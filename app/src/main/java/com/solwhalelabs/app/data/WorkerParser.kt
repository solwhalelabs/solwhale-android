package com.solwhalelabs.app.data

import org.json.JSONArray
import org.json.JSONObject

object WorkerParser {

    fun parseWebsiteScan(httpCode: Int, rawBody: String): ApiOutcome {
        val json = parseJsonOrNull(rawBody)
            ?: return ApiOutcome.Failure("Could not read response from scanner. Try again shortly.", true)
        if (httpCode !in 200..299 || json.has("error")) {
            val err = json.optString("error").ifBlank { "Website check failed (HTTP $httpCode)." }
            return ApiOutcome.Failure(err, httpCode >= 500)
        }

        val target = json.optString("finalUrl").ifBlank { json.optString("url") }
        val checksArr = json.optJSONArray("checks") ?: JSONArray()
        val items = mutableListOf<CheckItem>()
        for (i in 0 until checksArr.length()) {
            val c = checksArr.optJSONObject(i) ?: continue
            val status = c.optString("status").lowercase()
            val risk = when (status) {
                "fail" -> RiskLevel.HIGH
                "warn" -> RiskLevel.MEDIUM
                else -> RiskLevel.CLEAR
            }
            items.add(
                CheckItem(
                    id = c.optString("id", "check-$i"),
                    title = InputGuard.scrubJargon(c.optString("title", "Check")),
                    risk = risk,
                    detail = InputGuard.scrubJargon(c.optString("detail", "")),
                    action = InputGuard.scrubJargon(c.optString("fixHint", "")),
                )
            )
        }
        val sorted = items.sortedBy { it.risk.rank }
        val counts = json.optJSONObject("counts")
        val failCount = counts?.optInt("fail", 0) ?: sorted.count { it.risk == RiskLevel.HIGH }
        val warnCount = counts?.optInt("warn", 0) ?: sorted.count { it.risk == RiskLevel.MEDIUM }
        val hasEmailIssue = sorted.any { (it.id == "spf" || it.id == "dmarc") && it.risk != RiskLevel.CLEAR }

        val planId = when {
            failCount >= 4 -> "ddos-bot-lockdown-249"
            hasEmailIssue -> "fake-invoice-lockdown-99"
            else -> "website-watchdog-19"
        }
        val highest = sorted.firstOrNull()?.risk ?: RiskLevel.CLEAR
        val failPlural = if (failCount == 1) "" else "s"
        val warnPlural = if (warnCount == 1) "" else "s"
        val headline = when {
            failCount > 0 -> "$failCount high-risk gap$failPlural detected"
            warnCount > 0 -> "$warnCount hardening improvement$warnPlural available"
            else -> "No immediate website or email gaps detected"
        }
        val summaryLine = "Checked HTTPS, fake-invoice spoofing defence, exposed files, and browser account protection."
        val nextSteps = sorted.filter { it.risk != RiskLevel.CLEAR && it.action.isNotBlank() }
            .take(4)
            .map { it.action }

        val meta = buildList {
            val status = json.optInt("httpStatus", 0)
            if (status > 0) add("HTTP status" to status.toString())
            val ttfb = json.optInt("ttfbMs", -1)
            if (ttfb >= 0) add("Response time" to "$ttfb ms")
            add("Checks run" to sorted.size.toString())
        }

        return ApiOutcome.Success(
            ScanResult(
                checkType = CheckType.WEBSITE,
                target = target,
                headline = headline,
                summaryLine = summaryLine,
                riskLevel = highest,
                items = sorted,
                nextSteps = nextSteps,
                recommendedPlan = Catalog.planById(planId),
                metadata = meta,
            )
        )
    }

