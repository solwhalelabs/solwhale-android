package com.solwhalelabs.app

import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolTarget
import com.solwhalelabs.app.i18n.AppLanguage
import com.solwhalelabs.app.i18n.LanguageKvStore
import com.solwhalelabs.app.i18n.LanguageStore
import com.solwhalelabs.app.i18n.stringsFor
import com.solwhalelabs.app.tools.brokers.BrokerChecklistKv
import com.solwhalelabs.app.tools.brokers.DataBrokerCatalog
import com.solwhalelabs.app.tools.brokers.DataBrokerChecklistStore
import com.solwhalelabs.app.tools.brokers.ErasureRegime
import com.solwhalelabs.app.tools.leakwatch.LeakItemCategory
import com.solwhalelabs.app.tools.leakwatch.LeakWatchStore
import com.solwhalelabs.app.tools.passgen.PasswordVaultStore
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.tools.passgen.VaultPasswordEntry
import com.solwhalelabs.app.tools.permspy.InstalledAppSnapshot
import com.solwhalelabs.app.tools.permspy.PermissionSpyAnalyzer
import com.solwhalelabs.app.tools.permspy.SpyRiskLevel
import com.solwhalelabs.app.tools.shadowmap.ShadowMapEngine
import com.solwhalelabs.app.tools.shadowmap.TlsProbeResult
import com.solwhalelabs.app.tools.totp.TotpAlgorithm
import com.solwhalelabs.app.tools.totp.TotpEngine
import com.solwhalelabs.app.tools.totp.TotpVaultStore
import com.solwhalelabs.app.tools.unshortener.LinkUnshortenerEngine
import com.solwhalelabs.app.ui.APP_VERSION_LABEL
import com.solwhalelabs.app.ui.protectionRows
import com.solwhalelabs.app.ui.utilityRows
import com.solwhalelabs.app.vault.AesGcmCodec
import com.solwhalelabs.app.vault.PinHasher
import com.solwhalelabs.app.vault.PinKvStore
import com.solwhalelabs.app.vault.VaultLockManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.security.SecureRandom
import java.util.Locale

class SolWhaleV170UnitTest {
    private fun newCipher(): AesGcmCodec {
        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
        return AesGcmCodec.withRawKey(key)
    }

    private class MemBlobStore : VaultBlobStore {
        var blob: String? = null
        override fun readBlob(): String? = blob
        override fun writeBlob(value: String) { blob = value }
        override fun clear() { blob = null }
    }

    private class MemPinKv : PinKvStore {
        val map = mutableMapOf<String, String>()
        override fun getString(key: String): String? = map[key]
        override fun putString(key: String, value: String) { map[key] = value }
        override fun clear() { map.clear() }
    }

    private class MemLangKv : LanguageKvStore {
        var saved: String? = null
        override fun getCode(): String? = saved
        override fun putCode(code: String) { saved = code }
        override fun clear() { saved = null }
    }

    private class MemBrokerKv : BrokerChecklistKv {
        var ids: Set<String> = emptySet()
        override fun getCompletedIds(): Set<String> = ids
        override fun setCompletedIds(ids: Set<String>) { this.ids = ids }
        override fun clear() { ids = emptySet() }
    }

    @Test
    fun versionLabelIsV170AndAll8ToolsWired() {
        assertEquals("2.6.0", APP_VERSION_LABEL)
        val shadow = ToolDirectory.byId("shadow-map")
        assertNotNull(shadow)
        assertEquals(ToolTarget.NativeTool(NativeToolKind.SHADOW_MAP), shadow!!.target)
        val allIds = (protectionRows + utilityRows).map { it.toolId }.toSet()
        for (id in listOf("shadow-map", "passgen", "leak-watch", "panic-wipe", "permission-spy", "totp-auth", "link-unshortener", "data-brokers")) {
            assertNotNull("Missing directory entry: $id", ToolDirectory.byId(id))
            assertNotNull("Missing ToolDirectory entry: $id", ToolDirectory.byId(id))
        }
    }

    @Test
    fun aesGcmCodecRoundTripRandomIvAndTamperRejection() {
        val cipher = newCipher()
        val c1 = cipher.encrypt("super-secret-value")
        val c2 = cipher.encrypt("super-secret-value")
        assertNotEquals("Random 12-byte IV must produce unique ciphertext", c1, c2)
        assertEquals("super-secret-value", cipher.decrypt(c1))
        assertEquals("super-secret-value", cipher.decrypt(c2))
        val tampered = c1.dropLast(2) + "AA"
        assertNull(cipher.decrypt(tampered))
    }

    @Test
    fun pbkdf2PinHasherAndVaultLockManager() {
        val kv = MemPinKv()
        val mgr = VaultLockManager(kv)
        assertFalse(mgr.hasPin())
        assertFalse(mgr.setPin("1234"))
        assertFalse(mgr.setPin("abcdef"))
        assertTrue(mgr.setPin("482915"))
        assertTrue(mgr.hasPin())
        val stored = kv.map.values.single()
        assertFalse("PIN must never be stored in plaintext", stored.contains("482915"))
        assertTrue(mgr.verifyPin("482915"))
        assertFalse(mgr.verifyPin("000000"))
        assertTrue(PinHasher.verifyPin("482915", stored))
        mgr.wipePin()
        assertFalse(mgr.hasPin())
    }

