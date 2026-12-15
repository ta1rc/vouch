package app.vouch

import app.vouch.data.DemoStore
import app.vouch.feature.mentor.MentorPrompts
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class MentorPromptsTest {
    private val evening = LocalTime.of(20, 30)

    @Test fun nothingKeptIsStatedPlainly() {
        val ctx = MentorPrompts.dayContext(DemoStore(), evening)
        assertTrue(ctx, ctx.contains("kept 0 of 3"))
        assertTrue(ctx, ctx.contains("KEPT: none"))
        assertTrue(ctx, ctx.contains("5 push-ups"))
    }

    @Test fun sealedPromiseMovesToKeptWithReps() {
        val store = DemoStore()
        store.seal("pushups", reps = 5)
        val ctx = MentorPrompts.dayContext(store, evening)
        assertTrue(ctx, ctx.contains("kept 1 of 3"))
        assertTrue(ctx, ctx.contains("KEPT: 5 push-ups (5 reps)"))
        assertFalse(ctx, ctx.lines().first { it.startsWith("STILL TO DO") }.contains("push-ups"))
    }

    @Test fun systemPromptCarriesTheDay() {
        val ctx = MentorPrompts.dayContext(DemoStore(), evening)
        val sys = MentorPrompts.system(ctx)
        assertTrue(sys.endsWith(ctx))
        assertTrue(sys.contains("never praise something that isn't in KEPT"))
    }
}
