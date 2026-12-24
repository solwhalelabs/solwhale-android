package com.solwhalelabs.app.ui.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.photoxray.MetadataExposure
import com.solwhalelabs.app.tools.photoxray.PhotoExifAnalyzer
import com.solwhalelabs.app.tools.photoxray.PhotoMetadataSnapshot
import com.solwhalelabs.app.tools.photoxray.PhotoXRayReport
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette

@Composable
fun PhotoGpsXRayScreen(
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var report by remember { mutableStateOf<PhotoXRayReport?>(null) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            statusNotice = null
            val snapshot = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val lat = PhotoExifAnalyzer.parseDmsToDecimal(
                        exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE),
                        exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE_REF),
                    )
                    val lon = PhotoExifAnalyzer.parseDmsToDecimal(
                        exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE),
                        exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF),
                    )
                    val altStr = exif.getAttribute(ExifInterface.TAG_GPS_ALTITUDE)
                    val alt = altStr?.split("/")?.let { p ->
                        if (p.size == 2) p[0].toDoubleOrNull()?.div(p[1].toDoubleOrNull()?.takeIf { it != 0.0 } ?: 1.0)
                        else altStr.toDoubleOrNull()
                    }
                    PhotoMetadataSnapshot(
                        width = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0).takeIf { it > 0 },
                        height = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0).takeIf { it > 0 },
                        latitude = lat,
                        longitude = lon,
                        altitudeMeters = alt,
                        dateTime = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                            ?: exif.getAttribute(ExifInterface.TAG_DATETIME),
                        cameraMake = exif.getAttribute(ExifInterface.TAG_MAKE),
                        cameraModel = exif.getAttribute(ExifInterface.TAG_MODEL),
                        software = exif.getAttribute(ExifInterface.TAG_SOFTWARE),
                        orientation = exif.getAttribute(ExifInterface.TAG_ORIENTATION)?.takeIf { it != "0" && it != "1" },
                    )
                }
            }.getOrNull()
            report = snapshot?.let { PhotoExifAnalyzer.analyze(it) }
            if (report == null) {
                statusNotice = "Could not read EXIF metadata from that image."
            }
        }
    }

    val saveCleanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg"),
    ) { destUri ->
        val src = selectedUri
        if (destUri != null && src != null) {
            scope.launch {
                busy = true
                statusNotice = "Exporting clean copy…"
                val ok = withContext(Dispatchers.IO) {
                    var bmp: Bitmap? = null
                    var rotated: Bitmap? = null
                    try {
                        val orient = context.contentResolver.openInputStream(src)?.use { s ->
                            ExifInterface(s).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                        } ?: ExifInterface.ORIENTATION_NORMAL
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        context.contentResolver.openInputStream(src)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                        var sample = 1
                        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                        while (maxSide / sample > 2048) sample *= 2
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                        bmp = context.contentResolver.openInputStream(src)?.use { BitmapFactory.decodeStream(it, null, opts) }
                            ?: return@withContext false
                        val deg = when (orient) {
                            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                            else -> 0f
                        }
                        val outBmp = if (deg != 0f) {
                            val m = Matrix().apply { postRotate(deg) }
                            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also { rotated = it }
                        } else {
                            bmp
                        }
                        context.contentResolver.openOutputStream(destUri)?.use { out ->
                            outBmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                        } ?: false
                    } catch (_: Throwable) {
                        false
                    } finally {
                        rotated?.takeIf { it !== bmp }?.recycle()
                        bmp?.recycle()
                    }
                }
                busy = false
                statusNotice = if (ok) {
                    "Clean copy saved with all GPS and EXIF tags stripped."
                } else {
                    "Could not export the clean image."
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Photo GPS X-Ray", onClose = onClose)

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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Inspect hidden GPS & camera tags", color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Pick any photo using Android Photo Picker (zero storage permissions needed) to inspect embedded GPS coordinates, timestamps, and camera model — then export a clean stripped copy in one tap.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Button(
                    onClick = {
                        pickPhotoLauncher.launch(arrayOf("image/*"))
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                ) {
                    Text(if (selectedUri == null) "Pick a photo to inspect" else "Pick another photo", fontWeight = FontWeight.SemiBold)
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

            report?.let { r ->
                val accent = when (r.exposure) {
                    MetadataExposure.HIGH -> ToolsPalette.RiskCoral
                    MetadataExposure.MEDIUM -> ToolsPalette.Amber
                    MetadataExposure.LOW -> ToolsPalette.ProtectedEmerald
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(r.exposure.label, color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(r.headline, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)

                    if (r.fields.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        r.fields.forEach { (k, v) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(k, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                                Text(v, color = SolWhaleColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { saveCleanLauncher.launch("solwhale-clean-photo.jpg") },
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Strip Metadata & Export Clean Copy", color = SolWhaleColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
