package app.vouch.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vouch.data.Category

/** Slowly drifting sea-and-sky gradient behind every screen. */
@Composable
fun OceanBackdrop(modifier: Modifier = Modifier, scrim: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val c = oceanColors
    val drift = rememberInfiniteTransition(label = "drift")
    val t by drift.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Reverse),
        label = "t",
    )
    Box(
        modifier
            .fillMaxSize()
            .background(c.base)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun blob(color: Color, x: Float, y: Float, r: Float) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center = Offset(x, y), radius = r),
                    radius = r, center = Offset(x, y),
                )
            }
            blob(c.sky[0], w * (0.15f + 0.2f * t), h * 0.1f, w * 1.1f)
            blob(c.sky[2], w * (0.95f - 0.25f * t), h * (0.35f + 0.1f * t), w * 0.9f)
            blob(c.sky[1], w * (0.3f + 0.15f * t), h * 0.7f, w * 0.85f)
            blob(c.sky[3], w * 0.9f, h * (1.0f - 0.08f * t), w * 0.7f)
        }
        content()
        if (scrim) {
            // Keeps the clock and battery readable over scrolling content.
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(Brush.verticalGradient(listOf(c.base, c.base.copy(alpha = 0.85f)))),
            )
        }
    }
}

/** Frosted glass surface. */
fun Modifier.glass(ocean: Ocean, shape: Shape = RoundedCornerShape(26.dp), elevation: Dp = 14.dp): Modifier =
    this
        .shadow(elevation, shape, ambientColor = Color(0x26000000), spotColor = Color(0x1F3A2A1A))
        .clip(shape)
        .background(ocean.glass)
        .border(1.dp, ocean.glassEdge, shape)

/** Scales down a touch while pressed, like a real card under a thumb. */
@Composable
fun Modifier.pressable(onClick: () -> Unit, haptic: Boolean = true): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, Motion.snappy(), label = "press")
    val haptics = LocalHapticFeedback.current
    return this
        .scale(scale)
        .clickable(interactionSource = source, indication = null) {
            if (haptic) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val c = oceanColors
    Row(
        modifier
            .height(54.dp)
            .shadow(if (enabled) 10.dp else 0.dp, CircleShape, spotColor = c.accent, ambientColor = c.accent)
            .clip(CircleShape)
            .background(
                if (enabled) Brush.horizontalGradient(listOf(c.accent, c.accentEnd))
                else Brush.horizontalGradient(listOf(c.line, c.line))
            )
            .pressable(onClick = { if (enabled) onClick() })
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(20.dp))
            Box(Modifier.size(8.dp))
        }
        Text(text, color = c.onAccent, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
fun GlassIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    val c = oceanColors
    Box(
        Modifier
            .size(44.dp)
            .glass(c, CircleShape, 8.dp)
            .pressable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = c.ink, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun Pill(text: String, color: Color, background: Color, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        color = color,
        style = MaterialTheme.typography.labelMedium,
        fontSize = 10.sp,
    )
}

private val avatarTints = listOf(
    Color(0xFFBFE6F2), Color(0xFFCDEFE4), Color(0xFFFFD9CC), Color(0xFFD6E2FA), Color(0xFFF7E5B8), Color(0xFFE3D7F5),
)

@Composable
fun Avatar(name: String, size: Dp = 40.dp, ring: Color? = null) {
    val tint = avatarTints[(name.hashCode() and 0x7fffffff) % avatarTints.size]
    Box(
        Modifier
            .size(size)
            .then(if (ring != null) Modifier.border(2.dp, ring, CircleShape).padding(3.dp) else Modifier)
            .clip(CircleShape)
            .background(tint),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.take(1).uppercase(),
            color = Color(0xFF0B2638),
            fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.4f).sp,
        )
    }
}

/**
 * Small hand-drawn landscape for each kind of goal. Placeholder until the
 * illustrated scenes arrive.
 */
@Composable
fun CategoryScene(category: Category, modifier: Modifier = Modifier) {
    val c = oceanColors
    val palette = category.palette(c.isDark)
    val sway = rememberInfiniteTransition(label = "sway")
    val s by sway.animateFloat(
        0f, 1f, infiniteRepeatable(tween(6000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s",
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(palette[0], palette[1])))
        // sun
        drawCircle(palette[2], radius = h * 0.16f, center = Offset(w * 0.74f, h * (0.34f - 0.03f * s)))
        drawCircle(palette[2].copy(alpha = 0.25f), radius = h * 0.26f, center = Offset(w * 0.74f, h * (0.34f - 0.03f * s)))
        // far hills
        val far = Path().apply {
            moveTo(0f, h * 0.68f)
            cubicTo(w * 0.25f, h * 0.52f, w * 0.45f, h * 0.62f, w * 0.62f, h * 0.58f)
            cubicTo(w * 0.8f, h * 0.54f, w * 0.92f, h * 0.6f, w, h * 0.56f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(far, palette[3])
        // near hills
        val near = Path().apply {
            moveTo(0f, h * 0.82f)
            cubicTo(w * 0.3f, h * 0.7f, w * 0.55f, h * 0.9f, w, h * 0.76f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(near, palette[4])
        if (c.isDark) drawRect(Color(0x55061826), size = Size(w, h))
    }
}
