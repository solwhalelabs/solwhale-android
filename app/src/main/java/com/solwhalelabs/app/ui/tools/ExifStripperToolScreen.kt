package com.solwhalelabs.app.ui.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.exif.CleanPhotoResult
import com.solwhalelabs.app.tools.exif.ExifMetadataSummary
import com.solwhalelabs.app.tools.exif.ExifStripperEngine
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.launch

@Composable
fun ExifStripperToolScreen(
    onShareImage: (Uri) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var summary by remember { mutableStateOf<ExifMetadataSummary?>(null) }
    var cleanResult by remember { mutableStateOf<CleanPhotoResult?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            cleanResult = null
            statusMessage = null
            busy = true
            scope.launch {
                runCatching { ExifStripperEngine.readExifMetadata(context, uri) }
                    .onSuccess { summary = it }
                    .onFailure { statusMessage = "Could not read photo metadata." }
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(
            title = "EXIF Photo Stripper",
            onClose = onClose,
            onShare = cleanResult?.let { res -> { onShareImage(res.shareUri) } },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Inspect and strip hidden GPS coordinates, camera model, date taken and software EXIF metadata 100% on-device. Uses Android's Photo Picker with zero storage permissions.",
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )

            ToolPillButton(
                label = if (selectedUri == null) "Choose photo" else "Choose another photo",
                primary = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            )

            summary?.let { meta ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = SolWhaleColors.SurfaceLow,
                    border = BorderStroke(1.dp, SolWhaleColors.Hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Embedded Metadata",
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            val (bg, fg) = when {
                                meta.hasGps -> SolWhaleColors.BadgeCriticalBg to SolWhaleColors.BadgeCriticalFg
                                meta.tagCount > 0 -> SolWhaleColors.BadgeHighBg to SolWhaleColors.BadgeHighFg
                                else -> SolWhaleColors.BadgeClearBg to SolWhaleColors.BadgeClearFg
                            }
                            ToolBadge(
                                label = when {
                                    meta.hasGps -> "GPS Found"
                                    meta.tagCount > 0 -> "${meta.tagCount} tag${if (meta.tagCount == 1) "" else "s"}"
                                    else -> "Clean"
                                },
                                bg = bg,
                                fg = fg,
                            )
                        }

                        if (meta.tags.isEmpty()) {
                            Text(
                                text = "No GPS, camera, date or software EXIF tags detected. You can still re-encode a clean JPEG copy below.",
                                color = SolWhaleColors.TextMuted,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                        } else {
                            meta.tags.forEach { (k, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(k, color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                                    Text(v, color = SolWhaleColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        ToolPillButton(
                            label = if (busy) "Stripping metadata..." else "Strip all EXIF metadata",
                            primary = true,
                            enabled = !busy && selectedUri != null,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val u = selectedUri ?: return@ToolPillButton
                                busy = true
                                statusMessage = null
                                scope.launch {
                                    runCatching { ExifStripperEngine.stripMetadataToCache(context, u, meta) }
                                        .onSuccess { cleanResult = it }
                                        .onFailure { statusMessage = "Could not strip photo metadata." }
                                    busy = false
                                }
                            },
                        )
                    }
                }
            }

            cleanResult?.let { clean ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = SolWhaleColors.SurfaceLow,
                    border = BorderStroke(1.dp, SolWhaleColors.Hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Clean Copy Ready",
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            ToolBadge(
                                label = "${clean.remainingTagsAfterStrip} EXIF tags left",
                                bg = SolWhaleColors.BadgeClearBg,
                                fg = SolWhaleColors.BadgeClearFg,
                            )
                        }
                        val kb = (clean.sizeBytes / 1024L).coerceAtLeast(1L)
                        Text(
                            text = "Stripped ${clean.removedTagCount} metadata tag${if (clean.removedTagCount == 1) "" else "s"} · ${kb} KB clean JPEG.",
                            color = SolWhaleColors.TextMuted,
                            fontSize = 12.sp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ToolPillButton(
                                label = "Share clean photo",
                                primary = true,
                                modifier = Modifier.weight(1f),
                                onClick = { onShareImage(clean.shareUri) },
                            )
                            ToolPillButton(
                                label = "Save copy",
                                primary = false,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        val saved = ExifStripperEngine.saveCleanCopyToGallery(context, clean.file)
                                        statusMessage = if (saved) {
                                            "Saved clean copy to Pictures/SolWhale."
                                        } else {
                                            "Use Share clean photo on this Android version."
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            statusMessage?.let { msg ->
                Text(msg, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
