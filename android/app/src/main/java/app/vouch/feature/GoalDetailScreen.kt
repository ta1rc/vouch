package app.vouch.feature

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.SelfImprovement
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.vouch.Routes
import app.vouch.data.DemoStore
import app.vouch.data.GoalStatus
import app.vouch.data.ProofKind
import app.vouch.ui.Avatar
import app.vouch.ui.CategoryScene
import app.vouch.ui.GlassIconButton
import app.vouch.ui.Motion
import app.vouch.ui.OceanBackdrop
import app.vouch.ui.PrimaryButton
import app.vouch.ui.glass
import app.vouch.ui.oceanColors
import app.vouch.ui.pressable
import app.vouch.zoomSource
import kotlinx.coroutines.delay

@Composable
fun GoalDetailScreen(store: DemoStore, nav: NavHostController, goalId: String) {
    val c = oceanColors
    val state by store.state.collectAsState()
    val goal = state.goals.firstOrNull { it.id == goalId }
    if (goal == null) {
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }
    val item = store.statusOf(goal)
    val scroll = rememberScrollState()
    BackHandler { nav.popBackStack() }

    OceanBackdrop(scrim = false) {
        Column(
            Modifier
                .fillMaxSize()
                .zoomSource("goal-$goalId")
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
        ) {
            // Hero: stretches a little as you pull, drifts slower than the page.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .graphicsLayer { translationY = scroll.value * 0.45f },
            ) {
                val photo = item.checkIn?.photoPath
                if (photo != null) ProofPhoto(photo, Modifier.fillMaxSize())
                else CategoryScene(goal.category, Modifier.fillMaxSize())
                Box(Modifier.statusBarsPadding().padding(16.dp)) {
                    GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back") { nav.popBackStack() }
                }
            }

            Column(
                Modifier.padding(horizontal = 20.dp).graphicsLayer { translationY = -36.dp.toPx() },
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Summary
                Column(Modifier.fillMaxWidth().glass(c).padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(goal.category.label.uppercase(), style = MaterialTheme.typography.labelMedium, color = c.inkSoft, modifier = Modifier.weight(1f))
                        StatusPill(item)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(goal.title, style = MaterialTheme.typography.headlineSmall, color = c.ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        goal.window?.let { "Proof window ${it.label}" } ?: "Proof any time today",
                        style = MaterialTheme.typography.bodyMedium, color = c.inkSoft,
                    )
                    Spacer(Modifier.height(16.dp))
                    when (item.status) {
                        GoalStatus.Sealed -> {
                            val ci = item.checkIn!!
                            Text(
                                ci.reps?.let { "Kept. $it reps counted live on this phone." } ?: "Kept. Your proof is with your circle.",
                                color = c.accent, fontWeight = FontWeight.SemiBold,
                            )
                        }
                        GoalStatus.Open, GoalStatus.Anytime -> PrimaryButton(
                            text = if (goal.proof is ProofKind.Reps) "Count my reps" else "Show proof",
                            icon = if (goal.proof is ProofKind.Reps) Icons.Rounded.SelfImprovement else Icons.Rounded.CameraAlt,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            nav.navigate(if (goal.proof is ProofKind.Reps) Routes.reps(goal.id) else Routes.capture(goal.id))
                        }
                        GoalStatus.Upcoming -> Text("Not yet. Your window opens at ${goal.window?.label?.substringBefore(" –")}.", color = c.inkSoft)
                        GoalStatus.Missed -> Text("This one slipped today. Tomorrow is a clean page.", color = c.inkSoft)
                    }
                }

                WeekCard(goalId, item.status == GoalStatus.Sealed)

                // Friends doing the same kind of thing
                val companions = state.feed.filter { it.category == goal.category && it.personName != state.me }
                if (companions.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().glass(c).padding(20.dp)) {
                        Text("ALSO DID THIS TODAY", style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                        Spacer(Modifier.height(12.dp))
                        companions.forEach { ci ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).pressable({ nav.navigate(Routes.checkIn(ci.id)) }).padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(ci.personName, 36.dp, ring = c.glow)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(ci.personName, color = c.ink, fontWeight = FontWeight.SemiBold)
                                    Text(ci.goalTitle, color = c.inkSoft, fontSize = 13.sp)
                                }
                                Text(relativeTime(ci.minutesAgo), color = c.inkSoft, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Text(
                    "Let go of this promise",
                    color = c.danger,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(CircleShape)
                        .pressable({
                            store.removeGoal(goal.id)
                            nav.popBackStack()
                        })
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun WeekCard(goalId: String, todayKept: Boolean) {
    val c = oceanColors
    // Demo history until the backend is connected: stable per goal.
    val history = remember(goalId) {
        val seed = goalId.hashCode()
        List(6) { i -> ((seed shr i) and 1) == 1 || i % 3 == 0 }
    }
    val days = listOf("M", "T", "W", "T", "F", "S", "S")
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(150); shown = true }
    Column(Modifier.fillMaxWidth().glass(c).padding(20.dp)) {
        Text("THIS WEEK", style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (history + todayKept).forEachIndexed { i, kept ->
                val s by animateFloatAsState(if (shown) 1f else 0.3f, tween(400, delayMillis = i * 60), label = "dot$i")
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .scale(s)
                            .clip(CircleShape)
                            .background(if (kept) c.glow else c.surfaceDeep),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(days[i], color = if (i == 6) c.ink else c.inkSoft, fontSize = 12.sp, fontWeight = if (i == 6) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}
