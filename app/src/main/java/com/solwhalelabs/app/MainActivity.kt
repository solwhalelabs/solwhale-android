package com.solwhalelabs.app

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.view.WindowManager
import androidx.fragment.app.FragmentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.solwhalelabs.app.auth.AuthApiClient
import com.solwhalelabs.app.auth.AuthCallbackParser
import com.solwhalelabs.app.auth.AuthCallbackResult
import com.solwhalelabs.app.auth.AuthSessionStore
import com.solwhalelabs.app.billing.BillingManager
import kotlinx.coroutines.flow.MutableStateFlow
import com.solwhalelabs.app.data.LocalHistoryStore
import com.solwhalelabs.app.tools.passgen.PassphraseGenerator
import com.solwhalelabs.app.ui.AppActions
import com.solwhalelabs.app.ui.SolWhaleApp
import com.solwhalelabs.app.settings.AppSettingsStore
import com.solwhalelabs.app.ui.SolWhaleTheme
import com.solwhalelabs.app.ui.tools.SecureScreenCounter

class MainActivity : FragmentActivity() {
    private lateinit var history: LocalHistoryStore
    private lateinit var billingManager: BillingManager
    private lateinit var authStore: AuthSessionStore
    private val authClient = AuthApiClient()
    private val authCallbackFlow = MutableStateFlow<AuthCallbackResult?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SecureScreenCounter.setGlobalSecure(this, AppSettingsStore(this).load().hideInRecents)
        history = LocalHistoryStore(this)
        authStore = AuthSessionStore(this)
        com.solwhalelabs.app.auth.OAuthPkceStore.attach(this)
        billingManager = BillingManager(this)
        billingManager.startConnection()
        handleAuthIntent(intent)
        val canvas = android.graphics.Color.parseColor("#0B0C0F")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(canvas),
            navigationBarStyle = SystemBarStyle.dark(canvas),
        )
        val wordlist = runCatching {
            assets.open("wordlist.txt").bufferedReader().use { PassphraseGenerator.parseWordlist(it.readText()) }
        }.getOrDefault(emptyList())

        val actions = AppActions(
            onOpenExternal = ::openExternal,
            onOpenEmail = ::openSupportEmail,
            onShare = ::shareText,
            onShareImage = ::shareImage,
            isAppInstalled = ::isAppInstalled,
            onLaunchApp = ::launchApp,
            loadRecent = { history.recent() },
            loadChecksRun = { history.checksRun() },
            recordCheck = { id, target -> history.record(id, target) },
            removeRecentCheck = { entry -> history.removeRecent(entry) },
            clearRecentChecks = { history.clearRecent() },
            loadRecentRisks = { history.recentRisks() },
            recordRecentRisk = { id, target, risk -> history.recordRisk(id, target, risk) },
            loadLastScanRisk = { history.lastScanFlaggedRisk() },
            saveLastScanRisk = { risk -> history.setLastScanFlaggedRisk(risk) },
            loadLastDeviceExposure = { history.lastDeviceExposure() },
            saveLastDeviceExposure = { exposure -> history.setLastDeviceExposure(exposure) },
            passgenWords = wordlist,
            onCopySensitive = ::copySensitive,
            onWipeClipboard = ::wipeClipboard,
            onSetScreenshotBlock = ::setScreenshotBlock,
            onOpenCustomTab = ::openCustomTab,
            billingState = billingManager.state,
            onSubscribe = { productId -> billingManager.launchSubscription(this, productId) },
            onRestorePurchases = { billingManager.restorePurchases() },
            onClearBillingStatus = { billingManager.clearStatus() },
            authClient = authClient,
            loadAuthSession = { authStore.load() },
            saveAuthSession = { session -> authStore.save(session) },
            clearAuthSession = { authStore.clear() },
            authCallbackFlow = authCallbackFlow,
            onConsumeAuthCallback = { authCallbackFlow.value = null },
        )
        setContent {
            SolWhaleTheme {
                SolWhaleApp(actions = actions)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthIntent(intent)
    }

    private fun handleAuthIntent(intent: Intent?) {
        val raw = intent?.dataString ?: return
        val parsed = AuthCallbackParser.parse(raw)
        if (parsed != AuthCallbackResult.Ignored) {
            authCallbackFlow.value = parsed
        }
    }

    override fun onDestroy() {
        billingManager.destroy()
        super.onDestroy()
    }

    private fun openExternal(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun openCustomTab(url: String) {
        val opened = runCatching {
            androidx.browser.customtabs.CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
                .launchUrl(this, Uri.parse(url))
        }.isSuccess
        if (!opened) openExternal(url)
    }

    private fun openSupportEmail(email: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
        }
    }

    private fun shareText(title: String, text: String) {
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            startActivity(Intent.createChooser(send, null))
        }
    }

    private fun shareImage(uri: Uri) {
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, null))
        }
    }

    private fun clipboard(): ClipboardManager =
        getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    private fun copySensitive(text: String) {
        val clip = ClipData.newPlainText("SolWhale PassGen", text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard().setPrimaryClip(clip)
    }

    private fun wipeClipboard(expected: String) {
        val cm = clipboard()
        if (!cm.hasPrimaryClip()) return
        val clip = cm.primaryClip ?: return
        if (clip.itemCount == 0) return
        val current = clip.getItemAt(0).coerceToText(this)?.toString()
        if (current != expected) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            cm.clearPrimaryClip()
        } else {
            cm.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }

    private fun setScreenshotBlock(enabled: Boolean) {
        if (enabled) {
            SecureScreenCounter.acquire(this)
        } else {
            SecureScreenCounter.release(this)
        }
    }

    private fun isAppInstalled(packageName: String): Boolean =
        packageManager.getLaunchIntentForPackage(packageName) != null

    private fun launchApp(packageName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return runCatching { startActivity(intent) }.isSuccess
    }
}