    fun parseAiAppScan(httpCode: Int, rawBody: String): ApiOutcome {
        val json = parseJsonOrNull(rawBody)
            ?: return ApiOutcome.Failure("Could not read AI app check response. Try again shortly.", true)
        if (httpCode !in 200..299 || json.has("error")) {
            val err = json.optString("error").ifBlank { "AI app check failed (HTTP $httpCode)." }
            return ApiOutcome.Failure(err, httpCode >= 500)
        }

        val target = json.optString("url").ifBlank { json.optString("host") }
        val items = parseSeverityChecks(json.optJSONArray("checks"))
        val flagged = items.count { it.risk != RiskLevel.CLEAR }
        val highest = items.firstOrNull()?.risk ?: RiskLevel.CLEAR
        val plural = if (flagged == 1) "" else "s"
        val headline = if (flagged == 0) {
            "No exposed keys or open tables detected"
        } else {
            "$flagged AI app risk$plural detected"
        }
        val planId = if (flagged > 0) "ai-app-lockdown-149" else "ai-app-watch-49"
        val meta = buildList {
            val builder = json.optString("builder")
            if (builder.isNotBlank()) add("Platform" to builder)
            add("Checks run" to items.size.toString())
        }

        return ApiOutcome.Success(
            ScanResult(
                checkType = CheckType.AI_APP,
                target = target,
                headline = headline,
                summaryLine = "Checked client bundles, leaked API keys, database rules, and exposed environment files.",
                riskLevel = highest,
                items = items,
                nextSteps = items.filter { it.risk != RiskLevel.CLEAR && it.action.isNotBlank() }.take(4).map { it.action },
                recommendedPlan = Catalog.planById(planId),
                metadata = meta,
            )
        )
    }

    fun parseStoreScan(httpCode: Int, rawBody: String): ApiOutcome {
        val json = parseJsonOrNull(rawBody)
            ?: return ApiOutcome.Failure("Could not read store check response. Try again shortly.", true)
        if (httpCode !in 200..299 || json.has("error")) {
            val err = json.optString("error").ifBlank { "Store check failed (HTTP $httpCode)." }
            return ApiOutcome.Failure(err, httpCode >= 500)
        }

        val target = json.optString("url").ifBlank { json.optString("host") }
        val platform = json.optString("platform").ifBlank { "Storefront" }
        val items = parseSeverityChecks(json.optJSONArray("checks"))
        val flagged = items.count { it.risk != RiskLevel.CLEAR }
        val highest = items.firstOrNull()?.risk ?: RiskLevel.CLEAR
        val plural = if (flagged == 1) "" else "s"
        val headline = if (flagged == 0) {
            "No checkout skimmer or takeover risks detected"
        } else {
            "$flagged storefront risk$plural detected"
        }
        val planId = if (flagged > 0) "store-lockdown-149" else "store-skimmer-watch-99"

        return ApiOutcome.Success(
            ScanResult(
                checkType = CheckType.STORE,
                target = target,
                headline = headline,
                summaryLine = "Checked storefront scripts, checkout framing protection, and admin exposure.",
                riskLevel = highest,
                items = items,
                nextSteps = items.filter { it.risk != RiskLevel.CLEAR && it.action.isNotBlank() }.take(4).map { it.action },
                recommendedPlan = Catalog.planById(planId),
                metadata = listOf(
                    "Platform" to platform,
                    "Checks run" to items.size.toString(),
                ),
            )
        )
    }

    fun parseWalletScan(httpCode: Int, rawBody: String): ApiOutcome {
        if (httpCode == 503) {
            val json = parseJsonOrNull(rawBody)
            val err = json?.optString("error")?.ifBlank { null }
                ?: "The chain node did not answer. No result is given; try again shortly."
            return ApiOutcome.Failure(err, true)
        }
        val json = parseJsonOrNull(rawBody)
            ?: return ApiOutcome.Failure("Could not read wallet check response. Try again shortly.", true)
        if (httpCode !in 200..299 || json.optString("status") == "error" || json.has("error")) {
            val err = json.optString("error").ifBlank { "Wallet check failed (HTTP $httpCode)." }
            return ApiOutcome.Failure(err, httpCode >= 500)
        }

        val address = json.optString("address")
        val chain = json.optString("chain", "solana").replaceFirstChar { it.uppercase() }
        val items = parseSeverityChecks(json.optJSONArray("checks"))
        val flaggedCount = json.optInt("flaggedCount", items.count { it.risk != RiskLevel.CLEAR })
        val highest = parseRiskLevel(json.optString("riskLevel"))
        val plural = if (flaggedCount == 1) "" else "s"
        val headline = if (flaggedCount == 0) {
            "No drainer approvals flagged in checks run"
        } else {
            "$flaggedCount wallet risk$plural flagged"
        }
        val revokeSteps = jsonStringList(json.optJSONArray("revokeSteps"))

        return ApiOutcome.Success(
            ScanResult(
                checkType = CheckType.WALLET,
                target = address,
                headline = headline,
                summaryLine = "Read-only check on $chain for active delegates, token approvals, and account delegation.",
                riskLevel = highest,
                items = items,
                nextSteps = revokeSteps,
                recommendedPlan = Catalog.planById("website-watchdog-19"),
                metadata = listOf(
                    "Chain" to chain,
                    "Flagged" to flaggedCount.toString(),
                ),
            )
        )
    }