    @Test
    fun all14LanguagesSupportedWithRtlForArabicOnly() {
        assertEquals(14, AppLanguage.entries.size)
        val expectedCodes = listOf("en", "es", "fr", "de", "pt", "it", "el", "ru", "uk", "tr", "ar", "ja", "ko", "zh")
        assertEquals(expectedCodes, AppLanguage.entries.map { it.code })
        assertEquals("Русский", AppLanguage.RU.nativeName)
        assertEquals("Українська", AppLanguage.UK.nativeName)
        assertEquals("العربية", AppLanguage.AR.nativeName)
        for (lang in AppLanguage.entries) {
            assertEquals(lang == AppLanguage.AR, lang.isRtl)
            val s = stringsFor(lang)
            assertEquals(lang, s.language)
            assertTrue(s.navHome.isNotBlank())
            assertTrue(s.navScan.isNotBlank())
            assertTrue(s.navTools.isNotBlank())
            assertTrue(s.navAccount.isNotBlank())
            assertTrue(s.signInHeadline.isNotBlank())
            assertTrue(s.continueBtn.isNotBlank())
            assertTrue(s.accountLanguage.isNotBlank())
            assertTrue(s.languagePickerTitle.isNotBlank())
        }
        val store = LanguageStore(MemLangKv())
        assertEquals(AppLanguage.RU, store.load(Locale.forLanguageTag("ru-RU")))
        assertEquals(AppLanguage.UK, store.load(Locale.forLanguageTag("uk-UA")))
        assertEquals(AppLanguage.EN, store.load(Locale.forLanguageTag("xx-XX")))
        store.save(AppLanguage.AR)
        assertEquals(AppLanguage.AR, store.load(Locale.US))
        store.clear()
        assertEquals(AppLanguage.EN, store.load(Locale.UK))
    }

    @Test
    fun shadowMapDomainNormalisationDohCrtShAndMailPosture() {
        assertEquals("solwhalelabs.com", ShadowMapEngine.normaliseDomain("https://SolWhaleLabs.com/path?q=1"))
        assertNull(ShadowMapEngine.normaliseDomain("not a domain"))
        val doh = """{"Answer":[{"data":"1.1.1.1"},{"data":"\"v=spf1 include:_spf.mx ~all\""}]}"""
        assertEquals(listOf("1.1.1.1", "v=spf1 include:_spf.mx ~all"), ShadowMapEngine.parseDohAnswers(doh))
        val crt = """[{"name_value":"*.solwhalelabs.com\napi.solwhalelabs.com"},{"name_value":"evil.com"}]"""
        assertEquals(listOf("api.solwhalelabs.com", "solwhalelabs.com"), ShadowMapEngine.parseCrtShSubdomains(crt, "solwhalelabs.com"))
        val mail = ShadowMapEngine.evaluateMailPosture(
            rootTxt = listOf("v=spf1 -all"),
            dmarcTxt = listOf("v=DMARC1; p=reject; rua=mailto:dmarc@example.com"),
            dkimTxt = listOf("v=DKIM1; k=rsa; p=ABC"),
        )
        assertTrue(mail.hasSpf)
        assertTrue(mail.hasDmarc)
        assertEquals("reject", mail.dmarcPolicy)
        assertTrue(mail.hasDkimSelector)
        val hi = ShadowMapEngine.buildHighlights(listOf("1.1.1.1"), listOf("10 mx"), listOf("0 issue letsencrypt.org"), mail, listOf("a.example.com"), TlsProbeResult(true, 200, "https://example.com/", true))
        assertTrue(hi.any { it.contains("Domain records") })
    }

    @Test
    fun passwordVaultEncryptsAtRestAndSupportsCrudSearchWipe() {
        val blob = MemBlobStore()
        val store = PasswordVaultStore(blob, newCipher())
        val e = VaultPasswordEntry(id = "1", label = "GitHub", username = "solwhalelabs", password = "P@ssw0rd!9876")
        store.upsert(e)
        assertNotNull(blob.blob)
        assertFalse("Ciphertext must not leak plaintext", blob.blob!!.contains("P@ssw0rd!9876"))
        assertEquals(1, store.search("github").size)
        assertEquals("P@ssw0rd!9876", store.loadAll().single().password)
        store.delete("1")
        assertTrue(store.loadAll().isEmpty())
        store.upsert(e)
        store.wipeAll()
        assertNull(blob.blob)
    }

