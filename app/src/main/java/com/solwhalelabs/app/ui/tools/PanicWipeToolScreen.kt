package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.panic.PanicWipeController
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.delay

@Composable
fun PanicWipeToolScreen(
    onClose: () -> Unit,
    onDataShredded: () -> Unit,
) {
    val context = LocalContext.current
    var holding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var shredded by remember { mutableStateOf(false) }

    LaunchedEffect(holding) {
        if (!holding) {
            if (!shredded) progress = 0f
            return@LaunchedEffect
        }
        val steps = 40 // 40 * 50ms = 2000ms hold
        for (i in 1..steps) {
            if (!holding) {
                progress = 0f
                return@LaunchedEffect
            }
            progress = i.toFloat() / steps.toFloat()
            delay(50L)
        }
        PanicWipeController.shredAllLocalData(context)
        shredded = true
        delay(700L)
        onDataShredded()
    }

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "Panic Wipe", onClose = onClose)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Press and hold for 2 seconds to shred your local vault, 2FA codes, Leak Watch, PIN, scans, session, and clipboard.",
                color = SolWhaleColors.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )

            Box(
                modifier = Modifier
                    .size(188.dp)
                    .pointerInput(shredded) {
                        if (shredded) return@pointerInput
                        detectTapGestures(
                            onPress = {
                                holding = true
                                tryAwaitRelease()
                                holding = false
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(Color(0xFF261820), startAngle = 0f, sweepAngle = 360f, useCenter = false, style = stroke)
                    drawArc(Color(0xFFFF5C7A), startAngle = -90f, sweepAngle = 360f * progress, useCenter = false, style = stroke)
                }
                Column(
                    modifier = Modifier
                        .size(152.dp)
                        .clip(RoundedCornerShape(76.dp))
                        .background(if (holding || shredded) Color(0xFF3A1622) else Color(0xFF1F1318))
                        .border(1.dp, Color(0xFFFF5C7A).copy(alpha = 0.55f), RoundedCornerShape(76.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFFF5C7A), modifier = Modifier.size(34.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (shredded) "All local data shredded" else if (holding) "Hold… ${(progress * 100).toInt()}%" else "Shred SolWhale Data",
                        color = Color(0xFFF3F4F6),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }

            Text("Removes SolWhale data only · Full phone reset below", color = SolWhaleColors.TextMuted, fontSize = 11.sp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141519))
                    .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Full-phone emergency shortcuts", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                EmergencyShortcutRow(Icons.Rounded.Refresh, "Android Reset / Erase settings") { PanicWipeController.openResetSettings(context) }
                EmergencyShortcutRow(Icons.Rounded.Phone, "Google Find My Device") { PanicWipeController.openFindMyDevice(context) }
                EmergencyShortcutRow(Icons.Rounded.Settings, "Airplane Mode settings") { PanicWipeController.openAirplaneSettings(context) }
                EmergencyShortcutRow(Icons.Rounded.Place, "Location settings") { PanicWipeController.openLocationSettings(context) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun EmergencyShortcutRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(46.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = Color(0xFFFF5C7A), modifier = Modifier.size(18.dp))
            Text(label, color = SolWhaleColors.TextPrimary, fontSize = 13.sp)
        }
    }
}
