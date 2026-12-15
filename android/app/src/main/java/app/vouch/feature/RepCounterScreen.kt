package app.vouch.feature

import android.util.Size as ASize
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import app.vouch.data.DemoStore
import app.vouch.data.ProofKind
import app.vouch.feature.pose.Point
import app.vouch.feature.pose.PoseEngine
import app.vouch.feature.pose.Exercise
import app.vouch.feature.pose.RepCounter
import app.vouch.ui.Motion
import app.vouch.ui.PrimaryButton
import app.vouch.ui.oceanColors
import app.vouch.ui.LocalOcean
import app.vouch.ui.CameraPalette
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

private val Bones = listOf(
    11 to 12, 11 to 13, 13 to 15, 12 to 14, 14 to 16,
    11 to 23, 12 to 24, 23 to 24, 23 to 25, 25 to 27, 24 to 26, 26 to 28,
)

@Composable
fun RepCounterScreen(store: DemoStore, nav: NavHostController, goalId: String) {
    val goal = store.goal(goalId)
    val reps = goal?.proof as? ProofKind.Reps
    val target = reps?.target ?: 10
    val exercise = reps?.exercise ?: Exercise.Squat
    BackHandler { nav.popBackStack() }

    Box(Modifier.fillMaxSize().background(Color(0xFF0E0D0C))) {
        CompositionLocalProvider(LocalOcean provides CameraPalette) { WithCameraPermission {
            RepCounter(
                title = goal?.title ?: exercise.label,
                target = target,
                exercise = exercise,
                onClose = { nav.popBackStack() },
                onDone = { reps ->
                    store.seal(goalId, reps = reps)
                    nav.popBackStack()
                },
            )
        } }
    }
}

@Composable
private fun RepCounter(title: String, target: Int, exercise: Exercise, onClose: () -> Unit, onDone: (Int) -> Unit) {
    val c = oceanColors
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    val counter = remember { RepCounter(exercise) }
    var inPosition by remember { mutableStateOf(false) }
    var reps by remember { mutableIntStateOf(0) }
    var depth by remember { mutableFloatStateOf(0f) }
    var pose by remember { mutableStateOf<List<Point>?>(null) }
    var imageSize by remember { mutableStateOf(ASize(480, 640)) }
    var inferenceMs by remember { mutableLongStateOf(0L) }
    var delegate by remember { mutableStateOf("…") }
    var lastSeen by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(false) }

    val executor = remember { Executors.newSingleThreadExecutor() }
    val engine = remember {
        PoseEngine(context) { lms, w, h, ms, d ->
            imageSize = ASize(w, h)
            inferenceMs = ms
            delegate = d
            pose = lms
            if (lms != null && lms.size >= 33) {
                lastSeen = System.currentTimeMillis()
                if (!finished) {
                    val repDone = counter.update(lms)
                    depth = counter.depth
                    inPosition = counter.inPosition
                    if (repDone) {
                        reps = counter.reps
                        if (reps >= target) finished = true
                    }
                }
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            executor.shutdown()
            engine.close()
        }
    }

    // Haptic tick on each rep, a firmer one when the target is hit.
    LaunchedEffect(reps) { if (reps > 0) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    LaunchedEffect(finished) { if (finished) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }

    // "Step into view" hint when no body is seen for a moment.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(300); now = System.currentTimeMillis() } }
    val inView = now - lastSeen < 800

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val view = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                providerFuture.addListener({
                    val provider = providerFuture.get()
                    val selector = ResolutionSelector.Builder()
                        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                        .setResolutionStrategy(ResolutionStrategy(ASize(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
                        .build()
                    val preview = Preview.Builder()
                        .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build())
                        .build().also { it.surfaceProvider = view.surfaceProvider }
                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(selector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build().also { it.setAnalyzer(executor, engine) }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                }, ContextCompat.getMainExecutor(ctx))
                view
            },
        )

        // Skeleton, mirrored to match the selfie preview.
        Canvas(Modifier.fillMaxSize()) {
            val lms = pose ?: return@Canvas
            val iw = imageSize.width.toFloat()
            val ih = imageSize.height.toFloat()
            val scale = maxOf(size.width / iw, size.height / ih)
            val dx = (size.width - iw * scale) / 2f
            val dy = (size.height - ih * scale) / 2f
            fun at(p: Point) = Offset((1f - p.x) * iw * scale + dx, p.y * ih * scale + dy)
            val bone = Brush.linearGradient(listOf(c.glow, Color(0xFFFFB199)))
            Bones.forEach { (a, b) ->
                if (lms[a].visibility > 0.5f && lms[b].visibility > 0.5f) {
                    drawLine(bone, at(lms[a]), at(lms[b]), strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            listOf(23, 24, 25, 26, 27, 28, 11, 12).forEach { i ->
                if (lms[i].visibility > 0.5f) {
                    drawCircle(Color.White, 6.dp.toPx(), at(lms[i]))
                    drawCircle(c.glow, 3.5.dp.toPx(), at(lms[i]))
                }
            }
        }

        // Top bar
        Row(Modifier.statusBarsPadding().padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundDark(Icons.Rounded.Close, "Close", onClose)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("COUNTED LIVE", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.size(44.dp))
        }

        // Depth meter: fills as you squat down.
        val shownDepth by animateFloatAsState(depth, Motion.snappy(), label = "depth")
        Box(
            Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).width(10.dp).fillMaxHeight(0.36f)
                .clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
        ) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(shownDepth)
                    .clip(CircleShape).background(if (shownDepth >= 0.99f) c.glow else Color.White),
            )
        }

        // Bottom panel
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE60E0D0C))))
                .navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility((!inView || !inPosition) && !finished, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
                Text(
                    exercise.setupHint,
                    color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 16.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.4f)).padding(14.dp),
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedContent(
                    targetState = reps,
                    transitionSpec = { (slideInVertically { -it } + fadeIn() + scaleIn(initialScale = 1.3f)) togetherWith (slideOutVertically { it } + fadeOut()) },
                    label = "reps",
                ) { n ->
                    Text("$n", color = Color.White, fontSize = 88.sp, fontWeight = FontWeight.Bold, fontFamily = app.vouch.ui.Display)
                }
                Text(" / $target", color = Color.White.copy(alpha = 0.6f), fontSize = 28.sp, modifier = Modifier.padding(bottom = 20.dp))
            }
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Memory, null, tint = c.glow, modifier = Modifier.size(14.dp))
                Text(
                    "On-device · $delegate · ${inferenceMs} ms · offline",
                    color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(18.dp))
            AnimatedVisibility(finished, enter = fadeIn() + scaleIn(initialScale = 0.9f)) {
                PrimaryButton("Promise kept · Seal it", Modifier.fillMaxWidth()) { onDone(reps) }
            }
        }
    }
}
