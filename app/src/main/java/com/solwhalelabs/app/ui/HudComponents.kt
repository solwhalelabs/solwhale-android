package com.solwhalelabs.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/** Restrained top radial ambient HUD glow (ice cyan + electric indigo at 7-11% alpha). */
fun Modifier.futuristicAmbientGlow(
    strength: Float = 1f,
    accent: Color = SolWhaleColors.HudCyan,
): Modifier = this.drawBehind {
    val radius = 380.dp.toPx().coerceAtLeast(1f)
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to accent.copy(alpha = (0.11f * strength).coerceIn(0f, 0.25f)),
                0.48f to SolWhaleColors.HudIndigo.copy(alpha = (0.07f * strength).coerceIn(0f, 0.2f)),
                1f to Color.Transparent,
            ),
            center = Offset(size.width * 0.5f, 0f),
            radius = radius,
        ),
    )
}

/** Gradient hairline border brush: luminous cyan top-left fading to subtle white bottom-right. */
fun hudGlassBorderBrush(accent: Color = SolWhaleColors.HudSky, alpha: Float = 0.24f): Brush =
    Brush.linearGradient(
        colors = listOf(
            accent.copy(alpha = alpha),
            Color.White.copy(alpha = 0.09f),
            Color.White.copy(alpha = 0.04f),
        ),
    )

/** Translucent dark-glass card surface with luminous gradient hairline border. */
@Composable
fun HudGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    accent: Color = SolWhaleColors.HudSky,
    borderAlpha: Float = 0.24f,
    surfaceColor: Color = SolWhaleColors.GlassCard,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val base = modifier
        .clip(shape)
        .background(
            Brush.verticalGradient(
                colors = listOf(
                    surfaceColor.copy(alpha = 0.96f),
                    SolWhaleColors.GlassCardAlt.copy(alpha = 0.92f),
                ),
            ),
        )
        .border(1.dp, hudGlassBorderBrush(accent, borderAlpha), shape)
    val finalModifier = if (onClick != null) base.clickable(onClick = onClick) else base
    Box(modifier = finalModifier, content = content)
}

/** Glowing tinted icon pod for Bento tiles, Quick Launch, and Sidebar rows. */
@Composable
fun HudIconPod(
    icon: SuiteIcon,
    accent: Color,
    size: Dp = 40.dp,
    glyphSize: Dp = 20.dp,
    cornerRadius: Dp = 13.dp,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.24f),
                        accent.copy(alpha = 0.08f),
                        Color(0xFF0A0F18),
                    ),
                ),
            )
            .border(1.dp, accent.copy(alpha = 0.30f), shape),
        contentAlignment = Alignment.Center,
    ) {
        SuiteGlyph(icon, accent, glyphSize, strokeDp = 1.65.dp)
    }
}

/** Monospace micro-telemetry chip (e.g. LIVE, LOCAL, 08). */
@Composable
fun HudMonoChip(
    text: String,
    accent: Color = SolWhaleColors.HudCyan,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = 0.10f))
            .border(1.dp, accent.copy(alpha = 0.26f), shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.9.sp,
        )
    }
}

/** Soft pulsing live indicator dot for the Top HUD bar and live scanners. */
@Composable
fun HudPulsingDot(
    color: Color = SolWhaleColors.HudCyan,
    size: Dp = 8.dp,
    animate: Boolean = true,
) {
    val pulseAlpha = if (animate) {
        val transition = rememberInfiniteTransition(label = "hudPulse")
        val value by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "hudPulseAlpha",
        )
        value
    } else {
        0.95f
    }
    Box(
        modifier = Modifier.size(size + 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size + 6.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.22f * pulseAlpha)),
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.65f + 0.35f * pulseAlpha)),
        )
    }
}

/**
 * Custom Compose Canvas Orbital Shield / Radar Core.
 * Draws concentric thin rings, segmented arc ticks, a smooth slow rotating telemetry sweep,
 * soft center radial glow, and a crisp shield/radar glyph in the core.
 */
@Composable
fun OrbitalRadarCore(
    accent: Color = SolWhaleColors.HudCyan,
    diameter: Dp = 188.dp,
    sweepDurationMs: Int = 6400,
    centerGlyph: Glyph = Glyph.SHIELD,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "orbitalSweep")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = sweepDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbitalSweepAngle",
    )

    Box(
        modifier = modifier.size(diameter),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(diameter)) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val center = Offset(w / 2f, h / 2f)
            val maxR = (minOf(w, h) / 2f) - 2.dp.toPx()

            // Soft radial core glow
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to accent.copy(alpha = 0.24f),
                        0.45f to accent.copy(alpha = 0.08f),
                        0.82f to SolWhaleColors.HudIndigo.copy(alpha = 0.03f),
                        1f to Color.Transparent,
                    ),
                    center = center,
                    radius = maxR,
                ),
                radius = maxR,
                center = center,
            )

            // Outer concentric thin ring
            drawCircle(
                color = accent.copy(alpha = 0.18f),
                radius = maxR,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )

            // Middle concentric ring
            val midR = maxR * 0.74f
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = midR,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )

            // Inner core ring
            val innerR = maxR * 0.46f
            drawCircle(
                color = accent.copy(alpha = 0.28f),
                radius = innerR,
                center = center,
                style = Stroke(width = 1.25.dp.toPx()),
            )

            // Segmented arc ticks around outer perimeter (24 fine ticks)
            val tickOuter = maxR - 2.dp.toPx()
            val tickInnerShort = maxR - 7.dp.toPx()
            val tickInnerLong = maxR - 11.dp.toPx()
            for (i in 0 until 24) {
                val deg = i * 15.0
                val rad = Math.toRadians(deg)
                val isMajor = i % 6 == 0
                val rIn = if (isMajor) tickInnerLong else tickInnerShort
                val start = Offset(
                    center.x + (cos(rad) * rIn).toFloat(),
                    center.y + (sin(rad) * rIn).toFloat(),
                )
                val end = Offset(
                    center.x + (cos(rad) * tickOuter).toFloat(),
                    center.y + (sin(rad) * tickOuter).toFloat(),
                )
                drawLine(
                    color = if (isMajor) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Rotating telemetry sweep cone + leading glowing arc
            rotate(degrees = sweepAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.72f to Color.Transparent,
                        0.92f to accent.copy(alpha = 0.12f),
                        1.0f to accent.copy(alpha = 0.34f),
                        center = center,
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(center.x - maxR, center.y - maxR),
                    size = Size(maxR * 2f, maxR * 2f),
                )
                // Bright leading telemetry arc on middle ring
                drawArc(
                    color = accent.copy(alpha = 0.85f),
                    startAngle = -52f,
                    sweepAngle = 52f,
                    useCenter = false,
                    topLeft = Offset(center.x - midR, center.y - midR),
                    size = Size(midR * 2f, midR * 2f),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                )
                // Orbiting telemetry node dot
                drawCircle(
                    color = accent,
                    radius = 3.2.dp.toPx(),
                    center = Offset(center.x + midR, center.y),
                )
            }
        }

        // Crisp glowing core badge
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(SolWhaleColors.GlassCard.copy(alpha = 0.92f))
                .border(1.dp, accent.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(centerGlyph, accent, size = 30.dp, strokeWidth = 1.9.dp)
        }
    }
}
