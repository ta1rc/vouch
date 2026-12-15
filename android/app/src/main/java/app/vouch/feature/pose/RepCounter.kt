package app.vouch.feature.pose

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sqrt

data class Point(val x: Float, val y: Float, val visibility: Float = 1f)

/**
 * The joints and angles that make one rep of an exercise.
 * Landmark indices follow MediaPipe's 33-point body model.
 */
enum class Exercise(
    val label: String,
    val left: Triple<Int, Int, Int>,
    val right: Triple<Int, Int, Int>,
    /** Joint must bend below this to count as "down". */
    val downAngle: Float,
    /** And straighten past this to finish the rep. */
    val upAngle: Float,
    val setupHint: String,
) {
    Squat(
        "squats", left = Triple(23, 25, 27), right = Triple(24, 26, 28),
        downAngle = 100f, upAngle = 160f,
        setupHint = "Prop the phone up and step back until your whole body is in view.",
    ),
    Pushup(
        "push-ups", left = Triple(11, 13, 15), right = Triple(12, 14, 16),
        downAngle = 95f, upAngle = 150f,
        setupHint = "Put the phone on the floor facing you, a metre or two away, so your arms and shoulders are in view.",
    ),
}

/**
 * Counts reps from body landmarks. A rep is: the joint bends below the
 * exercise's down angle, then straightens past its up angle. Uses whichever
 * side the camera sees best and smooths the angle so jitter can't fake a rep.
 */
class RepCounter(val exercise: Exercise) {
    enum class Phase { Up, Down }

    var reps = 0
        private set
    var phase = Phase.Up
        private set
    var angle = 180f
        private set
    /** 0 = fully extended, 1 = deep enough to count. */
    var depth = 0f
        private set
    /** False when the body isn't in a position where this exercise makes sense. */
    var inPosition = false
        private set

    private var smoothed = Float.NaN

    /** @return true when this frame completed a rep. */
    fun update(landmarks: List<Point>): Boolean {
        if (landmarks.size < 33) return false
        val (la, lb, lc) = exercise.left
        val (ra, rb, rc) = exercise.right
        val leftVis = minOf(landmarks[la].visibility, landmarks[lb].visibility, landmarks[lc].visibility)
        val rightVis = minOf(landmarks[ra].visibility, landmarks[rb].visibility, landmarks[rc].visibility)
        if (maxOf(leftVis, rightVis) < 0.5f) { inPosition = false; return false }

        val useLeft = leftVis >= rightVis
        val (a, b, c) = if (useLeft) Triple(landmarks[la], landmarks[lb], landmarks[lc]) else Triple(landmarks[ra], landmarks[rb], landmarks[rc])
        inPosition = positionOk(a, b, c)
        if (!inPosition) return false

        val raw = angle(a, b, c)
        smoothed = if (smoothed.isNaN()) raw else smoothed * 0.6f + raw * 0.4f
        angle = smoothed
        depth = ((exercise.upAngle - smoothed) / (exercise.upAngle - exercise.downAngle)).coerceIn(0f, 1f)

        return when {
            phase == Phase.Up && smoothed < exercise.downAngle -> { phase = Phase.Down; false }
            phase == Phase.Down && smoothed > exercise.upAngle -> { phase = Phase.Up; reps++; true }
            else -> false
        }
    }

    /**
     * Push-ups: hands are on the floor, so wrists stay below the shoulders.
     * Bending your arms while standing lifts the wrists up and won't count.
     * (y grows downward in image coordinates.)
     */
    private fun positionOk(a: Point, b: Point, c: Point): Boolean = when (exercise) {
        Exercise.Squat -> true
        Exercise.Pushup -> c.y > a.y + 0.03f
    }

    fun reset() {
        reps = 0; phase = Phase.Up; angle = 180f; depth = 0f; smoothed = Float.NaN; inPosition = false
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
