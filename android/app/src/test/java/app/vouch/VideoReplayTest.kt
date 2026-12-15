package app.vouch

import app.vouch.feature.pose.Exercise
import app.vouch.feature.pose.Point
import app.vouch.feature.pose.RepCounter
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Replays pose landmarks recorded from a real video through the counter.
 * Put recordings in src/test/resources/replays/<exercise>-<expected reps>.csv,
 * e.g. pushup-5.csv. Skipped when there are none.
 */
class VideoReplayTest {

    @Test fun replaysCountTheExpectedReps() {
        val dir = File("src/test/resources/replays")
        val files = dir.listFiles { f -> f.extension == "csv" }.orEmpty()
        assumeTrue("no recordings", files.isNotEmpty())
        for (file in files) {
            val (name, expected) = file.nameWithoutExtension.split("-")
            val exercise = if (name == "pushup") Exercise.Pushup else Exercise.Squat
            val counter = RepCounter(exercise)
            var minAngle = 180f
            file.forEachLine { line ->
                val v = line.split(",")
                if (v.size >= 1 + 33 * 3) {
                    val pts = (0 until 33).map { i -> Point(v[1 + i * 3].toFloat(), v[2 + i * 3].toFloat(), v[3 + i * 3].toFloat()) }
                    counter.update(pts)
                    if (counter.inPosition) minAngle = minOf(minAngle, counter.angle)
                }
            }
            println("${file.name}: counted ${counter.reps}, deepest angle ${minAngle.toInt()}°")
            assertEquals(file.name, expected.toInt(), counter.reps)
        }
    }
}
