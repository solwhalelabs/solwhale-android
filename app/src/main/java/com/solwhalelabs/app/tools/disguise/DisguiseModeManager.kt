package com.solwhalelabs.app.tools.disguise

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

enum class DisguisePreset(
    val id: String,
    val label: String,
    val aliasClassName: String,
    val description: String,
) {
    SOLWHALE(
        id = "solwhale",
        label = "SolWhale",
        aliasClassName = "com.solwhalelabs.app.LauncherSolWhale",
        description = "Default SolWhale icon and name on your home screen.",
    ),
    CALCULATOR(
        id = "calculator",
        label = "Calculator",
        aliasClassName = "com.solwhalelabs.app.LauncherCalculator",
        description = "Shows a plain Calculator icon and label in your app drawer.",
    ),
    NOTES(
        id = "notes",
        label = "Notes",
        aliasClassName = "com.solwhalelabs.app.LauncherNotes",
        description = "Shows a plain Notes icon and label in your app drawer.",
    ),
}

/**
 * Play-compliant launcher icon switcher using Android activity-alias components.
 * Always enables the chosen alias BEFORE disabling the others so the launcher never drops the app.
 */
object DisguiseModeManager {
    fun currentPreset(context: Context): DisguisePreset {
        val pm = context.applicationContext.packageManager
        val pkg = context.applicationContext.packageName
        for (preset in DisguisePreset.entries) {
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, preset.aliasClassName))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return preset
            }
        }
        return DisguisePreset.SOLWHALE
    }

    fun applyPreset(context: Context, preset: DisguisePreset): Boolean = runCatching {
        val appCtx = context.applicationContext
        val pm = appCtx.packageManager
        val pkg = appCtx.packageName
        // Enable target first so the app always keeps an active launcher entry
        pm.setComponentEnabledSetting(
            ComponentName(pkg, preset.aliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        for (other in DisguisePreset.entries) {
            if (other == preset) continue
            pm.setComponentEnabledSetting(
                ComponentName(pkg, other.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        true
    }.getOrDefault(false)

    fun restoreDefault(context: Context): Boolean = applyPreset(context, DisguisePreset.SOLWHALE)
}
