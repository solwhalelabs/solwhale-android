package com.solwhalelabs.app.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

const val APP_LOCK_AUTHENTICATORS =
    BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.BIOMETRIC_WEAK or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL

fun Context.findFragmentActivity(): FragmentActivity? {
    var ctx: Context? = this
    while (ctx != null) {
        if (ctx is FragmentActivity) return ctx
        ctx = (ctx as? ContextWrapper)?.baseContext
    }
    return null
}

fun canUseDeviceBiometric(context: Context): Boolean {
    val result = runCatching {
        BiometricManager.from(context).canAuthenticate(APP_LOCK_AUTHENTICATORS)
    }.getOrDefault(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE)
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

fun launchBiometricPrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    if (!canUseDeviceBiometric(activity)) {
        onError("Set up fingerprint or screen lock first.")
        return
    }
    runCatching {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(APP_LOCK_AUTHENTICATORS)
            .build()
        prompt.authenticate(info)
    }.onFailure {
        onError("Biometric prompt unavailable on this device.")
    }
}

@Composable
fun AppLockOverlay(
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun promptUnlock() {
        errorMessage = null
        val activity = context.findFragmentActivity()
        if (activity == null) {
            errorMessage = "Unable to open unlock prompt."
            return
        }
        launchBiometricPrompt(
            activity = activity,
            title = "Unlock SolWhale",
            subtitle = "Use fingerprint or device PIN",
            onSuccess = onUnlocked,
            onError = { msg -> errorMessage = msg },
        )
    }

    LaunchedEffect(Unit) {
        promptUnlock()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                SolWhaleColors.HudCyan.copy(alpha = 0.22f),
                                SolWhaleColors.GlassCard,
                            ),
                        ),
                    )
                    .border(1.5.dp, SolWhaleColors.HudCyan.copy(alpha = 0.45f), CircleShape)
                    .clickable(onClick = ::promptUnlock),
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(
                    glyph = Glyph.FINGERPRINT,
                    tint = SolWhaleColors.HudCyan,
                    size = 38.dp,
                    strokeWidth = 1.9.dp,
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Unlock SolWhale",
                color = SolWhaleColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Fingerprint or device PIN",
                color = SolWhaleColors.TextMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            if (errorMessage != null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = errorMessage!!,
                    color = SolWhaleColors.HudAmber,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SolWhaleColors.ButtonPrimaryBg)
                    .clickable(onClick = ::promptUnlock),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Unlock",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
