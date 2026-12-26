package com.solwhalelabs.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SolWhaleColors {
    // Deep obsidian dark-glass HUD palette (v2.6.0)
    val Canvas = Color(0xFF05070B)
    val NavBar = Color(0xFF080B12)
    val NavPill = Color(0xFF101929)
    val NavInactive = Color(0xFF7B879B)
    val GroupSurface = Color(0xFF0D121C)
    val GroupBorder = Color.White.copy(alpha = 0.08f)
    val RowDivider = Color.White.copy(alpha = 0.06f)
    val IconTile = Color(0xFF131B2A)
    val IconTileBorder = Color.White.copy(alpha = 0.10f)
    val InputSurface = Color(0xFF0A0F18)
    val SoftLight = Color(0xFF22D3EE)
    val ActionSlate = Color(0xFF182235)
    val Chevron = Color(0xFF7B879B)
    val PillGreenBg = Color(0xFF0D2821)
    val PillGreenFg = Color(0xFF34D399)
    val PillSlateBg = Color(0xFF151E2E)
    val PillSlateFg = Color(0xFF9FB0C7)

    // Futuristic HUD accent spectrum
    val HudCyan = Color(0xFF22D3EE)
    val HudSky = Color(0xFF38BDF8)
    val HudIndigo = Color(0xFF6366F1)
    val HudEmerald = Color(0xFF34D399)
    val HudViolet = Color(0xFFA78BFA)
    val HudAmber = Color(0xFFFBBF24)
    val HudRose = Color(0xFFFB7185)
    val GlassCard = Color(0xFF0D121C)
    val GlassCardAlt = Color(0xFF101724)
    val GlassBorderTopLeft = Color(0xFF38BDF8).copy(alpha = 0.24f)
    val GlassBorderBottomRight = Color.White.copy(alpha = 0.05f)
    val HudMono = Color(0xFF7DD3FC)

    val AccentBlue = Color(0xFF38BDF8)
    val AccentTeal = Color(0xFF22D3EE)
    val AccentAmber = Color(0xFFFBBF24)
    val AccentViolet = Color(0xFFA78BFA)
    val AccentEmerald = Color(0xFF34D399)
    val AccentCoral = Color(0xFFFB7185)
    val AccentSky = Color(0xFF38BDF8)
    val AccentRose = Color(0xFFFB7185)
    val AccentLime = Color(0xFF34D399)

    val SurfaceLow = Color(0xFF0D121C)
    val SurfaceElevated = Color(0xFF131B2A)
    val Hairline = Color.White.copy(alpha = 0.08f)
    val HairlineStrong = Color.White.copy(alpha = 0.14f)
    val FocusBorder = Color(0xFF38BDF8).copy(alpha = 0.45f)
    val NavHairline = Color(0xFF38BDF8).copy(alpha = 0.12f)
    val ArrowIdleBg = Color(0xFF182235)
    val ArrowIdleFg = Color(0xFF9FB0C7)
    val Placeholder = Color(0xFF68768C)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFCBD5E1)
    val TextMuted = Color(0xFF8E9BB0)
    val ButtonPrimaryBg = Color(0xFF0EA5E9)
    val ButtonPrimaryFg = Color(0xFFFFFFFF)
    val BadgeCriticalBg = Color(0xFF2A1218)
    val BadgeCriticalFg = Color(0xFFFB7185)
    val BadgeHighBg = Color(0xFF271D10)
    val BadgeHighFg = Color(0xFFFBBF24)
    val BadgeMediumBg = Color(0xFF151C2B)
    val BadgeMediumFg = Color(0xFFCBD5E1)
    val BadgeClearBg = Color(0xFF0D241E)
    val BadgeClearFg = Color(0xFF34D399)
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
