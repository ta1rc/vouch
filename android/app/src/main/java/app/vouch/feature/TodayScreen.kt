package app.vouch.feature

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.vouch.Routes
import app.vouch.data.DemoStore
import app.vouch.data.GoalStatus
import app.vouch.data.GoalWithStatus
import app.vouch.data.ProofKind
import app.vouch.ui.CategoryScene
import app.vouch.ui.CategoryTile
import app.vouch.ui.Display
import app.vouch.ui.FacePile
import app.vouch.ui.GlassIconButton
import app.vouch.ui.GroupedCard
import app.vouch.ui.Hairline
import app.vouch.ui.Motion
import app.vouch.ui.OceanBackdrop
import app.vouch.ui.PrimaryButton
import app.vouch.ui.Ring
import app.vouch.ui.SectionHeader
import app.vouch.ui.StreakChip
import app.vouch.ui.glass
import app.vouch.ui.oceanColors
import app.vouch.ui.pressable
import app.vouch.zoomSource
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(store: DemoStore, nav: NavHostController, onNewPromise: () -> Unit) {
    val c = oceanColors
    val state by store.state.collectAsState()
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = LocalTime.now() } }

    val items = state.goals.map { store.statusOf(it, now) }
    val doNow = items.filter { it.status == GoalStatus.Open }
    val anytime = items.filter { it.status == GoalStatus.Anytime }
    val later = items.filter { it.status == GoalStatus.Upcoming }.sortedBy { it.goal.window?.start }
    val kept = items.filter { it.status == GoalStatus.Sealed }
    val missed = items.filter { it.status == GoalStatus.Missed }
    val keptToday = state.friends.filter { it.doneToday > 0 }.map { it.name }

    fun open(item: GoalWithStatus) = nav.navigate(Routes.goal(item.goal.id))
    fun prove(item: GoalWithStatus) =
        nav.navigate(if (item.goal.proof is ProofKind.Reps) Routes.reps(item.goal.id) else Routes.capture(item.goal.id))

    OceanBackdrop {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Row(Modifier.statusBarsPadding().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")).uppercase(),
                            style = MaterialTheme.typography.labelMedium, color = c.inkSoft,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(greeting(now), style = MaterialTheme.typography.displaySmall, color = c.ink)
                    }
                    GlassIconButton(Icons.Rounded.Add, "New promise", onNewPromise)
                }
            }

            item(key = "hero") {
                DayHero(
                    kept = kept.size, total = items.size, streak = state.streak,
                    friendsKept = keptToday, coach = coachLine(kept.size, items.size, doNow.size + anytime.size, missed.size),
                    onCoach = { nav.navigate(Routes.MENTOR) },
                )
            }

            if (items.isEmpty()) {
                item(key = "empty") { EmptyToday(onNewPromise) }
            }

            if (doNow.isNotEmpty()) {
                item(key = "h-now") { SectionHeader("Do now", doNow.size) }
                items(doNow, key = { it.goal.id }) { item ->
                    GoalCard(item, onOpen = { open(item) }, onProof = { prove(item) }, modifier = Modifier.animateItem())
                }
            }

            if (anytime.isNotEmpty()) {
                item(key = "h-any") { SectionHeader("Any time today", anytime.size) }
                item(key = "any") {
                    GroupedCard(Modifier.animateItem()) {
                        anytime.forEachIndexed { i, item ->
                            if (i > 0) Hairline()
                            GoalRow(item, detail = if (item.goal.proof is ProofKind.Reps) "Counted live" else "Photo proof", action = "Prove", onAction = { prove(item) }) { open(item) }
                        }
                    }
                }
            }

            if (later.isNotEmpty()) {
                item(key = "h-later") { SectionHeader("Later today", later.size) }
                item(key = "later") {
                    GroupedCard(Modifier.animateItem()) {
                        later.forEachIndexed { i, item ->
                            if (i > 0) Hairline()
                            GoalRow(item, detail = "Opens ${item.goal.window?.label?.substringBefore(" –")}") { open(item) }
                        }
                    }
                }
            }

            if (kept.isNotEmpty()) {
                item(key = "h-kept") { SectionHeader("Kept", kept.size) }
                item(key = "kept") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.animateItem()) {
                        items(kept, key = { it.goal.id }) { item -> KeptTile(item) { open(item) } }
                    }
                }
            }

            if (missed.isNotEmpty()) {
                item(key = "h-missed") { SectionHeader("Slipped", missed.size) }
                item(key = "missed") {
                    GroupedCard(Modifier.animateItem().alpha(0.8f)) {
                        missed.forEachIndexed { i, item ->
                            if (i > 0) Hairline()
                            GoalRow(item, detail = "Window closed at ${item.goal.window?.label?.substringAfter("– ")}") { open(item) }
                        }
                    }
                }
            }
        }
    }
}

