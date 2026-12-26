package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.ui.Glyph
import com.solwhalelabs.app.ui.LineIcon
import com.solwhalelabs.app.ui.LocalIsTabletPane
import com.solwhalelabs.app.ui.SolWhaleColors

@Composable
fun NativeToolTopBar(
    title: String,
    onClose: () -> Unit,
    onShare: (() -> Unit)? = null,
) {
    val isTabletPane = LocalIsTabletPane.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SolWhaleColors.Canvas)
            .then(if (isTabletPane) Modifier else Modifier.statusBarsPadding()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = if (isTabletPane) 16.dp else 12.dp, vertical = if (isTabletPane) 12.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isTabletPane) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SolWhaleColors.SurfaceLow)
                        .border(1.dp, SolWhaleColors.Hairline, CircleShape)
                        .clickable(onClick = onClose)
                        .semantics { contentDescription = "Back" },
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(Glyph.BACK, SolWhaleColors.TextPrimary, size = 20.dp, strokeWidth = 2.dp)
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = title,
                color = SolWhaleColors.TextPrimary,
                fontSize = if (isTabletPane) 20.sp else 16.sp,
                fontWeight = if (isTabletPane) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isTabletPane && onShare == null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SolWhaleColors.SurfaceLow)
                        .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "On-Device",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            if (onShare != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SolWhaleColors.SurfaceLow)
                        .border(1.dp, SolWhaleColors.Hairline, CircleShape)
                        .clickable(onClick = onShare),
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(Glyph.SHARE, SolWhaleColors.TextPrimary, size = 17.dp)
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.NavHairline)
    }
}

@Composable
fun ToolPillButton(
    label: String,
    primary: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = when {
        !enabled -> SolWhaleColors.SurfaceLow
        primary -> SolWhaleColors.ButtonPrimaryBg
        else -> SolWhaleColors.SurfaceElevated
    }
    val fg = when {
        !enabled -> SolWhaleColors.Placeholder
        primary -> SolWhaleColors.ButtonPrimaryFg
        else -> SolWhaleColors.TextPrimary
    }
    val border = if (primary && enabled) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.HairlineStrong
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ToolBadge(label: String, bg: Color, fg: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun ToolSegmentRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SolWhaleColors.SurfaceLow)
            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) SolWhaleColors.ButtonPrimaryBg else Color.Transparent)
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) SolWhaleColors.ButtonPrimaryFg else SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
