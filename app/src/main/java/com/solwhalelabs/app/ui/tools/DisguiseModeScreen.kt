package com.solwhalelabs.app.ui.tools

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.R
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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ToolSubtitle("Choose home-screen icon")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DisguisePreset.entries.forEach { preset ->
                    val selected = preset == activePreset
                    val iconRes = when (preset) {
                        DisguisePreset.SOLWHALE -> R.drawable.ic_launcher_default_preview
                        DisguisePreset.SOLWHALE_BLUE -> R.drawable.ic_launcher_blue_preview
                        DisguisePreset.CALCULATOR -> R.drawable.ic_disguise_calculator
                        DisguisePreset.NOTES -> R.drawable.ic_disguise_notes
                    }
                    val shortLabel = when (preset) {
                        DisguisePreset.SOLWHALE -> "SolWhale"
                        DisguisePreset.SOLWHALE_BLUE -> "Blue"
                        DisguisePreset.CALCULATOR -> "Calculator"
                        DisguisePreset.NOTES -> "Notes"
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF141519))
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) Color(0xFF2563EB) else Color(0xFF232630),
                                shape = RoundedCornerShape(18.dp),
                            )
                            .clickable {
                                if (!hasShieldAccess && preset != DisguisePreset.SOLWHALE) {
                                    onRequireShield("Disguise Mode")
                                    return@clickable
                                }
                                if (!selected) pendingPreset = preset
                            }
                            .padding(vertical = 18.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Image(
                                painter = painterResource(iconRes),
                                contentDescription = shortLabel,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1D4ED8)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(
                            text = shortLabel,
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (activePreset != DisguisePreset.SOLWHALE) {
                OutlinedButton(
                    onClick = { pendingPreset = DisguisePreset.SOLWHALE },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Restore SolWhale icon", color = SolWhaleColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            statusNotice?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF102A22))
                        .border(1.dp, Color(0xFF3DD6C0).copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    Text(msg, color = Color(0xFF3DD6C0), fontSize = 13.sp)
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
                Text("Android closes and restarts the app when changing its home-screen icon and name.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingPreset = null
                        if (DisguiseModeManager.applyPreset(context, chosen)) {
                            activePreset = chosen
                            statusNotice = "Switched icon to ${chosen.label}. App will restart shortly."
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
