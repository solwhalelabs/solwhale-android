package com.solwhalelabs.app.tools.quickcheck

enum class QuickCheckStepState { QUEUED, CHECKING, OK, REVIEW, RISK }

enum class QuickCheckTarget { WIRETAP, WIFI_ROUTER, PERMISSIONS, VAULT_LEAK_WATCH }

data class QuickCheckRow(
    val id: String,
    val title: String,
    val subtitle: String,
    val state: QuickCheckStepState,
    val statusLabel: String,
    val target: QuickCheckTarget,
)

data class QuickCheckSummary(
    val headline: String,
    val detail: String,
    val overallState: QuickCheckStepState,
    val completedCount: Int,
    val totalCount: Int,
)

object QuickCheckEngine {

    fun initialRows(): List<QuickCheckRow> = listOf(
        QuickCheckRow("device", "Device & Wiretap Check", "Checking debug, proxy, certificates & call-forwarding…", QuickCheckStepState.QUEUED, "Queued", QuickCheckTarget.WIRETAP),
        QuickCheckRow("wifi", "Wi-Fi & Router Check", "Checking connection, encryption, gateway & DNS…", QuickCheckStepState.QUEUED, "Queued", QuickCheckTarget.WIFI_ROUTER),
        QuickCheckRow("perms", "App Permissions Check", "Checking apps with mic, camera & location access…", QuickCheckStepState.QUEUED, "Queued", QuickCheckTarget.PERMISSIONS),
        QuickCheckRow("vault", "Vault & Leak Watch Status", "Checking local encrypted vault & watched items…", QuickCheckStepState.QUEUED, "Queued", QuickCheckTarget.VAULT_LEAK_WATCH),
    )

    fun summarize(rows: List<QuickCheckRow>): QuickCheckSummary {
        val done = rows.count {
            it.state == QuickCheckStepState.OK ||
                it.state == QuickCheckStepState.REVIEW ||
                it.state == QuickCheckStepState.RISK
        }
        val risks = rows.count { it.state == QuickCheckStepState.RISK }
        val reviews = rows.count { it.state == QuickCheckStepState.REVIEW }
        val overall = when {
            done < rows.size -> QuickCheckStepState.CHECKING
            risks > 0 -> QuickCheckStepState.RISK
            reviews > 0 -> QuickCheckStepState.REVIEW
            else -> QuickCheckStepState.OK
        }
        val headline = when (overall) {
            QuickCheckStepState.CHECKING -> "Running 4-part check…"
            QuickCheckStepState.OK -> "All Clear"
            QuickCheckStepState.REVIEW -> "Needs Attention"
            QuickCheckStepState.RISK -> "Action Needed"
            QuickCheckStepState.QUEUED -> "Ready to check"
        }
        val detail = if (done < rows.size) {
            "$done of ${rows.size} checks complete"
        } else {
            "${rows.size} of ${rows.size} checks complete · ${rows.count { it.state == QuickCheckStepState.OK }} clear"
        }
        return QuickCheckSummary(headline, detail, overall, done, rows.size)
    }
}
