package app.vouch.feature

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import app.vouch.data.GoalStatus
import app.vouch.data.GoalWithStatus
import app.vouch.data.ProofKind
import app.vouch.ui.Ocean
import app.vouch.ui.Pill
import app.vouch.ui.oceanColors
import androidx.compose.ui.graphics.Color

@Composable
fun StatusPill(item: GoalWithStatus) {
    val c = oceanColors
    val (text, fg, bg) = statusStyle(item, c)
    Pill(text, fg, bg)
}

fun statusStyle(item: GoalWithStatus, c: Ocean): Triple<String, Color, Color> = when (item.status) {
    GoalStatus.Sealed -> Triple("Kept", Color.White, c.glow)
    GoalStatus.Open -> Triple("Open now", c.onAccent, c.accent)
    GoalStatus.Anytime -> Triple("Any time", c.accent, c.accentSoft)
    GoalStatus.Upcoming -> Triple("Opens ${item.goal.window?.label?.substringBefore(" –")}", c.inkSoft, c.surfaceDeep)
    GoalStatus.Missed -> Triple("Missed", c.danger, c.surfaceDeep)
}

fun actionLabel(item: GoalWithStatus): String? = when {
    item.status == GoalStatus.Sealed -> null
    item.status == GoalStatus.Upcoming || item.status == GoalStatus.Missed -> null
    item.goal.proof is ProofKind.Reps -> "Count my reps"
    else -> "Show proof"
}

fun relativeTime(minutes: Int): String = when {
    minutes < 1 -> "just now"
    minutes < 60 -> "${minutes}m ago"
    else -> "${minutes / 60}h ago"
}

@Composable
fun ProofPhoto(path: String, modifier: Modifier = Modifier) {
    val bmp = remember(path) {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
    }
    if (bmp != null) Image(bmp, null, modifier, contentScale = ContentScale.Crop)
}
