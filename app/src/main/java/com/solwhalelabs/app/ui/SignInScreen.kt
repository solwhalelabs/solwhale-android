package com.solwhalelabs.app.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import com.solwhalelabs.app.i18n.GlobeIcon
import androidx.compose.material3.Text
import com.solwhalelabs.app.i18n.LocalAppStrings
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.solwhalelabs.app.auth.PasskeyClient
import com.solwhalelabs.app.auth.PasskeyMessages
import com.solwhalelabs.app.auth.PasskeyOutcome
import com.solwhalelabs.app.R
import com.solwhalelabs.app.auth.AuthApiClient
import com.solwhalelabs.app.auth.AuthResult
import com.solwhalelabs.app.auth.AuthSession
import com.solwhalelabs.app.auth.AuthValidator
import com.solwhalelabs.app.data.Catalog
import kotlinx.coroutines.launch

private enum class SignInStep { EMAIL, CODE }

const val SIGN_IN_MARKETING_LABEL = "Send me security alerts and updates"

private val AuthFieldFill = Color(0xFF141519)
private val AuthFieldBorder = Color(0xFF262832)
private val AuthHairline = Color(0xFF22242E)

@Composable
fun SignInScreen(
    authClient: AuthApiClient,
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
    onContinueWithGoogle: () -> Unit,
    onContinueWithGitHub: () -> Unit,
    onSignedIn: (AuthSession) -> Unit,
    onOpenExternal: (String) -> Unit,
    onOpenLanguagePicker: () -> Unit = {},
) {
    val strings = LocalAppStrings.current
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
    val context = LocalContext.current
    var passkeyLoading by remember { mutableStateOf(false) }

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

    fun signInWithPasskey() {
        if (loading || passkeyLoading) return
        clearErrors()
        infoMessage = null
        passkeyLoading = true
        val messages = PasskeyMessages(
            cancelled = strings.passkeyCancelled,
            noneFound = strings.passkeyNoneFound,
            unavailable = strings.passkeyUnavailable,
        )
        scope.launch {
            when (val options = authClient.passkeyLoginOptions()) {
                is AuthResult.Err -> errorMessage = options.message
                is AuthResult.Ok -> when (val outcome = PasskeyClient.signIn(context, options.data, messages)) {
                    is PasskeyOutcome.Failed -> if (!outcome.cancelled) errorMessage = outcome.message
                    is PasskeyOutcome.Ok -> when (val verified = authClient.passkeyLoginVerify(outcome.credentialJson)) {
                        is AuthResult.Ok -> onSignedIn(verified.data)
                        is AuthResult.Err -> errorMessage = verified.message
                    }
                }
            }
            passkeyLoading = false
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

    AuthScreenShell(onOpenExternal = onOpenExternal) {
        if (step == SignInStep.EMAIL) {
            AuthHeading(title = "Welcome", subtitle = "Continue with an account or your email")

            Spacer(modifier = Modifier.height(26.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SocialCircleButton(
                    description = "Continue with Google",
                    enabled = !loading,
                    onClick = {
                        clearErrors()
                        onContinueWithGoogle()
                    },
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_google_g),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
                SocialCircleButton(
                    description = "Continue with GitHub",
                    enabled = !loading,
                    onClick = {
                        clearErrors()
                        onContinueWithGitHub()
                    },
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_github_mark),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
                SocialCircleButton(
                    description = strings.passkeySignIn,
                    enabled = !loading && !passkeyLoading,
                    onClick = { signInWithPasskey() },
                ) {
                    if (passkeyLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        PasskeyIcon(tint = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = AuthHairline)
                Text(
                    text = strings.orDivider.uppercase(),
                    color = SolWhaleColors.Placeholder,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.6.sp,
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
                HorizontalDivider(modifier = Modifier.weight(1f), thickness = 1.dp, color = AuthHairline)
            }
            Spacer(modifier = Modifier.height(22.dp))

            EmailField(
                value = emailInput,
                onValueChange = {
                    emailInput = it
                    clearErrors()
                },
                onDone = { sendCode(false) },
            )

            Spacer(modifier = Modifier.height(10.dp))
            MarketingOptInRow(
                checked = marketingOptIn,
                onCheckedChange = { marketingOptIn = it },
            )

            if (shownError != null) {
                Spacer(modifier = Modifier.height(12.dp))
                AuthBanner(shownError, isError = true)
            }

            Spacer(modifier = Modifier.height(18.dp))
            val emailReady = AuthValidator.normaliseEmail(emailInput) != null && !loading
            PrimaryAuthButton(
                label = strings.continueBtn,
                contentDescription = "Continue with email",
                enabled = emailReady,
                loading = loading,
                onClick = { sendCode(false) },
            )
        } else {
            AuthHeading(title = "Check your inbox", subtitle = "We sent a 6-digit code to $normalizedEmail")
            Spacer(modifier = Modifier.height(28.dp))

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
                                    .height(56.dp)
                                    .clip(boxShape)
                                    .background(AuthFieldFill)
                                    .border(1.dp, if (focused) ToolsPalette.PrimaryBlue else AuthFieldBorder, boxShape),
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

            Spacer(modifier = Modifier.height(22.dp))
            val codeReady = AuthValidator.isValidCode(codeInput) && !loading
            PrimaryAuthButton(
                label = "Verify & continue",
                contentDescription = "Verify and continue",
                enabled = codeReady,
                loading = loading,
                onClick = { submitCode() },
            )

            Spacer(modifier = Modifier.height(18.dp))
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

/** 1-step email + GDPR marketing opt-in screen when social sign-in does not return an email. */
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
        AuthHeading(
            title = "Add your email",
            subtitle = "Add your email to finish setting up SolWhale.",
        )
        Spacer(modifier = Modifier.height(26.dp))

        EmailField(
            value = emailInput,
            onValueChange = {
                emailInput = it
                if (errorMessage != null) errorMessage = null
            },
            onDone = { submit() },
        )

        Spacer(modifier = Modifier.height(10.dp))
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
        PrimaryAuthButton(
            label = "Continue",
            contentDescription = "Continue",
            enabled = emailReady,
            loading = loading,
            onClick = { submit() },
        )

        Spacer(modifier = Modifier.height(16.dp))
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

/** Faint blue-violet top glow plus a very subtle top grid that fades into the canvas. */
private fun Modifier.authAmbientBackground(): Modifier = this
    .drawBehind {
        val radius = 420.dp.toPx()
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF2F7BFF).copy(alpha = 0.20f),
                    0.55f to Color(0xFF7C5CFF).copy(alpha = 0.07f),
                    1f to Color.Transparent,
                ),
                center = Offset(size.width / 2f, 0f),
                radius = radius,
            ),
        )
    }
    .drawBehind {
        val gridArea = size.height * 0.35f
        if (gridArea <= 0f) return@drawBehind
        val step = 28.dp.toPx()
        val stroke = 1.dp.toPx()
        val gridBrush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.045f), Color.White.copy(alpha = 0f)),
            startY = 0f,
            endY = gridArea,
        )
        var x = 0f
        while (x <= size.width) {
            drawLine(gridBrush, Offset(x, 0f), Offset(x, gridArea), strokeWidth = stroke)
            x += step
        }
        var y = 0f
        while (y <= gridArea) {
            drawLine(gridBrush, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
            y += step
        }
    }

@Composable
private fun AuthScreenShell(
    onOpenExternal: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .authAmbientBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Compact inline brand mark: [28dp rounded whale logo] SolWhale
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.solwhale_logo),
                    contentDescription = "SolWhale logo",
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                Spacer(modifier = Modifier.width(9.dp))
                Text(
                    text = "SolWhale Labs",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                )
            }
            Spacer(modifier = Modifier.height(34.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                content()
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Terms",
                color = SolWhaleColors.TextMuted,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onOpenExternal(Catalog.TERMS_URL) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
            Text(
                text = "·",
                color = SolWhaleColors.Placeholder,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Text(
                text = "Privacy",
                color = SolWhaleColors.TextMuted,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onOpenExternal(Catalog.PRIVACY_URL) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun SocialCircleButton(
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(AuthFieldFill)
            .border(1.dp, AuthFieldBorder, CircleShape)
            .clickable(enabled = enabled) { onClick() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        icon()
    }
}

@Composable
private fun AuthHeading(title: String, subtitle: String) {
    Text(
        text = title,
        color = SolWhaleColors.TextPrimary,
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = subtitle,
        color = SolWhaleColors.TextMuted,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun EmailField(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Text(
        text = "Email address",
        color = SolWhaleColors.TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    val inputShape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(inputShape)
            .background(AuthFieldFill)
            .border(1.dp, if (focused) ToolsPalette.PrimaryBlue else AuthFieldBorder, inputShape)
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
                .onFocusChanged { focused = it.isFocused }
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
private fun PrimaryAuthButton(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(if (enabled) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.ButtonPrimaryBg.copy(alpha = 0.45f))
            .clickable(enabled = !loading) { onClick() }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SolWhaleColors.ButtonPrimaryFg)
        } else {
            Text(
                text = label,
                color = SolWhaleColors.ButtonPrimaryFg,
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

/** Simple passkey mark: a key beside a person, drawn as clean vector strokes. */
@Composable
private fun PasskeyIcon(tint: Color) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val w = size.width
        val sw = w * 0.085f
        // Person: head + shoulders
        drawCircle(color = tint, radius = w * 0.13f, center = Offset(w * 0.70f, w * 0.30f), style = Stroke(width = sw))
        drawArc(
            color = tint,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.50f, w * 0.50f),
            size = androidx.compose.ui.geometry.Size(w * 0.40f, w * 0.36f),
            style = Stroke(width = sw, cap = StrokeCap.Round),
        )
        // Key: round bow + shaft + teeth
        drawCircle(color = tint, radius = w * 0.15f, center = Offset(w * 0.24f, w * 0.34f), style = Stroke(width = sw))
        drawLine(tint, Offset(w * 0.24f, w * 0.49f), Offset(w * 0.24f, w * 0.86f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.24f, w * 0.70f), Offset(w * 0.38f, w * 0.70f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.24f, w * 0.84f), Offset(w * 0.36f, w * 0.84f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}
