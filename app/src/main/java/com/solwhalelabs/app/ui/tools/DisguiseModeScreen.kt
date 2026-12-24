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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.disguise.DisguiseModeManager
import com.solwhalelabs.app.tools.disguise.DisguisePreset
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette

@Composable
fun DisguiseModeScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var activePreset by remember { mutableStateOf(DisguiseModeManager.currentPreset(context)) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var pendingPreset by remember { mutableStateOf<DisguisePreset?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Disguise Mode", onClose = onClose)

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
                    .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Change app icon & label",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Switch how SolWhale appears on your home screen and app drawer. Your phone's launcher may take a few seconds to refresh the new icon and name.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Text(
                    text = "Active icon: ${activePreset.label}",
                    color = ToolsPalette.Blue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            DisguisePreset.entries.forEach { preset ->
                val selected = preset == activePreset
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(
                            width = 1.dp,
                            color = if (selected) ToolsPalette.PrimaryBlue else Color(0xFF232630),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable {
                            if (!hasShieldAccess && preset != DisguisePreset.SOLWHALE) {
                                onRequireShield("Disguise Mode")
                                return@clickable
                            }
                            if (!selected) {
                                pendingPreset = preset
                            }
                        }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(preset.label, color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (selected) "Active" else "Select",
                            color = if (selected) ToolsPalette.ProtectedEmerald else ToolsPalette.Blue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(preset.description, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                }
            }

            if (activePreset != DisguisePreset.SOLWHALE) {
                OutlinedButton(
                    onClick = {
                        if (DisguiseModeManager.restoreDefault(context)) {
                            activePreset = DisguisePreset.SOLWHALE
                            statusNotice = "Restored default SolWhale icon and label."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Restore SolWhale icon", color = SolWhaleColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            if (statusNotice != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, ToolsPalette.ProtectedEmerald.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    Text(statusNotice!!, color = ToolsPalette.ProtectedEmerald, fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }

    pendingPreset?.let { chosen ->
        AlertDialog(
            onDismissRequest = { pendingPreset = null },
            containerColor = Color(0xFF141519),
            titleContentColor = SolWhaleColors.TextPrimary,
            textContentColor = SolWhaleColors.TextSecondary,
            title = { Text("Switch icon to ${chosen.label}?") },
            text = {
                Text("Android closes and restarts the app when changing its home-screen icon and name. Your home screen may take a few seconds to refresh.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingPreset = null
                        if (DisguiseModeManager.applyPreset(context, chosen)) {
                            activePreset = chosen
                            statusNotice = "Switched launcher icon to ${chosen.label}. Android will restart the app shortly."
                        } else {
                            statusNotice = "Could not switch the launcher icon on this device."
                        }
                    },
                ) {
                    Text("Switch & Restart", color = ToolsPalette.Blue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPreset = null }) {
                    Text("Cancel", color = SolWhaleColors.TextSecondary)
                }
            },
        )
    }
}
