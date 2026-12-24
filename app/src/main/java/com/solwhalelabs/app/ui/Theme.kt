package com.solwhalelabs.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SolWhaleColors {
    val Canvas = Color(0xFF0B0C0F)
    val NavBar = Color(0xFF0D0E12)
    val NavPill = Color(0xFF22242C)
    val NavInactive = Color(0xFF6E717C)
    val GroupSurface = Color(0xFF15161A)
    val GroupBorder = Color.White.copy(alpha = 0.08f)
    val RowDivider = Color.White.copy(alpha = 0.06f)
    val IconTile = Color(0xFF1D1F25)
    val IconTileBorder = Color.White.copy(alpha = 0.09f)
    val InputSurface = Color(0xFF0E1014)
    val SoftLight = Color(0xFFE8EAF0)
    val ActionSlate = Color(0xFF262A36)
    val Chevron = Color(0xFF6E717C)
    val PillGreenBg = Color(0xFF122B24)
    val PillGreenFg = Color(0xFF4ADE80)
    val PillSlateBg = Color(0xFF22252E)
    val PillSlateFg = Color(0xFFA8B0C2)

    val AccentBlue = Color(0xFF7AA2F7)
    val AccentTeal = Color(0xFF5EC8C0)
    val AccentAmber = Color(0xFFE0B36A)
    val AccentViolet = Color(0xFFA996F0)
    val AccentEmerald = Color(0xFF6FCF97)
    val AccentCoral = Color(0xFFE8928A)
    val AccentSky = Color(0xFF7FC4E8)
    val AccentRose = Color(0xFFD99AD0)
    val AccentLime = Color(0xFFB5D37A)

    val SurfaceLow = Color(0xFF15161A)
    val SurfaceElevated = Color(0xFF1D1F25)
    val Hairline = Color.White.copy(alpha = 0.08f)
    val HairlineStrong = Color.White.copy(alpha = 0.12f)
    val FocusBorder = Color(0xFF4A4D58)
    val NavHairline = Color.White.copy(alpha = 0.06f)
    val ArrowIdleBg = Color(0xFF262A36)
    val ArrowIdleFg = Color(0xFFA0A0A0)
    val Placeholder = Color(0xFF7A7D88)
    val TextPrimary = Color(0xFFF5F6F8)
    val TextSecondary = Color(0xFFD0D2DA)
    val TextMuted = Color(0xFF8E8E96)
    val ButtonPrimaryBg = Color(0xFFE8EAF0)
    val ButtonPrimaryFg = Color(0xFF0B0C0F)
    val BadgeCriticalBg = Color(0xFF261212)
    val BadgeCriticalFg = Color(0xFFF4A8A8)
    val BadgeHighBg = Color(0xFF241A12)
    val BadgeHighFg = Color(0xFFF0C79C)
    val BadgeMediumBg = Color(0xFF1D1D20)
    val BadgeMediumFg = Color(0xFFD8D8E0)
    val BadgeClearBg = Color(0xFF121814)
    val BadgeClearFg = Color(0xFFA8D8B8)
}

private val MonochromeColorScheme = darkColorScheme(
    primary = SolWhaleColors.ButtonPrimaryBg,
    onPrimary = SolWhaleColors.ButtonPrimaryFg,
    background = SolWhaleColors.Canvas,
    onBackground = SolWhaleColors.TextPrimary,
    surface = SolWhaleColors.SurfaceLow,
    onSurface = SolWhaleColors.TextPrimary,
    surfaceVariant = SolWhaleColors.SurfaceElevated,
    onSurfaceVariant = SolWhaleColors.TextMuted,
    outline = SolWhaleColors.Hairline,
)

@Composable
fun SolWhaleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MonochromeColorScheme,
        content = content,
    )
}
