package app.vouch

import app.vouch.feature.pose.Point
import app.vouch.feature.pose.SquatCounter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class SquatCounterTest {

    /** Leg with the given knee angle: hip straight above the knee, ankle rotated. */
    private fun leg(kneeDeg: Double, vis: Float = 1f): Triple<Point, Point, Point> {
        val knee = Point(0.5f, 0.6f, vis)
        val hip = Point(0.5f, 0.4f, vis)
        val r = Math.toRadians(kneeDeg)
        // Vector knee->hip points up (0,-1); rotate by kneeDeg to get knee->ankle.
        val ankle = Point((0.5 + 0.2 * sin(r)).toFloat(), (0.6 - 0.2 * cos(r)).toFloat(), vis)
        return Triple(hip, knee, ankle)
    }

    private fun SquatCounter.feed(deg: Double, vis: Float = 1f): Boolean {
        val (h, k, a) = leg(deg, vis)
        return update(h, k, a, h, k, a)
    }

    @Test fun angleOfStraightLegIs180() {
        val (h, k, a) = leg(180.0)
        assertEquals(180f, SquatCounter.angle(h, k, a), 0.5f)
    }

    @Test fun angleOfRightAngleIs90() {
        val (h, k, a) = leg(90.0)
        assertEquals(90f, SquatCounter.angle(h, k, a), 0.5f)
    }

    @Test fun fullSquatCountsOnce() {
        val s = SquatCounter()
        repeat(5) { s.feed(175.0) }
        repeat(8) { s.feed(80.0) }
        var counted = false
        repeat(8) { if (s.feed(175.0)) counted = true }
        assertTrue(counted)
        assertEquals(1, s.reps)
    }

    @Test fun halfSquatDoesNotCount() {
        val s = SquatCounter()
        repeat(5) { s.feed(175.0) }
        repeat(8) { s.feed(125.0) }
        repeat(8) { s.feed(175.0) }
        assertEquals(0, s.reps)
    }

    @Test fun singleJitterFrameCannotFakeARep() {
        val s = SquatCounter()
        repeat(5) { s.feed(175.0) }
        s.feed(60.0)
        repeat(5) { s.feed(175.0) }
        assertEquals(0, s.reps)
    }

    @Test fun hiddenLegsAreIgnored() {
        val s = SquatCounter()
        repeat(5) { assertFalse(s.feed(80.0, vis = 0.2f)) }
        assertEquals(SquatCounter.Phase.Up, s.phase)
    }

    @Test fun twentySquats() {
        val s = SquatCounter()
        repeat(20) {
            repeat(6) { s.feed(175.0) }
            repeat(6) { s.feed(85.0) }
        }
        repeat(6) { s.feed(175.0) }
        assertEquals(20, s.reps)
    }
}
