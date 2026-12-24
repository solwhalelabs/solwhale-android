package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.passgen.EntropyMath
import com.solwhalelabs.app.tools.passgen.PassphraseGenerator
import com.solwhalelabs.app.tools.passgen.PassphraseOptions
import com.solwhalelabs.app.tools.passgen.Separator
import com.solwhalelabs.app.tools.passgen.PasswordGenerator
import com.solwhalelabs.app.tools.passgen.PasswordOptions
import com.solwhalelabs.app.tools.passgen.TokenGenerator
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.solwhalelabs.app.tools.passgen.PasswordVaultStore
import com.solwhalelabs.app.vault.PinHasher
import com.solwhalelabs.app.vault.VaultLockManager
import com.solwhalelabs.app.vault.VaultUnlockMode
import com.solwhalelabs.app.tools.passgen.TokenKind
import com.solwhalelabs.app.tools.passgen.VaultPasswordEntry
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import java.util.UUID
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.delay

@Composable
fun PassGenToolScreen(
    words: List<String>,
    onCopySensitive: (String) -> Unit,
    onWipeClipboard: (String) -> Unit,
    onSetScreenshotBlock: (Boolean) -> Unit,
    onClose: () -> Unit,
    initialTab: Int = 0,
    onShare: (String, String) -> Unit = { _, _ -> },
) {
    var hubTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    val pwGen = remember { PasswordGenerator() }
    val tokGen = remember { TokenGenerator() }
    val safeWords = remember(words) {
        if (words.size >= PassphraseGenerator.MIN_WORDLIST_SIZE) words
        else (0 until PassphraseGenerator.MIN_WORDLIST_SIZE).map { "word$it" }
    }
    val phraseGen = remember(safeWords) { PassphraseGenerator(safeWords) }
    var mode by remember { mutableIntStateOf(0) } // 0 = Password, 1 = Passphrase, 2 = Token

    // Password state
    var pwLength by remember { mutableIntStateOf(20) }
    var pwUpper by remember { mutableStateOf(true) }
    var pwLower by remember { mutableStateOf(true) }
    var pwDigits by remember { mutableStateOf(true) }
    var pwSymbols by remember { mutableStateOf(true) }
    var pwNoAmbiguous by remember { mutableStateOf(false) }

    // Passphrase state
    var phraseWords by remember { mutableIntStateOf(5) }
    var phraseSep by remember { mutableStateOf(Separator.HYPHEN) }
    var phraseCap by remember { mutableStateOf(true) }
    var phraseNum by remember { mutableStateOf(false) }

    // Token state
    var tokenKind by remember { mutableStateOf(TokenKind.HEX_256) }
    var pinDigits by remember { mutableIntStateOf(6) }

    // Security & clipboard state
    var screenshotBlock by remember { mutableStateOf(true) }
    var lastCopied by remember { mutableStateOf<String?>(null) }
    var wipeCountdown by remember { mutableIntStateOf(0) }

    DisposableEffect(screenshotBlock) {
        onSetScreenshotBlock(screenshotBlock)
        onDispose { onSetScreenshotBlock(false) }
    }

    fun generateCurrent(): Pair<String, Double> = when (mode) {
        0 -> {
            val opts = PasswordOptions(
                length = pwLength,
                uppercase = pwUpper,
                lowercase = pwLower,
                digits = pwDigits,
                symbols = pwSymbols,
                excludeAmbiguous = pwNoAmbiguous,
            )
            pwGen.generate(opts) to PasswordGenerator.entropyBits(opts)
        }
        1 -> {
            val opts = PassphraseOptions(
                wordCount = phraseWords,
                separator = phraseSep,
                capitalise = phraseCap,
                appendDigit = phraseNum,
            )
            phraseGen.generate(opts) to phraseGen.entropyBits(opts)
        }
        else -> {
            tokGen.generate(tokenKind, pinDigits) to tokGen.entropyOf(tokenKind, pinDigits)
        }
    }

    var generatedPair by remember { mutableStateOf(generateCurrent()) }

    fun regenerate() {
        generatedPair = generateCurrent()
    }

    LaunchedEffect(
        mode, pwLength, pwUpper, pwLower, pwDigits, pwSymbols, pwNoAmbiguous,
        phraseWords, phraseSep, phraseCap, phraseNum, tokenKind, pinDigits,
    ) {
        regenerate()
    }

    LaunchedEffect(lastCopied, wipeCountdown) {
        if (lastCopied != null && wipeCountdown > 0) {
            delay(1000L)
            val next = wipeCountdown - 1
            wipeCountdown = next
            if (next == 0) {
                lastCopied?.let { onWipeClipboard(it) }
                lastCopied = null
            }
        }
    }

    val context = LocalContext.current
    val vaultStore = remember(context) { PasswordVaultStore(context) }
    var showSavePrompt by remember { mutableStateOf(false) }
    var saveSiteInput by remember { mutableStateOf("") }
    var saveUserInput by remember { mutableStateOf("") }
    var savedBanner by remember { mutableStateOf<String?>(null) }

    val (value, bits) = generatedPair
    val crackTime = EntropyMath.crackTime(bits)
    val strengthFraction = (bits / 100.0).coerceIn(0.15, 1.0).toFloat()
    val (strengthLabel, strengthTone, strengthColor) = when {
        bits >= 80.0 -> Triple("Very Strong", LiveCheckTone.OK, Color(0xFF3DD6C0))
        bits >= 55.0 -> Triple("Strong", LiveCheckTone.OK, Color(0xFF6EA8FF))
        else -> Triple("Medium", LiveCheckTone.CHECK, Color(0xFFF0B35A))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .imePadding(),
    ) {
        NativeToolTopBar(title = "SolWhale PassGen", onClose = onClose)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToolSegmentRow(
                labels = listOf("Generator", "Leak Check", "Vault · Shield"),
                selectedIndex = hubTab,
                onSelect = { hubTab = it },
            )
            if (hubTab == 2) {
                PassGenVaultPanel(
                    suggestedPassword = value,
                    onCopySensitive = { secret ->
                        onCopySensitive(secret)
                        lastCopied = secret
                        wipeCountdown = 30
                    },
                )
            } else if (hubTab == 1) {
                PasswordLeakContent(
                    onSetScreenshotBlock = onSetScreenshotBlock,
                    onShare = onShare,
                )
            } else {
            ToolSubtitle("Offline password generator with 1-tap encrypted vault save.")

            ToolSegmentRow(
                labels = listOf("Password", "Passphrase", "Token"),
                selectedIndex = mode,
                onSelect = { mode = it },
            )

            // NordPass / 1Password-style Hero Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SolWhaleColors.GroupSurface,
                border = BorderStroke(1.dp, SolWhaleColors.GroupBorder),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = EntropyMath.formatBits(bits) + " · " + crackTime,
                            color = SolWhaleColors.TextMuted,
                            fontSize = 12.sp,
                        )
                        LiveStatusPill(strengthLabel, strengthTone)
                    }
                    Text(
                        text = value,
                        color = SolWhaleColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = if (value.length > 32) 16.sp else 21.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    LinearProgressIndicator(
                        progress = { strengthFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = strengthColor,
                        trackColor = Color(0xFF232733),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ToolPillButton(
                            label = if (wipeCountdown > 0) "Copied (${wipeCountdown}s)" else "Copy",
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onCopySensitive(value)
                                lastCopied = value
                                wipeCountdown = 30
                            },
                        )
                        ToolPillButton(
                            label = "Regenerate",
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                regenerate()
                                savedBanner = null
                            },
                        )
                    }
                    ToolPillButton(
                        label = if (showSavePrompt) "Hide Vault fields" else "Save to Vault",
                        primary = !showSavePrompt,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showSavePrompt = !showSavePrompt
                            savedBanner = null
                        },
                    )
                    if (showSavePrompt) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF101218))
                                .border(1.dp, Color(0xFF242731), RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SolWhaleFilledInput(
                                value = saveSiteInput,
                                onValueChange = { saveSiteInput = it },
                                label = "Site or label (optional)",
                                placeholder = "Site or app name",
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
                                imeAction = androidx.compose.ui.text.input.ImeAction.Next,
                            )
                            SolWhaleFilledInput(
                                value = saveUserInput,
                                onValueChange = { saveUserInput = it },
                                label = "Username or email (optional)",
                                placeholder = "Email or username",
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Email,
                                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                            )
                            ToolPillButton(
                                label = "Save password to encrypted Vault",
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val entryLabel = saveSiteInput.trim().ifBlank { "Generated password" }
                                    vaultStore.upsert(
                                        VaultPasswordEntry(
                                            id = java.util.UUID.randomUUID().toString(),
                                            label = entryLabel,
                                            username = saveUserInput.trim(),
                                            password = value,
                                        ),
                                    )
                                    savedBanner = "Saved “$entryLabel” to encrypted Vault."
                                    saveSiteInput = ""
                                    saveUserInput = ""
                                    showSavePrompt = false
                                },
                            )
                        }
                    }
                    if (savedBanner != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF102A22))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(savedBanner!!, color = Color(0xFF3DD6C0), fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(
                                "Open Vault",
                                color = Color(0xFFF5F7FA),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { hubTab = 2 },
                            )
                        }
                    }
                    if (wipeCountdown > 0 && lastCopied != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Clipboard auto-wipes in ${wipeCountdown}s",
                                color = SolWhaleColors.TextMuted,
                                fontSize = 12.sp,
                            )
                            Text(
                                text = "Wipe now",
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    lastCopied?.let { onWipeClipboard(it) }
                                    lastCopied = null
                                    wipeCountdown = 0
                                },
                            )
                        }
                    }
                }
            }

            // Mode-specific controls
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
                    when (mode) {
                        0 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Length", color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                                Text("$pwLength chars", color = SolWhaleColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Slider(
                                value = pwLength.toFloat(),
                                onValueChange = { pwLength = it.toInt().coerceIn(8, 128) },
                                valueRange = 8f..128f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SolWhaleColors.TextPrimary,
                                    activeTrackColor = SolWhaleColors.TextPrimary,
                                    inactiveTrackColor = SolWhaleColors.HairlineStrong,
                                ),
                            )
                            PassGenToggleRow("Uppercase (A-Z)", pwUpper) {
                                if (it || pwLower || pwDigits || pwSymbols) pwUpper = it
                            }
                            PassGenToggleRow("Lowercase (a-z)", pwLower) {
                                if (it || pwUpper || pwDigits || pwSymbols) pwLower = it
                            }
                            PassGenToggleRow("Digits (0-9)", pwDigits) {
                                if (it || pwUpper || pwLower || pwSymbols) pwDigits = it
                            }
                            PassGenToggleRow("Symbols (!@#$%)", pwSymbols) {
                                if (it || pwUpper || pwLower || pwDigits) pwSymbols = it
                            }
                            PassGenToggleRow("Exclude ambiguous (0 O 1 l I)", pwNoAmbiguous) { pwNoAmbiguous = it }
                        }
                        1 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Words (${words.size.coerceAtLeast(2048)}-word offline list)", color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                                Text("$phraseWords words", color = SolWhaleColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Slider(
                                value = phraseWords.toFloat(),
                                onValueChange = { phraseWords = it.toInt().coerceIn(3, 10) },
                                valueRange = 3f..10f,
                                steps = 6,
                                colors = SliderDefaults.colors(
                                    thumbColor = SolWhaleColors.TextPrimary,
                                    activeTrackColor = SolWhaleColors.TextPrimary,
                                    inactiveTrackColor = SolWhaleColors.HairlineStrong,
                                ),
                            )
                            Text("Separator", color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Separator.entries.forEach { sep -> val label = sep.label;
                                    val sel = phraseSep == sep
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (sel) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.Canvas)
                                            .border(1.dp, if (sel) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.HairlineStrong, RoundedCornerShape(10.dp))
                                            .clickable { phraseSep = sep }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (sel) SolWhaleColors.ButtonPrimaryFg else SolWhaleColors.TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            PassGenToggleRow("Capitalise words", phraseCap) { phraseCap = it }
                            PassGenToggleRow("Append number", phraseNum) { phraseNum = it }
                        }
                        else -> {
                            Text("Token format", color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TokenKind.entries.forEach { kind ->
                                    val sel = tokenKind == kind
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (sel) SolWhaleColors.SurfaceElevated else SolWhaleColors.Canvas)
                                            .border(1.dp, if (sel) SolWhaleColors.TextPrimary else SolWhaleColors.Hairline, RoundedCornerShape(12.dp))
                                            .clickable { tokenKind = kind }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(kind.label, color = SolWhaleColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text(if (sel) "Selected" else "", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                                    }
                                }
                            }
                            if (tokenKind == TokenKind.PIN) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("PIN digits", color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                                    Text("$pinDigits digits", color = SolWhaleColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Slider(
                                    value = pinDigits.toFloat(),
                                    onValueChange = { pinDigits = TokenGenerator.clampPinLength(if (it < 5f) 4 else if (it < 7f) 6 else 8) },
                                    valueRange = 4f..8f,
                                    steps = 1,
                                    colors = SliderDefaults.colors(
                                        thumbColor = SolWhaleColors.TextPrimary,
                                        activeTrackColor = SolWhaleColors.TextPrimary,
                                        inactiveTrackColor = SolWhaleColors.HairlineStrong,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Screen-capture protection toggle
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = SolWhaleColors.SurfaceLow,
                border = BorderStroke(1.dp, SolWhaleColors.Hairline),
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    PassGenToggleRow("Block screenshots on this screen", screenshotBlock) { screenshotBlock = it }
                }
            }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PassGenToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = SolWhaleColors.TextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SolWhaleColors.ButtonPrimaryFg,
                checkedTrackColor = SolWhaleColors.ButtonPrimaryBg,
                uncheckedThumbColor = SolWhaleColors.TextMuted,
                uncheckedTrackColor = SolWhaleColors.Canvas,
                uncheckedBorderColor = SolWhaleColors.HairlineStrong,
            ),
        )
    }
}

