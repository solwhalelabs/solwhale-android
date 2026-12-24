package com.solwhalelabs.app.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.R
import com.solwhalelabs.app.auth.AuthApiClient
import com.solwhalelabs.app.auth.AuthResult
import com.solwhalelabs.app.auth.AuthSession
import com.solwhalelabs.app.auth.AuthValidator
import com.solwhalelabs.app.data.Catalog
import kotlinx.coroutines.launch

private enum class SignInStep { EMAIL, CODE }

const val SIGN_IN_MARKETING_LABEL = "Send me security alerts and updates"

@Composable
fun SignInScreen(
    authClient: AuthApiClient,
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
    onContinueWithX: () -> Unit,
    onSignedIn: (AuthSession) -> Unit,
    onOpenExternal: (String) -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(SignInStep.EMAIL) }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var normalizedEmail by rememberSaveable { mutableStateOf("") }
    var marketingOptIn by rememberSaveable { mutableStateOf(false) }
    var codeInput by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var resending by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val shownError = errorMessage ?: externalError

    fun clearErrors() {
        errorMessage = null
        if (externalError != null) onClearExternalError()
    }

    fun sendCode(isResend: Boolean = false) {
        if (loading || resending) return
        val clean = AuthValidator.normaliseEmail(if (isResend) normalizedEmail else emailInput)
        if (clean == null) {
            errorMessage = "Enter a valid email address."
            return
        }
        clearErrors()
        infoMessage = null
        if (isResend) resending = true else loading = true
        scope.launch {
            val result = authClient.requestCode(clean)
            loading = false
            resending = false
            when (result) {
                is AuthResult.Ok -> {
                    normalizedEmail = clean
                    emailInput = clean
                    if (isResend) {
                        infoMessage = "New 6-digit code sent."
                    } else {
                        codeInput = ""
                        step = SignInStep.CODE
                    }
                }
                is AuthResult.Err -> {
                    errorMessage = result.message
                }
            }
        }
    }

    fun submitCode() {
        if (loading) return
        val cleanCode = AuthValidator.normaliseCode(codeInput)
        if (!AuthValidator.isValidCode(cleanCode)) {
            errorMessage = "Enter the 6-digit code from your email."
            return
        }
        clearErrors()
        infoMessage = null
        loading = true
        scope.launch {
            val result = authClient.verifyCode(normalizedEmail, cleanCode, marketingOptIn)
            loading = false
            when (result) {
                is AuthResult.Ok -> onSignedIn(result.data)
                is AuthResult.Err -> errorMessage = result.message
            }
        }
    }

    AuthScreenShell(onOpenExternal = onOpenExternal, showWordmark = step == SignInStep.EMAIL) {
        if (step == SignInStep.EMAIL) {
            Text(
                text = "Sign in",
                color = SolWhaleColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.4).sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Continue with X or enter your email for a 6-digit code.",
                color = SolWhaleColors.TextMuted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(modifier = Modifier.height(20.dp))

            val xPill = RoundedCornerShape(999.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(xPill)
                    .background(ToolsPalette.TileBase)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), xPill)
                    .clickable(enabled = !loading) {
                        clearErrors()
                        onContinueWithX()
                    }
                    .semantics { contentDescription = "Continue with X" },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SuiteGlyph(SuiteIcon.X_MARK, Color.White, size = 16.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Continue with X",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    thickness = 1.dp,
                    color = Color.White.copy(alpha = 0.08f),
                )
                Text(
                    text = "or",
                    color = SolWhaleColors.Placeholder,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    thickness = 1.dp,
                    color = Color.White.copy(alpha = 0.08f),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            EmailField(
                value = emailInput,
                onValueChange = {
                    emailInput = it
                    clearErrors()
                },
                onDone = { sendCode(false) },
            )

            Spacer(modifier = Modifier.height(12.dp))
            MarketingOptInRow(
                checked = marketingOptIn,
                onCheckedChange = { marketingOptIn = it },
            )

            if (shownError != null) {
                Spacer(modifier = Modifier.height(12.dp))
                AuthBanner(shownError, isError = true)
            }

            Spacer(modifier = Modifier.height(16.dp))
            val emailReady = AuthValidator.normaliseEmail(emailInput) != null && !loading
            PrimaryAuthPill(
                label = "Continue with email",
                enabled = emailReady,
                loading = loading,
                onClick = { sendCode(false) },
            )
        } else {
            Text(
                text = "Check your inbox",
                color = SolWhaleColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.4).sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "We sent a 6-digit code to $normalizedEmail",
                color = SolWhaleColors.TextMuted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(modifier = Modifier.height(22.dp))

            BasicTextField(
                value = codeInput,
                onValueChange = { raw ->
                    codeInput = AuthValidator.normaliseCode(raw)
                    clearErrors()
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(onDone = { submitCode() }),
                cursorBrush = SolidColor(Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "6-digit sign-in code" },
                decorationBox = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        repeat(6) { idx ->
                            val ch = codeInput.getOrNull(idx)?.toString().orEmpty()
                            val focused = idx == codeInput.length && codeInput.length < 6
                            val boxShape = RoundedCornerShape(12.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clip(boxShape)
                                    .background(SolWhaleColors.InputSurface)
                                    .border(
                                        1.dp,
                                        if (focused) ToolsPalette.PrimaryBlue else Color.White.copy(alpha = 0.12f),
                                        boxShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = ch,
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                },
            )

            if (shownError != null) {
                Spacer(modifier = Modifier.height(14.dp))
                AuthBanner(shownError, isError = true)
            }
            if (infoMessage != null) {
                Spacer(modifier = Modifier.height(14.dp))
                AuthBanner(infoMessage!!, isError = false)
            }

            Spacer(modifier = Modifier.height(20.dp))
            val codeReady = AuthValidator.isValidCode(codeInput) && !loading
            PrimaryAuthPill(
                label = "Verify & continue",
                enabled = codeReady,
                loading = loading,
                onClick = { submitCode() },
            )

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (resending) "Sending…" else "Resend code",
                    color = ToolsPalette.Blue,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !resending && !loading) { sendCode(true) }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                )
                Text(
                    text = "Change email",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !loading) {
                            step = SignInStep.EMAIL
                            codeInput = ""
                            clearErrors()
                            infoMessage = null
                        }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** 1-step post-X email + GDPR marketing opt-in screen when X OAuth does not return an email. */
@Composable
fun CompleteEmailScreen(
    session: AuthSession,
    authClient: AuthApiClient,
    onCompleted: (AuthSession) -> Unit,
    onSignOut: () -> Unit,
    onOpenExternal: (String) -> Unit,
) {
    var emailInput by rememberSaveable { mutableStateOf("") }
    var marketingOptIn by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (loading) return
        val clean = AuthValidator.normaliseEmail(emailInput)
        if (clean == null) {
            errorMessage = "Enter a valid email address."
            return
        }
        errorMessage = null
        loading = true
        scope.launch {
            val result = authClient.completeEmail(session.token, clean, marketingOptIn)
            loading = false
            when (result) {
                is AuthResult.Ok -> {
                    val u = result.data
                    onCompleted(
                        session.copy(
                            email = u.email.ifBlank { clean },
                            marketingOptIn = u.marketingOptIn,
                            xUsername = u.xUsername ?: session.xUsername,
                            authProvider = u.authProvider,
                            needsEmail = false,
                        )
                    )
                }
                is AuthResult.Err -> {
                    if (result.isUnauthorized) {
                        onSignOut()
                    } else {
                        errorMessage = result.message
                    }
                }
            }
        }
    }

    AuthScreenShell(onOpenExternal = onOpenExternal) {
        Text(
            text = "Add your email",
            color = SolWhaleColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.4).sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (!session.xUsername.isNullOrBlank()) {
                "Signed in as @" + session.xUsername + ". Add your email to finish setup."
            } else {
                "Add your email to finish setting up SolWhale."
            },
            color = SolWhaleColors.TextMuted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        Spacer(modifier = Modifier.height(20.dp))

        EmailField(
            value = emailInput,
            onValueChange = {
                emailInput = it
                if (errorMessage != null) errorMessage = null
            },
            onDone = { submit() },
        )

        Spacer(modifier = Modifier.height(12.dp))
        MarketingOptInRow(
            checked = marketingOptIn,
            onCheckedChange = { marketingOptIn = it },
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            AuthBanner(errorMessage!!, isError = true)
        }

        Spacer(modifier = Modifier.height(18.dp))
        val emailReady = AuthValidator.normaliseEmail(emailInput) != null && !loading
        PrimaryAuthPill(
            label = "Continue",
            enabled = emailReady,
            loading = loading,
            onClick = { submit() },
        )

        Spacer(modifier = Modifier.height(14.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = "Sign out",
                color = SolWhaleColors.TextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !loading) { onSignOut() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun AuthScreenShell(
    onOpenExternal: (String) -> Unit,
    showWordmark: Boolean = true,
    cardContent: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .ambientTopGlow()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Real SolWhale whale logo, cleanly rounded.
        Image(
            painter = painterResource(R.drawable.solwhale_logo),
            contentDescription = "SolWhale logo",
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(16.dp)),
        )
        if (showWordmark) {
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "SolWhale",
            color = SolWhaleColors.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
        )
        }
        Spacer(modifier = Modifier.height(24.dp))

        val cardShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(SolWhaleColors.GroupSurface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
                .padding(22.dp),
        ) {
            cardContent()
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "By continuing you agree to our ",
                color = SolWhaleColors.TextMuted,
                fontSize = 12.sp,
            )
            Text(
                text = "Terms",
                color = ToolsPalette.Blue,
                fontSize = 12.sp,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable { onOpenExternal(Catalog.TERMS_URL) },
            )
            Text(
                text = " and ",
                color = SolWhaleColors.TextMuted,
                fontSize = 12.sp,
            )
            Text(
                text = "Privacy",
                color = ToolsPalette.Blue,
                fontSize = 12.sp,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable { onOpenExternal(Catalog.PRIVACY_URL) },
            )
        }
    }
}

@Composable
private fun EmailField(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    Text(
        text = "Email address",
        color = SolWhaleColors.TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
    )
    Spacer(modifier = Modifier.height(8.dp))
    val inputShape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(inputShape)
            .background(SolWhaleColors.InputSurface)
            .border(1.dp, Color.White.copy(alpha = 0.12f), inputShape)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = "you@example.com",
                color = SolWhaleColors.Placeholder,
                fontSize = 15.sp,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = SolWhaleColors.TextPrimary, fontSize = 15.sp),
            cursorBrush = SolidColor(ToolsPalette.Blue),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
                autoCorrectEnabled = false,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Email address" },
        )
    }
}

@Composable
private fun MarketingOptInRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = ToolsPalette.PrimaryBlue,
                uncheckedColor = SolWhaleColors.TextMuted,
                checkmarkColor = Color.White,
            ),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = SIGN_IN_MARKETING_LABEL,
            color = SolWhaleColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PrimaryAuthPill(
    label: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (enabled) ToolsPalette.PrimaryBlue else ToolsPalette.PrimaryBlue.copy(alpha = 0.45f))
            .clickable(enabled = !loading) { onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
        } else {
            Text(
                text = label,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun AuthBanner(message: String, isError: Boolean) {
    val accent = if (isError) ToolsPalette.RiskCoral else ToolsPalette.ProtectedEmerald
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.30f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = message,
            color = accent,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Start,
        )
    }
}
