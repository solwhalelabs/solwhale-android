package com.solwhalelabs.app.ui.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.deaddrop.DeadDropCrypto
import com.solwhalelabs.app.tools.deaddrop.DeadDropNote
import com.solwhalelabs.app.tools.deaddrop.DeadDropStore
import com.solwhalelabs.app.tools.deaddrop.PngStegoEngine
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette
import java.util.UUID

@Composable
fun SecretDeadDropScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    SecureScreenEffect()
    val store = remember(context) { DeadDropStore(context) }
    var tab by remember { mutableIntStateOf(0) } // 0 = Notes, 1 = Image PNG
    var notes by remember { mutableStateOf(store.loadAll()) }

    // Notes tab state
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var notePass by remember { mutableStateOf("") }
    var envelopeIn by remember { mutableStateOf("") }
    var unlockPass by remember { mutableStateOf("") }
    var unlockedText by remember { mutableStateOf<String?>(null) }
    var noteStatus by remember { mutableStateOf<String?>(null) }
    var noteError by remember { mutableStateOf<String?>(null) }

    // Image steganography tab state
    var carrierUri by remember { mutableStateOf<Uri?>(null) }
    var stegoSecret by remember { mutableStateOf("") }
    var stegoPass by remember { mutableStateOf("") }
    var pendingStegoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var unpackedMessage by remember { mutableStateOf<String?>(null) }
    var stegoStatus by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var stegoBusy by remember { mutableStateOf(false) }
    var stegoError by remember { mutableStateOf<String?>(null) }

    val pickCarrierLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            carrierUri = uri
            stegoStatus = "Image selected. Ready to hide or extract an encrypted note."
            stegoError = null
        }
    }

    val savePngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png"),
    ) { destUri ->
        val bmp = pendingStegoBitmap
        if (destUri != null && bmp != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: false
            }.getOrDefault(false)
            pendingStegoBitmap?.recycle()
        pendingStegoBitmap = null
            stegoStatus = if (ok) "Lossless PNG saved with hidden encrypted note." else "Could not write the PNG file."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Secret Dead-Drop", onClose = onClose)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Encrypted Notes", "Image Dead-Drop").forEachIndexed { idx, label ->
                    val active = tab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) ToolsPalette.PrimaryBlue else Color(0xFF1B1D23))
                            .border(1.dp, if (active) ToolsPalette.PrimaryBlue else Color(0xFF2A2E3B), RoundedCornerShape(10.dp))
                            .clickable { tab = idx }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            if (tab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Lock a note with a passphrase", color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Encrypted 100% offline on this device. Copy the locked envelope to share offline or keep it in your local locker.", color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                    OutlinedTextField(value = noteTitle, onValueChange = { noteTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = DarkFieldColors())
                    OutlinedTextField(value = noteBody, onValueChange = { noteBody = it }, label = { Text("Secret note") }, modifier = Modifier.fillMaxWidth(), minLines = 2, colors = DarkFieldColors())
                    OutlinedTextField(value = notePass, onValueChange = { notePass = it }, label = { Text("Passphrase") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), colors = DarkFieldColors())
                    if (noteError != null) Text(noteError!!, color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                    if (noteStatus != null) Text(noteStatus!!, color = ToolsPalette.ProtectedEmerald, fontSize = 12.sp)
                    Button(
                        onClick = {
                            if (!hasShieldAccess) { onRequireShield("Secret Dead-Drop"); return@Button }
                            if (noteBody.isBlank() || notePass.length < 4) {
                                noteError = "Enter a secret note and a passphrase (at least 4 characters)."
                                return@Button
                            }
                            val env = DeadDropCrypto.encryptEnvelope(noteBody, notePass)
                            notes = store.add(DeadDropNote(UUID.randomUUID().toString(), noteTitle.ifBlank { "Locked Note" }, env))
                            noteTitle = ""; noteBody = ""; notePass = ""; noteError = null
                            noteStatus = "Note encrypted and saved on this device."
                        },
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                    ) {
                        Text("Encrypt & save note", fontWeight = FontWeight.SemiBold)
                    }
                }

                // Decrypt envelope box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Unlock a Dead-Drop envelope", color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = envelopeIn, onValueChange = { envelopeIn = it; unlockedText = null }, label = { Text("Locked envelope") }, placeholder = { Text("SWDD1:...") }, modifier = Modifier.fillMaxWidth(), minLines = 2, colors = DarkFieldColors())
                    OutlinedTextField(value = unlockPass, onValueChange = { unlockPass = it }, label = { Text("Passphrase") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), colors = DarkFieldColors())
                    OutlinedButton(
                        onClick = {
                            val dec = DeadDropCrypto.decryptEnvelope(envelopeIn, unlockPass)
                            unlockedText = dec ?: "Wrong passphrase or damaged envelope."
                        },
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Unlock note", color = SolWhaleColors.TextPrimary)
                    }
                    if (unlockedText != null) {
                        Text(unlockedText!!, color = ToolsPalette.ProtectedEmerald, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    }
                }

                notes.forEach { n ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(n.title, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(n.envelope.take(44) + "…", color = SolWhaleColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { onCopyText(n.envelope); noteStatus = "Copied locked envelope." }) { Text("Copy envelope", color = ToolsPalette.Blue, fontSize = 12.sp) }
                            TextButton(onClick = { envelopeIn = n.envelope }) { Text("Load to unlock", color = ToolsPalette.ProtectedEmerald, fontSize = 12.sp) }
                            TextButton(onClick = { notes = store.delete(n.id) }) { Text("Delete", color = ToolsPalette.RiskCoral, fontSize = 12.sp) }
                        }
                    }
                }
            } else {
                // Image PNG Dead-Drop tab
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Hide or extract a note inside a PNG", color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Uses Android Photo Picker with zero storage permissions. Exports a lossless PNG so hidden encrypted data stays intact.", color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                    OutlinedButton(
                        onClick = {
                            pickCarrierLauncher.launch(arrayOf("image/*"))
                        },
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(if (carrierUri == null) "Pick image from gallery" else "Change selected image", color = SolWhaleColors.TextPrimary)
                    }
                    OutlinedTextField(value = stegoSecret, onValueChange = { stegoSecret = it }, label = { Text("Secret message (for hiding)") }, modifier = Modifier.fillMaxWidth(), minLines = 2, colors = DarkFieldColors())
                    OutlinedTextField(value = stegoPass, onValueChange = { stegoPass = it }, label = { Text("Passphrase") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), colors = DarkFieldColors())
                    if (stegoError != null) Text(stegoError!!, color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                    if (stegoStatus != null) Text(stegoStatus!!, color = ToolsPalette.ProtectedEmerald, fontSize = 12.sp)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (!hasShieldAccess) { onRequireShield("Secret Dead-Drop"); return@Button }
                                val uri = carrierUri
                                if (uri == null || stegoSecret.isBlank() || stegoPass.length < 4) {
                                    stegoError = "Pick an image, enter a message, and use a passphrase (4+ chars)."
                                    return@Button
                                }
                                if (stegoBusy) return@Button
                                scope.launch {
                                    stegoBusy = true
                                    stegoError = null
                                    val resultBmp = withContext(Dispatchers.Default) {
                                        var bmp: Bitmap? = null
                                        try {
                                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                                            var sample = 1
                                            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                                            while (maxSide / sample > 2048) sample *= 2
                                            val opts = BitmapFactory.Options().apply {
                                                inSampleSize = sample
                                                inPreferredConfig = Bitmap.Config.ARGB_8888
                                            }
                                            bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                                                ?: return@withContext null
                                            val w = bmp.width
                                            val h = bmp.height
                                            val pixels = IntArray(w * h)
                                            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
                                            bmp.recycle()
                                            bmp = null
                                            val enc = DeadDropCrypto.encryptBytes(stegoSecret.toByteArray(Charsets.UTF_8), stegoPass)
                                            val embedded = PngStegoEngine.embed(pixels, enc) ?: return@withContext null
                                            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                                                setPixels(embedded, 0, w, 0, 0, w, h)
                                            }
                                        } catch (_: Throwable) {
                                            bmp?.recycle()
                                            null
                                        }
                                    }
                                    stegoBusy = false
                                    if (resultBmp == null) {
                                        stegoError = "Could not hide note in that image. Try a standard PNG or JPEG photo."
                                    } else {
                                        pendingStegoBitmap = resultBmp
                                        savePngLauncher.launch("solwhale-deaddrop.png")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                        ) {
                            Text("Hide & export PNG", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = {
                                if (!hasShieldAccess) { onRequireShield("Secret Dead-Drop"); return@OutlinedButton }
                                val uri = carrierUri
                                if (uri == null || stegoPass.isEmpty()) {
                                    stegoError = "Pick a PNG image and enter its passphrase."
                                    return@OutlinedButton
                                }
                                if (stegoBusy) return@OutlinedButton
                                scope.launch {
                                    stegoBusy = true
                                    stegoError = null
                                    val plain = withContext(Dispatchers.Default) {
                                        var bmp: Bitmap? = null
                                        try {
                                            val opts = BitmapFactory.Options().apply {
                                                inPreferredConfig = Bitmap.Config.ARGB_8888
                                                inScaled = false
                                                inPremultiplied = false
                                            }
                                            bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                                                ?: return@withContext null
                                            val pixels = IntArray(bmp.width * bmp.height)
                                            bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                                            bmp.recycle()
                                            bmp = null
                                            val extracted = PngStegoEngine.extract(pixels)
                                            extracted?.let { DeadDropCrypto.decryptBytes(it, stegoPass)?.toString(Charsets.UTF_8) }
                                        } catch (_: Throwable) {
                                            bmp?.recycle()
                                            null
                                        }
                                    }
                                    stegoBusy = false
                                    if (plain == null) {
                                        stegoError = "No hidden Dead-Drop found or wrong passphrase."
                                        unpackedMessage = null
                                    } else {
                                        stegoError = null
                                        stegoStatus = "Hidden note extracted on-device."
                                        unpackedMessage = plain
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Extract note", color = SolWhaleColors.TextPrimary, fontSize = 12.sp)
                        }
                    }

                    if (unpackedMessage != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0E1015))
                                .border(1.dp, ToolsPalette.ProtectedEmerald.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                        ) {
                            Text("Extracted message:", color = ToolsPalette.ProtectedEmerald, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(unpackedMessage!!, color = SolWhaleColors.TextPrimary, fontSize = 13.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
