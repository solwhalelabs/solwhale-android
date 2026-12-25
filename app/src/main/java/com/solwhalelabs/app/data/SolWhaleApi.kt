package com.solwhalelabs.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class SolWhaleApi(
    private val baseUrl: String = Catalog.WORKER_BASE_URL,
) {
    suspend fun scanWebsite(rawInput: String): ApiOutcome = withContext(Dispatchers.IO) {
        val clean = InputGuard.sanitizeUrl(rawInput)
            ?: return@withContext ApiOutcome.Failure("Enter a valid website domain or URL, such as example.com.")
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val (code, body) = executeGet("$baseUrl/scan?url=$encoded")
        if (code == -1) return@withContext ApiOutcome.Failure(body, true)
        WorkerParser.parseWebsiteScan(code, body)
    }

    suspend fun scanAiApp(rawInput: String): ApiOutcome = withContext(Dispatchers.IO) {
        val clean = InputGuard.sanitizeUrl(rawInput)
            ?: return@withContext ApiOutcome.Failure("Enter a valid app URL, such as your-app.lovable.app.")
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val (code, body) = executeGet("$baseUrl/ai-app-scan?url=$encoded")
        if (code == -1) return@withContext ApiOutcome.Failure(body, true)
        WorkerParser.parseAiAppScan(code, body)
    }

    suspend fun scanStore(rawInput: String): ApiOutcome = withContext(Dispatchers.IO) {
        val clean = InputGuard.sanitizeUrl(rawInput)
            ?: return@withContext ApiOutcome.Failure("Enter a valid store URL, such as yourstore.com.")
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val (code, body) = executeGet("$baseUrl/store-scan?url=$encoded")
        if (code == -1) return@withContext ApiOutcome.Failure(body, true)
        WorkerParser.parseStoreScan(code, body)
    }

    suspend fun scanWallet(rawInput: String, selectedChain: String): ApiOutcome = withContext(Dispatchers.IO) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return@withContext ApiOutcome.Failure("Paste a Solana, Ethereum, or Base wallet address.")
        }
        if (InputGuard.looksLikeWalletSecret(trimmed)) {
            return@withContext ApiOutcome.Failure(InputGuard.SECRET_REJECT_MESSAGE)
        }
        val chain = selectedChain.lowercase().ifBlank { InputGuard.detectWalletChain(trimmed) }
        if (chain == "solana" && !InputGuard.isValidSolanaAddress(trimmed)) {
            return@withContext ApiOutcome.Failure("That is not a valid Solana wallet address.")
        }
        if ((chain == "ethereum" || chain == "base") && !InputGuard.isValidEvmAddress(trimmed)) {
            return@withContext ApiOutcome.Failure("Enter a valid 0x Ethereum or Base wallet address (42 characters).")
        }
        val encAddr = URLEncoder.encode(trimmed, "UTF-8")
        val encChain = URLEncoder.encode(chain, "UTF-8")
        val (code, body) = executeGet("$baseUrl/wallet-scan?address=$encAddr&chain=$encChain")
        if (code == -1) return@withContext ApiOutcome.Failure(body, true)
        WorkerParser.parseWalletScan(code, body)
    }

    suspend fun scanPackages(rawInput: String): ApiOutcome = withContext(Dispatchers.IO) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return@withContext ApiOutcome.Failure("Paste a GitHub repository URL or raw package.json contents.")
        }
        val payload = JSONObject()
        if (trimmed.startsWith("{")) {
            payload.put("packageJson", trimmed)
        } else {
            val normalizedRepo = if (trimmed.startsWith("github.com/")) "https://$trimmed" else trimmed
            if (!InputGuard.isValidGithubRepoUrl(normalizedRepo)) {
                return@withContext ApiOutcome.Failure(
                    "Enter a GitHub repository link like https://github.com/owner/repo or paste package.json."
                )
            }
            payload.put("repoUrl", normalizedRepo)
        }
        val (code, body) = executePost("$baseUrl/package-scan", payload.toString())
        if (code == -1) return@withContext ApiOutcome.Failure(body, true)
        WorkerParser.parsePackageScan(code, body)
    }

    suspend fun scanBreach(rawInput: String): ApiOutcome = withContext(Dispatchers.IO) {
        val email = rawInput.trim().lowercase()
        if (!InputGuard.isValidEmail(email)) {
            return@withContext ApiOutcome.Failure("Enter a valid email address.")
        }
        val encoded = URLEncoder.encode(email, "UTF-8")
        val (code, body) = executeGet("$baseUrl/breach?email=$encoded")
        if (code == -1) return@withContext ApiOutcome.Failure(body, true)
        WorkerParser.parseBreachScan(email, code, body)
    }

    private fun executeGet(urlStr: String): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 18_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "SolWhale-Android/" + com.solwhalelabs.app.BuildConfig.VERSION_NAME)
            }
            readResponse(conn)
        } catch (_: Exception) {
            -1 to "Could not reach SolWhale scanner. Check your connection and try again."
        } finally {
            conn?.disconnect()
        }
    }

    private fun executePost(urlStr: String, jsonBody: String): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 12_000
                readTimeout = 18_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("User-Agent", "SolWhale-Android/" + com.solwhalelabs.app.BuildConfig.VERSION_NAME)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }
            readResponse(conn)
        } catch (_: Exception) {
            -1 to "Could not reach SolWhale scanner. Check your connection and try again."
        } finally {
            conn?.disconnect()
        }
    }

    private fun readResponse(conn: HttpURLConnection): Pair<Int, String> {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        if (stream == null) return code to ""
        val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        return code to text
    }
}
