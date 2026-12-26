package com.solwhalelabs.app.ui.tools

import android.app.Activity
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

object SecureScreenCounter {
    private var activeCount = 0
    private var globalSecure = false

    fun setGlobalSecure(activity: Activity?, enabled: Boolean) {
        globalSecure = enabled
        applyFlag(activity)
    }

    fun acquire(activity: Activity?) {
        activity ?: return
        activeCount += 1
        applyFlag(activity)
    }

    fun release(activity: Activity?) {
        activity ?: return
        activeCount = (activeCount - 1).coerceAtLeast(0)
        applyFlag(activity)
    }

    private fun applyFlag(activity: Activity?) {
        val win = activity?.window ?: return
        if (globalSecure || activeCount > 0) {
            win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            win.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

/** Reference-counted FLAG_SECURE guard for sensitive vault, 2FA, and Dead-Drop screens. */
@Composable
fun SecureScreenEffect() {
    val ctx = LocalContext.current
    DisposableEffect(ctx) {
        val act = generateSequence(ctx) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
        SecureScreenCounter.acquire(act)
        onDispose { SecureScreenCounter.release(act) }
    }
}
