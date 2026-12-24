package com.solwhalelabs.app.tools.exif

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class ExifMetadataSummary(
    val hasGps: Boolean,
    val gpsDisplay: String?,
    val cameraMake: String?,
    val cameraModel: String?,
    val dateTaken: String?,
    val software: String?,
    val orientation: Int,
    val width: Int,
    val height: Int,
    val tags: List<Pair<String, String>>,
) {
    val tagCount: Int get() = tags.size
    val hasIdentifyingMetadata: Boolean
        get() = hasGps || cameraMake != null || cameraModel != null || dateTaken != null || software != null || tags.isNotEmpty()
}

data class CleanPhotoResult(
    val file: File,
    val shareUri: Uri,
    val sizeBytes: Long,
    val removedTagCount: Int,
    val remainingTagsAfterStrip: Int,
)

/**
 * 100% on-device EXIF metadata reader & pixel re-encoder.
 * Uses Android's Photo Picker (zero storage permissions) and FileProvider cache for sharing.
 */
object ExifStripperEngine {

    fun formatGps(lat: Double, lon: Double): String {
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "E" else "W"
        return String.format(
            Locale.UK,
            "%.5f° %s, %.5f° %s",
            kotlin.math.abs(lat), latDir,
            kotlin.math.abs(lon), lonDir,
        )
    }

    fun buildSummaryFromMap(
        rawTags: Map<String, String?>,
        latLong: DoubleArray? = null,
        orientation: Int = ExifInterface.ORIENTATION_NORMAL,
        width: Int = 0,
        height: Int = 0,
    ): ExifMetadataSummary {
        val clean = linkedMapOf<String, String>()
        val hasGps = latLong != null && latLong.size == 2 &&
            latLong[0].isFinite() && latLong[1].isFinite()
        val gpsDisplay = if (hasGps) formatGps(latLong!![0], latLong[1]) else null
        if (gpsDisplay != null) clean["GPS Location"] = gpsDisplay

        val make = rawTags["Make"]?.trim()?.takeIf { it.isNotEmpty() }
        val model = rawTags["Model"]?.trim()?.takeIf { it.isNotEmpty() }
        val dateTaken = (rawTags["DateTimeOriginal"] ?: rawTags["DateTime"])?.trim()?.takeIf { it.isNotEmpty() }
        val software = rawTags["Software"]?.trim()?.takeIf { it.isNotEmpty() }
        val lens = rawTags["LensModel"]?.trim()?.takeIf { it.isNotEmpty() }
        val artist = rawTags["Artist"]?.trim()?.takeIf { it.isNotEmpty() }
        val comment = rawTags["UserComment"]?.trim()?.takeIf { it.isNotEmpty() }

        if (make != null) clean["Camera Make"] = make
        if (model != null) clean["Camera Model"] = model
        if (lens != null) clean["Lens"] = lens
        if (dateTaken != null) clean["Date Taken"] = dateTaken
        if (software != null) clean["Software"] = software
        if (artist != null) clean["Author / Artist"] = artist
        if (comment != null) clean["Comment"] = comment
        if (orientation != ExifInterface.ORIENTATION_NORMAL && orientation != ExifInterface.ORIENTATION_UNDEFINED) {
            clean["Orientation Tag"] = orientationLabel(orientation)
        }

        return ExifMetadataSummary(
            hasGps = hasGps,
            gpsDisplay = gpsDisplay,
            cameraMake = make,
            cameraModel = model,
            dateTaken = dateTaken,
            software = software,
            orientation = orientation,
            width = width,
            height = height,
            tags = clean.entries.map { it.key to it.value },
        )
    }

    fun orientationLabel(orientation: Int): String = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> "Rotate 90°"
        ExifInterface.ORIENTATION_ROTATE_180 -> "Rotate 180°"
        ExifInterface.ORIENTATION_ROTATE_270 -> "Rotate 270°"
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> "Flip Horizontal"
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> "Flip Vertical"
        else -> "Normal"
    }

    fun rotationDegreesForOrientation(orientation: Int): Float = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }

    fun buildCleanFilename(timestampMs: Long): String = "solwhale_clean_${timestampMs}.jpg"

    suspend fun readExifMetadata(context: Context, uri: Uri): ExifMetadataSummary = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            val rawTags = mapOf(
                "Make" to exif.getAttribute(ExifInterface.TAG_MAKE),
                "Model" to exif.getAttribute(ExifInterface.TAG_MODEL),
                "LensModel" to exif.getAttribute(ExifInterface.TAG_LENS_MODEL),
                "DateTimeOriginal" to exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                "DateTime" to exif.getAttribute(ExifInterface.TAG_DATETIME),
                "Software" to exif.getAttribute(ExifInterface.TAG_SOFTWARE),
                "Artist" to exif.getAttribute(ExifInterface.TAG_ARTIST),
                "UserComment" to exif.getAttribute(ExifInterface.TAG_USER_COMMENT),
            )
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
            val width = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
            val height = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
            buildSummaryFromMap(
                rawTags = rawTags,
                latLong = exif.latLong,
                orientation = orientation,
                width = width,
                height = height,
            )
        } ?: buildSummaryFromMap(emptyMap())
    }

    suspend fun stripMetadataToCache(
        context: Context,
        uri: Uri,
        beforeSummary: ExifMetadataSummary,
    ): CleanPhotoResult = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide / sample > 4096) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Could not decode image pixels.")

        val degrees = rotationDegreesForOrientation(beforeSummary.orientation)
        val cleanBitmap = if (degrees != 0f) {
            val matrix = Matrix().apply { postRotate(degrees) }
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true).also {
                if (it !== rawBitmap) rawBitmap.recycle()
            }
        } else {
            rawBitmap
        }

        val dir = File(context.cacheDir, "clean_photos").apply { mkdirs() }
        dir.listFiles()?.forEach { old -> runCatching { old.delete() } }

        val outFile = File(dir, buildCleanFilename(System.currentTimeMillis()))
        FileOutputStream(outFile).use { fos ->
            cleanBitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos)
        }
        cleanBitmap.recycle()

        val afterExif = ExifInterface(outFile.absolutePath)
        val afterSummary = buildSummaryFromMap(
            rawTags = mapOf(
                "Make" to afterExif.getAttribute(ExifInterface.TAG_MAKE),
                "Model" to afterExif.getAttribute(ExifInterface.TAG_MODEL),
                "DateTimeOriginal" to afterExif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                "DateTime" to afterExif.getAttribute(ExifInterface.TAG_DATETIME),
                "Software" to afterExif.getAttribute(ExifInterface.TAG_SOFTWARE),
                "Artist" to afterExif.getAttribute(ExifInterface.TAG_ARTIST),
                "UserComment" to afterExif.getAttribute(ExifInterface.TAG_USER_COMMENT),
            ),
            latLong = afterExif.latLong,
        )

        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile,
        )

        CleanPhotoResult(
            file = outFile,
            shareUri = shareUri,
            sizeBytes = outFile.length(),
            removedTagCount = beforeSummary.tagCount,
            remainingTagsAfterStrip = afterSummary.tagCount,
        )
    }

    suspend fun saveCleanCopyToGallery(context: Context, file: File): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SolWhale")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val destUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext false
        try {
            resolver.openOutputStream(destUri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: return@withContext false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(destUri, values, null, null)
            true
        } catch (_: Throwable) {
            runCatching { resolver.delete(destUri, null, null) }
            false
        }
    }
}
