package com.solwhalelabs.app

import com.solwhalelabs.app.tools.brokers.BrokerProfileState
import com.solwhalelabs.app.tools.brokers.DataBrokerProfileStore
import com.solwhalelabs.app.tools.leakwatch.LeakItemCategory
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.tools.quickcheck.QuickCheckEngine
import com.solwhalelabs.app.tools.quickcheck.QuickCheckStepState
import com.solwhalelabs.app.tools.wifiradar.RouterCheckTone
import com.solwhalelabs.app.tools.wifiradar.WifiRouterCheckEngine
import com.solwhalelabs.app.tools.wifiradar.WifiRouterSnapshot
import com.solwhalelabs.app.ui.APP_VERSION_LABEL
import com.solwhalelabs.app.vault.AesGcmCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SolWhaleV210UnitTest {

    @Test
    fun versionLabelIs210() {
        assertEquals("2.3.0", APP_VERSION_LABEL)
    }

    @Test
    fun quickCheckInitializesFourStepsAndSummarizesAllClear() {
        val initial = QuickCheckEngine.initialRows()
        assertEquals(4, initial.size)
        val running = QuickCheckEngine.summarize(initial)
        assertEquals(QuickCheckStepState.CHECKING, running.overallState)

        val allOk = initial.map { it.copy(state = QuickCheckStepState.OK, statusLabel = "OK") }
        val done = QuickCheckEngine.summarize(allOk)
        assertEquals(QuickCheckStepState.OK, done.overallState)
        assertEquals("All Clear", done.headline)
        assertEquals(4, done.completedCount)
    }

    @Test
    fun quickCheckEscalatesToRiskWhenAnyStepHasRisk() {
        val rows = QuickCheckEngine.initialRows().mapIndexed { idx, row ->
            if (idx == 1) row.copy(state = QuickCheckStepState.RISK, statusLabel = "Risk")
            else row.copy(state = QuickCheckStepState.OK, statusLabel = "OK")
        }
        val summary = QuickCheckEngine.summarize(rows)
        assertEquals(QuickCheckStepState.RISK, summary.overallState)
        assertEquals("Action Needed", summary.headline)
    }

    @Test
    fun wifiRouterEngineEvaluatesOpenWifiAsRiskAndWpa3WithDoTAsOk() {
        val clean = WifiRouterCheckEngine.evaluate(
            WifiRouterSnapshot(
                connected = true,
                isWifi = true,
                ssid = "HomeMesh",
                securityLabel = "WPA3",
                isOpenOrWeak = false,
                localIp = "192.168.1.42",
                gatewayIp = "192.168.1.1",
                dnsServers = listOf("1.1.1.1"),
                privateDnsActive = true,
                nearbyNetworkCount = 4,
                duplicateSsidCount = 0,
            ),
        )
        assertEquals(RouterCheckTone.OK, clean.overallTone)
        assertEquals(6, clean.items.size)

        val openWifi = WifiRouterCheckEngine.evaluate(
            WifiRouterSnapshot(
                connected = true,
                isWifi = true,
                ssid = "Airport_WiFi",
                securityLabel = "Open (unencrypted)",
                isOpenOrWeak = true,
                localIp = "10.0.0.22",
                gatewayIp = "10.0.0.1",
                dnsServers = listOf("10.0.0.1"),
                privateDnsActive = false,
                nearbyNetworkCount = 12,
                duplicateSsidCount = 2,
            ),
        )
        assertEquals(RouterCheckTone.RISK, openWifi.overallTone)
    }

    @Test
    fun leakWatchCategoriesHaveCleanPlaceholdersWithoutDummyUkNumber() {
        assertFalse(LeakItemCategory.PHONE.placeholder.contains("+44"))
        assertEquals("Phone number", LeakItemCategory.PHONE.placeholder)
        assertEquals("Email address", LeakItemCategory.EMAIL.placeholder)
        assertEquals("Street & postcode", LeakItemCategory.ADDRESS.placeholder)
        assertEquals("Card number", LeakItemCategory.BANK_CARD.placeholder)
    }

    @Test
    fun dataBrokerProfileStoreEncryptsAndWipesCleanly() {
        val mem = object : VaultBlobStore {
            var raw: String? = null
            override fun readBlob(): String? = raw
            override fun writeBlob(value: String) { raw = value }
            override fun clear() { raw = null }
        }
        val codec = AesGcmCodec.withRawKey(ByteArray(32) { (it * 5 + 3).toByte() })
        val store = DataBrokerProfileStore(mem, codec)
        store.save(
            BrokerProfileState(
                fullName = "Alex Taylor",
                email = "alex@example.net",
                requestedDates = mapOf("whitepages" to "2026-12-24"),
            ),
        )
        assertTrue("Stored blob must be encrypted", mem.raw != null && !mem.raw!!.contains("Alex Taylor"))
        val loaded = store.load()
        assertEquals("Alex Taylor", loaded.fullName)
        assertEquals("alex@example.net", loaded.email)
        assertEquals("2026-12-24", loaded.requestedDates["whitepages"])

        store.wipeAll()
        assertEquals("", store.load().fullName)
    }

    @Test
    fun usernameHunterNeverFalsePositivesOpaqueSpaShells() {
        val spaHtml = "<html><head><title>X</title></head><body>JavaScript is not available</body></html>"
        assertEquals(
            com.solwhalelabs.app.tools.username.HandleStatus.UNCONFIRMED,
            com.solwhalelabs.app.tools.username.UsernameHunterEngine.classifyHttpResponse("X", 200, spaHtml),
        )
        assertEquals(
            com.solwhalelabs.app.tools.username.HandleStatus.UNCONFIRMED,
            com.solwhalelabs.app.tools.username.UsernameHunterEngine.classifyHttpResponse("TikTok", 200, spaHtml),
        )
        assertEquals(
            com.solwhalelabs.app.tools.username.HandleStatus.UNCONFIRMED,
            com.solwhalelabs.app.tools.username.UsernameHunterEngine.classifyHttpResponse("Instagram", 200, spaHtml),
        )
        assertEquals(
            com.solwhalelabs.app.tools.username.HandleStatus.UNCONFIRMED,
            com.solwhalelabs.app.tools.username.UsernameHunterEngine.classifyHttpResponse("Twitch", 200, spaHtml),
        )
    }

    @Test
    fun canaryTrapEngineHasNoDeadExampleDefaultUrl() {
        val blankUrl = com.solwhalelabs.app.tools.canary.CanaryTrapEngine.buildTrapUrl("sw-c-123", "")
        assertFalse(blankUrl.contains(".example"))
        val realUrl = com.solwhalelabs.app.tools.canary.CanaryTrapEngine.buildTrapUrl("sw-c-123", "https://ntfy.sh/test-canary")
        assertEquals("https://ntfy.sh/test-canary/sw-c-123", realUrl)
    }

    @Test
    fun securityF01_pkceStateConsumedOnceAndRejectsWrongState() {
        val pkce = com.solwhalelabs.app.auth.OAuthPkceStore.createChallenge()
        assertTrue(pkce.state.length >= 32)
        assertTrue(pkce.codeChallenge.length >= 32)
        assertEquals(null, com.solwhalelabs.app.auth.OAuthPkceStore.consumeVerifier("wrong-state"))
        assertEquals(pkce.codeVerifier, com.solwhalelabs.app.auth.OAuthPkceStore.consumeVerifier(pkce.state))
        assertEquals(null, com.solwhalelabs.app.auth.OAuthPkceStore.consumeVerifier(pkce.state))
    }

    @Test
    fun qaF08_qrDetonatorAllowsFdicAndFcbarcelonaButBlocksIpv6Ula() {
        assertFalse(com.solwhalelabs.app.tools.qr.QrLinkDetonatorEngine.isBlockedLocalHost("fdic.gov"))
        assertFalse(com.solwhalelabs.app.tools.qr.QrLinkDetonatorEngine.isBlockedLocalHost("fcbarcelona.com"))
        assertTrue(com.solwhalelabs.app.tools.qr.QrLinkDetonatorEngine.isBlockedLocalHost("fc00::1"))
        assertTrue(com.solwhalelabs.app.tools.qr.QrLinkDetonatorEngine.isBlockedLocalHost("fd12:3456::1"))
    }

    @Test
    fun qaF07_scamScannerDoesNotFlagLegitimateOtpSms() {
        val res = com.solwhalelabs.app.tools.scam.ScamScannerEngine.analyse("Your bank one-time code is 482910. Do not share it.")
        assertEquals(com.solwhalelabs.app.tools.scam.ScamVerdict.NO_COMMON_RED_FLAGS, res.verdict)
    }

    @Test
    fun qaF10_fakeEmailExtractsFinalSenderDomain() {
        val dom = com.solwhalelabs.app.tools.emailcheck.FakeEmailEngine.domainOfAddress(
            "\"PayPal <security@paypal.com>\" <phish@evil-example.xyz>",
        )
        assertEquals("evil-example.xyz", dom)
    }

    @Test
    fun qaF11_spoofDomainTreatsPctZeroAsWeak() {
        val rep = com.solwhalelabs.app.tools.spoof.SpoofDomainAnalyzer.evaluate(
            domain = "example.com",
            spfTxts = listOf("v=spf1 -all"),
            dmarcTxts = listOf("v=DMARC1; p=reject; pct=0"),
            foundDkimSelectors = listOf("google"),
        )
        assertFalse(rep.dmarc.strong)
    }

    @Test
    fun securityF05_vaultPinLockoutTriggersAfterFiveFailures() {
        val mem = mutableMapOf<String, String>()
        val kv = object : com.solwhalelabs.app.vault.PinKvStore {
            override fun getString(key: String) = mem[key]
            override fun putString(key: String, value: String) { mem[key] = value }
            override fun remove(key: String) { mem.remove(key) }
            override fun clear() { mem.clear() }
        }
        val mgr = com.solwhalelabs.app.vault.VaultLockManager(kv)
        assertTrue(mgr.setPin("135790"))
        val t0 = 1_000_000L
        repeat(5) { assertEquals(null, mgr.unlockWithPin("000000", nowMs = t0)) }
        assertTrue(mgr.lockoutRemainingSeconds(t0) >= 30L)
        assertEquals(null, mgr.unlockWithPin("135790", nowMs = t0 + 1000L))
        assertEquals(com.solwhalelabs.app.vault.VaultUnlockMode.REAL, mgr.unlockWithPin("135790", nowMs = t0 + 35_000L))
    }
}
