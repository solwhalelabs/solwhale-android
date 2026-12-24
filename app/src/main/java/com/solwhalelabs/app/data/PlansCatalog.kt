package com.solwhalelabs.app.data

import com.solwhalelabs.app.billing.BillingProducts
import com.solwhalelabs.app.billing.PlanTier

enum class PlanAudience(val label: String) {
    PERSONAL("Personal"),
    BUSINESS("Business"),
}

data class SubscriptionPlan(
    val tier: PlanTier,
    val name: String,
    val audience: PlanAudience,
    val summary: String,
    val features: List<String>,
) {
    val productId: String? get() = tier.productId
    val fallbackPrice: String get() = tier.fallbackPrice
}

object PlansCatalog {
    val PLAY_SUBSCRIPTIONS_URL: String = BillingProducts.PLAY_SUBSCRIPTIONS_URL

    val personalPlans: List<SubscriptionPlan> = listOf(
        SubscriptionPlan(
            tier = PlanTier.CORE,
            name = "Core",
            audience = PlanAudience.PERSONAL,
            summary = "Essential on-device checks included on your phone.",
            features = listOf(
                "PassGen, Photo Cleaner & Password Leak Check",
                "Camera QR Scan, Fake Email & Phone Wiretap Check",
                "Manual Scam Shield text check & single Shadow Map scans",
            ),
        ),
        SubscriptionPlan(
            tier = PlanTier.SHIELD,
            name = "Shield",
            audience = PlanAudience.PERSONAL,
            summary = "Real-time personal protection against scam messages & hidden cameras.",
            features = listOf(
                "Live Scam Shield for incoming SMS & WhatsApp alerts",
                "Room Sweep Magnetic & Wi-Fi camera scans",
                "Continuous personal breach & domain alerts",
            ),
        ),
    )

    val businessPlans: List<SubscriptionPlan> = listOf(
        SubscriptionPlan(
            tier = PlanTier.COMMAND,
            name = "Command",
            audience = PlanAudience.BUSINESS,
            summary = "Multi-domain attack-surface & store watch for founders and teams.",
            features = listOf(
                "Everything in Shield on Android",
                "Multi-domain Shadow Map & email spoofing watch",
                "AI app & online store exposure alerts",
            ),
        ),
        SubscriptionPlan(
            tier = PlanTier.APEX,
            name = "Apex",
            audience = PlanAudience.BUSINESS,
            summary = "Full organisation watch across domains, stores & client sites.",
            features = listOf(
                "Everything in Command",
                "Organisation-wide attack-surface monitoring",
                "Priority takedown playbooks & weekly reports",
            ),
        ),
    )

    val allPlans: List<SubscriptionPlan> = personalPlans + businessPlans
}
