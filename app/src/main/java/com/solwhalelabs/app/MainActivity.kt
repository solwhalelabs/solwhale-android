package com.solwhalelabs.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.solwhalelabs.app.data.LocalHistoryStore
import com.solwhalelabs.app.ui.AppActions
import com.solwhalelabs.app.ui.SolWhaleApp
import com.solwhalelabs.app.ui.SolWhaleTheme

class MainActivity : ComponentActivity() {
    private lateinit var history: LocalHistoryStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        history = LocalHistoryStore(this)
        val canvas = android.graphics.Color.parseColor("#141414")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(canvas),
            navigationBarStyle = SystemBarStyle.dark(canvas),
        )
        val actions = AppActions(
            onOpenExternal = ::openExternal,
            onOpenEmail = ::openSupportEmail,
            onShare = ::shareText,
            isAppInstalled = ::isAppInstalled,
            onLaunchApp = ::launchApp,
            loadRecent = { history.recent() },
            loadChecksRun = { history.checksRun() },
            recordCheck = { id, target -> history.record(id, target) },
        )
        setContent {
            SolWhaleTheme {
                SolWhaleApp(actions = actions)
            }
        }
    }

    private fun openExternal(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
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

    private fun isAppInstalled(packageName: String): Boolean =
        packageManager.getLaunchIntentForPackage(packageName) != null

    private fun launchApp(packageName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return runCatching { startActivity(intent) }.isSuccess
    }
}
