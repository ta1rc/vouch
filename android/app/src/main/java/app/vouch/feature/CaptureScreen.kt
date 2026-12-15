package app.vouch.feature

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import app.vouch.data.DemoStore
import app.vouch.ui.Motion
import app.vouch.ui.PrimaryButton
import app.vouch.ui.oceanColors
import app.vouch.ui.LocalOcean
import app.vouch.ui.CameraPalette
import androidx.compose.runtime.CompositionLocalProvider
import app.vouch.ui.pressable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import app.vouch.data.Category
import app.vouch.feature.proof.CheckResult
import app.vouch.feature.proof.ProofChecker
import app.vouch.feature.proof.Verdict
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val CameraDark = Color(0xFF0E0D0C)

@Composable
fun CaptureScreen(store: DemoStore, nav: NavHostController, goalId: String) {
    val goal = store.goal(goalId)
    var shot by remember { mutableStateOf<File?>(null) }
    val context = LocalContext.current
    // Load the image model while the person lines up the shot.
    val checker by produceState<ProofChecker?>(null) {
        value = withContext(Dispatchers.Default) { runCatching { ProofChecker(context.applicationContext) }.getOrNull() }
        awaitDispose { value?.close() }
    }
    BackHandler { if (shot != null) { shot?.delete(); shot = null } else nav.popBackStack() }

    Box(Modifier.fillMaxSize().background(CameraDark)) {
        CompositionLocalProvider(LocalOcean provides CameraPalette) { WithCameraPermission {
            AnimatedContent(
                targetState = shot,
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut() },
                label = "capture",
            ) { file ->
                if (file == null) {
                    LiveCamera(goal?.title ?: "Proof", onClose = { nav.popBackStack() }, onShot = { shot = it })
                } else {
                    Review(
                        file = file,
                        title = goal?.title ?: "Proof",
                        category = goal?.category ?: Category.Other,
                        checker = checker,
                        onRetake = { file.delete(); shot = null },
                        onSeal = { note, verdict ->
                            store.seal(
                                goalId,
                                photoPath = file.absolutePath,
                                note = note.ifBlank { null },
                                verified = verdict is Verdict.Matches,
                                seen = (verdict as? Verdict.Matches)?.seen,
                            )
                            nav.popBackStack()
                        },
                    )
                }
            }
        } }
    }
}

@Composable
private fun LiveCamera(title: String, onClose: () -> Unit, onShot: (File) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val controller = remember {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(LifecycleCameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
        }
    }
    var busy by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (busy) 0.86f else 1f, Motion.snappy(), label = "shutter")

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize().padding(top = 0.dp).clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    this.controller = controller
                    controller.bindToLifecycle(lifecycle)
                }
            },
        )
        Row(
            Modifier.statusBarsPadding().padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundDark(Icons.Rounded.Close, "Close", onClose)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("LIVE PROOF", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
            RoundDark(Icons.Rounded.Cameraswitch, "Flip camera") {
                controller.cameraSelector =
                    if (controller.cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) CameraSelector.DEFAULT_FRONT_CAMERA
                    else CameraSelector.DEFAULT_BACK_CAMERA
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("No gallery. Only what's in front of you right now.", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .size(78.dp)
                    .scale(press)
                    .border(4.dp, Color.White, CircleShape)
                    .padding(7.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .pressable({
                        if (busy) return@pressable
                        busy = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        takePhoto(context, controller, onDone = { busy = false; onShot(it) }, onFail = { busy = false })
                    }, haptic = false),
            )
        }
    }
}

private fun takePhoto(context: Context, controller: LifecycleCameraController, onDone: (File) -> Unit, onFail: () -> Unit) {
    val dir = File(context.filesDir, "proof").apply { mkdirs() }
    val file = File(dir, "${System.currentTimeMillis()}.jpg")
    controller.takePicture(
        ImageCapture.OutputFileOptions.Builder(file).build(),
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) = onDone(file)
            override fun onError(exception: ImageCaptureException) = onFail()
        },
    )
}

