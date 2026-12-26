package com.solwhalelabs.app

import com.solwhalelabs.app.community.CommunityParser
import com.solwhalelabs.app.community.CommunitySort
import com.solwhalelabs.app.community.Solflaire
import com.solwhalelabs.app.settings.AppLockPolicy
import com.solwhalelabs.app.settings.AutoLockTimeout
import com.solwhalelabs.app.settings.CommunityProfile
import com.solwhalelabs.app.settings.CommunityProfileValidator
import com.solwhalelabs.app.tools.disguise.DisguiseModeManager
import com.solwhalelabs.app.tools.disguise.DisguisePreset
import com.solwhalelabs.app.tools.passgen.PasswordVaultStore
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.tools.passgen.VaultPasswordEntry
import com.solwhalelabs.app.ui.APP_VERSION_LABEL
import com.solwhalelabs.app.ui.AppTab
import com.solwhalelabs.app.ui.resolveActiveSidebarId
import com.solwhalelabs.app.vault.AesGcmCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.GeneralSecurityException

class SolWhaleV280UnitTest {
    @Test
    fun versionAndManifestIncludeSolWhaleBlueAlias() {
        assertEquals("2.8.0", APP_VERSION_LABEL)
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 28"))
        assertTrue(gradle.contains("""versionName = "2.8.0""""))

        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""android:name=".LauncherSolWhale""""))
        assertTrue(manifest.contains("""android:name=".LauncherSolWhaleBlue""""))
        assertTrue(manifest.contains("""android:icon="@mipmap/ic_launcher_blue""""))
        assertTrue(manifest.contains("""android:name=".LauncherCalculator""""))
        assertTrue(manifest.contains("""android:name=".LauncherNotes""""))
    }

    @Test
    fun disguiseManagerEnablesTargetFirstAndPreservesAllAliases() {
        assertEquals(
            listOf("solwhale", "solwhale_blue", "calculator", "notes"),
            DisguisePreset.entries.map { it.id },
        )
        for (target in DisguisePreset.entries) {
            val ops = DisguiseModeManager.aliasOperationsFor(target)
            assertEquals(DisguisePreset.entries.size, ops.size)
            assertEquals(target.aliasClassName to true, ops.first())
            assertTrue(ops.drop(1).all { !it.second })
        }
    }

    @Test
    fun appLockPolicyHonorsColdStartAndAutoLockTimeouts() {
        assertFalse(AppLockPolicy.shouldLock(false, AutoLockTimeout.IMMEDIATE, 1000L, 999999L, true))
        assertTrue(AppLockPolicy.shouldLock(true, AutoLockTimeout.FIVE_MIN, 0L, 1000L, true))
        assertFalse(AppLockPolicy.shouldLock(true, AutoLockTimeout.FIVE_MIN, 0L, 1000L, false))
        assertTrue(AppLockPolicy.shouldLock(true, AutoLockTimeout.IMMEDIATE, 1000L, 1001L, false))
        assertFalse(AppLockPolicy.shouldLock(true, AutoLockTimeout.ONE_MIN, 1000L, 60_999L, false))
        assertTrue(AppLockPolicy.shouldLock(true, AutoLockTimeout.ONE_MIN, 1000L, 61_000L, false))
        assertFalse(AppLockPolicy.shouldLock(true, AutoLockTimeout.FIVE_MIN, 1000L, 300_999L, false))
        assertTrue(AppLockPolicy.shouldLock(true, AutoLockTimeout.FIVE_MIN, 1000L, 301_000L, false))
    }

    @Test
    fun communityParserHandlesPostsMediaRepliesVotesAndRelativeTime() {
        val postsJson = """
            {
              "ok": true,
              "posts": [
                {
                  "id": "post-1",
                  "author_handle": "solwhalelabs",
                  "is_team": true,
                  "category": "ideas",
                  "body": "SolWhale Blue icon is live\n\nSwitch to it in Settings.",
                  "upvotes": 14,
                  "reply_count": 3,
                  "created_at": "2026-12-26T10:00:00.000Z",
                  "viewer_voted": true,
                  "is_author": true,
                  "media_url": "https://auth.solwhalelabs.com/v1/community/media/abc.png",
                  "media_type": "image"
                }
              ]
            }
        """.trimIndent()

        val posts = CommunityParser.parsePostsResponse(postsJson)
        assertEquals(1, posts.size)
        val p = posts.first()
        assertEquals("post-1", p.id)
        assertTrue(p.isTeam)
        assertEquals("ideas", p.category)
        assertEquals(14, p.upvotes)
        assertEquals("https://auth.solwhalelabs.com/v1/community/media/abc.png", p.mediaUrl)
        assertEquals("image", p.mediaType)
        val (headline, detail) = p.splitHeadlineAndBody()
        assertEquals("SolWhale Blue icon is live", headline)
        assertEquals("Switch to it in Settings.", detail)

        val vote = CommunityParser.parseVoteResponse("""{"ok":true,"post_id":"post-1","upvotes":15,"viewer_voted":true}""")
        assertNotNull(vote)
        assertEquals(15, vote!!.upvotes)

        val media = CommunityParser.parseMediaUploadResponse("""{"ok":true,"media_url":"https://auth.solwhalelabs.com/m/1.mp4","media_type":"video"}""")
        assertNotNull(media)
        assertEquals("video", media!!.mediaType)

        assertEquals("Title\n\nBody text", CommunityParser.combineTitleAndBody("Title", "Body text"))
        val baseMs = java.time.Instant.parse("2026-12-26T10:00:00.000Z").toEpochMilli()
        assertEquals("5m", CommunityParser.formatRelativeTime("2026-12-26T10:00:00.000Z", baseMs + 5 * 60_000L))
        assertEquals(listOf("ideas", "bugs", "security", "general"), Solflaire.postFlaires.map { it.id })
        assertEquals(listOf("latest", "top"), CommunitySort.entries.map { it.id })
    }

    @Test
    fun profileValidatorAndNavigationIntegration() {
        assertNull(CommunityProfileValidator.validateHandle("whale_01"))
        assertNotNull(CommunityProfileValidator.validateHandle("ab"))
        assertNotNull(CommunityProfileValidator.validateHandle("bad handle!"))
        assertEquals("whale_01", CommunityProfileValidator.normalizeHandle("u/whale_01"))
        assertEquals(5, CommunityProfile.ACCENT_PALETTE.size)

        assertEquals("tab-community", resolveActiveSidebarId(AppTab.COMMUNITY, null, false))
        assertEquals("settings", resolveActiveSidebarId(AppTab.HOME, null, false, showSettings = true))
    }

    @Test
    fun passGenVaultCrashFixAndCorruptKeystoreRecovery() {
        // Verify PassGenToolScreen passes embeddedInScroll = true to VaultUnlockGate to prevent nested verticalScroll crash
        val pgSrc = File("src/main/java/com/solwhalelabs/app/ui/tools/PassGenToolScreen.kt").readText()
        assertTrue(pgSrc.contains("embeddedInScroll = true"))

        // Verify PasswordVaultStore recovers cleanly without crashing when Android Keystore throws GeneralSecurityException
        val mem = object : VaultBlobStore {
            var blob: String? = "corrupt-ciphertext"
            override fun readBlob(): String? = blob
            override fun writeBlob(value: String) { blob = value }
            override fun clear() { blob = null }
        }
        val throwingCipher = object : AesGcmCipher {
            override fun encrypt(plaintext: String): String = plaintext
            override fun decrypt(encoded: String): String? = throw GeneralSecurityException("Simulated keystore failure")
        }
        val store = PasswordVaultStore(mem, throwingCipher)
        assertEquals(emptyList<VaultPasswordEntry>(), store.loadAll())
    }

    @Test
    fun v280FilesContainZeroBannedWords() {
        val banned = Regex(
            "\\b(guarantee\\w*|audit\\w*|finding\\w*|beta|free|public(ly)?|exclusive|safe|safety|verified|coming\\s+soon|vip|private)\\b",
            RegexOption.IGNORE_CASE,
        )
        val targets = listOf(
            "src/main/java/com/solwhalelabs/app/ui/SettingsScreen.kt",
            "src/main/java/com/solwhalelabs/app/ui/CommunityScreen.kt",
            "src/main/java/com/solwhalelabs/app/ui/ProfileSetupScreen.kt",
            "src/main/java/com/solwhalelabs/app/ui/AppLockOverlay.kt",
            "src/main/java/com/solwhalelabs/app/tools/disguise/DisguiseModeManager.kt",
        )
        val stringLit = Regex("\"([^\"\\n\\r\\\\]{2,})\"")
        for (path in targets) {
            val content = File(path).readText()
            for (m in stringLit.findAll(content)) {
                val lit = m.groupValues[1]
                if (lit.startsWith("http") || lit.startsWith("/v1/") || lit.startsWith("com.solwhalelabs")) continue
                assertFalse("Banned word in " + path + ": " + lit, banned.containsMatchIn(lit))
            }
        }
    }
}
