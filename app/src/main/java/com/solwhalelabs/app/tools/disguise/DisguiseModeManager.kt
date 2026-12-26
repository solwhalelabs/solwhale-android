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
        description = "Default obsidian SolWhale icon.",
    ),
    SOLWHALE_BLUE(
        id = "solwhale_blue",
        label = "SolWhale Blue",
        aliasClassName = "com.solwhalelabs.app.LauncherSolWhaleBlue",
        description = "Electric blue SolWhale icon.",
    ),
    CALCULATOR(
        id = "calculator",
        label = "Calculator",
        aliasClassName = "com.solwhalelabs.app.LauncherCalculator",
        description = "Plain Calculator home icon.",
    ),
    NOTES(
        id = "notes",
        label = "Notes",
        aliasClassName = "com.solwhalelabs.app.LauncherNotes",
        description = "Plain Notes home icon.",
    ),
}

/**
 * Play-compliant launcher icon switcher using Android activity-alias components.
 * Always enables the chosen alias BEFORE disabling the others so the launcher never drops the app.
 */
object DisguiseModeManager {
    /**
     * Ordered list of (aliasClassName, shouldEnable) operations for switching to [target].
     * Guarantees the target alias is enabled first before any other alias is disabled.
     */
    fun aliasOperationsFor(target: DisguisePreset): List<Pair<String, Boolean>> = buildList {
        add(target.aliasClassName to true)
        for (other in DisguisePreset.entries) {
            if (other != target) add(other.aliasClassName to false)
        }
    }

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
        for ((alias, enable) in aliasOperationsFor(preset)) {
            pm.setComponentEnabledSetting(
                ComponentName(pkg, alias),
                if (enable) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        true
    }.getOrDefault(false)

    fun restoreDefault(context: Context): Boolean = applyPreset(context, DisguisePreset.SOLWHALE)
}