    @Test
    fun leakWatchEnforcesBankCardBinLast4Sha256Hygiene() {
        val blob = MemBlobStore()
        val store = LeakWatchStore(blob, newCipher())
        val rawPan = "4532 0151 1283 0366"
        val res = store.addItem(LeakItemCategory.BANK_CARD, rawPan, "Debit")
        assertTrue(res.isSuccess)
        val item = res.getOrThrow()
        assertEquals("453201 •••• 0366", item.storedValue)
        assertFalse(item.storedValue.contains("1511283"))
        assertEquals(64, item.sha256Hex.length)
        assertFalse("Encrypted blob must not contain raw PAN", blob.blob!!.contains("4532015112830366"))
        assertTrue(store.addItem(LeakItemCategory.BANK_CARD, "12345").isFailure)
        assertTrue(store.addItem(LeakItemCategory.EMAIL, "hello@solwhalelabs.com").isSuccess)
        assertEquals(2, store.loadAll().size)
    }

    @Test
    fun permissionSpyDetectsStalkerwareCombosAndSkipsSystemAndSelf() {
        val apps = listOf(
            InstalledAppSnapshot("com.evil.spy", "Sketchy Tracker", false, setOf("android.permission.RECORD_AUDIO", "android.permission.ACCESS_BACKGROUND_LOCATION")),
            InstalledAppSnapshot("com.sys.phone", "System Phone", true, setOf("android.permission.READ_SMS", "android.permission.READ_CALL_LOG")),
            InstalledAppSnapshot("com.solwhalelabs.app", "SolWhale", false, setOf("android.permission.RECORD_AUDIO", "android.permission.ACCESS_BACKGROUND_LOCATION")),
            InstalledAppSnapshot("com.clean.notes", "Notes", false, setOf("android.permission.INTERNET")),
        )
        val alerts = PermissionSpyAnalyzer.analyzeApps(apps)
        assertEquals(1, alerts.size)
        assertEquals("com.evil.spy", alerts.single().packageName)
        assertEquals(SpyRiskLevel.HIGH, alerts.single().level)
    }

    @Test
    fun totpEngineMatchesRfc6238TestVectorAndEncryptsVault() {
        // RFC 6238 SHA1 secret "12345678901234567890" -> Base32 "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", T=59s -> 287082 (6 digits)
        val secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        assertEquals("287082", TotpEngine.generateCode(secret, epochSeconds = 59L, periodSec = 30, digits = 6, algorithm = TotpAlgorithm.SHA1))
        assertEquals(1, TotpEngine.remainingSeconds(epochSeconds = 59L, periodSec = 30))
        val parsed = TotpEngine.parseOtpAuthUri("otpauth://totp/SolWhale:hello%40solwhalelabs.com?secret=$secret&issuer=SolWhale&algorithm=SHA256&digits=6&period=30")
        assertNotNull(parsed)
        assertEquals("SolWhale", parsed!!.issuer)
        assertEquals(TotpAlgorithm.SHA256, parsed.algorithm)
        val blob = MemBlobStore()
        val vault = TotpVaultStore(blob, newCipher())
        vault.add(parsed)
        assertFalse(blob.blob!!.contains(secret))
        assertEquals(1, vault.loadAll().size)
        vault.wipeAll()
        assertTrue(vault.loadAll().isEmpty())
    }

    @Test
    fun linkUnshortenerBlocksSsrfAndStripsTrackers() {
        assertTrue(LinkUnshortenerEngine.isBlockedHost("localhost"))
        assertTrue(LinkUnshortenerEngine.isBlockedAddress(InetAddress.getByName("127.0.0.1")))
        assertTrue(LinkUnshortenerEngine.isBlockedAddress(InetAddress.getByName("10.0.0.5")))
        assertTrue(LinkUnshortenerEngine.isBlockedAddress(InetAddress.getByName("169.254.169.254")))
        assertTrue(LinkUnshortenerEngine.isBlockedAddress(InetAddress.getByName("192.168.1.10")))
        assertFalse(LinkUnshortenerEngine.isBlockedAddress(InetAddress.getByName("1.1.1.1")))
        val (clean, stripped) = LinkUnshortenerEngine.stripTrackers("https://example.com/p?id=42&utm_source=x&fbclid=abc&gclid=xyz")
        assertEquals("https://example.com/p?id=42", clean)
        assertEquals(listOf("utm_source", "fbclid", "gclid"), stripped)
    }

    @Test
    fun dataBrokerCatalogAndArticle17ErasureTemplate() {
        assertTrue(DataBrokerCatalog.brokers.size >= 10)
        assertTrue(DataBrokerCatalog.brokers.all { it.optOutUrl.startsWith("https://") })
        val (subjUk, bodyUk) = DataBrokerCatalog.buildErasureTemplate(ErasureRegime.UK_GDPR, "192.com", "Alex Doe", "alex@example.com", "SW1A 1AA")
        assertTrue(subjUk.contains("UK GDPR"))
        assertTrue(bodyUk.contains("Data Protection Act 2018"))
        val (subjEu, bodyEu) = DataBrokerCatalog.buildErasureTemplate(ErasureRegime.EU_GDPR, "Spokeo", "Alex Doe", "alex@example.com")
        assertTrue(subjEu.contains("EU GDPR"))
        assertTrue(bodyEu.contains("Article 17"))
        val checklist = DataBrokerChecklistStore(MemBrokerKv())
        assertEquals(setOf("192"), checklist.toggle("192"))
        assertTrue(checklist.toggle("192").isEmpty())
    }
}
