package com.solwhalelabs.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class SuiteIcon { ROOM, TAP, SCAM, WIFI, KEY, QR, PHOTO, MAP, LEAK, MAIL, PHONE, SHIELD_EYE, X_MARK, CLOCK, LINK, USER, DOC, LIFEBUOY, USB, SETTINGS, COMMUNITY, FINGERPRINT }

enum class StatusTone { GREEN, SLATE, EMERALD }

/** Vivid flat colour pops for the Tools tab icon tiles (Grok-style palette). */
object ToolsPalette {
    // v1.6.0 tinted glass palette: 4 hues only; coral is reserved for risk status.
    val Blue = Color(0xFF6EA8FF)
    val Teal = Color(0xFF3DD6C0)
    val Violet = Color(0xFFA996F0)
    val Amber = Color(0xFFF0B35A)
    val RiskCoral = Color(0xFFFF5C7A)
    val ProtectedEmerald = Color(0xFF34D399)
    val AttentionAmber = Color(0xFFF5B042)
    val PrimaryBlue = Color(0xFF3B82F6)
    val TileBase = Color(0xFF1B1D23)
    val White = Color(0xFFFFFFFF)
    val XTile = Color(0xFF242731)

    // v1.5.x names kept as aliases onto the v1.6.0 hues.
    val ElectricBlue = Blue
    val EmeraldTeal = Teal
    val PunchyViolet = Violet
    val CoralRed = Amber
    val WarmOrange = Amber
}

@Composable
fun ScreenTitle(title: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = SolWhaleColors.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text = text,
        color = SolWhaleColors.TextMuted,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 6.dp, bottom = 10.dp),
    )
}

@Composable
fun GroupedContainer(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SolWhaleColors.GroupSurface)
            .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(20.dp)),
    ) {
        content()
    }
}

@Composable
fun GroupDivider(inset: Dp = 72.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = inset)
            .height(1.dp)
            .background(SolWhaleColors.RowDivider),
    )
}

@Composable
fun StatusPill(label: String, tone: StatusTone) {
    val bg = when (tone) {
        StatusTone.GREEN -> SolWhaleColors.PillGreenBg
        StatusTone.EMERALD -> ToolsPalette.EmeraldTeal.copy(alpha = 0.20f)
        StatusTone.SLATE -> SolWhaleColors.PillSlateBg
    }
    val fg = when (tone) {
        StatusTone.GREEN -> SolWhaleColors.PillGreenFg
        StatusTone.EMERALD -> Color(0xFF2EE6CC)
        StatusTone.SLATE -> SolWhaleColors.PillSlateFg
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text = label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun Chevron() {
    Text(text = "\u203A", color = SolWhaleColors.Chevron, fontSize = 22.sp, fontWeight = FontWeight.Normal)
}

@Composable
fun IconTile(
    icon: SuiteIcon,
    accent: Color,
    tileColor: Color = SolWhaleColors.IconTile,
    tileBorder: Color = SolWhaleColors.IconTileBorder,
    glyphColor: Color = accent,
    cornerRadius: Dp = 10.dp,
) {
    val shape = RoundedCornerShape(12.dp)
    val mono = tileColor == ToolsPalette.XTile
    val hue = if (tileColor == SolWhaleColors.IconTile) accent else tileColor
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(if (mono) ToolsPalette.XTile else ToolsPalette.TileBase)
            .then(if (mono) Modifier else Modifier.background(hue.copy(alpha = 0.14f)))
            .border(1.dp, if (mono) Color.White.copy(alpha = 0.10f) else hue.copy(alpha = 0.24f), shape),
        contentAlignment = Alignment.Center,
    ) {
        SuiteGlyph(icon, if (mono) Color.White else hue, 21.dp, strokeDp = 1.75.dp)
    }
}

@Composable
fun GroupedRow(
    icon: SuiteIcon,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    pill: String? = null,
    pillTone: StatusTone = StatusTone.GREEN,
    tierBadge: String? = null,
    trailing: String? = null,
    showChevron: Boolean = true,
    tileColor: Color = SolWhaleColors.IconTile,
    tileBorder: Color = SolWhaleColors.IconTileBorder,
    glyphColor: Color = accent,
    tileCornerRadius: Dp = 10.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 70.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, accent, tileColor, tileBorder, glyphColor, tileCornerRadius)
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (tierBadge != null) {
                    Spacer(modifier = Modifier.width(if (pill != null) 6.dp else 8.dp))
                    TierBadge(tierBadge)
                }
                if (pill != null) {
                    Spacer(modifier = Modifier.width(if (tierBadge != null) 6.dp else 8.dp))
                    StatusPill(pill, pillTone)
                }
            }
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.size(2.dp))
                Text(
                    text = subtitle,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = trailing, color = SolWhaleColors.TextMuted, fontSize = 13.sp)
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(10.dp))
            Chevron()
        }
    }
}