@Composable
private fun PassGenVaultPanel(
    suggestedPassword: String,
    onCopySensitive: (String) -> Unit,
) {
    val context = LocalContext.current
    val realStore = remember(context) { PasswordVaultStore(context) }
    val decoyStore = remember(context) { PasswordVaultStore.decoy(context) }
    val lockManager = remember(context) { VaultLockManager(context) }
    var unlockMode by remember { mutableStateOf<VaultUnlockMode?>(null) }
    val store = if (unlockMode == VaultUnlockMode.DECOY) decoyStore else realStore
    var entries by remember(unlockMode) {
        mutableStateOf(
            when (unlockMode) {
                VaultUnlockMode.REAL -> realStore.loadAll()
                VaultUnlockMode.DECOY -> decoyStore.seedIfEmpty(PasswordVaultStore.defaultDecoyEntries())
                null -> emptyList()
            },
        )
    }
    var query by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var label by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var revealedIds by remember { mutableStateOf(emptySet<String>()) }
    var hasDuressPin by remember { mutableStateOf(lockManager.hasDuressPin()) }
    var duressInput by remember { mutableStateOf("") }
    var duressConfirm by remember { mutableStateOf("") }
    var duressMessage by remember { mutableStateOf<String?>(null) }
    var duressError by remember { mutableStateOf<String?>(null) }

    if (unlockMode == null) {
        VaultUnlockGate(
            title = "Unlock PassGen Vault",
            subtitle = "Your passwords stay encrypted on this device",
            onUnlocked = {},
            onUnlockedMode = { mode ->
                unlockMode = mode
                entries = if (mode == VaultUnlockMode.DECOY) {
                    decoyStore.seedIfEmpty(PasswordVaultStore.defaultDecoyEntries())
                } else {
                    realStore.loadAll()
                }
            },
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF141519))
                .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                .padding(12.dp),
        ) {
            Text("Encrypted on this device", color = SolWhaleColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("Unlocked with fingerprint or PIN · Never synced to servers", color = SolWhaleColors.TextMuted, fontSize = 11.sp)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search vault") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF3B82F6),
                unfocusedBorderColor = Color(0xFF262A35),
                focusedTextColor = SolWhaleColors.TextPrimary,
                unfocusedTextColor = SolWhaleColors.TextPrimary,
            ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF141519))
                .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(if (editingId == null) "Save new password" else "Edit saved entry", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Site or app") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF3B82F6), unfocusedBorderColor = Color(0xFF262A35), focusedTextColor = SolWhaleColors.TextPrimary, unfocusedTextColor = SolWhaleColors.TextPrimary))
            OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username or email") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF3B82F6), unfocusedBorderColor = Color(0xFF262A35), focusedTextColor = SolWhaleColors.TextPrimary, unfocusedTextColor = SolWhaleColors.TextPrimary))
            OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF3B82F6), unfocusedBorderColor = Color(0xFF262A35), focusedTextColor = SolWhaleColors.TextPrimary, unfocusedTextColor = SolWhaleColors.TextPrimary))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { password = suggestedPassword }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                    Text("Use generated", color = Color(0xFF60A5FA), fontSize = 12.sp)
                }
                Button(
                    onClick = {
                        if (label.isNotBlank() && password.isNotBlank()) {
                            entries = store.upsert(
                                VaultPasswordEntry(
                                    id = editingId ?: UUID.randomUUID().toString(),
                                    label = label.trim(),
                                    username = username.trim(),
                                    password = password,
                                ),
                            )
                            editingId = null; label = ""; username = ""; password = ""
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                ) {
                    Text(if (editingId == null) "Save" else "Update", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
        }
        val visible = remember(entries, query) {
            val q = query.trim().lowercase()
            if (q.isEmpty()) entries else entries.filter { it.label.lowercase().contains(q) || it.username.lowercase().contains(q) }
        }
        if (visible.isEmpty()) {
            Text("No saved passwords yet. Everything stays encrypted locally on this device.", color = SolWhaleColors.TextMuted, fontSize = 13.sp)
        } else {
            visible.forEach { entry ->
                val shown = entry.id in revealedIds
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(entry.label, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (entry.username.isNotBlank()) Text(entry.username, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                    Text(if (shown) entry.password else "••••••••••••", color = Color(0xFF60A5FA), fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { revealedIds = if (shown) revealedIds - entry.id else revealedIds + entry.id }) { Text(if (shown) "Hide" else "Reveal", color = SolWhaleColors.TextSecondary, fontSize = 12.sp) }
                        TextButton(onClick = { onCopySensitive(entry.password) }) { Text("Copy", color = Color(0xFF10B981), fontSize = 12.sp) }
                        TextButton(onClick = { editingId = entry.id; label = entry.label; username = entry.username; password = entry.password }) { Text("Edit", color = Color(0xFF60A5FA), fontSize = 12.sp) }
                        TextButton(onClick = { entries = store.delete(entry.id) }) { Text("Delete", color = Color(0xFFFF5C7A), fontSize = 12.sp) }
                    }
                }
            }
        }
        if (unlockMode == VaultUnlockMode.REAL) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF141519))
                    .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Decoy Vault (Duress PIN)", color = SolWhaleColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (hasDuressPin) "Active" else "Not set",
                        color = if (hasDuressPin) Color(0xFF10B981) else SolWhaleColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "Set a separate 6-digit PIN that opens a realistic decoy vault while keeping all real passwords hidden.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.sp,
                )
                OutlinedTextField(
                    value = duressInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { duressInput = it; duressError = null; duressMessage = null } },
                    label = { Text(if (hasDuressPin) "New 6-digit Duress PIN" else "Set 6-digit Duress PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF3B82F6),
                        unfocusedBorderColor = Color(0xFF262A35),
                        focusedTextColor = SolWhaleColors.TextPrimary,
                        unfocusedTextColor = SolWhaleColors.TextPrimary,
                    ),
                )
                OutlinedTextField(
                    value = duressConfirm,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { duressConfirm = it; duressError = null; duressMessage = null } },
                    label = { Text("Confirm 6-digit Duress PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF3B82F6),
                        unfocusedBorderColor = Color(0xFF262A35),
                        focusedTextColor = SolWhaleColors.TextPrimary,
                        unfocusedTextColor = SolWhaleColors.TextPrimary,
                    ),
                )
                if (duressError != null) Text(duressError!!, color = Color(0xFFFF5C7A), fontSize = 12.sp)
                if (duressMessage != null) Text(duressMessage!!, color = Color(0xFF10B981), fontSize = 12.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (!PinHasher.isValidPin(duressInput)) {
                                duressError = "Enter a 6-digit PIN"
                            } else if (duressInput != duressConfirm) {
                                duressError = "Duress PINs do not match"
                            } else if (!lockManager.setDuressPin(duressInput)) {
                                duressError = "Duress PIN must be different from your main Vault PIN"
                            } else {
                                hasDuressPin = true
                                duressInput = ""
                                duressConfirm = ""
                                duressError = null
                                duressMessage = "Duress PIN saved on this device"
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                    ) {
                        Text(if (hasDuressPin) "Update Duress PIN" else "Save Duress PIN", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (hasDuressPin) {
                        OutlinedButton(
                            onClick = {
                                lockManager.clearDuressPin()
                                hasDuressPin = false
                                duressError = null
                                duressMessage = "Duress PIN removed"
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Remove", color = Color(0xFFFF5C7A), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
