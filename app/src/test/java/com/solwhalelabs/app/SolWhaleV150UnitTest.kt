package com.solwhalelabs.app

import com.solwhalelabs.app.billing.BillingProducts
import com.solwhalelabs.app.billing.BillingState
import com.solwhalelabs.app.billing.PlanTier
import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.PlansCatalog
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV150UnitTest {

    @Test
    fun billingProducts_matchExactPlayConsoleIdsAndFallbackPrices() {
        assertEquals(
            listOf("solwhale_shield_monthly", "solwhale_command_monthly", "solwhale_apex_monthly"),
            BillingProducts.ALL_SUBSCRIPTION_IDS,
        )
        assertEquals("$0", PlanTier.CORE.fallbackPrice)
        assertEquals("$19/mo", PlanTier.SHIELD.fallbackPrice)
        assertEquals("$49/mo", PlanTier.COMMAND.fallbackPrice)
        assertEquals("$99/mo", PlanTier.APEX.fallbackPrice)
        assertNull(PlanTier.CORE.productId)
        assertEquals("https://play.google.com/store/account/subscriptions", BillingProducts.PLAY_SUBSCRIPTIONS_URL)
    }

    @Test
    fun resolveHighestTier_enforcesPrecedenceAndShieldAccessGating() {
        assertEquals(PlanTier.CORE, BillingProducts.resolveHighestTier(emptyList()))
        assertEquals(PlanTier.CORE, BillingProducts.resolveHighestTier(listOf("unknown_sku")))
        assertEquals(PlanTier.SHIELD, BillingProducts.resolveHighestTier(listOf(BillingProducts.SHIELD_MONTHLY)))
        assertEquals(
            PlanTier.COMMAND,
            BillingProducts.resolveHighestTier(listOf(BillingProducts.SHIELD_MONTHLY, BillingProducts.COMMAND_MONTHLY)),
        )
        assertEquals(
            PlanTier.APEX,
            BillingProducts.resolveHighestTier(
                listOf(BillingProducts.SHIELD_MONTHLY, BillingProducts.APEX_MONTHLY, BillingProducts.COMMAND_MONTHLY),
            ),
        )

        assertFalse(PlanTier.CORE.hasShieldAccess)
        assertTrue(PlanTier.SHIELD.hasShieldAccess)
        assertTrue(PlanTier.COMMAND.hasShieldAccess)
        assertTrue(PlanTier.APEX.hasShieldAccess)
    }

    @Test
    fun formatPrice_usesLivePlayPriceWhenAvailableAndFallsBackOtherwise() {
        val live = mapOf(BillingProducts.SHIELD_MONTHLY to "£14.99/mo")
        assertEquals("£14.99/mo", BillingProducts.formatPrice(PlanTier.SHIELD, live))
        assertEquals("$49/mo", BillingProducts.formatPrice(PlanTier.COMMAND, live))
        assertEquals("$0", BillingProducts.formatPrice(PlanTier.CORE, live))
        assertEquals(PlanTier.CORE, BillingState().activeTier)
    }

    @Test
    fun plansCatalog_isCleanPersonalAndBusinessPlaySubscriptions() {
        assertEquals(listOf("Core", "Shield"), PlansCatalog.personalPlans.map { it.name })
        assertEquals(listOf("Command", "Apex"), PlansCatalog.businessPlans.map { it.name })
        assertEquals(ToolTarget.NativeTool(NativeToolKind.PLANS), ToolDirectory.byId("ddos-bot-lockdown")?.target)
    }

    @Test
    fun mainSources_containZeroExternalCheckoutUrls() {
        val mainDir = File("src/main")
        val offending = mutableListOf<String>()
        mainDir.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .forEach { file ->
                val text = file.readText()
                if (text.contains("solwhalelabs.com/services", ignoreCase = true)) {
                    offending.add(file.path + " contains solwhalelabs.com/services")
                }
                if (text.contains("gumroad.com", ignoreCase = true)) {
                    offending.add(file.path + " contains gumroad.com")
                }
            }
        assertTrue("External checkout links found: $offending", offending.isEmpty())
    }
}
