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
    const val BILLING_CAPTION = "Billed via Google Play · Cancel any time"
    const val CURRENT_PLAN_LABEL = "Current plan"
    const val UPGRADE_SHEET_CTA = "Get Shield"

    /** Shield | Command (centre, most popular) | Apex. Core is shown as the top current-plan pill. */
    val carouselCards: List<PricingCard> = listOf(
        PricingCard(
            tier = PlanTier.SHIELD,
            name = "Shield",
            ctaLabel = "Get Shield",
            bullets = listOf(
                "Live Scam Shield for incoming SMS & WhatsApp",
                "Room Sweep hidden camera & magnetic sensor scans",
                "Wi-Fi Radar & router hardening checks",
                "Personal breach & leaked-password alerts",
                "Unlimited Phone Wiretap & fake-email checks",
            ),
        ),
        PricingCard(
            tier = PlanTier.COMMAND,
            name = "Command",
            ctaLabel = "Get Command",
            bullets = listOf(
                "Everything in Shield",
                "Continuous Shadow Map watch (up to 5 domains)",
                "Fake invoice & email spoofing alerts",
                "Exposed login, API & store checkout monitoring",
                "Monthly plain-English exposure report",
                "Priority support when an alert fires",
            ),
            mostPopular = true,
        ),
        PricingCard(
            tier = PlanTier.APEX,
            name = "Apex",
            ctaLabel = "Get Apex",
            bullets = listOf(
                "Everything in Command",
                "Unlimited domains, subdomains & cloud endpoints",
                "Lookalike domain & brand impersonation alerts",
                "Weekly security reports",
                "Priority spoofed-site & scam takedown help",
                "Direct lockdown guidance on new exposures",
            ),
        ),
    )
}
