package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.leakwatch.LeakItemCategory
import com.solwhalelabs.app.tools.leakwatch.LeakWatchStore
import com.solwhalelabs.app.ui.SolWhaleColors

@Composable
fun LeakWatchToolScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { LeakWatchStore(context) }
    var items by remember { mutableStateOf(store.loadAll()) }
    var category by remember { mutableStateOf(LeakItemCategory.EMAIL) }
    var labelInput by remember { mutableStateOf("") }
    var valueInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "Leak Watch", onClose = onClose)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Keep an eye on your emails, phone numbers, home addresses, and bank cards. Everything is encrypted on this device. Only the first 6 and last 4 digits of a card are kept — full card numbers are never saved.",
                color = SolWhaleColors.TextSecondary,
                fontSize = 13.sp,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LeakItemCategory.entries.forEach { cat ->
                    val active = cat == category
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) Color(0xFF1A2438) else Color(0xFF141519))
                            .border(1.dp, if (active) Color(0xFF3B82F6) else Color(0xFF232630), RoundedCornerShape(10.dp))
                            .clickable { category = cat; errorMsg = null }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(cat.label, color = if (active) Color(0xFF60A5FA) else SolWhaleColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            OutlinedTextField(
                value = labelInput,
                onValueChange = { labelInput = it },
                label = { Text("Label (optional)") },
                placeholder = { Text("e.g. Personal, Work, Bank") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF3B82F6),
                    unfocusedBorderColor = Color(0xFF262A35),
                    focusedTextColor = SolWhaleColors.TextPrimary,
                    unfocusedTextColor = SolWhaleColors.TextPrimary,
                ),
            )
            OutlinedTextField(
                value = valueInput,
                onValueChange = { valueInput = it; errorMsg = null },
                label = { Text(category.label) },
                placeholder = { Text(category.placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF3B82F6),
                    unfocusedBorderColor = Color(0xFF262A35),
                    focusedTextColor = SolWhaleColors.TextPrimary,
                    unfocusedTextColor = SolWhaleColors.TextPrimary,
                ),
            )
            if (errorMsg != null) {
                Text(errorMsg!!, color = Color(0xFFFF5C7A), fontSize = 12.sp)
            }
            Button(
                onClick = {
                    store.addItem(category, valueInput, labelInput).onSuccess {
                        items = store.loadAll()
                        valueInput = ""
                        labelInput = ""
                        errorMsg = null
                    }.onFailure { errorMsg = it.message }
                },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
            ) {
                Text("Add to encrypted Leak Watch", fontWeight = FontWeight.SemiBold)
            }

            Text("Watched items (${items.size})", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (items.isEmpty()) {
                Text("No items watched yet. Everything stays encrypted locally on your device.", color = SolWhaleColors.TextMuted, fontSize = 13.sp)
            } else {
                items.forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${item.category.label} · ${item.label}", color = Color(0xFF60A5FA), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = { items = store.delete(item.id) }) {
                                Text("Remove", color = Color(0xFFFF5C7A), fontSize = 12.sp)
                            }
                        }
                        Text(item.storedValue, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
                        Text(item.statusNote, color = SolWhaleColors.TextMuted, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
