package com.solwhalelabs.app.ui.tools

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.os.BatteryManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.size
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.solwhalelabs.app.tools.usbguard.PowerSource
import com.solwhalelabs.app.tools.usbguard.UsbGuardAnalyzer
import com.solwhalelabs.app.tools.usbguard.UsbGuardLevel
import com.solwhalelabs.app.tools.usbguard.UsbSnapshot
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette

private const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"

private fun readUsbSnapshot(context: Context): UsbSnapshot {
    val bat = runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
    val plugged = bat?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val power = when {
        (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> PowerSource.USB
        (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> PowerSource.AC
        (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> PowerSource.WIRELESS
        else -> PowerSource.NONE
    }
    val usb = runCatching { context.registerReceiver(null, IntentFilter(ACTION_USB_STATE)) }.getOrNull()
    val um = context.getSystemService(Context.USB_SERVICE) as? UsbManager
    val hostCount = runCatching { um?.deviceList?.size ?: 0 }.getOrDefault(0)
    return UsbSnapshot(
        powerSource = power,
        usbConnected = usb?.getBooleanExtra("connected", false) ?: false,
        usbConfigured = usb?.getBooleanExtra("configured", false) ?: false,
        mtpEnabled = usb?.getBooleanExtra("mtp", false) ?: false,
        ptpEnabled = usb?.getBooleanExtra("ptp", false) ?: false,
        adbEnabled = usb?.getBooleanExtra("adb", false) ?: false,
        rndisEnabled = usb?.getBooleanExtra("rndis", false) ?: false,
        midiEnabled = usb?.getBooleanExtra("midi", false) ?: false,
        accessoryEnabled = usb?.getBooleanExtra("accessory", false) ?: false,
        attachedHostDevices = hostCount,
    )
}

@Composable
fun UsbGuardScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checkedLabel by remember { mutableStateOf<String?>(null) }
    var snapshot by remember { mutableStateOf(readUsbSnapshot(context)) }
    val verdict = remember(snapshot) { UsbGuardAnalyzer.evaluate(snapshot) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                snapshot = readUsbSnapshot(context)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(ACTION_USB_STATE)
        }
        runCatching { ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED) }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val accent = when (verdict.level) {
        UsbGuardLevel.DATA_WARNING -> ToolsPalette.RiskCoral
        UsbGuardLevel.CHARGE_ONLY -> ToolsPalette.Blue
        UsbGuardLevel.CLEAR -> ToolsPalette.ProtectedEmerald
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "USB Juice-Jacking Guard", onClose = onClose)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141519))
                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(verdict.level.label, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(verdict.headline, color = SolWhaleColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(verdict.detail, color = SolWhaleColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Text("Power source: ${snapshot.powerSource.label}", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (!hasShieldAccess) {
                            onRequireShield("USB Juice-Jacking Guard")
                            return@Button
                        }
                        if (!checking) {
                            scope.launch {
                                checking = true
                                snapshot = readUsbSnapshot(context)
                                checkedLabel = "Checked just now"
                                checking = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                ) {
                    if (checking) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SolWhaleColors.ButtonPrimaryFg) else Text("Check USB now", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = {
                        val intents = listOf(
                            Intent("android.settings.USB_SETTINGS"),
                            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                            Intent(Settings.ACTION_SETTINGS),
                        )
                        for (i in intents) {
                            val opened = runCatching {
                                context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                true
                            }.getOrDefault(false)
                            if (opened) break
                        }
                    },
                    modifier = Modifier.height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("USB Settings", color = SolWhaleColors.TextPrimary, fontSize = 13.sp)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141519))
                    .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Recommended steps", color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                verdict.actions.forEach { step ->
                    Text("• $step", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }

            checkedLabel?.let { lbl ->
                Text(lbl, color = Color(0xFF3DD6C0), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