@Composable
private fun Review(
    file: File,
    title: String,
    category: Category,
    checker: ProofChecker?,
    onRetake: () -> Unit,
    onSeal: (String, Verdict?) -> Unit,
) {
    val c = oceanColors
    var note by remember { mutableStateOf("") }
    var result by remember(file) { mutableStateOf<CheckResult?>(null) }
    var failed by remember(file) { mutableStateOf(false) }
    LaunchedEffect(file, checker) {
        if (checker == null || result != null) return@LaunchedEffect
        val r = withContext(Dispatchers.Default) { runCatching { checker.check(file, category) }.getOrNull() }
        if (r == null) failed = true else result = r
    }
    val verdict = result?.verdict
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(verdict) {
        when (verdict) {
            is Verdict.Matches -> haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            is Verdict.Screen -> haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            else -> {}
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ProofPhoto(file.absolutePath, Modifier.fillMaxSize().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)))
            if (result == null && !failed) ScanSweep(Modifier.fillMaxSize().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)))
            Box(Modifier.statusBarsPadding().padding(16.dp)) { RoundDark(Icons.Rounded.Close, "Retake", onRetake) }
        }
        Column(
            Modifier.navigationBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            AnimatedContent(
                targetState = when {
                    failed -> "failed"
                    result == null -> "checking"
                    else -> "done"
                },
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut() },
                label = "verdict",
            ) { stage ->
                when (stage) {
                    "checking" -> VerdictRow(Icons.Rounded.Memory, c.glow, "Checking on this phone…", null)
                    "failed" -> VerdictRow(Icons.Rounded.HelpOutline, Color.White.copy(alpha = 0.7f), "Couldn't run the check", "You can still share it. Your circle will see it wasn't checked.")
                    else -> VerdictView(result!!)
                }
            }
            if (verdict !is Verdict.Screen) {
                BasicTextField(
                    value = note,
                    onValueChange = { if (it.length <= 120) note = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(c.accentEnd),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                        .padding(16.dp),
                    decorationBox = { inner ->
                        if (note.isEmpty()) Text("Add a line for your circle (optional)", color = Color.White.copy(alpha = 0.5f))
                        inner()
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val retakeOnly = verdict is Verdict.Screen
                Text(
                    "Retake",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .then(if (retakeOnly) Modifier.weight(1f) else Modifier)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (retakeOnly) 0.2f else 0.12f))
                        .pressable(onRetake)
                        .padding(horizontal = 22.dp, vertical = 16.dp),
                )
                if (!retakeOnly) {
                    PrimaryButton(
                        text = when (verdict) {
                            is Verdict.Matches -> "Seal it"
                            null -> if (failed) "Share anyway" else "Checking…"
                            else -> "Share anyway"
                        },
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Check,
                        enabled = result != null || failed,
                    ) { onSeal(note, verdict) }
                }
            }
        }
    }
}

@Composable
private fun VerdictView(r: CheckResult) {
    val c = oceanColors
    val speed = "${r.millis} ms on-device · offline"
    when (val v = r.verdict) {
        is Verdict.Matches -> VerdictRow(Icons.Rounded.Verified, c.glow, "Checked: looks like ${article(v.seen)}", speed)
        is Verdict.Unsure -> VerdictRow(
            Icons.Rounded.HelpOutline, Color(0xFFFFD27A),
            "Not sure this matches the promise",
            "You can still share it. Your circle will see it wasn't checked.",
        )
        is Verdict.Screen -> VerdictRow(
            Icons.Rounded.Block, c.glow,
            "That looks like a photo of a screen",
            "Proof has to be the real thing. Try again.",
        )
    }
}

private fun article(label: String): String {
    val pretty = label.lowercase().let { if (it == "book jacket") "a book" else it }
    if (pretty.startsWith("a ")) return pretty
    return if (pretty.first() in "aeiou") "an $pretty" else "a $pretty"
}

@Composable
private fun VerdictRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, detail: String?) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.08f)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            if (detail != null) Text(detail, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        }
    }
}

/** A soft band of light that sweeps over the photo while it's being checked. */
@Composable
private fun ScanSweep(modifier: Modifier) {
    val c = oceanColors
    val t by rememberInfiniteTransition(label = "scan").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "t",
    )
    Canvas(modifier) {
        val y = size.height * t
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, c.glow.copy(alpha = 0.3f), Color.Transparent),
                startY = y - 140f, endY = y + 140f,
            ),
        )
        drawLine(c.glow.copy(alpha = 0.9f), Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
    }
}

@Composable
fun RoundDark(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)).pressable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}