private fun greeting(t: LocalTime) = when (t.hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

/** Honest, encouraging, short. */
private fun coachLine(kept: Int, total: Int, open: Int, missed: Int): String = when {
    total == 0 -> "Make one small promise. Small ones get kept."
    kept == total -> "Every promise kept. That's what showing up looks like."
    missed > 0 && kept == 0 -> "Today got away from you. One kept promise still turns it around."
    open > 0 && kept == 0 -> "Nothing kept yet, and that's fine. Start with the easiest one."
    open > 0 -> "$kept down. The next one is right in front of you."
    else -> "$kept kept so far. The rest open later."
}

@Composable
private fun DayHero(kept: Int, total: Int, streak: Int, friendsKept: List<String>, coach: String, onCoach: () -> Unit) {
    val c = oceanColors
    Column(
        Modifier
            .fillMaxWidth()
            .glass(c, RoundedCornerShape(30.dp), 16.dp)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(if (total == 0) 0f else kept / total.toFloat(), 92.dp, 10.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$kept", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = c.ink)
                    Text("of $total", fontSize = 12.sp, color = c.inkSoft, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (total == 0) "A blank page" else if (kept == total) "All kept" else "${total - kept} to go",
                    style = MaterialTheme.typography.titleLarge, color = c.ink,
                )
                Spacer(Modifier.height(8.dp))
                StreakChip(streak)
                if (friendsKept.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FacePile(friendsKept, 24.dp, max = 3)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (friendsKept.size == 1) "${friendsKept.first()} kept one" else "${friendsKept.size} friends in",
                            fontSize = 12.sp, color = c.inkSoft, fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.line.copy(alpha = 0.7f)))
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).pressable(onCoach)) {
            Text(coach, fontFamily = Display, fontStyle = FontStyle.Italic, fontSize = 16.sp, lineHeight = 22.sp, color = c.ink)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(c.glow))
                Spacer(Modifier.width(8.dp))
                Text("Talk it through with your coach", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.glow)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, null, tint = c.glow, modifier = Modifier.size(12.dp))
            }
        }
    }
}

@Composable
private fun GoalCard(item: GoalWithStatus, onOpen: () -> Unit, onProof: () -> Unit, modifier: Modifier = Modifier) {
    val c = oceanColors
    val reps = item.goal.proof is ProofKind.Reps
    Column(
        modifier
            .fillMaxWidth()
            .zoomSource("goal-${item.goal.id}")
            .glass(c, RoundedCornerShape(28.dp))
            .animateContentSize(Motion.smooth()),
    ) {
        Column(Modifier.pressable(onOpen)) {
            Box(Modifier.fillMaxWidth().height(132.dp)) {
                CategoryScene(item.goal.category, Modifier.fillMaxSize())
                Box(Modifier.align(Alignment.TopEnd).padding(12.dp)) { StatusPill(item) }
                Text(
                    item.goal.category.emoji, fontSize = 26.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                )
            }
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp)) {
                Text(item.goal.title, style = MaterialTheme.typography.titleLarge, color = c.ink)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Schedule, null, tint = c.inkSoft, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(item.goal.window?.label ?: "Any time today", style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
                }
                Spacer(Modifier.height(2.dp))
                Text(proofHint(item), style = MaterialTheme.typography.bodyMedium, color = c.glow, fontWeight = FontWeight.Bold)
            }
        }
        PrimaryButton(
            text = if (reps) "Count my reps" else "Show proof",
            icon = if (reps) Icons.Rounded.SelfImprovement else Icons.Rounded.CameraAlt,
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            onClick = onProof,
        )
    }
}

@Composable
private fun GoalRow(item: GoalWithStatus, detail: String, action: String? = null, onAction: () -> Unit = {}, onClick: () -> Unit) {
    val c = oceanColors
    Row(
        Modifier.fillMaxWidth().zoomSource("goal-${item.goal.id}").pressable(onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryTile(item.goal.category)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(item.goal.title, style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
        }
        if (action != null) {
            Row(
                Modifier.clip(CircleShape).background(Brush.horizontalGradient(listOf(c.accent, c.accentEnd)))
                    .pressable(onAction).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (item.goal.proof is ProofKind.Reps) Icons.Rounded.SelfImprovement else Icons.Rounded.CameraAlt,
                    null, tint = c.onAccent, modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(action, color = c.onAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        } else {
            Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, null, tint = c.inkSoft.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
        }
    }
}

private fun proofHint(item: GoalWithStatus) =
    (item.goal.proof as? ProofKind.Reps)?.let { "${it.target} ${it.exercise.label} · counted live" } ?: "Photo · checked on-device"

/** Polaroid-style tile for a kept promise. */
@Composable
private fun KeptTile(item: GoalWithStatus, onClick: () -> Unit) {
    val c = oceanColors
    val ci = item.checkIn
    Column(
        Modifier.width(150.dp).zoomSource("goal-${item.goal.id}").glass(c, RoundedCornerShape(22.dp), 8.dp).pressable(onClick).padding(8.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp))) {
            if (ci?.photoPath != null) ProofPhoto(ci.photoPath, Modifier.fillMaxSize())
            else CategoryScene(item.goal.category, Modifier.fillMaxSize())
            if (ci?.reps != null) {
                Text(
                    "${ci.reps}", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 40.sp, color = Color.White,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            if (ci?.verified == true || ci?.reps != null) {
                Icon(
                    Icons.Rounded.Verified, "Checked", tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(20.dp),
                )
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x55000000)))))
        }
        Spacer(Modifier.height(8.dp))
        Text(item.goal.title, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1, modifier = Modifier.padding(horizontal = 4.dp))
        Text(
            when {
                ci?.reps != null -> "Counted live"
                ci?.verified == true -> "Checked on-device"
                else -> "Shared unchecked"
            },
            style = MaterialTheme.typography.bodySmall, color = if (ci?.verified == false) c.inkSoft else c.accent,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun EmptyToday(onNew: () -> Unit) {
    val c = oceanColors
    Column(
        Modifier.fillMaxWidth().glass(c).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🌊", fontSize = 40.sp)
        Spacer(Modifier.height(8.dp))
        Text("Nothing promised yet", style = MaterialTheme.typography.titleLarge, color = c.ink)
        Text("Pick one thing you'll do today. Your circle will cheer when it's done.", color = c.inkSoft, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        PrimaryButton("Make a promise", icon = Icons.Rounded.Add, onClick = onNew)
    }
}

