package com.solwhalelabs.app.auth

import android.content.Context
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.CreateCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException

sealed class PasskeyOutcome {
    data class Ok(val credentialJson: String) : PasskeyOutcome()
    data class Failed(val message: String, val cancelled: Boolean = false) : PasskeyOutcome()
}

/** Android Credential Manager wrapper for passkey sign-in and passkey enrolment. */
object PasskeyClient {
    suspend fun signIn(context: Context, optionsJson: String, strings: PasskeyMessages): PasskeyOutcome = try {
        val manager = CredentialManager.create(context)
        val request = GetCredentialRequest(listOf(GetPublicKeyCredentialOption(optionsJson)))
        val response = manager.getCredential(context, request)
        val cred = response.credential
        if (cred is PublicKeyCredential) PasskeyOutcome.Ok(cred.authenticationResponseJson)
        else PasskeyOutcome.Failed(strings.unavailable)
    } catch (_: GetCredentialCancellationException) {
        PasskeyOutcome.Failed(strings.cancelled, cancelled = true)
    } catch (_: NoCredentialException) {
        PasskeyOutcome.Failed(strings.noneFound)
    } catch (_: GetCredentialProviderConfigurationException) {
        PasskeyOutcome.Failed("Enable Google Password Manager or Samsung Pass in Android Passwords & Accounts settings.")
    } catch (e: Exception) {
        val detail = e.message?.takeIf { it.isNotBlank() && it.length < 120 }
        PasskeyOutcome.Failed(detail ?: strings.unavailable)
    }

    suspend fun register(context: Context, optionsJson: String, strings: PasskeyMessages): PasskeyOutcome = try {
        val manager = CredentialManager.create(context)
        val response = manager.createCredential(context, CreatePublicKeyCredentialRequest(optionsJson))
        val json = response.data.getString("androidx.credentials.BUNDLE_KEY_REGISTRATION_RESPONSE_JSON")
        if (json.isNullOrBlank()) PasskeyOutcome.Failed(strings.unavailable) else PasskeyOutcome.Ok(json)
    } catch (_: CreateCredentialCancellationException) {
        PasskeyOutcome.Failed(strings.cancelled, cancelled = true)
    } catch (_: CreateCredentialProviderConfigurationException) {
        PasskeyOutcome.Failed("Enable Google Password Manager or Samsung Pass in Android Passwords & Accounts settings.")
    } catch (e: Exception) {
        val detail = e.message?.takeIf { it.isNotBlank() && it.length < 120 }
        PasskeyOutcome.Failed(detail ?: strings.unavailable)
    }
}

data class PasskeyMessages(
    val cancelled: String,
    val noneFound: String,
    val unavailable: String,
)
