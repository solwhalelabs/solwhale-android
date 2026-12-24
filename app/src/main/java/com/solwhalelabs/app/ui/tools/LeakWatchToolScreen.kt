package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.solwhalelabs.app.tools.leakxray.LeakXRayEngine
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.leakwatch.LeakItemCategory
import com.solwhalelabs.app.tools.leakwatch.LeakWatchStore
import com.solwhalelabs.app.ui.SolWhaleColors

fun keyboardTypeForLeakCategory(category: LeakItemCategory): KeyboardType = when (category) {
    LeakItemCategory.EMAIL -> KeyboardType.Email
    LeakItemCategory.PHONE -> KeyboardType.Phone
    LeakItemCategory.ADDRESS -> KeyboardType.Text
    LeakItemCategory.BANK_CARD -> KeyboardType.Number
}

@Composable
fun LeakWatchToolScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { LeakWatchStore(context) }
    var items by remember { mutableStateOf(store.loadAll()) }
    var category by remember { mutableStateOf(LeakItemCategory.EMAIL) }
    var labelInput by remember { mutableStateOf("") }
    var valueInput by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var checkingId by remember { mutableStateOf<String?>(null) }
    var checkingAll by remember { mutableStateOf(false) }
    var checkStatuses by remember { mutableStateOf<Map<String, Pair<String, LiveCheckTone>>>(emptyMap()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun submitItem() {
        store.addItem(category, valueInput, labelInput).onSuccess {
            items = store.loadAll()
            valueInput = ""
            labelInput = ""
            errorMsg = null
        }.onFailure { errorMsg = it.message }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        NativeToolTopBar(title = "Leak Watch", onClose = onClose)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToolSubtitle("Encrypted on-device. Full card numbers are never saved.")

            SolWhaleSegmentedPillBar(
                labels = LeakItemCategory.entries.map { it.shortLabel },
                selectedIndex = LeakItemCategory.entries.indexOf(category),
                onSelect = { idx ->
                    category = LeakItemCategory.entries[idx]
                    errorMsg = null
                },
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SolWhaleColors.GroupSurface)
                    .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SolWhaleFilledInput(
                    value = valueInput,
                    onValueChange = { valueInput = it; errorMsg = null },
                    label = category.label,
                    placeholder = category.placeholder,
                    keyboardType = keyboardTypeForLeakCategory(category),
                    imeAction = ImeAction.Next,
                )
                SolWhaleFilledInput(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    label = "Label (optional)",
                    placeholder = "Personal, Work, Bank",
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    onImeAction = ::submitItem,
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFFF5C7A), fontSize = 12.sp)
                }
                ToolPillButton(
                    label = "Add to encrypted Leak Watch",
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = ::submitItem,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Watched items (${items.size})",
                    color = Color(0xFF8B92A5),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                if (items.any { it.category == LeakItemCategory.EMAIL }) {
                    TextButton(
                        enabled = !checkingAll,
                        onClick = {
                            scope.launch {
                                checkingAll = true
                                try {
                                    val updated = checkStatuses.toMutableMap()
                                    items.filter { it.category == LeakItemCategory.EMAIL }.forEach { em ->
                                        val res = LeakXRayEngine.checkEmail(em.storedValue)
                                        updated[em.id] = when {
                                            res == null || !res.checkedOk -> "Check unavailable" to LiveCheckTone.IDLE
                                            res.breaches.size > 0 -> "${res.breaches.size} breach(es)" to LiveCheckTone.RISK
                                            else -> "No breach found" to LiveCheckTone.OK
                                        }
                                    }
                                    checkStatuses = updated
                                } finally {
                                    checkingAll = false
                                }
                            }
                        },
                    ) {
                        Text(if (checkingAll) "Checking…" else "Check All", color = Color(0xFF6EA8FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SolWhaleColors.GroupSurface)
                        .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(16.dp))
                        .padding(18.dp),
                ) {
                    Text(
                        "No items watched yet. Entries stay encrypted locally on this device.",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SolWhaleColors.GroupSurface)
                        .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(16.dp)),
                ) {
                    items.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    "${item.category.shortLabel} · ${item.label}",
                                    color = Color(0xFF6EA8FF),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    item.storedValue,
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    item.statusNote,
                                    color = SolWhaleColors.TextMuted,
                                    fontSize = 11.sp,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                val badge = checkStatuses[item.id]
                                if (badge != null) {
                                    LiveStatusPill(badge.first, badge.second)
                                } else if (item.category != LeakItemCategory.EMAIL) {
                                    LiveStatusPill("Local watch", LiveCheckTone.IDLE)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (item.category == LeakItemCategory.EMAIL) {
                                        TextButton(
                                            enabled = checkingId == null && !checkingAll,
                                            onClick = {
                                                scope.launch {
                                                    checkingId = item.id
                                                    try {
                                                        val res = LeakXRayEngine.checkEmail(item.storedValue)
                                                        val pair = when {
                                                            res == null || !res.checkedOk -> "Unavailable" to LiveCheckTone.IDLE
                                                            res.breaches.size > 0 -> "${res.breaches.size} breach(es)" to LiveCheckTone.RISK
                                                            else -> "Clear" to LiveCheckTone.OK
                                                        }
                                                        checkStatuses = checkStatuses + (item.id to pair)
                                                    } finally {
                                                        checkingId = null
                                                    }
                                                }
                                            },
                                        ) {
                                            Text(if (checkingId == item.id) "…" else "Check Now", color = Color(0xFF6EA8FF), fontSize = 12.sp)
                                        }
                                    }
                                    TextButton(onClick = { items = store.delete(item.id) }) {
                                        Text("Remove", color = Color(0xFFFF5C7A), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        if (idx < items.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.RowDivider)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
