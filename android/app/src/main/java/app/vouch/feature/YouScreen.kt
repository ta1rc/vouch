package app.vouch.feature

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import app.vouch.Routes
import app.vouch.data.DemoStore
import app.vouch.data.GoalStatus
import app.vouch.data.ProofKind
import app.vouch.ui.Avatar
import app.vouch.ui.CategoryTile
import app.vouch.ui.GroupedCard
import app.vouch.ui.Hairline
import app.vouch.ui.OceanBackdrop
import app.vouch.ui.SectionHeader
import app.vouch.ui.StatTile
import app.vouch.ui.glass
import app.vouch.ui.oceanColors
import app.vouch.ui.pressable
import app.vouch.zoomSource
import kotlinx.coroutines.delay

@Composable
fun YouScreen(store: DemoStore, nav: NavHostController) {
    val c = oceanColors
    val state by store.state.collectAsState()
    val todayItems = state.goals.map { store.statusOf(it) }
    val todayShare = if (todayItems.isEmpty()) -1f else todayItems.count { it.status == GoalStatus.Sealed } / todayItems.size.toFloat()
    val history = state.history.dropLast(1) + todayShare

    OceanBackdrop {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.statusBarsPadding().padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar("You", 64.dp, ring = c.glow)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("You", style = MaterialTheme.typography.displaySmall, color = c.ink)
                        Text("Member of ${state.circleName}", color = c.inkSoft)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("🔥 ${state.streak}", "day streak", Modifier.weight(1f), accent = c.glow)
                    StatTile("${state.weekKept * 100 / state.weekTotal.coerceAtLeast(1)}%", "kept this week", Modifier.weight(1f))
                    StatTile("${state.totalKept}", "promises kept", Modifier.weight(1f))
                }
            }
            item { SectionHeader("Last 5 weeks") }
            item { Heatmap(history) }

            item { SectionHeader("Your promises", state.goals.size) }
            item {
                GroupedCard {
                    state.goals.forEachIndexed { i, g ->
                        if (i > 0) Hairline()
                        Row(
                            Modifier.fillMaxWidth().zoomSource("goal-${g.id}").pressable({ nav.navigate(Routes.goal(g.id)) })
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryTile(g.category)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(g.title, style = MaterialTheme.typography.titleSmall, color = c.ink)
                                Text(
                                    (g.window?.label ?: "Any time") + " · " +
                                        if (g.proof is ProofKind.Reps) "reps counted live" else "photo checked on-device",
                                    style = MaterialTheme.typography.bodySmall, color = c.inkSoft,
                                )
                            }
                            Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, null, tint = c.inkSoft.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            item { SectionHeader("Privacy") }
            item {
                GroupedCard {
                    PrivacyRow(Icons.Rounded.Memory, "Checked on this phone", "Photos and reps are checked by models running on your phone.")
                    Hairline()
                    PrivacyRow(Icons.Rounded.Lock, "Only your circle sees it", "Proof is shared with your circle and no one else. No ads, ever.")
                    Hairline()
                    PrivacyRow(Icons.Rounded.WifiOff, "Works offline", "Checks still run without a connection and sync later.")
                }
            }
        }
    }
}

/** 5 x 7 grid of days, darker = more promises kept. */
@Composable
private fun Heatmap(days: List<Float>) {
    val c = oceanColors
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(100); shown = true }
    Column(Modifier.fillMaxWidth().glass(c, RoundedCornerShape(24.dp), 10.dp).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = c.inkSoft, modifier = Modifier.weight(1f).padding(bottom = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        days.chunked(7).forEachIndexed { w, week ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                week.forEachIndexed { d, v ->
                    val i = w * 7 + d
                    val s by animateFloatAsState(if (shown) 1f else 0.2f, tween(350, delayMillis = i * 12), label = "cell$i")
                    val color = when {
                        v < 0f -> c.line.copy(alpha = 0.35f)
                        v == 0f -> c.line.copy(alpha = 0.8f)
                        else -> c.glow.copy(alpha = 0.2f + 0.8f * v)
                    }
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).scale(s).clip(RoundedCornerShape(8.dp)).background(color)
                            .then(if (i == days.lastIndex) Modifier.background(Color.Transparent) else Modifier),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Less", style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
            listOf(0.8f, 0.4f, 0.65f, 1f).forEachIndexed { i, a ->
                Box(Modifier.padding(start = 4.dp).size(12.dp).clip(RoundedCornerShape(3.dp)).background(if (i == 0) c.line.copy(alpha = a) else c.glow.copy(alpha = a)))
            }
            Text("  More", style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
        }
    }
}

@Composable
private fun PrivacyRow(icon: ImageVector, title: String, detail: String) {
    val c = oceanColors
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
        }
    }
}
