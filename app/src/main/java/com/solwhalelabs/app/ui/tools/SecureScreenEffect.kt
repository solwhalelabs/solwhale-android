package com.solwhalelabs.app.ui.tools

import android.app.Activity
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

private object SecureScreenCounter {
    private var activeCount = 0

    fun acquire(activity: Activity?) {
        activity ?: return
        activeCount += 1
        activity.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    fun release(activity: Activity?) {
        activity ?: return
        activeCount = (activeCount - 1).coerceAtLeast(0)
        if (activeCount == 0) {
            activity.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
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
