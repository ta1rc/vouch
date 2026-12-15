package app.vouch.feature.pose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult

/**
 * Runs MediaPipe pose tracking on camera frames, fully on the phone.
 * Prefers the GPU and falls back to CPU if the GPU delegate is unavailable.
 */
class PoseEngine(
    context: Context,
    private val onPose: (landmarks: List<Point>?, imageWidth: Int, imageHeight: Int, inferenceMs: Long, delegate: String) -> Unit,
) : ImageAnalysis.Analyzer {

    private val landmarker: PoseLandmarker
    val delegate: String
    private var lastTimestamp = 0L

    init {
        var made: PoseLandmarker? = null
        var used = "GPU"
        for (d in listOf(Delegate.GPU, Delegate.CPU)) {
            try {
                made = PoseLandmarker.createFromOptions(context, options(d))
                used = d.name
                break
            } catch (e: Exception) {
                Log.w("PoseEngine", "Delegate $d unavailable: ${e.message}")
            }
        }
        landmarker = made ?: error("Pose model could not load")
        delegate = used
    }

    private fun options(d: Delegate) = PoseLandmarker.PoseLandmarkerOptions.builder()
        .setBaseOptions(BaseOptions.builder().setModelAssetPath("pose_landmarker_lite.task").setDelegate(d).build())
        .setRunningMode(RunningMode.LIVE_STREAM)
        .setNumPoses(1)
        .setMinPoseDetectionConfidence(0.5f)
        .setMinPosePresenceConfidence(0.5f)
        .setMinTrackingConfidence(0.5f)
        .setResultListener(::handle)
        .setErrorListener { e -> Log.w("PoseEngine", "Inference error: ${e.message}") }
        .build()

    private var frameW = 0
    private var frameH = 0

    override fun analyze(image: ImageProxy) {
        val rotation = image.imageInfo.rotationDegrees
        val raw = image.toBitmap()
        image.close()
        val bitmap = if (rotation == 0) raw else {
            val m = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        }
        frameW = bitmap.width
        frameH = bitmap.height
        val ts = SystemClock.uptimeMillis().coerceAtLeast(lastTimestamp + 1)
        lastTimestamp = ts
        landmarker.detectAsync(BitmapImageBuilder(bitmap).build(), ts)
    }

    private fun handle(result: PoseLandmarkerResult, input: com.google.mediapipe.framework.image.MPImage) {
        val ms = SystemClock.uptimeMillis() - result.timestampMs()
        val pose = result.landmarks().firstOrNull()?.map { lm ->
            Point(lm.x(), lm.y(), lm.visibility().orElse(1f))
        }
        onPose(pose, input.width, input.height, ms, delegate)
    }

    fun close() = landmarker.close()
}
