package com.solwhalelabs.app.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

data class CommunityProfile(
    val profileSetupComplete: Boolean = false,
    val communityHandle: String = "",
    val avatarColorHex: String = DEFAULT_AVATAR_HEX,
    val bio: String = "",
    val avatarPhotoPath: String = "",
) {
    companion object {
        const val DEFAULT_AVATAR_HEX = "#22D3EE"
        val ACCENT_PALETTE: List<Pair<String, String>> = listOf(
            "#22D3EE" to "Cyan",
            "#38BDF8" to "Blue",
            "#6366F1" to "Indigo",
            "#34D399" to "Emerald",
            "#94A3B8" to "Obsidian",
        )
    }
}

object CommunityProfileValidator {
    private val HANDLE_REGEX = Regex("^[a-zA-Z0-9_]{3,20}$")
    const val MAX_BIO_LENGTH = 80

    fun normalizeHandle(raw: String): String =
        raw.trim().removePrefix("u/").removePrefix("@").replace(" ", "_")

    fun validateHandle(raw: String): String? {
        val clean = normalizeHandle(raw)
        if (clean.length < 3) return "Use at least 3 characters"
        if (clean.length > 20) return "Max 20 characters"
        if (!HANDLE_REGEX.matches(clean)) return "Letters, numbers, underscores only"
        return null
    }

    fun normalizeBio(raw: String): String = raw.trim().take(MAX_BIO_LENGTH)
}

/** Zero-knowledge on-device profile preferences for c/SolWhale. */
class CommunityProfileStore(context: Context) {
    private val appCtx = context.applicationContext
    private val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): CommunityProfile = CommunityProfile(
        profileSetupComplete = prefs.getBoolean(KEY_COMPLETE, false),
        communityHandle = prefs.getString(KEY_HANDLE, "").orEmpty(),
        avatarColorHex = prefs.getString(KEY_AVATAR_HEX, CommunityProfile.DEFAULT_AVATAR_HEX)
            ?: CommunityProfile.DEFAULT_AVATAR_HEX,
        bio = prefs.getString(KEY_BIO, "").orEmpty(),
        avatarPhotoPath = prefs.getString(KEY_AVATAR_PHOTO, "").orEmpty(),
    )

    fun save(
        handle: String,
        avatarColorHex: String,
        bio: String,
        avatarPhotoPath: String = load().avatarPhotoPath,
    ): CommunityProfile {
        val cleanHandle = CommunityProfileValidator.normalizeHandle(handle)
        val cleanBio = CommunityProfileValidator.normalizeBio(bio)
        val hex = if (CommunityProfile.ACCENT_PALETTE.any { it.first.equals(avatarColorHex, ignoreCase = true) }) {
            avatarColorHex
        } else {
            CommunityProfile.DEFAULT_AVATAR_HEX
        }
        prefs.edit()
            .putBoolean(KEY_COMPLETE, true)
            .putString(KEY_HANDLE, cleanHandle)
            .putString(KEY_AVATAR_HEX, hex)
            .putString(KEY_BIO, cleanBio)
            .putString(KEY_AVATAR_PHOTO, avatarPhotoPath.trim())
            .apply()
        return load()
    }

    fun clear() {
        runCatching { File(appCtx.filesDir, AVATAR_FILE_NAME).delete() }
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "solwhale_community_profile"
        private const val KEY_COMPLETE = "profile_setup_complete"
        private const val KEY_HANDLE = "community_handle"
        private const val KEY_AVATAR_HEX = "avatar_color_hex"
        private const val KEY_BIO = "bio"
        private const val KEY_AVATAR_PHOTO = "avatar_photo_path"
        private const val AVATAR_FILE_NAME = "profile_avatar.jpg"
        private const val AVATAR_SIZE_PX = 256

        fun saveAvatarPhoto(context: Context, sourceUri: Uri): String? = runCatching {
            val appCtx = context.applicationContext
            val rawBitmap = appCtx.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null
            val minSide = minOf(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
            val xOff = ((rawBitmap.width - minSide) / 2).coerceAtLeast(0)
            val yOff = ((rawBitmap.height - minSide) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(rawBitmap, xOff, yOff, minSide, minSide)
            val scaled = Bitmap.createScaledBitmap(cropped, AVATAR_SIZE_PX, AVATAR_SIZE_PX, true)
            val outFile = File(appCtx.filesDir, AVATAR_FILE_NAME)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                fos.flush()
            }
            if (cropped !== rawBitmap) cropped.recycle()
            if (scaled !== cropped) scaled.recycle()
            rawBitmap.recycle()
            outFile.absolutePath
        }.getOrNull()
    }
}
