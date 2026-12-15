package app.vouch.feature.proof

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import app.vouch.data.Category
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imageclassifier.ImageClassifier
import java.io.File

data class CheckResult(val verdict: Verdict, val labels: List<Label>, val millis: Long, val delegate: String)

/** Classifies a proof photo on the phone. Nothing leaves the device. */
class ProofChecker(context: Context) : AutoCloseable {

    private val classifier: ImageClassifier
    private val delegate: String

    init {
        var made: ImageClassifier? = null
        var used = "CPU"
        for (d in listOf(Delegate.GPU, Delegate.CPU)) {
            try {
                made = ImageClassifier.createFromOptions(
                    context,
                    ImageClassifier.ImageClassifierOptions.builder()
                        .setBaseOptions(BaseOptions.builder().setModelAssetPath("efficientnet_lite2.tflite").setDelegate(d).build())
                        .setRunningMode(RunningMode.IMAGE)
                        .setMaxResults(10)
                        .build(),
                )
                used = d.name
                break
            } catch (e: Exception) {
                Log.w("ProofChecker", "Delegate $d unavailable: ${e.message}")
            }
        }
        classifier = made ?: error("Image model could not load")
        delegate = used
    }

    fun check(photo: File, category: Category): CheckResult {
        val bitmap = loadUpright(photo)
        val start = SystemClock.uptimeMillis()
        val result = classifier.classify(BitmapImageBuilder(bitmap).build())
        val ms = SystemClock.uptimeMillis() - start
        val labels = result.classificationResult().classifications().firstOrNull()?.categories().orEmpty()
            .map { Label(it.categoryName(), it.score()) }
        Log.d("ProofChecker", "$category → ${labels.take(5)} in ${ms}ms on $delegate")
        return CheckResult(ProofRules.judge(category, labels), labels, ms, delegate)
    }

    private fun loadUpright(file: File): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 512) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        val rotation = when (ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        return if (rotation == 0f) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation) }, true)
    }

    override fun close() = classifier.close()
}
