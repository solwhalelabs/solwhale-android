package com.solwhalelabs.app.billing

enum class PlanTier(
    val id: String,
    val displayName: String,
    val productId: String?,
    val fallbackPrice: String,
    val rank: Int,
) {
    CORE("core", "Core", null, "$0", 0),
    SHIELD("shield", "Shield", BillingProducts.SHIELD_MONTHLY, "$19/mo", 1),
    COMMAND("command", "Command", BillingProducts.COMMAND_MONTHLY, "$49/mo", 2),
    APEX("apex", "Apex", BillingProducts.APEX_MONTHLY, "$99/mo", 3);

    val hasShieldAccess: Boolean
        get() = rank >= SHIELD.rank

    companion object {
        fun fromId(id: String?): PlanTier =
            entries.firstOrNull { it.id == id } ?: CORE
    }
}

object BillingProducts {
    const val SHIELD_MONTHLY = "solwhale_shield_monthly"
    const val COMMAND_MONTHLY = "solwhale_command_monthly"
    const val APEX_MONTHLY = "solwhale_apex_monthly"

    val ALL_SUBSCRIPTION_IDS: List<String> = listOf(
        SHIELD_MONTHLY,
        COMMAND_MONTHLY,
        APEX_MONTHLY,
    )

    const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions"

    fun tierForProductId(productId: String): PlanTier? = when (productId) {
        SHIELD_MONTHLY -> PlanTier.SHIELD
        COMMAND_MONTHLY -> PlanTier.COMMAND
        APEX_MONTHLY -> PlanTier.APEX
        else -> null
    }

    /** Resolves highest active tier across Play subscriptions: Apex > Command > Shield > Core. */
    fun resolveHighestTier(activeProductIds: Collection<String>): PlanTier {
        var highest = PlanTier.CORE
        for (pid in activeProductIds) {
            val tier = tierForProductId(pid) ?: continue
            if (tier.rank > highest.rank) highest = tier
        }
        return highest
    }

    fun formatPrice(tier: PlanTier, livePrices: Map<String, String>): String {
        val pid = tier.productId ?: return tier.fallbackPrice
        return livePrices[pid]?.takeIf { it.isNotBlank() } ?: tier.fallbackPrice
    }
}

data class BillingState(
    val activeTier: PlanTier = PlanTier.CORE,
    val productPrices: Map<String, String> = emptyMap(),
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val billingAvailable: Boolean = false,
)
