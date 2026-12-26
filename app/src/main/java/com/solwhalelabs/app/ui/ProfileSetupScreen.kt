package com.solwhalelabs.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.settings.CommunityProfile
import com.solwhalelabs.app.settings.CommunityProfileStore
import com.solwhalelabs.app.settings.CommunityProfileValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

fun parseProfileAccentColor(hex: String): Color = when (hex.uppercase()) {
    "#22D3EE" -> Color(0xFF22D3EE)
    "#38BDF8" -> Color(0xFF38BDF8)
    "#6366F1" -> Color(0xFF6366F1)
    "#34D399" -> Color(0xFF34D399)
    "#94A3B8" -> Color(0xFF94A3B8)
    else -> SolWhaleColors.HudCyan
}

@Composable
fun ProfileSetupScreen(
    initialProfile: CommunityProfile,
    suggestedHandle: String,
    isEditing: Boolean,
    onSave: (handle: String, avatarColorHex: String, bio: String, avatarPhotoPath: String) -> Unit,
    onClose: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var handle by remember(initialProfile) {
        mutableStateOf(
            initialProfile.communityHandle.ifBlank {
                CommunityProfileValidator.normalizeHandle(suggestedHandle).take(20)
            },
        )
    }
    var selectedHex by remember(initialProfile) {
        mutableStateOf(initialProfile.avatarColorHex.ifBlank { CommunityProfile.DEFAULT_AVATAR_HEX })
    }
    var bio by remember(initialProfile) { mutableStateOf(initialProfile.bio) }
    var photoPath by remember(initialProfile) { mutableStateOf(initialProfile.avatarPhotoPath) }
    var avatarBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(photoPath) {
        avatarBitmap = if (photoPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(photoPath)
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                }.getOrNull()
            }
        } else {
            null
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                CommunityProfileStore.saveAvatarPhoto(context, uri)
            }
            if (savedPath != null) {
                photoPath = savedPath
                avatarBitmap = withContext(Dispatchers.IO) {
                    runCatching { BitmapFactory.decodeFile(savedPath) }.getOrNull()
                }
            }
        }
    }

    val cleanHandle = CommunityProfileValidator.normalizeHandle(handle)
    val handleError = if (handle.isNotEmpty()) CommunityProfileValidator.validateHandle(handle) else null
    val canSubmit = CommunityProfileValidator.validateHandle(handle) == null
    val accent = parseProfileAccentColor(selectedHex)
    val initials = cleanHandle.take(2).uppercase().ifEmpty { "SW" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isEditing && onClose != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SolWhaleColors.GlassCardAlt)
                        .border(1.dp, SolWhaleColors.GroupBorder, CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(Glyph.BACK, SolWhaleColors.TextPrimary, size = 18.dp, strokeWidth = 1.9.dp)
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Edit Profile",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(24.dp))
        } else {
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Set up your profile",
                color = SolWhaleColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Choose your photo & handle",
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(24.dp))
        }

        // Interactive circular avatar with Profile Photo picker + edit badge
        Box(
            modifier = Modifier
                .size(92.dp)
                .clickable {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f))
                    .border(2.dp, accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = avatarBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Profile photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = initials,
                        color = accent,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(SolWhaleColors.HudCyan)
                    .border(2.dp, SolWhaleColors.Canvas, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(Glyph.MEDIA, SolWhaleColors.Canvas, size = 14.dp, strokeWidth = 2.1.dp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (avatarBitmap != null) "Change photo" else "Add photo",
                color = SolWhaleColors.HudCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
            )
            if (avatarBitmap != null) {
                Text(
                    text = "Remove",
                    color = SolWhaleColors.TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        photoPath = ""
                        avatarBitmap = null
                    },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "u/" + cleanHandle.ifEmpty { "handle" },
            color = SolWhaleColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )

        Spacer(Modifier.height(18.dp))

        // 5 accent color circles
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CommunityProfile.ACCENT_PALETTE.forEach { (hex, _) ->
                val dotColor = parseProfileAccentColor(hex)
                val selected = selectedHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(dotColor.copy(alpha = 0.25f))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) dotColor else dotColor.copy(alpha = 0.5f),
                            shape = CircleShape,
                        )
                        .clickable { selectedHex = hex },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            LineIcon(Glyph.CHECK, SolWhaleColors.Canvas, size = 11.dp, strokeWidth = 2.4.dp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        OutlinedTextField(
            value = handle,
            onValueChange = { handle = it.take(20) },
            label = { Text("Handle", color = SolWhaleColors.TextMuted) },
            prefix = { Text("u/", color = SolWhaleColors.HudCyan, fontWeight = FontWeight.SemiBold) },
            singleLine = true,
            isError = handleError != null,
            supportingText = if (handleError != null) {
                { Text(handleError, color = ToolsPalette.RiskCoral, fontSize = 11.sp) }
            } else {
                null
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = SolWhaleColors.TextPrimary,
                unfocusedTextColor = SolWhaleColors.TextPrimary,
                focusedBorderColor = SolWhaleColors.HudCyan,
                unfocusedBorderColor = SolWhaleColors.GroupBorder,
                errorBorderColor = ToolsPalette.RiskCoral,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = bio,
            onValueChange = { bio = it.take(CommunityProfileValidator.MAX_BIO_LENGTH) },
            label = { Text("Bio (optional)", color = SolWhaleColors.TextMuted) },
            singleLine = true,
            supportingText = {
                Text(
                    text = bio.length.toString() + " / " + CommunityProfileValidator.MAX_BIO_LENGTH,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 11.sp,
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = SolWhaleColors.TextPrimary,
                unfocusedTextColor = SolWhaleColors.TextPrimary,
                focusedBorderColor = SolWhaleColors.HudCyan,
                unfocusedBorderColor = SolWhaleColors.GroupBorder,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(22.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (canSubmit) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.ActionSlate)
                .clickable(enabled = canSubmit) {
                    onSave(cleanHandle, selectedHex, bio, photoPath)
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isEditing) "Save" else "Continue",
                color = if (canSubmit) Color.White else SolWhaleColors.TextMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
