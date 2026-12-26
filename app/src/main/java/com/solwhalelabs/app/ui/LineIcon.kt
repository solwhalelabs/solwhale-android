package com.solwhalelabs.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Thin monochrome line icons drawn on Canvas (no icon dependency needed). */
enum class Glyph { PLUS, ARROW_UP, ARROW_RIGHT, BACK, RELOAD, SHARE, HOME, SCAN, APPS, ACCOUNT, SHIELD, CLOSE, X_LOGO, SOUND, STOP, SETTINGS, COMMUNITY, FINGERPRINT, COMMENT, MORE_HORIZ, UPVOTE, CHECK, MEDIA, PLAY }

@Composable
fun LineIcon(
    glyph: Glyph,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    strokeWidth: Dp = 1.8.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = strokeWidth.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * w, y * h)
        when (glyph) {
            Glyph.PLUS -> {
                drawLine(tint, p(0.5f, 0.18f), p(0.5f, 0.82f), sw, StrokeCap.Round)
                drawLine(tint, p(0.18f, 0.5f), p(0.82f, 0.5f), sw, StrokeCap.Round)
            }
            Glyph.ARROW_UP -> {
                drawLine(tint, p(0.5f, 0.8f), p(0.5f, 0.22f), sw, StrokeCap.Round)
                drawLine(tint, p(0.24f, 0.47f), p(0.5f, 0.21f), sw, StrokeCap.Round)
                drawLine(tint, p(0.76f, 0.47f), p(0.5f, 0.21f), sw, StrokeCap.Round)
            }
            Glyph.ARROW_RIGHT -> {
                drawLine(tint, p(0.18f, 0.5f), p(0.8f, 0.5f), sw, StrokeCap.Round)
                drawLine(tint, p(0.54f, 0.25f), p(0.8f, 0.5f), sw, StrokeCap.Round)
                drawLine(tint, p(0.54f, 0.75f), p(0.8f, 0.5f), sw, StrokeCap.Round)
            }
            Glyph.BACK -> {
                drawLine(tint, p(0.82f, 0.5f), p(0.2f, 0.5f), sw, StrokeCap.Round)
                drawLine(tint, p(0.46f, 0.25f), p(0.2f, 0.5f), sw, StrokeCap.Round)
                drawLine(tint, p(0.46f, 0.75f), p(0.2f, 0.5f), sw, StrokeCap.Round)
            }
            Glyph.RELOAD -> {
                drawArc(
                    color = tint,
                    startAngle = -50f,
                    sweepAngle = 300f,
                    useCenter = false,
                    topLeft = p(0.18f, 0.18f),
                    size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.64f),
                    style = stroke,
                )
                val head = Path().apply {
                    moveTo(w * 0.60f, h * 0.08f)
                    lineTo(w * 0.80f, h * 0.22f)
                    lineTo(w * 0.58f, h * 0.34f)
                }
                drawPath(head, tint, style = stroke)
            }
            Glyph.SHARE -> {
                drawLine(tint, p(0.5f, 0.66f), p(0.5f, 0.12f), sw, StrokeCap.Round)
                drawLine(tint, p(0.3f, 0.31f), p(0.5f, 0.11f), sw, StrokeCap.Round)
                drawLine(tint, p(0.7f, 0.31f), p(0.5f, 0.11f), sw, StrokeCap.Round)
                val tray = Path().apply {
                    moveTo(w * 0.32f, h * 0.42f)
                    lineTo(w * 0.2f, h * 0.42f)
                    lineTo(w * 0.2f, h * 0.88f)
                    lineTo(w * 0.8f, h * 0.88f)
                    lineTo(w * 0.8f, h * 0.42f)
                    lineTo(w * 0.68f, h * 0.42f)
                }
                drawPath(tray, tint, style = stroke)
            }
            Glyph.HOME -> {
                val roof = Path().apply {
                    moveTo(w * 0.12f, h * 0.48f)
                    lineTo(w * 0.5f, h * 0.14f)
                    lineTo(w * 0.88f, h * 0.48f)
                }
                drawPath(roof, tint, style = stroke)
                val body = Path().apply {
                    moveTo(w * 0.22f, h * 0.42f)
                    lineTo(w * 0.22f, h * 0.86f)
                    lineTo(w * 0.78f, h * 0.86f)
                    lineTo(w * 0.78f, h * 0.42f)
                }
                drawPath(body, tint, style = stroke)
            }
            Glyph.SCAN -> {
                drawCircle(tint, radius = w * 0.28f, center = p(0.44f, 0.44f), style = stroke)
                drawLine(tint, p(0.65f, 0.65f), p(0.86f, 0.86f), sw, StrokeCap.Round)
            }
            Glyph.APPS -> {
                val s = w * 0.3f
                val r = androidx.compose.ui.geometry.CornerRadius(w * 0.07f, w * 0.07f)
                val sz = androidx.compose.ui.geometry.Size(s, s)
                drawRoundRect(tint, p(0.14f, 0.14f), sz, r, style = stroke)
                drawRoundRect(tint, p(0.56f, 0.14f), sz, r, style = stroke)
                drawRoundRect(tint, p(0.14f, 0.56f), sz, r, style = stroke)
                drawRoundRect(tint, p(0.56f, 0.56f), sz, r, style = stroke)
            }
            Glyph.ACCOUNT -> {
                drawCircle(tint, radius = w * 0.17f, center = p(0.5f, 0.34f), style = stroke)
                drawArc(
                    color = tint,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = p(0.18f, 0.56f),
                    size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.6f),
                    style = stroke,
                )
            }
            Glyph.SHIELD -> {
                val shield = Path().apply {
                    moveTo(w * 0.5f, h * 0.1f)
                    lineTo(w * 0.84f, h * 0.23f)
                    lineTo(w * 0.84f, h * 0.5f)
                    cubicTo(w * 0.84f, h * 0.7f, w * 0.7f, h * 0.84f, w * 0.5f, h * 0.91f)
                    cubicTo(w * 0.3f, h * 0.84f, w * 0.16f, h * 0.7f, w * 0.16f, h * 0.5f)
                    lineTo(w * 0.16f, h * 0.23f)
                    close()
                }
                drawPath(shield, tint, style = stroke)
                val check = Path().apply {
                    moveTo(w * 0.36f, h * 0.5f)
                    lineTo(w * 0.46f, h * 0.6f)
                    lineTo(w * 0.65f, h * 0.39f)
                }
                drawPath(check, tint, style = stroke)
            }
            Glyph.CLOSE -> {
                drawLine(tint, p(0.25f, 0.25f), p(0.75f, 0.75f), sw, StrokeCap.Round)
                drawLine(tint, p(0.75f, 0.25f), p(0.25f, 0.75f), sw, StrokeCap.Round)
            }
            Glyph.X_LOGO -> {
                drawLine(tint, p(0.16f, 0.12f), p(0.84f, 0.88f), sw * 1.3f, StrokeCap.Butt)
                drawLine(tint, p(0.84f, 0.12f), p(0.16f, 0.88f), sw * 1.3f, StrokeCap.Butt)
            }
            Glyph.SOUND -> {
                val cone = Path().apply {
                    moveTo(w * 0.14f, h * 0.38f)
                    lineTo(w * 0.30f, h * 0.38f)
                    lineTo(w * 0.50f, h * 0.20f)
                    lineTo(w * 0.50f, h * 0.80f)
                    lineTo(w * 0.30f, h * 0.62f)
                    lineTo(w * 0.14f, h * 0.62f)
                    close()
                }
                drawPath(cone, tint, style = stroke)
                drawArc(
                    color = tint,
                    startAngle = -42f,
                    sweepAngle = 84f,
                    useCenter = false,
                    topLeft = p(0.46f, 0.30f),
                    size = androidx.compose.ui.geometry.Size(w * 0.26f, h * 0.40f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = -45f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = p(0.54f, 0.16f),
                    size = androidx.compose.ui.geometry.Size(w * 0.36f, h * 0.68f),
                    style = stroke,
                )
            }
            Glyph.STOP -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.24f, 0.24f),
                    size = androidx.compose.ui.geometry.Size(w * 0.52f, h * 0.52f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.12f, h * 0.12f),
                    style = stroke,
                )
            }
            Glyph.SETTINGS -> {
                drawCircle(tint, radius = w * 0.16f, center = p(0.5f, 0.5f), style = stroke)
                drawCircle(tint, radius = w * 0.30f, center = p(0.5f, 0.5f), style = stroke)
                val ticks = listOf(
                    (0.5f to 0.10f) to (0.5f to 0.20f),
                    (0.5f to 0.80f) to (0.5f to 0.90f),
                    (0.10f to 0.5f) to (0.20f to 0.5f),
                    (0.80f to 0.5f) to (0.90f to 0.5f),
                    (0.22f to 0.22f) to (0.29f to 0.29f),
                    (0.71f to 0.71f) to (0.78f to 0.78f),
                    (0.78f to 0.22f) to (0.71f to 0.29f),
                    (0.29f to 0.71f) to (0.22f to 0.78f),
                )
                ticks.forEach { (a, b) ->
                    drawLine(tint, p(a.first, a.second), p(b.first, b.second), sw, StrokeCap.Round)
                }
            }
            Glyph.COMMUNITY -> {
                val bubble = Path().apply {
                    moveTo(w * 0.18f, h * 0.24f)
                    lineTo(w * 0.82f, h * 0.24f)
                    lineTo(w * 0.82f, h * 0.66f)
                    lineTo(w * 0.44f, h * 0.66f)
                    lineTo(w * 0.26f, h * 0.82f)
                    lineTo(w * 0.26f, h * 0.66f)
                    lineTo(w * 0.18f, h * 0.66f)
                    close()
                }
                drawPath(bubble, tint, style = stroke)
                drawLine(tint, p(0.32f, 0.40f), p(0.68f, 0.40f), sw, StrokeCap.Round)
                drawLine(tint, p(0.32f, 0.52f), p(0.56f, 0.52f), sw, StrokeCap.Round)
            }
            Glyph.FINGERPRINT -> {
                drawArc(
                    color = tint,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = p(0.16f, 0.16f),
                    size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.68f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 190f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = p(0.28f, 0.28f),
                    size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.48f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 200f,
                    sweepAngle = 145f,
                    useCenter = false,
                    topLeft = p(0.40f, 0.40f),
                    size = androidx.compose.ui.geometry.Size(w * 0.20f, h * 0.34f),
                    style = stroke,
                )
                drawLine(tint, p(0.50f, 0.52f), p(0.50f, 0.82f), sw, StrokeCap.Round)
            }
            Glyph.COMMENT -> {
                val bubble = Path().apply {
                    moveTo(w * 0.16f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.68f)
                    lineTo(w * 0.46f, h * 0.68f)
                    lineTo(w * 0.26f, h * 0.84f)
                    lineTo(w * 0.26f, h * 0.68f)
                    lineTo(w * 0.16f, h * 0.68f)
                    close()
                }
                drawPath(bubble, tint, style = stroke)
            }
            Glyph.MORE_HORIZ -> {
                drawCircle(tint, radius = w * 0.075f, center = p(0.24f, 0.5f))
                drawCircle(tint, radius = w * 0.075f, center = p(0.50f, 0.5f))
                drawCircle(tint, radius = w * 0.075f, center = p(0.76f, 0.5f))
            }
            Glyph.UPVOTE -> {
                val arrow = Path().apply {
                    moveTo(w * 0.50f, h * 0.18f)
                    lineTo(w * 0.82f, h * 0.54f)
                    lineTo(w * 0.62f, h * 0.54f)
                    lineTo(w * 0.62f, h * 0.84f)
                    lineTo(w * 0.38f, h * 0.84f)
                    lineTo(w * 0.38f, h * 0.54f)
                    lineTo(w * 0.18f, h * 0.54f)
                    close()
                }
                drawPath(arrow, tint, style = stroke)
            }
            Glyph.CHECK -> {
                val check = Path().apply {
                    moveTo(w * 0.20f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.74f)
                    lineTo(w * 0.82f, h * 0.28f)
                }
                drawPath(check, tint, style = stroke)
            }
            Glyph.MEDIA -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.14f, 0.20f),
                    size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.60f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.10f, h * 0.10f),
                    style = stroke,
                )
                drawCircle(tint, radius = w * 0.07f, center = p(0.34f, 0.38f))
                val mtn = Path().apply {
                    moveTo(w * 0.18f, h * 0.74f)
                    lineTo(w * 0.44f, h * 0.50f)
                    lineTo(w * 0.60f, h * 0.64f)
                    lineTo(w * 0.70f, h * 0.54f)
                    lineTo(w * 0.84f, h * 0.74f)
                }
                drawPath(mtn, tint, style = stroke)
            }
            Glyph.PLAY -> {
                val tri = Path().apply {
                    moveTo(w * 0.30f, h * 0.20f)
                    lineTo(w * 0.80f, h * 0.50f)
                    lineTo(w * 0.30f, h * 0.80f)
                    close()
                }
                drawPath(tri, tint, style = stroke)
            }
        }
    }
}
