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
import androidx.compose.ui.graphics.Color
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

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.solwhalelabs.app.tools.health.DeviceHealthEngine
import com.solwhalelabs.app.tools.health.DeviceHealthInput
import com.solwhalelabs.app.tools.health.HealthRow
import com.solwhalelabs.app.tools.health.HealthStatus
import com.solwhalelabs.app.tools.health.SettingsTarget
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.GroupDivider
import com.solwhalelabs.app.ui.SectionLabel
import com.solwhalelabs.app.ui.StatusPill
import java.time.LocalDate

private fun readHealth(context: Context): List<HealthRow> {
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    val lock = runCatching { km?.isDeviceSecure }.getOrNull()
    val dev = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) }.getOrNull()
    val adb = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED) }.getOrNull()
    return DeviceHealthEngine.evaluate(
        DeviceHealthInput(
            securityPatch = Build.VERSION.SECURITY_PATCH,
            screenLockSet = lock,
            developerOptions = dev,
            adbEnabled = adb,
            osRelease = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            today = LocalDate.now(),
        ),
    )
}

private fun openSettings(context: Context, target: SettingsTarget) {
    val action = when (target) {
        SettingsTarget.SECURITY -> Settings.ACTION_SECURITY_SETTINGS
        SettingsTarget.DEVELOPER -> Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
        SettingsTarget.SYSTEM_UPDATE -> "android.settings.SYSTEM_UPDATE_SETTINGS"
        SettingsTarget.NONE -> return
    }
    val ok = runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!ok) runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
fun DeviceHealthToolScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checkedLabel by remember { mutableStateOf<String?>(null) }
    var rows by remember { mutableStateOf(readHealth(context)) }
    val actions = DeviceHealthEngine.actionCount(rows)

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "Device Health Check", onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            checkedLabel?.let { lbl ->
                Text(lbl, color = Color(0xFF3DD6C0), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(if (actions == 0) "All checks look good" else "$actions item${if (actions == 1) "" else "s"} to review")
                Text(
                    text = "Re-check",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            if (!checking) {
                                scope.launch {
                                    checking = true
                                    rows = withContext(Dispatchers.Default) { readHealth(context) }
                                    checkedLabel = "Checked just now"
                                    checking = false
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            GroupedContainer {
                rows.forEachIndexed { i, row ->
                    if (i > 0) GroupDivider(inset = 18.dp)
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(row.title, color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            StatusPill(row.status.label, if (row.status == HealthStatus.GOOD) StatusTone.GREEN else StatusTone.SLATE)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(row.detail, color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                        if (row.settings != SettingsTarget.NONE && row.status != HealthStatus.GOOD) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Open Settings  \u203A",
                                color = SolWhaleColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { openSettings(context, row.settings) }
                                    .padding(vertical = 4.dp),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
