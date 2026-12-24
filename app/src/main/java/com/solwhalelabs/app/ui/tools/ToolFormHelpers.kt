package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.GroupedRow
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.StatusTone
import com.solwhalelabs.app.ui.SuiteIcon


@Composable
internal fun CompactAction(label: String, enabled: Boolean = true, loading: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) SolWhaleColors.SoftLight else SolWhaleColors.ActionSlate)
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SolWhaleColors.TextPrimary)
        } else {
            Text(label, color = if (enabled) SolWhaleColors.Canvas else SolWhaleColors.TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun DarkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = SolWhaleColors.TextPrimary,
    unfocusedTextColor = SolWhaleColors.TextPrimary,
    focusedContainerColor = SolWhaleColors.InputSurface,
    unfocusedContainerColor = SolWhaleColors.InputSurface,
    focusedBorderColor = SolWhaleColors.FocusBorder,
    unfocusedBorderColor = SolWhaleColors.HairlineStrong,
    cursorColor = SolWhaleColors.TextPrimary,
)

@Composable
internal fun ResultLevelPill(label: String, high: Boolean, caution: Boolean) {
    com.solwhalelabs.app.ui.StatusPill(
        label,
        if (high || caution) StatusTone.SLATE else StatusTone.GREEN,
    )
}

