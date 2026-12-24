package com.solwhalelabs.app.data

enum class PlanAudience { PERSONAL, BUSINESS }

data class SubscriptionPlan(
    val id: String,
    val name: String,
    val price: String,
    val summary: String,
    val audience: PlanAudience,
    val isCurrent: Boolean = false,
    val actionLabel: String? = null,
    val url: String? = null,
)

data class OneTimeLockdown(
    val id: String,
    val name: String,
    val price: String,
    val summary: String,
    val url: String,
)

object PlansCatalog {
    const val SERVICES_BASE = "https://solwhalelabs.com/services/"
    const val CURRENT_PLAN_NAME = "Core"

    val monthlyPlans: List<SubscriptionPlan> = listOf(
        SubscriptionPlan(
            id = "core",
            name = "Core",
            price = "$0",
            summary = "Included on device",
            audience = PlanAudience.PERSONAL,
            isCurrent = true,
        ),
        SubscriptionPlan(
            id = "shield",
            name = "Shield",
            price = "$19/mo",
            summary = "Continuous website & email monitoring",
            audience = PlanAudience.PERSONAL,
            actionLabel = "Select Shield",
            url = SERVICES_BASE + "#personal",
        ),
        SubscriptionPlan(
            id = "command",
            name = "Command",
            price = "$49/mo",
            summary = "AI app & API watch",
            audience = PlanAudience.BUSINESS,
            actionLabel = "Select Command",
            url = SERVICES_BASE + "#business",
        ),
        SubscriptionPlan(
            id = "apex",
            name = "Apex",
            price = "$99/mo",
            summary = "Multi-domain agency watch",
            audience = PlanAudience.BUSINESS,
            actionLabel = "Select Apex",
            url = SERVICES_BASE + "#business",
        ),
    )

    val oneTimeLockdowns: List<OneTimeLockdown> = listOf(
        OneTimeLockdown(
            id = "fake-invoice-lockdown",
            name = "Fake Invoice & Email Lockdown",
            price = "$99",
            summary = "Full SPF, DKIM & DMARC hardening",
            url = SERVICES_BASE + "#one-time",
        ),
        OneTimeLockdown(
            id = "ai-app-lockdown",
            name = "AI App Lockdown",
            price = "$149",
            summary = "Close exposed keys, routes & tables",
            url = SERVICES_BASE + "#one-time",
        ),
        OneTimeLockdown(
            id = "store-checkout-lockdown",
            name = "Store Checkout Lockdown",
            price = "$149",
            summary = "Harden storefront scripts & admin",
            url = SERVICES_BASE + "#one-time",
        ),
        OneTimeLockdown(
            id = "ddos-hardening-lockdown",
            name = "DDoS Hardening Lockdown",
            price = "$249",
            summary = "Edge rate limits & origin shielding",
            url = SERVICES_BASE + "#one-time",
        ),
    )

    fun plansFor(audience: PlanAudience): List<SubscriptionPlan> =
        monthlyPlans.filter { it.audience == audience }
}