@Composable
fun SuiteGlyph(icon: SuiteIcon, color: Color, size: Dp, strokeDp: Dp? = null) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = if (strokeDp != null) strokeDp.toPx() else w * 0.085f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * w, y * h)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, p(x1, y1), p(x2, y2), sw, StrokeCap.Round)
        when (icon) {
            SuiteIcon.ROOM -> {
                drawRoundRect(color, p(0.12f, 0.34f), Size(w * 0.58f, h * 0.34f), CornerRadius(w * 0.1f), stroke)
                drawCircle(color, w * 0.09f, p(0.34f, 0.51f), style = stroke)
                line(0.7f, 0.42f, 0.88f, 0.3f)
                line(0.88f, 0.3f, 0.88f, 0.72f)
                line(0.88f, 0.72f, 0.7f, 0.6f)
                line(0.28f, 0.68f, 0.28f, 0.84f)
            }
            SuiteIcon.TAP -> {
                drawRoundRect(color, p(0.3f, 0.08f), Size(w * 0.4f, h * 0.84f), CornerRadius(w * 0.1f), stroke)
                drawArc(color, 210f, 120f, false, p(0.02f, 0.26f), Size(w * 0.3f, h * 0.48f), style = stroke)
                drawArc(color, 30f, 120f, false, p(0.68f, 0.26f), Size(w * 0.3f, h * 0.48f), style = stroke)
                line(0.42f, 0.78f, 0.58f, 0.78f)
            }
            SuiteIcon.SCAM -> {
                drawRoundRect(color, p(0.1f, 0.16f), Size(w * 0.8f, h * 0.56f), CornerRadius(w * 0.16f), stroke)
                line(0.3f, 0.72f, 0.24f, 0.88f)
                line(0.24f, 0.88f, 0.46f, 0.72f)
                line(0.5f, 0.3f, 0.5f, 0.46f)
                drawCircle(color, w * 0.045f, p(0.5f, 0.58f))
            }
            SuiteIcon.WIFI -> {
                drawArc(color, 215f, 110f, false, p(0.08f, 0.22f), Size(w * 0.84f, h * 0.84f), style = stroke)
                drawArc(color, 215f, 110f, false, p(0.24f, 0.4f), Size(w * 0.52f, h * 0.52f), style = stroke)
                drawCircle(color, w * 0.07f, p(0.5f, 0.8f))
            }
            SuiteIcon.KEY -> {
                drawCircle(color, w * 0.2f, p(0.34f, 0.5f), style = stroke)
                line(0.52f, 0.5f, 0.9f, 0.5f)
                line(0.78f, 0.5f, 0.78f, 0.66f)
                line(0.9f, 0.5f, 0.9f, 0.64f)
            }
            SuiteIcon.QR -> {
                drawRoundRect(color, p(0.12f, 0.12f), Size(w * 0.28f, h * 0.28f), CornerRadius(w * 0.05f), stroke)
                drawRoundRect(color, p(0.6f, 0.12f), Size(w * 0.28f, h * 0.28f), CornerRadius(w * 0.05f), stroke)
                drawRoundRect(color, p(0.12f, 0.6f), Size(w * 0.28f, h * 0.28f), CornerRadius(w * 0.05f), stroke)
                line(0.6f, 0.6f, 0.72f, 0.6f)
                line(0.88f, 0.6f, 0.88f, 0.72f)
                line(0.6f, 0.76f, 0.6f, 0.88f)
                line(0.74f, 0.88f, 0.88f, 0.88f)
            }
            SuiteIcon.PHOTO -> {
                drawRoundRect(color, p(0.1f, 0.16f), Size(w * 0.8f, h * 0.68f), CornerRadius(w * 0.12f), stroke)
                drawCircle(color, w * 0.08f, p(0.36f, 0.4f), style = stroke)
                val path = Path().apply {
                    moveTo(w * 0.16f, h * 0.76f)
                    lineTo(w * 0.42f, h * 0.52f)
                    lineTo(w * 0.58f, h * 0.66f)
                    lineTo(w * 0.7f, h * 0.56f)
                    lineTo(w * 0.84f, h * 0.74f)
                }
                drawPath(path, color, style = stroke)
            }
            SuiteIcon.MAP -> {
                drawCircle(color, w * 0.1f, p(0.5f, 0.5f), style = stroke)
                drawCircle(color, w * 0.38f, p(0.5f, 0.5f), style = stroke)
                drawCircle(color, w * 0.07f, p(0.8f, 0.26f))
                drawCircle(color, w * 0.06f, p(0.2f, 0.72f))
            }
            SuiteIcon.LEAK -> {
                drawRoundRect(color, p(0.2f, 0.44f), Size(w * 0.6f, h * 0.44f), CornerRadius(w * 0.1f), stroke)
                drawArc(color, 180f, 180f, false, p(0.32f, 0.12f), Size(w * 0.36f, h * 0.44f), style = stroke)
                drawCircle(color, w * 0.05f, p(0.5f, 0.64f))
            }
            SuiteIcon.MAIL -> {
                drawRoundRect(color, p(0.08f, 0.2f), Size(w * 0.84f, h * 0.6f), CornerRadius(w * 0.1f), stroke)
                val path = Path().apply {
                    moveTo(w * 0.12f, h * 0.26f)
                    lineTo(w * 0.5f, h * 0.54f)
                    lineTo(w * 0.88f, h * 0.26f)
                }
                drawPath(path, color, style = stroke)
            }
            SuiteIcon.PHONE -> {
                drawRoundRect(color, p(0.26f, 0.06f), Size(w * 0.48f, h * 0.88f), CornerRadius(w * 0.12f), stroke)
                val path = Path().apply {
                    moveTo(w * 0.38f, h * 0.5f)
                    lineTo(w * 0.47f, h * 0.6f)
                    lineTo(w * 0.63f, h * 0.4f)
                }
                drawPath(path, color, style = stroke)
            }
            SuiteIcon.SHIELD_EYE -> {
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.08f)
                    lineTo(w * 0.84f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.5f)
                    quadraticTo(w * 0.84f, h * 0.78f, w * 0.5f, h * 0.92f)
                    quadraticTo(w * 0.16f, h * 0.78f, w * 0.16f, h * 0.5f)
                    lineTo(w * 0.16f, h * 0.22f)
                    close()
                }
                drawPath(path, color, style = stroke)
                drawOval(color, p(0.32f, 0.4f), Size(w * 0.36f, h * 0.2f), style = stroke)
                drawCircle(color, w * 0.05f, p(0.5f, 0.5f))
            }
            SuiteIcon.X_MARK -> {
                line(0.16f, 0.14f, 0.84f, 0.86f)
                line(0.84f, 0.14f, 0.16f, 0.86f)
            }
            SuiteIcon.CLOCK -> {
                drawCircle(color, w * 0.38f, p(0.5f, 0.5f), style = stroke)
                line(0.5f, 0.28f, 0.5f, 0.52f)
                line(0.5f, 0.52f, 0.66f, 0.62f)
            }
            SuiteIcon.LINK -> {
                drawRoundRect(color, p(0.08f, 0.36f), Size(w * 0.5f, h * 0.28f), CornerRadius(w * 0.14f), stroke)
                drawRoundRect(color, p(0.42f, 0.36f), Size(w * 0.5f, h * 0.28f), CornerRadius(w * 0.14f), stroke)
            }
            SuiteIcon.USER -> {
                drawCircle(color, w * 0.17f, p(0.5f, 0.32f), style = stroke)
                drawArc(color, 200f, 140f, false, p(0.18f, 0.56f), Size(w * 0.64f, h * 0.6f), style = stroke)
            }
            SuiteIcon.DOC -> {
                drawRoundRect(color, p(0.2f, 0.08f), Size(w * 0.6f, h * 0.84f), CornerRadius(w * 0.08f), stroke)
                line(0.34f, 0.36f, 0.66f, 0.36f)
                line(0.34f, 0.52f, 0.66f, 0.52f)
                line(0.34f, 0.68f, 0.56f, 0.68f)
            }
            SuiteIcon.LIFEBUOY -> {
                drawCircle(color, w * 0.38f, p(0.5f, 0.5f), style = stroke)
                drawCircle(color, w * 0.16f, p(0.5f, 0.5f), style = stroke)
                line(0.23f, 0.23f, 0.38f, 0.38f)
                line(0.77f, 0.23f, 0.62f, 0.38f)
                line(0.23f, 0.77f, 0.38f, 0.62f)
                line(0.77f, 0.77f, 0.62f, 0.62f)
            }
            SuiteIcon.USB -> {
                line(0.5f, 0.86f, 0.5f, 0.16f)
                line(0.4f, 0.26f, 0.5f, 0.14f)
                line(0.6f, 0.26f, 0.5f, 0.14f)
                line(0.5f, 0.64f, 0.26f, 0.44f)
                drawCircle(color, w * 0.06f, p(0.24f, 0.40f))
                line(0.5f, 0.54f, 0.74f, 0.38f)
                drawRoundRect(color, p(0.68f, 0.30f), Size(w * 0.12f, h * 0.12f), CornerRadius(w * 0.02f), stroke)
                drawCircle(color, w * 0.07f, p(0.5f, 0.86f))
            }
            SuiteIcon.SETTINGS -> {
                drawCircle(color, w * 0.15f, p(0.5f, 0.5f), style = stroke)
                drawCircle(color, w * 0.30f, p(0.5f, 0.5f), style = stroke)
                line(0.5f, 0.10f, 0.5f, 0.20f)
                line(0.5f, 0.80f, 0.5f, 0.90f)
                line(0.10f, 0.5f, 0.20f, 0.5f)
                line(0.80f, 0.5f, 0.90f, 0.5f)
            }
            SuiteIcon.COMMUNITY -> {
                val bubble = Path().apply {
                    moveTo(w * 0.18f, h * 0.22f)
                    lineTo(w * 0.82f, h * 0.22f)
                    lineTo(w * 0.82f, h * 0.66f)
                    lineTo(w * 0.44f, h * 0.66f)
                    lineTo(w * 0.26f, h * 0.82f)
                    lineTo(w * 0.26f, h * 0.66f)
                    lineTo(w * 0.18f, h * 0.66f)
                    close()
                }
                drawPath(bubble, color, style = stroke)
                line(0.32f, 0.39f, 0.68f, 0.39f)
                line(0.32f, 0.51f, 0.56f, 0.51f)
            }
            SuiteIcon.FINGERPRINT -> {
                drawArc(color, 200f, 140f, false, p(0.16f, 0.16f), Size(w * 0.68f, h * 0.68f), style = stroke)
                drawArc(color, 190f, 160f, false, p(0.28f, 0.28f), Size(w * 0.44f, h * 0.48f), style = stroke)
                line(0.50f, 0.50f, 0.50f, 0.82f)
            }
        }
    }
}

