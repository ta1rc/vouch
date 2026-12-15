package app.vouch.feature

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import app.vouch.Routes
import app.vouch.data.CheckIn
import app.vouch.data.DemoStore
import app.vouch.data.Friend
import app.vouch.ui.Avatar
import app.vouch.ui.CategoryScene
import app.vouch.ui.GlassIconButton
import app.vouch.ui.Motion
import app.vouch.ui.OceanBackdrop
import app.vouch.ui.glass
import app.vouch.ui.oceanColors
import app.vouch.ui.pressable
import app.vouch.zoomSource
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import app.vouch.ui.Display
import app.vouch.ui.FacePile
import app.vouch.ui.GroupedCard
import app.vouch.ui.Hairline
import app.vouch.ui.Ring
import app.vouch.ui.SectionHeader

@Composable
fun CircleScreen(store: DemoStore, nav: NavHostController) {
    val c = oceanColors
    val state by store.state.collectAsState()
    val nudged = remember { mutableStateMapOf<String, Boolean>() }
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    val board = (state.friends.map { Triple(it.name, it.weekKept, it.weekTotal) } +
        Triple(state.me, state.weekKept, state.weekTotal))
        .sortedByDescending { if (it.third == 0) 0f else it.second / it.third.toFloat() }
    val behind = state.friends.filter { it.doneToday < it.promisesToday }
    val recent = state.feed.filter { it.minutesAgo < 60 }
    val earlier = state.feed.filter { it.minutesAgo >= 60 }

    OceanBackdrop {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Row(Modifier.statusBarsPadding().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("YOUR CIRCLE", style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                        Spacer(Modifier.height(4.dp))
                        Text(state.circleName, style = MaterialTheme.typography.displaySmall, color = c.ink)
                    }
                    GlassIconButton(Icons.Rounded.PersonAdd, "Invite") {
                        clipboard.setText(AnnotatedString("Join my circle on Vouch: code SUNRISE"))
                        copied = true
                    }
                }
            }
            item(key = "sub") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FacePile(state.friends.map { it.name } + state.me, 26.dp, max = 6)
                    Text(
                        if (copied) "  Invite code copied" else "  ${state.friends.size + 1} members · code SUNRISE",
                        color = if (copied) c.accent else c.inkSoft, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                    )
                }
            }

            item(key = "h-board") { SectionHeader("This week") }
            item(key = "board") {
                GroupedCard {
                    board.forEachIndexed { i, (name, kept, total) ->
                        if (i > 0) Hairline(start = 64.dp)
                        BoardRow(i + 1, name, kept, total, isMe = name == state.me)
                    }
                }
            }

            if (behind.isNotEmpty()) {
                item(key = "h-nudge") { SectionHeader("Needs a nudge", behind.size) }
                item(key = "nudge") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(behind, key = { it.name }) { f ->
                            FriendChip(f, nudged[f.name] == true) { nudged[f.name] = true }
                        }
                    }
                }
            }

            if (recent.isNotEmpty()) {
                item(key = "h-recent") { SectionHeader("Last hour", recent.size) }
                items(recent, key = { it.id }) { ci ->
                    Postcard(ci, onOpen = { nav.navigate(Routes.checkIn(ci.id)) }, onReact = { store.react(ci.id, it) }, modifier = Modifier.animateItem())
                }
            }
            if (earlier.isNotEmpty()) {
                item(key = "h-earlier") { SectionHeader("Earlier today", earlier.size) }
                items(earlier, key = { it.id }) { ci ->
                    Postcard(ci, onOpen = { nav.navigate(Routes.checkIn(ci.id)) }, onReact = { store.react(ci.id, it) }, modifier = Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun BoardRow(rank: Int, name: String, kept: Int, total: Int, isMe: Boolean) {
    val c = oceanColors
    val share = if (total == 0) 0f else kept / total.toFloat()
    val bar by animateFloatAsState(share, Motion.gentle(), label = "bar$name")
    Row(
        Modifier.fillMaxWidth().background(if (isMe) c.accentSoft.copy(alpha = 0.5f) else Color.Transparent).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            when (rank) { 1 -> "🥇"; 2 -> "🥈"; 3 -> "🥉"; else -> "$rank" },
            fontSize = if (rank <= 3) 18.sp else 14.sp, fontWeight = FontWeight.Bold, color = c.inkSoft,
            modifier = Modifier.width(28.dp),
        )
        Avatar(name, 34.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (isMe) "You" else name, style = MaterialTheme.typography.titleSmall, color = c.ink)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(c.line.copy(alpha = 0.6f))) {
                Box(
                    Modifier.fillMaxWidth(bar).height(6.dp).clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(c.glow.copy(alpha = 0.8f), c.glow))),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text("${(share * 100).toInt()}%", style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text("$kept/$total", style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
        }
    }
}

@Composable
private fun FriendChip(f: Friend, nudged: Boolean, onNudge: () -> Unit) {
    val c = oceanColors
    Column(
        Modifier.width(120.dp).glass(c, RoundedCornerShape(22.dp), 8.dp).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Ring(f.doneToday / f.promisesToday.toFloat(), 56.dp, 4.dp) { Avatar(f.name, 44.dp) }
        }
        Spacer(Modifier.height(8.dp))
        Text(f.name, style = MaterialTheme.typography.titleSmall, color = c.ink)
        Text("${f.promisesToday - f.doneToday} still open", color = c.inkSoft, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        val s by animateFloatAsState(if (nudged) 0.94f else 1f, Motion.gentle(), label = "nudge")
        Text(
            if (nudged) "Nudged 👋" else "Nudge",
            color = if (nudged) c.inkSoft else c.onAccent,
            fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier
                .scale(s)
                .clip(CircleShape)
                .background(if (nudged) c.surfaceDeep else c.accent)
                .pressable({ if (!nudged) onNudge() })
                .padding(horizontal = 18.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun Postcard(ci: CheckIn, onOpen: () -> Unit, onReact: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = oceanColors
    Column(modifier.fillMaxWidth().zoomSource("checkin-${ci.id}").glass(c, RoundedCornerShape(28.dp))) {
        Column(Modifier.pressable(onOpen)) {
            Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(ci.personName, 36.dp, ring = c.glow)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(ci.personName, style = MaterialTheme.typography.titleSmall, color = c.ink)
                    Text("${ci.category.emoji} ${ci.goalTitle}", style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
                }
                Text(relativeTime(ci.minutesAgo), style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
            }
            Box(Modifier.padding(horizontal = 10.dp).fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp))) {
                if (ci.photoPath != null) ProofPhoto(ci.photoPath, Modifier.fillMaxSize())
                else CategoryScene(ci.category, Modifier.fillMaxSize())
                if (ci.reps != null) {
                    Text(
                        "${ci.reps}", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 64.sp, color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                proofBadge(ci)?.let { (text, good) ->
                    Text(
                        text,
                        color = if (good) c.onAccent else c.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp).clip(CircleShape)
                            .background(if (good) c.accent else c.surface.copy(alpha = 0.9f)).padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            ci.note?.let {
                Text(
                    "“$it”", fontFamily = Display, fontSize = 16.sp, color = c.ink,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                )
            }
        }
        ReactionBar(ci.reactions, onReact, Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp))
    }
}

@Composable
fun ReactionBar(reactions: Map<String, Int>, onReact: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = oceanColors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("🔥", "👏", "💪", "📚").forEach { e ->
            val n = reactions[e] ?: 0
            val s by animateFloatAsState(if (n > 0) 1f else 0.96f, Motion.gentle(), label = "r$e")
            Row(
                Modifier
                    .scale(s)
                    .clip(CircleShape)
                    .background(if (n > 0) c.accentSoft else c.surfaceDeep.copy(alpha = 0.6f))
                    .pressable({ onReact(e) })
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(e, fontSize = 15.sp)
                if (n > 0) {
                    Spacer(Modifier.width(4.dp))
                    Text("$n", color = c.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun CheckInScreen(store: DemoStore, nav: NavHostController, id: String) {
    val c = oceanColors
    val state by store.state.collectAsState()
    val ci = state.feed.firstOrNull { it.id == id } ?: store.checkIn(id)
    if (ci == null) {
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }
    BackHandler { nav.popBackStack() }
    val friend = state.friends.firstOrNull { it.name == ci.personName }

    OceanBackdrop(scrim = false) {
        Column(
            Modifier.fillMaxSize().zoomSource("checkin-$id").verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(420.dp)) {
                if (ci.photoPath != null) ProofPhoto(ci.photoPath, Modifier.fillMaxSize())
                else CategoryScene(ci.category, Modifier.fillMaxSize())
                Box(Modifier.statusBarsPadding().padding(16.dp)) {
                    GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back") { nav.popBackStack() }
                }
            }
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.fillMaxWidth().glass(c).padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(ci.personName, 46.dp, ring = c.glow)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(ci.personName, style = MaterialTheme.typography.titleMedium, color = c.ink)
                            Text("${ci.goalTitle} · ${relativeTime(ci.minutesAgo)}", color = c.inkSoft, fontSize = 13.sp)
                        }
                    }
                    ci.note?.let {
                        Spacer(Modifier.height(14.dp))
                        Text("“$it”", style = MaterialTheme.typography.bodyLarge, color = c.ink)
                    }
                    ci.reps?.let {
                        Spacer(Modifier.height(10.dp))
                        Text("$it reps, counted live on their phone.", color = c.accent, fontWeight = FontWeight.SemiBold)
                    }
                    when (ci.verified) {
                        true -> {
                            Spacer(Modifier.height(10.dp))
                            Text("Photo checked on their phone${ci.seen?.let { ": ${it.lowercase()}" } ?: ""}.", color = c.accent, fontWeight = FontWeight.SemiBold)
                        }
                        false -> {
                            Spacer(Modifier.height(10.dp))
                            Text("Shared without a match. The phone wasn't sure about this one.", color = c.inkSoft)
                        }
                        null -> {}
                    }
                    Spacer(Modifier.height(16.dp))
                    ReactionBar(ci.reactions, { store.react(ci.id, it) })
                }
                if (friend != null) {
                    Column(Modifier.fillMaxWidth().glass(c).padding(20.dp)) {
                        Text("${friend.name.uppercase()}'S DAY", style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                        Spacer(Modifier.height(10.dp))
                        Text("${friend.doneToday} of ${friend.promisesToday} promises kept", color = c.ink, fontWeight = FontWeight.SemiBold)
                        if (friend.streak > 0) Text("${friend.streak} days in a row", color = c.inkSoft)
                    }
                }
            }
        }
    }
}

/** Short label for how a proof was checked, and whether it's a good sign. */
fun proofBadge(ci: CheckIn): Pair<String, Boolean>? = when {
    ci.reps != null -> "${ci.reps} reps · counted on-device" to true
    ci.verified == true -> "✓ Checked on-device" to true
    ci.verified == false -> "Not checked" to false
    else -> null
}
