package app.vouch

import app.vouch.feature.pose.Exercise
import app.vouch.feature.pose.Point
import app.vouch.feature.pose.RepCounter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class RepCounterTest {

    /**
     * A body with one joint bent to [deg] on both sides. The first point of
     * the joint sits straight above the middle one; the third is rotated.
     * [endDy] shifts the last point down (positive) or up (negative).
     */
    private fun body(exercise: Exercise, deg: Double, vis: Float = 1f, aboveY: Float = 0.4f): List<Point> {
        val pts = MutableList(33) { Point(0.5f, 0.5f, vis) }
        val r = Math.toRadians(deg)
        for ((a, b, c) in listOf(exercise.left, exercise.right)) {
            val mid = Point(0.5f, aboveY + 0.2f, vis)
            pts[a] = Point(0.5f, aboveY, vis)
            pts[b] = mid
            pts[c] = Point((0.5 + 0.2 * sin(r)).toFloat(), (mid.y - 0.2 * cos(r)).toFloat(), vis)
        }
        return pts
    }

    private fun RepCounter.feed(deg: Double, vis: Float = 1f) = update(body(exercise, deg, vis))

    @Test fun angleOfStraightJointIs180() {
        val b = body(Exercise.Squat, 180.0)
        assertEquals(180f, RepCounter.angle(b[23], b[25], b[27]), 0.5f)
    }

    @Test fun angleOfRightAngleIs90() {
        val b = body(Exercise.Squat, 90.0)
        assertEquals(90f, RepCounter.angle(b[23], b[25], b[27]), 0.5f)
    }

    @Test fun fullSquatCountsOnce() {
        val s = RepCounter(Exercise.Squat)
        repeat(5) { s.feed(175.0) }
        repeat(8) { s.feed(80.0) }
        var counted = false
        repeat(8) { if (s.feed(175.0)) counted = true }
        assertTrue(counted)
        assertEquals(1, s.reps)
    }

    @Test fun halfSquatDoesNotCount() {
        val s = RepCounter(Exercise.Squat)
        repeat(5) { s.feed(175.0) }
        repeat(8) { s.feed(125.0) }
        repeat(8) { s.feed(175.0) }
        assertEquals(0, s.reps)
    }

    @Test fun singleJitterFrameCannotFakeARep() {
        val s = RepCounter(Exercise.Squat)
        repeat(5) { s.feed(175.0) }
        s.feed(60.0)
        repeat(5) { s.feed(175.0) }
        assertEquals(0, s.reps)
    }

    @Test fun hiddenJointsAreIgnored() {
        val s = RepCounter(Exercise.Squat)
        repeat(5) { assertFalse(s.feed(80.0, vis = 0.2f)) }
        assertEquals(RepCounter.Phase.Up, s.phase)
    }

    @Test fun twentySquats() {
        val s = RepCounter(Exercise.Squat)
        repeat(20) {
            repeat(6) { s.feed(175.0) }
            repeat(6) { s.feed(85.0) }
        }
        repeat(6) { s.feed(175.0) }
        assertEquals(20, s.reps)
    }

    @Test fun fivePushups() {
        val p = RepCounter(Exercise.Pushup)
        // Straight arm (180) puts the wrist below the shoulder; a 70° bend still keeps it below.
        repeat(5) {
            repeat(6) { p.feed(175.0) }
            repeat(6) { p.feed(70.0) }
        }
        repeat(6) { p.feed(175.0) }
        assertEquals(5, p.reps)
    }

    @Test fun shallowPushupDoesNotCount() {
        val p = RepCounter(Exercise.Pushup)
        repeat(6) { p.feed(175.0) }
        repeat(8) { p.feed(120.0) }
        repeat(8) { p.feed(175.0) }
        assertEquals(0, p.reps)
    }

    @Test fun bendingArmsWhileStandingDoesNotCount() {
        val p = RepCounter(Exercise.Pushup)
        // A curl brings the wrist up past the shoulder: angle 20° puts the hand above the elbow and shoulder.
        repeat(3) {
            repeat(6) { p.feed(175.0) }
            repeat(6) { p.feed(20.0) }
        }
        repeat(6) { p.feed(175.0) }
        assertEquals(0, p.reps)
    }
}
