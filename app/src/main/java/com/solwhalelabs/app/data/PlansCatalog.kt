package com.solwhalelabs.app.data

import com.solwhalelabs.app.billing.BillingProducts
import com.solwhalelabs.app.billing.PlanTier

/** One swipeable pricing card on the Plans & Upgrade carousel. */
data class PricingCard(
    val tier: PlanTier,
    val name: String,
    val ctaLabel: String,
    val bullets: List<String>,
    val mostPopular: Boolean = false,
) {
    val productId: String? get() = tier.productId
    val fallbackPrice: String get() = tier.fallbackPrice
}

object PlansCatalog {
    val PLAY_SUBSCRIPTIONS_URL: String = BillingProducts.PLAY_SUBSCRIPTIONS_URL

    /** Page the carousel opens on, so Command sits in the centre. */
    const val INITIAL_PAGE = 1
    const val MOST_POPULAR_LABEL = "Most popular"
    const val BILLING_CAPTION = "Renews automatically each month via Google Play unless cancelled before renewal."
    const val CURRENT_PLAN_LABEL = "Current plan"
    const val UPGRADE_SHEET_CTA = "Get Shield"

    /** Shield | Command (centre, most popular) | Apex. Core is shown as the top current-plan pill. */
    val carouselCards: List<PricingCard> = listOf(
        PricingCard(
            tier = PlanTier.SHIELD,
            name = "Shield",
            ctaLabel = "Get Shield",
            bullets = listOf(
                "Scam Shield alerts, Leak Watch & Live Leak X-Ray",
                "Room Sweep, Wi-Fi & Router checks & Data-Broker Takedown",
                "Encrypted PassGen Vault, Duress PIN & 2FA Authenticator",
            ),
        ),
        PricingCard(
            tier = PlanTier.COMMAND,
            name = "Command",
            ctaLabel = "Get Command",
            bullets = listOf(
                "Everything in Shield",
                "Shadow Map, Spoof-a-CEO & Hacker’s-Eye domain checks",
                "Ghost Radar, Secret Dead-Drop, Burner Aliases & Canary Traps",
            ),
            mostPopular = true,
        ),
        PricingCard(
            tier = PlanTier.APEX,
            name = "Apex",
            ctaLabel = "Get Apex",
            bullets = listOf(
                "Everything in Command",
                "Full suite across every SolWhale Labs protection & utility tool",
                "Priority email support from the SolWhale Labs team",
            ),
        ),
    )
}