enum class TierBadgeTone { CORE, SHIELD, COMMAND }

fun tierBadgeTone(label: String): TierBadgeTone = when (label) {
    "Shield" -> TierBadgeTone.SHIELD
    "Command" -> TierBadgeTone.COMMAND
    else -> TierBadgeTone.CORE
}

/** Tiny rounded plan badge shown beside a tool name on the Tools tab. */
@Composable
fun TierBadge(label: String) {
    val tone = tierBadgeTone(label)
    val bg = when (tone) {
        TierBadgeTone.SHIELD -> ToolsPalette.PrimaryBlue.copy(alpha = 0.18f)
        TierBadgeTone.COMMAND -> Color(0xFF8B5CF6).copy(alpha = 0.18f)
        TierBadgeTone.CORE -> Color.White.copy(alpha = 0.08f)
    }
    val fg = when (tone) {
        TierBadgeTone.SHIELD -> Color(0xFF8FBBFF)
        TierBadgeTone.COMMAND -> Color(0xFFC4B5FD)
        TierBadgeTone.CORE -> Color(0xFFC9CCD6)
    }
    val border = when (tone) {
        TierBadgeTone.SHIELD -> ToolsPalette.PrimaryBlue.copy(alpha = 0.30f)
        TierBadgeTone.COMMAND -> Color(0xFF8B5CF6).copy(alpha = 0.30f)
        TierBadgeTone.CORE -> Color.White.copy(alpha = 0.08f)
    }
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(text = label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
