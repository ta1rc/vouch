package app.vouch.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vouch.data.Category

/** Small caps label above a group, with an optional count and trailing action. */
@Composable
fun SectionHeader(title: String, count: Int? = null, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    val c = oceanColors
    Row(modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
        if (count != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                "$count", style = MaterialTheme.typography.labelMedium, color = c.accent,
                modifier = Modifier.clip(CircleShape).background(c.accentSoft).padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** One glass container holding several rows, separated by hairlines. */
@Composable
fun GroupedCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = oceanColors
    Column(modifier.fillMaxWidth().glass(c, RoundedCornerShape(24.dp), 10.dp), content = content)
}

@Composable
fun Hairline(start: Dp = 72.dp) {
    val c = oceanColors
    Box(Modifier.padding(start = start).fillMaxWidth().height(1.dp).background(c.line.copy(alpha = 0.7f)))
}

/** Rounded tile with the category's colours and emoji. */
@Composable
fun CategoryTile(category: Category, size: Dp = 44.dp) {
    val p = category.palette(oceanColors.isDark)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f))
            .background(Brush.linearGradient(listOf(p[0], p[3]))),
        contentAlignment = Alignment.Center,
    ) { Text(category.emoji, fontSize = (size.value * 0.45f).sp) }
}

/** Progress ring with a gradient stroke that fills on change. */
@Composable
fun Ring(progress: Float, size: Dp, stroke: Dp, modifier: Modifier = Modifier, track: Color? = null, content: @Composable () -> Unit = {}) {
    val c = oceanColors
    val sweep by animateFloatAsState(progress.coerceIn(0f, 1f), Motion.gentle(), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val s = stroke.toPx()
            val box = Size(this.size.width - s, this.size.height - s)
            val tl = Offset(s / 2, s / 2)
            drawArc(track ?: c.line.copy(alpha = 0.6f), 0f, 360f, false, tl, box, style = Stroke(s))
            if (sweep > 0f) drawArc(
                Brush.sweepGradient(listOf(c.glow.copy(alpha = 0.75f), c.glow, c.glow.copy(alpha = 0.75f))), -90f, 360f * sweep, false, tl, box,
                style = Stroke(s, cap = StrokeCap.Round),
            )
        }
        content()
    }
}

/** Overlapping avatars, like the "seen by" row in messaging apps. */
@Composable
fun FacePile(names: List<String>, size: Dp = 28.dp, max: Int = 4) {
    val c = oceanColors
    Row(horizontalArrangement = Arrangement.spacedBy(-(size * 0.3f))) {
        names.take(max).forEach { n ->
            Box(Modifier.clip(CircleShape).border(2.dp, c.surface, CircleShape).padding(2.dp)) { Avatar(n, size - 4.dp) }
        }
        if (names.size > max) {
            Box(
                Modifier.size(size).clip(CircleShape).background(c.surfaceDeep).border(2.dp, c.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("+${names.size - max}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.inkSoft) }
        }
    }
}

/** Small stat with a big number, like the summary tiles in fitness apps. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, accent: Color? = null) {
    val c = oceanColors
    Column(modifier.glass(c, RoundedCornerShape(22.dp), 8.dp).padding(16.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = accent ?: c.ink)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
    }
}

@Composable
fun StreakChip(days: Int) {
    val c = oceanColors
    Row(
        Modifier.clip(CircleShape).background(c.glow.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("🔥", fontSize = 13.sp)
        Text("$days days", color = c.glow, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
    }
}
