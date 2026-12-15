package app.vouch.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import app.vouch.feature.pose.Exercise
import java.time.LocalTime
import java.util.UUID

/**
 * In-memory circle used until the backend is wired up. Everything here
 * behaves like the real thing: windows open and close with the clock and
 * proof seals a goal.
 */
class DemoStore {

    data class State(
        val me: String = "You",
        val circleName: String = "Sunrise Club",
        val goals: List<Goal>,
        val myCheckIns: List<CheckIn> = emptyList(),
        val feed: List<CheckIn>,
        val friends: List<Friend>,
        val streak: Int = 6,
        val weekKept: Int = 14,
        val weekTotal: Int = 18,
        val totalKept: Int = 87,
        /** Share of promises kept per day for the last 35 days, oldest first. -1 = no promises. */
        val history: List<Float> = demoHistory(),
    )

    private val _state = MutableStateFlow(seed())
    val state: StateFlow<State> = _state.asStateFlow()

    fun statusOf(goal: Goal, now: LocalTime = LocalTime.now()): GoalWithStatus {
        val done = _state.value.myCheckIns.firstOrNull { it.goalId == goal.id }
        val status = when {
            done != null -> GoalStatus.Sealed
            goal.window == null -> GoalStatus.Anytime
            goal.window.contains(now) -> GoalStatus.Open
            now.isBefore(goal.window.start) -> GoalStatus.Upcoming
            else -> GoalStatus.Missed
        }
        return GoalWithStatus(goal, status, done)
    }

    fun goal(id: String): Goal? = _state.value.goals.firstOrNull { it.id == id }

    fun checkIn(id: String): CheckIn? =
        _state.value.myCheckIns.firstOrNull { it.id == id } ?: _state.value.feed.firstOrNull { it.id == id }

    fun seal(goalId: String, photoPath: String? = null, reps: Int? = null, note: String? = null, verified: Boolean? = null, seen: String? = null) {
        val goal = goal(goalId) ?: return
        val entry = CheckIn(
            id = UUID.randomUUID().toString(),
            goalId = goalId,
            personName = _state.value.me,
            goalTitle = goal.title,
            category = goal.category,
            minutesAgo = 0,
            note = note,
            photoPath = photoPath,
            reps = reps,
            verified = verified,
            seen = seen,
        )
        _state.update { it.copy(myCheckIns = it.myCheckIns.filterNot { c -> c.goalId == goalId } + entry, feed = listOf(entry) + it.feed) }
    }

    fun react(checkInId: String, emoji: String) {
        _state.update { s ->
            s.copy(feed = s.feed.map { c ->
                if (c.id != checkInId) c
                else c.copy(reactions = c.reactions + (emoji to (c.reactions[emoji] ?: 0) + 1))
            })
        }
    }

    fun addGoal(title: String, category: Category, window: ProofWindow?, proof: ProofKind) {
        val g = Goal(UUID.randomUUID().toString(), title, category, window, proof)
        _state.update { it.copy(goals = it.goals + g) }
    }

    fun removeGoal(id: String) {
        _state.update { s -> s.copy(goals = s.goals.filterNot { it.id == id }, myCheckIns = s.myCheckIns.filterNot { it.goalId == id }) }
    }

    private fun seed(): State {
        val now = LocalTime.now()
        // A window that's open right now, kept inside today so it never wraps past midnight.
        val openWindow = ProofWindow(
            if (now.hour == 0) LocalTime.MIDNIGHT else now.minusHours(1).withMinute(0),
            if (now.hour >= 22) LocalTime.of(23, 59) else now.plusHours(2).withMinute(0),
        )
        val goals = listOf(
            Goal("pushups", "5 push-ups", Category.Gym, openWindow, ProofKind.Reps(5, Exercise.Pushup)),
            Goal("read", "Read 20 pages", Category.Read, null, ProofKind.Photo),
            Goal("meal", "Home-cooked dinner", Category.Meal, ProofWindow(LocalTime.of(19, 0), LocalTime.of(22, 30)), ProofKind.Photo),
        )
        val feed = listOf(
            CheckIn("c1", "x", "Aarav", "Morning run, 5 km", Category.Run, 42, note = "Legs are gone. Worth it.", reactions = mapOf("🔥" to 3, "👏" to 1)),
            CheckIn("c2", "x", "Meera", "30 squats", Category.Gym, 75, reps = 30, reactions = mapOf("💪" to 2)),
            CheckIn("c3", "x", "Kabir", "Read 20 pages", Category.Read, 130, note = "Finally finished chapter 4", verified = true, seen = "book jacket", reactions = mapOf("📚" to 1)),
            CheckIn("c4", "x", "Isha", "Home-cooked dinner", Category.Meal, 210, verified = true, seen = "plate"),
        )
        val friends = listOf(
            Friend("Aarav", 3, 2, 12, weekKept = 17, weekTotal = 20),
            Friend("Meera", 2, 2, 21, weekKept = 14, weekTotal = 14),
            Friend("Kabir", 4, 1, 5, weekKept = 15, weekTotal = 26),
            Friend("Isha", 2, 1, 8, weekKept = 10, weekTotal = 13),
            Friend("Rohan", 3, 0, 0, weekKept = 6, weekTotal = 19),
        )
        return State(goals = goals, feed = feed, friends = friends)
    }
}

private fun demoHistory(): List<Float> {
    val rnd = java.util.Random(7)
    return List(35) { i ->
        when {
            i == 34 -> 0f // today, filled in live
            rnd.nextInt(9) == 0 -> -1f
            else -> listOf(0.34f, 0.5f, 0.67f, 1f, 1f, 1f, 0.67f)[rnd.nextInt(7)]
        }
    }
}
