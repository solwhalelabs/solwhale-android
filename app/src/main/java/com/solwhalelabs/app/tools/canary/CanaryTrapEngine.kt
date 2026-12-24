package com.solwhalelabs.app.tools.canary

import java.security.SecureRandom
import java.util.Locale

enum class CanaryTemplate(val label: String, val defaultTitle: String) {
    TAX_FOLDER("Tax Folder Decoy", "Tax Folder Decoy"),
    SEED_NOTE("Fake Backup Seed Note", "Fake Backup Seed Note"),
    HR_DOC("HR Salary Doc", "HR Salary Doc"),
    CUSTOM("Custom Decoy Note", "Custom Canary Trap"),
}

data class CanaryTrapEntry(
    val id: String,
    val label: String,
    val template: CanaryTemplate,
    val tokenId: String,
    val alertUrl: String,
    val decoyBody: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

/**
 * Pure-Kotlin generator for 100% legal defensive canary traps and decoy notes.
 * Users plant these inside their own folders, notes, or inbox to spot unauthorised access.
 */
object CanaryTrapEngine {
    private const val ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"

    fun generateTokenId(rng: SecureRandom = SecureRandom()): String {
        val sb = StringBuilder("sw-c-")
        repeat(12) {
            sb.append(ALPHABET[rng.nextInt(ALPHABET.length)])
        }
        return sb.toString()
    }

    /**
     * Builds the canary URL using the user's own HTTPS alert/webhook base URL when provided,
     * or a clearly marked placeholder link they can point to their own alert endpoint.
     */
    fun buildTrapUrl(tokenId: String, customBaseUrl: String? = null): String {
        val clean = customBaseUrl?.trim().orEmpty()
        if (clean.startsWith("https://", ignoreCase = true) && clean.length > 10) {
            val base = clean.trimEnd('/')
            return if (base.contains("?")) "$base&canary=$tokenId" else "$base/$tokenId"
        }
        return "https://your-alert-endpoint.example/canary/$tokenId"
    }

    fun buildDecoyNote(label: String, template: CanaryTemplate, trapUrl: String): String = when (template) {
        CanaryTemplate.TAX_FOLDER -> """
            # $label — Archived Statements
            Reference copy stored for annual review.
            Full spreadsheet and receipt archive:
            $trapUrl
        """.trimIndent()
        CanaryTemplate.SEED_NOTE -> """
            # $label — Recovery Reference
            Cold storage backup instructions and vault index:
            $trapUrl
            Do not share this document.
        """.trimIndent()
        CanaryTemplate.HR_DOC -> """
            # $label — Compensation Schedule
            Updated payroll and bonus breakdown document:
            $trapUrl
        """.trimIndent()
        CanaryTemplate.CUSTOM -> """
            # $label
            Document reference link:
            $trapUrl
        """.trimIndent()
    }

    fun placementGuide(template: CanaryTemplate): List<String> = when (template) {
        CanaryTemplate.TAX_FOLDER -> listOf(
            "Save the decoy note as a PDF or text file inside your cloud drive or Documents folder.",
            "Point the alert link at your own webhook or alert inbox so any click notifies you immediately.",
            "Never open the link yourself once planted — any hit means someone else browsed your files.",
        )
        CanaryTemplate.SEED_NOTE -> listOf(
            "Place the decoy note in a notes app or email draft alongside an obvious title like 'Wallet Backup'.",
            "Keep your real recovery phrases completely offline on paper or hardware — never in notes.",
            "If your alert endpoint triggers, assume that device or cloud account has been accessed and rotate logins.",
        )
        CanaryTemplate.HR_DOC -> listOf(
            "Store the decoy file in a shared drive folder or email inbox you want to monitor.",
            "Avoid clicking the link yourself after planting it.",
            "If an alert fires, check recent account sign-in activity and revoke unknown sessions.",
        )
        CanaryTemplate.CUSTOM -> listOf(
            "Paste the decoy note into a folder, cloud doc, or draft email that only you should open.",
            "Use your own HTTPS webhook URL so you receive an instant ping if the link is visited.",
            "Treat any unexpected hit as an early warning to lock down that account.",
        )
    }

    fun isValidCustomAlertUrl(raw: String): Boolean {
        val t = raw.trim().lowercase(Locale.ROOT)
        return t.isEmpty() || (t.startsWith("https://") && t.length > 12 && !t.contains(" "))
    }
}
