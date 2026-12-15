package app.vouch.feature.mentor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.vouch.data.DemoStore
import app.vouch.ui.Display
import app.vouch.ui.GlassIconButton
import app.vouch.ui.OceanBackdrop
import app.vouch.ui.PrimaryButton
import app.vouch.ui.Ring
import app.vouch.ui.glass
import app.vouch.ui.oceanColors
import app.vouch.ui.pressable
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private data class Line(val fromCoach: Boolean, val text: String)

@Composable
fun MentorScreen(store: DemoStore, engine: MentorEngine, nav: NavHostController) {
    val c = oceanColors
    val state by engine.state.collectAsState()
    val lines = remember { mutableStateListOf<Line>() }
    var streaming by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf<Float?>(null) }
    var input by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    BackHandler { engine.stop(); nav.popBackStack() }

    LaunchedEffect(Unit) { engine.warmUp() }

    fun send(text: String, showAsUser: Boolean = true) {
        if (streaming || text.isBlank()) return
        if (showAsUser) lines += Line(false, text)
        lines += Line(true, "")
        streaming = true
        job = scope.launch {
            engine.ask(text, MentorPrompts.dayContext(store))
                .catch { lines[lines.lastIndex] = Line(true, "Sorry, I lost my train of thought. Try again?") }
                .collect { chunk ->
                    val last = lines.last()
                    lines[lines.lastIndex] = last.copy(text = last.text + chunk.text)
                    chunk.tokensPerSecond?.let { speed = it }
                }
            streaming = false
        }
    }

    // First thing the coach does: review the day.
    LaunchedEffect(state) {
        if (state is MentorState.Ready && lines.isEmpty()) {
            engine.newConversation(MentorPrompts.dayContext(store))
            send(MentorPrompts.REVIEW, showAsUser = false)
        }
    }
    LaunchedEffect(lines.size, lines.lastOrNull()?.text?.length) {
        if (lines.isNotEmpty()) list.animateScrollToItem(lines.size)
    }

    OceanBackdrop {
        Column(Modifier.fillMaxSize().imePadding()) {
            Row(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back") { engine.stop(); nav.popBackStack() }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Coach", style = MaterialTheme.typography.headlineSmall, color = c.ink)
                    StatusLine(state, speed)
                }
            }

            AnimatedContent(
                targetState = state is MentorState.Ready,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f),
                label = "mentor",
            ) { ready ->
                if (!ready) {
                    Setup(state, onDownload = { engine.download(MentorModel.Gemma4) })
                } else {
                    LazyColumn(
                        state = list,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(lines) { i, line ->
                            Bubble(line, typing = streaming && i == lines.lastIndex)
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }

            AnimatedVisibility(state is MentorState.Ready, enter = fadeIn() + slideInVertically { it / 2 }) {
                Column(Modifier.navigationBarsPadding().padding(bottom = 10.dp)) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.alpha(if (streaming) 0.4f else 1f),
                    ) {
                        items(MentorPrompts.suggestions) { s ->
                            Text(
                                s, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                                modifier = Modifier.glass(c, CircleShape, 4.dp).pressable({ send(s) }).padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            textStyle = TextStyle(color = c.ink, fontSize = 16.sp),
                            cursorBrush = SolidColor(c.glow),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { send(input); input = "" }),
                            modifier = Modifier.weight(1f).glass(c, RoundedCornerShape(24.dp), 6.dp).padding(horizontal = 18.dp, vertical = 15.dp),
                            decorationBox = { inner ->
                                if (input.isEmpty()) Text("Ask your coach…", color = c.inkSoft, fontSize = 16.sp)
                                inner()
                            },
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier.size(52.dp).clip(CircleShape).background(if (streaming) c.ink else c.glow)
                                .pressable({ if (streaming) { engine.stop(); job?.cancel(); streaming = false } else { send(input); input = "" } }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (streaming) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                                if (streaming) "Stop" else "Send", tint = c.onAccent, modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusLine(state: MentorState, speed: Float?) {
    val c = oceanColors
    val text = when (state) {
        is MentorState.Ready -> "${state.model.label} · ${state.backend} · offline" + (speed?.let { " · ${"%.1f".format(it)} tok/s" } ?: "")
        is MentorState.Loading -> "Waking up…"
        is MentorState.Downloading -> "Downloading ${(state.progress * 100).toInt()}%"
        is MentorState.Failed -> "Not available"
        MentorState.Missing -> "Not installed"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(if (state is MentorState.Ready) c.glow else c.line))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = c.inkSoft, maxLines = 1)
    }
}

@Composable
private fun Bubble(line: Line, typing: Boolean) {
    val c = oceanColors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (line.fromCoach) Arrangement.Start else Arrangement.End) {
        if (line.fromCoach) {
            Column(Modifier.widthIn(max = 320.dp).glass(c, RoundedCornerShape(topStart = 6.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 24.dp), 8.dp).padding(18.dp)) {
                if (line.text.isEmpty()) {
                    TypingDots()
                } else {
                    Text(
                        line.text.trim() + if (typing) " ▍" else "",
                        fontFamily = Display, fontSize = 17.sp, lineHeight = 25.sp, color = c.ink,
                    )
                }
            }
        } else {
            Text(
                line.text, color = c.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 6.dp, bottomEnd = 22.dp, bottomStart = 22.dp))
                    .background(c.accent).padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun TypingDots() {
    val c = oceanColors
    val t by rememberInfiniteTransition(label = "dots").animateFloat(0f, 3f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "t")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        repeat(3) { i ->
            Box(Modifier.size(8.dp).clip(CircleShape).background(c.glow.copy(alpha = if (t.toInt() == i) 1f else 0.3f)))
        }
    }
}

@Composable
private fun Setup(state: MentorState, onDownload: () -> Unit) {
    val c = oceanColors
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.fillMaxWidth().glass(c).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when (state) {
                is MentorState.Downloading -> Ring(state.progress, 96.dp, 9.dp) {
                    Text("${(state.progress * 100).toInt()}%", fontFamily = Display, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = c.ink)
                }
                MentorState.Loading -> {
                    val t by rememberInfiniteTransition(label = "load").animateFloat(0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "p")
                    Ring(0.15f + 0.7f * t, 96.dp, 9.dp) { Text("🌊", fontSize = 32.sp) }
                }
                else -> Text("🧭", fontSize = 44.sp)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                when (state) {
                    MentorState.Loading -> "Waking up your coach"
                    is MentorState.Downloading -> "Bringing your coach onto this phone"
                    is MentorState.Failed -> "Coach isn't available"
                    else -> "Your coach lives on this phone"
                },
                style = MaterialTheme.typography.titleLarge, color = c.ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                when (state) {
                    MentorState.Loading -> "Loading the model into memory. This takes a few seconds the first time."
                    is MentorState.Failed -> state.reason
                    else -> "It reads your day and talks it through with you, fully offline. Nothing you say leaves the phone."
                },
                color = c.inkSoft, style = MaterialTheme.typography.bodyMedium,
            )
            if (state is MentorState.Missing || state is MentorState.Failed) {
                Spacer(Modifier.height(18.dp))
                PrimaryButton("Download coach · ${"%.1f".format(MentorModel.Gemma4.sizeMb / 1000f)} GB", icon = Icons.Rounded.Download, onClick = onDownload)
            }
        }
    }
}
