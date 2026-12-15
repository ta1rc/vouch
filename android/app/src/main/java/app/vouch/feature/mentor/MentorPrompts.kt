package app.vouch.feature.mentor

import app.vouch.data.DemoStore
import app.vouch.data.GoalStatus
import app.vouch.data.ProofKind
import java.time.LocalTime

/** Everything the mentor is told. Kept short: small models follow short prompts best. */
object MentorPrompts {

    fun system(day: String) = """
You are the coach inside Vouch, an app where small groups of friends keep daily promises and prove them with live photos or reps counted by the phone.

How you talk:
- Speak to the user as "you", never "we".
- Honest, warm and brief. Two to four short sentences unless asked for more.
- Name what actually happened today. Praise real wins, don't pretend misses didn't happen.
- Suggest one small, concrete next step. Never shame, never lecture.
- Plain everyday English. No lists unless asked. At most one emoji.
- Only mention promises exactly as listed below. If KEPT is none, nothing is done yet: never praise something that isn't in KEPT.
- Today is not over until midnight; talk about tonight, not tomorrow, if things are still to do.

Today:
$day
""".trim()

    fun user(message: String) = message.trim()

    /** A plain-text snapshot of the day, pre-digested so a small model can't misread it. */
    fun dayContext(store: DemoStore, now: LocalTime = LocalTime.now()): String {
        val s = store.state.value
        val goals = s.goals.map { store.statusOf(it, now) }
        fun name(g: app.vouch.data.GoalWithStatus) = g.goal.title
        val kept = goals.filter { it.status == GoalStatus.Sealed }
        val missed = goals.filter { it.status == GoalStatus.Missed }
        val todo = goals.filter { it.status == GoalStatus.Open || it.status == GoalStatus.Anytime }
        val later = goals.filter { it.status == GoalStatus.Upcoming }
        fun list(xs: List<app.vouch.data.GoalWithStatus>, extra: (app.vouch.data.GoalWithStatus) -> String = { "" }) =
            if (xs.isEmpty()) "none" else xs.joinToString("; ") { name(it) + extra(it) }
        val behind = s.friends.filter { it.doneToday < it.promisesToday }.sortedBy { it.doneToday }
        val ahead = s.friends.filter { it.doneToday >= it.promisesToday && it.promisesToday > 0 }
        return listOf(
            "It is ${now.hour}:${"%02d".format(now.minute)}.",
            "Summary: kept ${kept.size} of ${goals.size} promises so far today.",
            "KEPT: " + list(kept) { g -> g.checkIn?.reps?.let { " ($it reps)" } ?: "" },
            "STILL TO DO TODAY: " + list(todo) { g -> g.goal.window?.let { " (until ${it.label.substringAfter("–").trim()})" } ?: "" },
            "OPENS LATER: " + list(later) { g -> " (${g.goal.window?.label})" },
            "MISSED: " + list(missed),
            "Streak: ${s.streak} days. This week: ${s.weekKept} of ${s.weekTotal} kept.",
            "Friends done for today: " + (ahead.joinToString { it.name }.ifEmpty { "none yet" }),
            "Friends behind today: " + (behind.joinToString { "${it.name} (${it.doneToday} of ${it.promisesToday})" }.ifEmpty { "none" }),
        ).joinToString("\n")
    }

    const val REVIEW = "Give me my review for today so far, and one thing to do next."
    val suggestions = listOf(
        "Plan my tomorrow",
        "I keep skipping my workouts. Help?",
        "Write a kind nudge for whoever is behind",
        "How is my circle doing?",
    )
}
