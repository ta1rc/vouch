package app.vouch.feature.pose

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sqrt

data class Point(val x: Float, val y: Float, val visibility: Float = 1f)

/**
 * Counts squats from body landmarks. A rep is: knees bend below [downAngle],
 * then straighten past [upAngle]. Uses whichever leg the camera sees best,
 * and smooths the angle so jitter can't fake a rep.
 */
class SquatCounter(
    private val downAngle: Float = 100f,
    private val upAngle: Float = 160f,
) {
    enum class Phase { Up, Down }

    var reps = 0
        private set
    var phase = Phase.Up
        private set
    var kneeAngle = 180f
        private set
    /** 0 = standing tall, 1 = deep enough to count. */
    var depth = 0f
        private set

    private var smoothed = Float.NaN

    /**
     * @param hip, knee, ankle for left and right legs (MediaPipe 23/25/27 and 24/26/28).
     * @return true when this frame completed a rep.
     */
    fun update(leftHip: Point, leftKnee: Point, leftAnkle: Point, rightHip: Point, rightKnee: Point, rightAnkle: Point): Boolean {
        val leftVis = minOf(leftHip.visibility, leftKnee.visibility, leftAnkle.visibility)
        val rightVis = minOf(rightHip.visibility, rightKnee.visibility, rightAnkle.visibility)
        if (maxOf(leftVis, rightVis) < 0.5f) return false

        val raw = if (leftVis >= rightVis) angle(leftHip, leftKnee, leftAnkle) else angle(rightHip, rightKnee, rightAnkle)
        smoothed = if (smoothed.isNaN()) raw else smoothed * 0.6f + raw * 0.4f
        kneeAngle = smoothed
        depth = ((upAngle - smoothed) / (upAngle - downAngle)).coerceIn(0f, 1f)

        return when {
            phase == Phase.Up && smoothed < downAngle -> { phase = Phase.Down; false }
            phase == Phase.Down && smoothed > upAngle -> { phase = Phase.Up; reps++; true }
            else -> false
        }
    }

    fun reset() {
        reps = 0; phase = Phase.Up; kneeAngle = 180f; depth = 0f; smoothed = Float.NaN
    }

    companion object {
        /** Angle at [b] in degrees between segments b→a and b→c. */
        fun angle(a: Point, b: Point, c: Point): Float {
            val v1x = a.x - b.x; val v1y = a.y - b.y
            val v2x = c.x - b.x; val v2y = c.y - b.y
            val dot = v1x * v2x + v1y * v2y
            val mag = sqrt(v1x * v1x + v1y * v1y) * sqrt(v2x * v2x + v2y * v2y)
            if (mag < 1e-6f) return 180f
            val cos = (dot / mag).coerceIn(-1f, 1f)
            return abs(Math.toDegrees(acos(cos).toDouble()).toFloat())
        }
    }
}
