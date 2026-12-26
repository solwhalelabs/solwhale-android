package com.solwhalelabs.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.R
import com.solwhalelabs.app.i18n.AppLanguage
import com.solwhalelabs.app.settings.AppSettings
import com.solwhalelabs.app.settings.AutoLockTimeout
import com.solwhalelabs.app.tools.disguise.DisguiseModeManager
import com.solwhalelabs.app.tools.disguise.DisguisePreset
import com.solwhalelabs.app.ui.tools.SolWhaleSwitch

@Composable
fun SettingsScreen(
    settings: AppSettings,
    appLanguage: AppLanguage,
    profileHandle: String = "",
    onOpenEditProfile: () -> Unit = {},
    onToggleBiometricLock: (Boolean) -> Unit,
    onSelectAutoLockTimeout: (AutoLockTimeout) -> Unit,
    onToggleHideInRecents: (Boolean) -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onClearLocalData: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var activeIcon by remember { mutableStateOf(DisguiseModeManager.currentPreset(context)) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    fun openNotificationSettings() {
        val pkg = context.packageName
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", pkg, null)
            }
        }
        val opened = runCatching { context.startActivity(intent) }.isSuccess
        if (!opened) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", pkg, null)
                    },
                )
            }
        }
    }

    fun handleBiometricToggle(desired: Boolean) {
        if (!desired) {
            onToggleBiometricLock(false)
            statusBanner = "Fingerprint unlock disabled"
            return
        }
        val activity = context.findFragmentActivity()
        if (activity == null) {
            statusBanner = "Biometric prompt unavailable"
            return
        }
        if (!canUseDeviceBiometric(context)) {
            statusBanner = "Set up fingerprint or PIN in Android Settings"
            return
        }
        launchBiometricPrompt(
            activity = activity,
            title = "Enable Fingerprint Unlock",
            subtitle = "Confirm fingerprint or device PIN",
            onSuccess = {
                onToggleBiometricLock(true)
                statusBanner = "Fingerprint unlock enabled"
            },
            onError = { msg ->
                statusBanner = msg
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(SolWhaleColors.GlassCardAlt)
                    .border(1.dp, SolWhaleColors.GroupBorder, CircleShape)
                    .clickable(onClick = onClose)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(Glyph.BACK, SolWhaleColors.TextPrimary, size = 18.dp, strokeWidth = 1.9.dp)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Settings",
                color = SolWhaleColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            if (statusBanner != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SolWhaleColors.HudCyan.copy(alpha = 0.12f))
                        .border(1.dp, SolWhaleColors.HudCyan.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = statusBanner!!,
                        color = SolWhaleColors.HudCyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            SectionLabel("App Icon")
            GroupedContainer {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DisguisePreset.entries.forEach { preset ->
                            val selected = preset == activeIcon
                            val iconRes = when (preset) {
                                DisguisePreset.SOLWHALE -> R.drawable.ic_launcher_default_preview
                                DisguisePreset.SOLWHALE_BLUE -> R.drawable.ic_launcher_blue_preview
                                DisguisePreset.CALCULATOR -> R.drawable.ic_disguise_calculator
                                DisguisePreset.NOTES -> R.drawable.ic_disguise_notes
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) SolWhaleColors.HudCyan.copy(alpha = 0.12f)
                                        else SolWhaleColors.GlassCardAlt,
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) SolWhaleColors.HudCyan else SolWhaleColors.GroupBorder,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        if (preset != activeIcon) {
                                            val ok = DisguiseModeManager.applyPreset(context, preset)
                                            if (ok) {
                                                activeIcon = preset
                                                val msg = "App icon updated to " + preset.label
                                                statusBanner = msg
                                                runCatching {
                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                }
                                            } else {
                                                statusBanner = "Could not update icon"
                                            }
                                        }
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Image(
                                        painter = painterResource(id = iconRes),
                                        contentDescription = preset.label,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(13.dp)),
                                    )
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(SolWhaleColors.HudCyan),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            LineIcon(Glyph.CHECK, SolWhaleColors.Canvas, size = 11.dp, strokeWidth = 2.4.dp)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = preset.label,
                                    color = if (selected) SolWhaleColors.TextPrimary else SolWhaleColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            SectionLabel("Security & Privacy")
            GroupedContainer {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable { handleBiometricToggle(!settings.biometricLockEnabled) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(SuiteIcon.FINGERPRINT, SolWhaleColors.HudCyan, SolWhaleColors.HudCyan)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fingerprint Unlock",
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Biometric or device PIN",
                            color = SolWhaleColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    SolWhaleSwitch(
                        checked = settings.biometricLockEnabled,
                        onCheckedChange = ::handleBiometricToggle,
                    )
                }

                if (settings.biometricLockEnabled) {
                    GroupDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "Auto-Lock Timer",
                            color = SolWhaleColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AutoLockTimeout.entries.forEach { option ->
                                val selected = settings.autoLockTimeout == option
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (selected) SolWhaleColors.HudCyan.copy(alpha = 0.16f)
                                            else SolWhaleColors.GlassCardAlt,
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) SolWhaleColors.HudCyan else SolWhaleColors.GroupBorder,
                                            RoundedCornerShape(999.dp),
                                        )
                                        .clickable { onSelectAutoLockTimeout(option) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = option.label,
                                        color = if (selected) SolWhaleColors.HudCyan else SolWhaleColors.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }

                GroupDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable { onToggleHideInRecents(!settings.hideInRecents) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(SuiteIcon.SHIELD_EYE, ToolsPalette.Violet, ToolsPalette.Violet)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hide in Recents",
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Block previews & screenshots",
                            color = SolWhaleColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    SolWhaleSwitch(
                        checked = settings.hideInRecents,
                        onCheckedChange = onToggleHideInRecents,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            SectionLabel("Preferences")
            GroupedContainer {
                GroupedRow(
                    icon = SuiteIcon.USER,
                    accent = SolWhaleColors.HudCyan,
                    tileColor = SolWhaleColors.HudCyan,
                    title = "Edit Profile",
                    subtitle = if (profileHandle.isNotBlank()) "u/" + profileHandle else "Set your c/SolWhale handle",
                    onClick = onOpenEditProfile,
                )
                GroupDivider()
                GroupedRow(
                    icon = SuiteIcon.MAP,
                    accent = ToolsPalette.Blue,
                    tileColor = ToolsPalette.Blue,
                    title = "Language",
                    subtitle = appLanguage.nativeName,
                    onClick = onOpenLanguagePicker,
                )
                GroupDivider()
                GroupedRow(
                    icon = SuiteIcon.SCAM,
                    accent = ToolsPalette.Amber,
                    tileColor = ToolsPalette.Amber,
                    title = "Notifications",
                    subtitle = "System alert settings",
                    onClick = ::openNotificationSettings,
                )
                GroupDivider()
                GroupedRow(
                    icon = SuiteIcon.LEAK,
                    accent = ToolsPalette.RiskCoral,
                    tileColor = ToolsPalette.RiskCoral,
                    title = "Clear Local Data",
                    subtitle = "Wipe on-device scan history",
                    onClick = { showClearDialog = true },
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = SolWhaleColors.GroupSurface,
            title = {
                Text(
                    text = "Clear Local Data",
                    color = SolWhaleColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    text = "Removes recent scan history stored on this device.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearLocalData()
                        statusBanner = "Local scan history cleared"
                    },
                ) {
                    Text("Clear", color = ToolsPalette.RiskCoral, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = SolWhaleColors.TextSecondary)
                }
            },
        )
    }
}
