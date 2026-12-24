package com.solwhalelabs.app.tools.scam

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.solwhalelabs.app.MainActivity

/**
 * Opt-in on-device notification scanner. Inspects incoming message notifications locally
 * using ScamScannerEngine — never uploads message text anywhere.
 */
class ScamNotificationListenerService : NotificationListenerService() {

    private var lastKey: String? = null
    private var lastTsMs: Long = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val prefs = ScamShieldPrefs(this)
        if (!prefs.isEnabled()) return

        val pkg = sbn.packageName ?: return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val combined = listOf(title, text).filter { it.isNotBlank() }.joinToString(" — ")

        if (!ScamShieldFilter.shouldInspect(pkg, packageName, combined)) return

        val now = System.currentTimeMillis()
        val key = ScamShieldFilter.dedupeKey(pkg, combined)
        if (ScamShieldFilter.isDuplicate(key, lastKey, lastTsMs, now)) return
        lastKey = key
        lastTsMs = now

        val result = ScamScannerEngine.analyse(combined)
        if (result.verdict == ScamVerdict.NO_COMMON_RED_FLAGS) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg)

        val alert = ScamAlert(
            id = "$now-${key.hashCode()}",
            timestampMs = now,
            appName = appLabel,
            packageName = pkg,
            snippet = ScamShieldFilter.maskSnippet(combined),
            verdict = result.verdict,
            headline = result.headline,
        )
        prefs.recordAlert(alert)

        if (result.verdict == ScamVerdict.HIGH_RISK) {
            postLocalWarning(alert)
        }
    }

    private fun postLocalWarning(alert: ScamAlert) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val nm = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Scam Shield Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "On-device warnings when a suspicious message or link arrives."
            }
            nm.createNotificationChannel(channel)
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Suspicious message in ${alert.appName}")
            .setContentText("Inspect before tapping any links: ${alert.snippet}")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Inspect before tapping any links:\n${alert.snippet}"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        runCatching {
            NotificationManagerCompat.from(this).notify(alert.id.hashCode(), notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "scam_shield_alerts"
    }
}
