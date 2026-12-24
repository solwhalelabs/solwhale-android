package com.solwhalelabs.app.auth

import com.solwhalelabs.app.billing.PlanTier

/** Server-side account entitlement ("core" or "apex") granted by solwhale-auth. */
object EntitlementTier {
    const val CORE = "core"
    const val APEX = "apex"

    fun normalise(raw: String?): String = when (raw?.trim()?.lowercase()) {
        APEX -> APEX
        "command" -> "command"
        "shield" -> "shield"
        else -> CORE
    }

    fun isApex(raw: String?): Boolean = normalise(raw) == APEX

    /** Highest of the Google Play tier and the server-side account entitlement. */
    fun effectiveTier(billingTier: PlanTier, entitlementTier: String?): PlanTier {
        val granted = PlanTier.fromId(normalise(entitlementTier))
        return if (granted.rank > billingTier.rank) granted else billingTier
    }
}