    fun parsePackageScan(httpCode: Int, rawBody: String): ApiOutcome {
        if (httpCode == 503) {
            val json = parseJsonOrNull(rawBody)
            val err = json?.optString("error")?.ifBlank { null }
                ?: "GitHub or npm did not answer in time. Try again shortly."
            return ApiOutcome.Failure(err, true)
        }
        val json = parseJsonOrNull(rawBody)
            ?: return ApiOutcome.Failure("Could not read package check response. Try again shortly.", true)
        if (httpCode !in 200..299 || json.optString("status") == "error" || json.has("error")) {
            val err = json.optString("error").ifBlank { "Package check failed (HTTP $httpCode)." }
            return ApiOutcome.Failure(err, httpCode >= 500)
        }

        val source = json.optString("source").ifBlank { "package.json" }
        val items = parseSeverityChecks(json.optJSONArray("checks"))
        val flagged = items.count { it.risk != RiskLevel.CLEAR }
        val highest = parseRiskLevel(json.optString("riskLevel"))
        val depsFound = json.optInt("dependenciesFound", 0)
        val pkgChecked = json.optInt("packagesChecked", 0)
        val plural = if (flagged == 1) "" else "s"
        val headline = if (flagged == 0) {
            "No poisoned packages or malicious install scripts flagged"
        } else {
            "$flagged package risk$plural flagged"
        }
        val fixSteps = jsonStringList(json.optJSONArray("fixSteps"))

        return ApiOutcome.Success(
            ScanResult(
                checkType = CheckType.PACKAGES,
                target = source,
                headline = headline,
                summaryLine = "Inspected install lifecycle scripts, typosquat names, and npm registry metadata.",
                riskLevel = highest,
                items = items,
                nextSteps = fixSteps,
                recommendedPlan = Catalog.planById("ai-app-lockdown-149"),
                metadata = listOf(
                    "Dependencies" to depsFound.toString(),
                    "Registry checked" to pkgChecked.toString(),
                ),
            )
        )
    }

