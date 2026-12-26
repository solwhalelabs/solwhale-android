package com.solwhalelabs.app.ui.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.usbscanner.DriveScanReport
import com.solwhalelabs.app.tools.usbscanner.UsbHardwareReport
import com.solwhalelabs.app.tools.usbscanner.UsbOtgAnalyzer
import com.solwhalelabs.app.tools.usbscanner.UsbRiskLevel
import com.solwhalelabs.app.ui.Chevron
import com.solwhalelabs.app.ui.GroupDivider
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.IconTile
import com.solwhalelabs.app.ui.SectionLabel
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.SuiteIcon
import com.solwhalelabs.app.ui.ToolsPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun UsbDriveScannerToolScreen(
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hardwareReport by remember { mutableStateOf<UsbHardwareReport?>(null) }
    var scanningHardware by remember { mutableStateOf(false) }
    var driveReport by remember { mutableStateOf<DriveScanReport?>(null) }
    var scanningDrive by remember { mutableStateOf(false) }

    fun refreshHardware() {
        scanningHardware = true
        scope.launch {
            hardwareReport = withContext(Dispatchers.IO) {
                UsbOtgAnalyzer.readConnectedDevices(context)
            }
            scanningHardware = false
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scanningDrive = true
        scope.launch {
            driveReport = withContext(Dispatchers.IO) {
                UsbOtgAnalyzer.scanDocumentTree(context, uri)
            }
            scanningDrive = false
        }
    }

    LaunchedEffect(Unit) {
        refreshHardware()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(
            title = "USB & Drive Scanner",
            onClose = onClose,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Section A: Plugged-in USB-C / OTG Hardware
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("PLUGGED-IN USB")
                CompactActionPill(
                    label = if (scanningHardware) "Scanning..." else "Refresh",
                    enabled = !scanningHardware,
                    onClick = ::refreshHardware,
                )
            }

            GroupedContainer {
                val report = hardwareReport
                if (report == null || report.devices.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !scanningHardware) { refreshHardware() }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconTile(
                            icon = SuiteIcon.USB,
                            accent = ToolsPalette.Blue,
                            tileColor = SolWhaleColors.IconTile,
                            tileBorder = SolWhaleColors.IconTileBorder,
                            cornerRadius = 10.dp,
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = report?.summaryLabel ?: "No USB device connected",
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = report?.error ?: "Plug in a drive, cable, or phone via USB-C",
                                color = SolWhaleColors.TextMuted,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    report.devices.forEachIndexed { index, device ->
                        if (index > 0) GroupDivider(inset = 66.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconTile(
                                icon = SuiteIcon.USB,
                                accent = riskAccent(device.level),
                                tileColor = SolWhaleColors.IconTile,
                                tileBorder = SolWhaleColors.IconTileBorder,
                                cornerRadius = 10.dp,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = device.displayName,
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${device.vidPid} · ${device.interfaceKinds.joinToString(", ") { it.label }}",
                                    color = SolWhaleColors.TextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${device.manufacturer} · ${device.note}",
                                    color = if (device.level == UsbRiskLevel.RISK) SolWhaleColors.BadgeCriticalFg else SolWhaleColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            UsbRiskPill(device.statusLabel, device.level)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Section B: Scan Plugged-in Drive or Backup Folder
            SectionLabel("DRIVE & BACKUP FOLDER")
            GroupedContainer {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !scanningDrive) {
                            try {
                                folderPicker.launch(null)
                            } catch (_: Exception) {
                                // Ignore if system document picker is unavailable
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(
                        icon = SuiteIcon.DOC,
                        accent = ToolsPalette.Teal,
                        tileColor = SolWhaleColors.IconTile,
                        tileBorder = SolWhaleColors.IconTileBorder,
                        cornerRadius = 10.dp,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (scanningDrive) "Scanning folder..." else "Scan USB Drive or Folder",
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Check drives, backups & .ndjson logs",
                            color = SolWhaleColors.TextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    if (scanningDrive) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = SolWhaleColors.TextPrimary,
                        )
                    } else {
                        Chevron()
                    }
                }
            }

            val scan = driveReport
            if (scan != null) {
                Spacer(modifier = Modifier.height(16.dp))
                GroupedContainer {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = scan.folderName,
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val countText = if (scan.truncated) {
                                "${scan.totalFilesScanned}+ files checked locally"
                            } else {
                                "${scan.totalFilesScanned} file${if (scan.totalFilesScanned == 1) "" else "s"} checked locally"
                            }
                            Text(
                                text = scan.error ?: countText,
                                color = SolWhaleColors.TextMuted,
                                fontSize = 13.sp,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        UsbRiskPill(
                            label = when (scan.overallLevel) {
                                UsbRiskLevel.RISK -> "Risk"
                                UsbRiskLevel.REVIEW -> "Review"
                                UsbRiskLevel.CLEAN -> "Clean"
                            },
                            level = scan.overallLevel,
                        )
                    }

                    val backup = scan.backupStatus
                    if (backup != null) {
                        GroupDivider(inset = 16.dp)
                        val backupLevel = when (backup.encrypted) {
                            true -> UsbRiskLevel.CLEAN
                            false -> UsbRiskLevel.RISK
                            null -> UsbRiskLevel.REVIEW
                        }
                        val backupPill = when (backup.encrypted) {
                            true -> "On"
                            false -> "Off"
                            null -> "Review"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Backup encryption",
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = backup.detail,
                                    color = SolWhaleColors.TextMuted,
                                    fontSize = 12.sp,
                                )
                            }
                            UsbRiskPill(backupPill, backupLevel)
                        }
                    }

                    if (scan.ndjsonLogs.isNotEmpty()) {
                        GroupDivider(inset = 16.dp)
                        val totalEntries = scan.ndjsonLogs.sumOf { it.entryCount }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Privacy logs",
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "${scan.ndjsonLogs.size} file${if (scan.ndjsonLogs.size == 1) "" else "s"} · $totalEntries entries",
                                    color = SolWhaleColors.TextMuted,
                                    fontSize = 12.sp,
                                )
                            }
                            UsbRiskPill("Info", UsbRiskLevel.CLEAN)
                        }
                    }

                    if (scan.flags.isEmpty()) {
                        GroupDivider(inset = 16.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "No risky payloads or scripts detected",
                                color = SolWhaleColors.TextSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                            )
                            UsbRiskPill("Clean", UsbRiskLevel.CLEAN)
                        }
                    } else {
                        scan.flags.take(25).forEach { flag ->
                            GroupDivider(inset = 16.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = flag.path,
                                        color = SolWhaleColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = flag.reason,
                                        color = SolWhaleColors.TextMuted,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                UsbRiskPill(
                                    label = if (flag.level == UsbRiskLevel.RISK) "Risk" else "Review",
                                    level = flag.level,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
private fun CompactActionPill(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .padding(bottom = 8.dp)
            .heightIn(min = 30.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(SolWhaleColors.SurfaceElevated)
            .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (enabled) SolWhaleColors.TextPrimary else SolWhaleColors.TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun UsbRiskPill(label: String, level: UsbRiskLevel) {
    val (bg, fg) = when (level) {
        UsbRiskLevel.RISK -> SolWhaleColors.BadgeCriticalBg to SolWhaleColors.BadgeCriticalFg
        UsbRiskLevel.REVIEW -> SolWhaleColors.BadgeHighBg to SolWhaleColors.BadgeHighFg
        UsbRiskLevel.CLEAN -> SolWhaleColors.BadgeClearBg to SolWhaleColors.BadgeClearFg
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun riskAccent(level: UsbRiskLevel): Color = when (level) {
    UsbRiskLevel.RISK -> ToolsPalette.RiskCoral
    UsbRiskLevel.REVIEW -> ToolsPalette.AttentionAmber
    UsbRiskLevel.CLEAN -> ToolsPalette.ProtectedEmerald
}
