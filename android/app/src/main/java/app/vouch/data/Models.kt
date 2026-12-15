package app.vouch.data

import androidx.compose.ui.graphics.Color
import app.vouch.feature.pose.Exercise
import java.time.LocalTime

enum class Category(val label: String, val emoji: String) {
    Gym("Gym", "🏋️"),
    Run("Run", "🏃"),
    Walk("Walk", "🚶"),
    Read("Read", "📖"),
    Meal("Eat well", "🥗"),
    Mind("Mind", "🧘"),
    Other("Other", "✨");

    /** sky top, sky bottom, sun, far hill, near hill */
    fun palette(dark: Boolean): List<Color> = when (this) {
        Gym -> listOf(0xFFFFE3D3, 0xFFFFF4EC, 0xFFFF9A6C, 0xFFB9D9C9, 0xFF7FB79E)
        Run -> listOf(0xFFCDEBF7, 0xFFF1FAFD, 0xFFFFC16E, 0xFF9CCFE0, 0xFF4E9DB8)
        Walk -> listOf(0xFFDFF2E4, 0xFFF6FBF4, 0xFFFFD27A, 0xFFAED7B3, 0xFF6FB07A)
        Read -> listOf(0xFFE7E3F6, 0xFFF8F6FD, 0xFFFFB98A, 0xFFC5BEE6, 0xFF8E86C6)
        Meal -> listOf(0xFFFFF0D2, 0xFFFFFAEE, 0xFFFF8A65, 0xFFD8E6A8, 0xFF9DBE6A)
        Mind -> listOf(0xFFD7EEF9, 0xFFF2FAFD, 0xFFFFE08A, 0xFFB6DCEB, 0xFF6FA9C6)
        Other -> listOf(0xFFDCEBF3, 0xFFF4F9FC, 0xFFFFB47A, 0xFFB7D3E2, 0xFF7AA7C2)
    }.map { Color(it) }
}

sealed interface ProofKind {
    /** A live photo, checked on the phone. */
    data object Photo : ProofKind
    /** Reps counted live by the camera. */
    data class Reps(val target: Int, val exercise: Exercise = Exercise.Squat) : ProofKind
}

data class ProofWindow(val start: LocalTime, val end: LocalTime) {
    fun contains(t: LocalTime) = !t.isBefore(start) && !t.isAfter(end)
    val label: String get() = "${fmt(start)} – ${fmt(end)}"

    private fun fmt(t: LocalTime): String {
        val h = if (t.hour % 12 == 0) 12 else t.hour % 12
        val m = if (t.minute == 0) "" else ":%02d".format(t.minute)
        return "$h$m ${if (t.hour < 12) "am" else "pm"}"
    }
}

data class Goal(
    val id: String,
    val title: String,
    val category: Category,
    val window: ProofWindow?,
    val proof: ProofKind,
)

data class CheckIn(
    val id: String,
    val goalId: String,
    val personName: String,
    val goalTitle: String,
    val category: Category,
    val minutesAgo: Int,
    val note: String? = null,
    val photoPath: String? = null,
    val reps: Int? = null,
    /** true = checked on the phone and matched, false = shared unchecked, null = not a photo. */
    val verified: Boolean? = null,
    /** What the phone recognised in the photo, e.g. "book jacket". */
    val seen: String? = null,
    val reactions: Map<String, Int> = emptyMap(),
)

enum class GoalStatus { Upcoming, Open, Anytime, Sealed, Missed }

data class Friend(
    val name: String,
    val promisesToday: Int,
    val doneToday: Int,
    val streak: Int,
    /** Promises kept and made over the last 7 days. */
    val weekKept: Int = 0,
    val weekTotal: Int = 0,
)

data class GoalWithStatus(val goal: Goal, val status: GoalStatus, val checkIn: CheckIn?)