    /**
     * Fail-closed breach parser: HTTP 503 or any unavailable error MUST NEVER report a clean check.
     */
    fun parseBreachScan(email: String, httpCode: Int, rawBody: String): ApiOutcome {
        if (httpCode == 503) {
            val json = parseJsonOrNull(rawBody)
            val err = json?.optString("error")?.ifBlank { null }
                ?: "Breach lookup is temporarily unavailable. No result was returned; try again in a moment."
            return ApiOutcome.Failure(err, true)
        }
        val json = parseJsonOrNull(rawBody)
            ?: return ApiOutcome.Failure("Breach lookup did not return readable data. Try again shortly.", true)

        val status = json.optString("status").lowercase()
        if (httpCode !in 200..299 || status == "error" || json.has("error")) {
            val err = json.optString("error").ifBlank { "Breach lookup is temporarily unavailable. Try again in a moment." }
            return ApiOutcome.Failure(err, httpCode >= 500)
        }

        val sourcesChecked = jsonStringList(json.optJSONArray("sourcesChecked"))
        val sourcesUnavailable = jsonStringList(json.optJSONArray("sourcesUnavailable"))

        if (status == "breached" || json.optBoolean("breached", false)) {
            val breachesArr = json.optJSONArray("breaches") ?: JSONArray()
            val count = json.optInt("count", breachesArr.length())
            val items = mutableListOf<CheckItem>()
            for (i in 0 until breachesArr.length().coerceAtMost(30)) {
                val b = breachesArr.optJSONObject(i) ?: continue
                val name = b.optString("name", "Credential leak")
                val date = b.optString("date")
                val classes = jsonStringList(b.optJSONArray("dataClasses"))
                val detail = buildString {
                    if (date.isNotBlank()) append("Recorded: $date. ")
                    if (classes.isNotEmpty()) append("Exposed fields: " + classes.take(6).joinToString(", ") + ".")
                    else append("Email appeared in this leak dataset.")
                }
                items.add(
                    CheckItem(
                        id = "breach-$i",
                        title = name,
                        risk = RiskLevel.HIGH,
                        detail = detail,
                        action = "Rotate passwords on this account and enable two-factor authentication.",
                    )
                )
            }
            val plural = if (count == 1) "" else "es"
            return ApiOutcome.Success(
                ScanResult(
                    checkType = CheckType.BREACH,
                    target = email,
                    headline = "Found in $count known breach$plural",
                    summaryLine = "Change reused passwords immediately and lock down domain email spoofing.",
                    riskLevel = RiskLevel.HIGH,
                    items = items,
                    nextSteps = listOf(
                        "Change the password on every account that shares this email and password.",
                        "Enable authenticator-app two-factor sign-in on your email and financial accounts.",
                        "Lock down SPF, DKIM, and DMARC if this is a business domain.",
                    ),
                    recommendedPlan = Catalog.planById("fake-invoice-lockdown-99"),
                    metadata = buildList {
                        add("Sources checked" to sourcesChecked.joinToString(", ").ifBlank { "Multiple" })
                        if (sourcesUnavailable.isNotEmpty()) {
                            add("Unavailable" to sourcesUnavailable.joinToString(", "))
                        }
                    },
                )
            )
        }

        if (status == "clean") {
            val partial = json.optBoolean("partial", false)
            val headline = if (partial) {
                "No leaks matched in available indexes"
            } else {
                "No breaches matched for this email"
            }
            val summary = if (partial) {
                "Some breach indexes did not answer during this check. Run again later for full coverage."
            } else {
                "This email did not appear in the breach indexes checked."
            }
            return ApiOutcome.Success(
                ScanResult(
                    checkType = CheckType.BREACH,
                    target = email,
                    headline = headline,
                    summaryLine = summary,
                    riskLevel = if (partial) RiskLevel.LOW else RiskLevel.CLEAR,
                    items = listOf(
                        CheckItem(
                            id = "breach-clean",
                            title = headline,
                            risk = if (partial) RiskLevel.LOW else RiskLevel.CLEAR,
                            detail = summary,
                            action = "Use a unique password manager entry and two-factor sign-in on every account.",
                        )
                    ),
                    nextSteps = listOf(
                        "Keep two-factor sign-in active on your primary email account.",
                        "Use unique passwords across every service.",
                    ),
                    recommendedPlan = Catalog.planById("website-watchdog-19"),
                    metadata = buildList {
                        add("Sources checked" to sourcesChecked.joinToString(", ").ifBlank { "Active" })
                        if (sourcesUnavailable.isNotEmpty()) {
                            add("Unavailable" to sourcesUnavailable.joinToString(", "))
                        }
                    },
                )
            )
        }

        return ApiOutcome.Failure("Breach lookup returned an unexpected status. Try again shortly.", true)
    }

    private fun parseSeverityChecks(arr: JSONArray?): List<CheckItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<CheckItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                CheckItem(
                    id = o.optString("id", "check-$i"),
                    title = InputGuard.scrubJargon(o.optString("title", "Check")),
                    risk = parseRiskLevel(o.optString("severity")),
                    detail = InputGuard.scrubJargon(o.optString("detail", "")),
                    action = InputGuard.scrubJargon(o.optString("action", "")),
                )
            )
        }
        return list.sortedBy { it.risk.rank }
    }

    private fun parseRiskLevel(raw: String): RiskLevel = when (raw.trim().lowercase()) {
        "critical" -> RiskLevel.CRITICAL
        "high" -> RiskLevel.HIGH
        "medium", "warn" -> RiskLevel.MEDIUM
        "low" -> RiskLevel.LOW
        else -> RiskLevel.CLEAR
    }

    private fun jsonStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i).trim()
            if (s.isNotEmpty()) out.add(s)
        }
        return out
    }

    private fun parseJsonOrNull(raw: String): JSONObject? = try {
        JSONObject(raw)
    } catch (_: Exception) {
        null
    }
}
