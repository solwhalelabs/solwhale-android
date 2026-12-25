package com.solwhalelabs.app.ui.tools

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.StatusTone

val InputFillDark = Color(0xFF16181F)
val InputBorderIdle = Color(0xFF242731)
val InputBorderFocus = Color(0xFF6EA8FF)
val InputHintMuted = Color(0xFF7B8294)
val SegmentedTrackDark = Color(0xFF14161B)
val SegmentedActivePill = Color(0xFF232733)
val SegmentedBorder = Color(0xFF20232C)

/** One short muted subtitle line at the top of a tool screen. */
@Composable
fun ToolSubtitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = Color(0xFF8B92A5),
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        modifier = modifier,
    )
}

/** Unified Grok x NordVPN dark filled input — replaces generic Material OutlinedTextField signup boxes. */
@Composable
fun SolWhaleFilledInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    enabled: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = if (focused) InputBorderFocus else InputBorderIdle
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = Color(0xFF8B92A5),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (singleLine) 50.dp else (minLines * 24 + 28).dp)
                .clip(RoundedCornerShape(14.dp))
                .background(InputFillDark)
                .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = InputHintMuted,
                        fontSize = 15.sp,
                        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = singleLine,
                    minLines = minLines,
                    textStyle = TextStyle(
                        color = Color(0xFFF5F7FA),
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                    ),
                    cursorBrush = SolidColor(InputBorderFocus),
                    visualTransformation = visualTransformation,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        imeAction = imeAction,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onImeAction?.invoke() },
                        onSearch = { onImeAction?.invoke() },
                        onGo = { onImeAction?.invoke() },
                        onSend = { onImeAction?.invoke() },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            if (trailingContent != null) {
                Spacer(Modifier.width(8.dp))
                trailingContent()
            } else if (value.isNotEmpty() && singleLine && enabled) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF232733))
                        .clickable { onValueChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("×", color = Color(0xFF9AA3B5), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Grok-style rounded command bar with an integrated pill/circular action button. */
@Composable
fun SolWhaleCommandBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    actionLabel: String,
    loading: Boolean = false,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Uri,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = if (focused) InputBorderFocus else InputBorderIdle
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(InputFillDark)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = InputHintMuted,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = Color(0xFFF5F7FA),
                    fontSize = 15.sp,
                ),
                cursorBrush = SolidColor(InputBorderFocus),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(
                    onSearch = { if (enabled && !loading) onSubmit() },
                    onDone = { if (enabled && !loading) onSubmit() },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (enabled && !loading) SolWhaleColors.ButtonPrimaryBg else Color(0xFF262A36))
                .clickable(enabled = enabled && !loading, onClick = onSubmit)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xFFF5F7FA),
                )
            } else {
                Text(
                    text = actionLabel,
                    color = if (enabled) SolWhaleColors.ButtonPrimaryFg else Color(0xFF8B92A5),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Sleek dark segmented pill bar replacing boxy bordered tab/category buttons. */
@Composable
fun SolWhaleSegmentedPillBar(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SegmentedTrackDark)
            .border(1.dp, SegmentedBorder, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { idx, label ->
            val active = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) SegmentedActivePill else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (active) Color(0xFFF5F7FA) else Color(0xFF8B92A5),
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

enum class LiveCheckTone { OK, CHECK, RISK, IDLE }

@Composable
fun LiveStatusPill(label: String, tone: LiveCheckTone) {
    val (bg, fg) = when (tone) {
        LiveCheckTone.OK -> Color(0xFF102A22) to Color(0xFF3DD6C0)
        LiveCheckTone.CHECK -> Color(0xFF2B2214) to Color(0xFFF0B35A)
        LiveCheckTone.RISK -> Color(0xFF2D161D) to Color(0xFFFF5C7A)
        LiveCheckTone.IDLE -> Color(0xFF1E212A) to Color(0xFF8B92A5)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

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
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SolWhaleColors.ButtonPrimaryFg)
        } else {
            Text(label, color = if (enabled) SolWhaleColors.ButtonPrimaryFg else SolWhaleColors.TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun DarkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = SolWhaleColors.TextPrimary,
    unfocusedTextColor = SolWhaleColors.TextPrimary,
    focusedContainerColor = InputFillDark,
    unfocusedContainerColor = InputFillDark,
    focusedBorderColor = InputBorderFocus,
    unfocusedBorderColor = InputBorderIdle,
    cursorColor = InputBorderFocus,
)

@Composable
internal fun ResultLevelPill(label: String, high: Boolean, caution: Boolean) {
    com.solwhalelabs.app.ui.StatusPill(
        label,
        if (high || caution) StatusTone.SLATE else StatusTone.GREEN,
    )
}


/** Sleek dark-slate switch replacing stark white Material 3 switches app-wide. */
@Composable
fun SolWhaleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = Color(0xFF1D4ED8),
            checkedBorderColor = Color(0xFF2563EB),
            uncheckedThumbColor = Color(0xFF9CA3AF),
            uncheckedTrackColor = Color(0xFF1F2430),
            uncheckedBorderColor = Color(0xFF323A4A),
            disabledCheckedThumbColor = Color(0xFF9CA3AF),
            disabledCheckedTrackColor = Color(0xFF1E3A8A),
            disabledUncheckedThumbColor = Color(0xFF6B7280),
            disabledUncheckedTrackColor = Color(0xFF161922),
        ),
    )
}

/** Slim modern slider replacing chunky Material 3 vertical-bar white sliders. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SolWhaleSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        modifier = modifier,
        thumb = {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, Color(0xFF2563EB), CircleShape),
            )
        },
        track = { state ->
            val fraction = ((state.value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF242936)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF2563EB)),
                )
            }
        },
    )
}
