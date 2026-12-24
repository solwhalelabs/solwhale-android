package com.solwhalelabs.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SolWhaleColors {
    val Canvas = Color(0xFF141414)
    val SurfaceLow = Color(0xFF1A1A1A)
    val SurfaceElevated = Color(0xFF1F1F1F)
    val Hairline = Color(0xFF2A2A2A)
    val HairlineStrong = Color(0xFF2E2E2E)
    val FocusBorder = Color(0xFF4A4A4A)
    val NavHairline = Color(0xFF222222)
    val ArrowIdleBg = Color(0xFF2B2B2B)
    val ArrowIdleFg = Color(0xFFA0A0A0)
    val Placeholder = Color(0xFF7A7A7A)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFD0D0D6)
    val TextMuted = Color(0xFF8E8E96)
    val ButtonPrimaryBg = Color(0xFFFFFFFF)
    val ButtonPrimaryFg = Color(0xFF000000)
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
