package com.solwhalelabs.app.community

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

enum class Solflaire(
    val id: String,
    val label: String,
) {
    ALL("all", "All"),
    IDEAS("ideas", "Ideas"),
    BUGS("bugs", "Bugs"),
    SECURITY("security", "Security"),
    GENERAL("general", "General");

    companion object {
        val postFlaires: List<Solflaire> = listOf(IDEAS, BUGS, SECURITY, GENERAL)
        fun fromId(raw: String?): Solflaire =
            entries.firstOrNull { it.id == raw?.trim()?.lowercase() } ?: GENERAL
    }
}

enum class CommunitySort(
    val id: String,
    val label: String,
) {
    NEW("latest", "New"),
    TOP("top", "Top"),
}

data class CommunityPost(
    val id: String,
    val authorHandle: String,
    val isTeam: Boolean,
    val category: String,
    val body: String,
    val upvotes: Int,
    val replyCount: Int,
    val createdAt: String,
    val viewerVoted: Boolean,
    val isAuthor: Boolean,
    val mediaUrl: String? = null,
    val mediaType: String? = null,
) {
    /** Splits multi-line posts into (headline, detailBody) for Reddit-style cards. */
    fun splitHeadlineAndBody(): Pair<String, String?> {
        val trimmed = body.trim()
        val nl = trimmed.indexOf('\n')
        if (nl in 1..140) {
            val head = trimmed.substring(0, nl).trim()
            val rest = trimmed.substring(nl + 1).trim().ifBlank { null }
            if (head.isNotEmpty()) return head to rest
        }
        return trimmed to null
    }
}

data class CommunityReply(
    val id: String,
    val postId: String,
    val authorHandle: String,
    val isTeam: Boolean,
    val body: String,
    val createdAt: String,
)

data class VoteUpdate(
    val postId: String,
    val upvotes: Int,
    val viewerVoted: Boolean,
)

data class MediaUploadResult(
    val mediaUrl: String,
    val mediaType: String,
)

sealed class CommunityResult<out T> {
    data class Ok<T>(val data: T) : CommunityResult<T>()
    data class Err(
        val message: String,
        val statusCode: Int = -1,
        val isUnauthorized: Boolean = false,
    ) : CommunityResult<Nothing>()
}

/** Pure JSON parser and helpers for c/SolWhale community endpoints. */
object CommunityParser {
    fun parsePostsResponse(raw: String): List<CommunityPost> {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("posts") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                parsePostObject(obj)?.let(::add)
            }
        }
    }

    fun parseSinglePostResponse(raw: String): CommunityPost? {
        val root = JSONObject(raw)
        val obj = root.optJSONObject("post") ?: return null
        return parsePostObject(obj)
    }

    fun parsePostObject(obj: JSONObject): CommunityPost? {
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) return null
        val mediaUrl = obj.optString("media_url", "").trim().ifEmpty { null }
            ?.takeIf { it != "null" }
        val mediaType = obj.optString("media_type", "").trim().lowercase().ifEmpty { null }
            ?.takeIf { it != "null" }
        return CommunityPost(
            id = id,
            authorHandle = obj.optString("author_handle", "member").trim().ifEmpty { "member" },
            isTeam = obj.optBoolean("is_team", false),
            category = obj.optString("category", "general").trim().lowercase().ifEmpty { "general" },
            body = obj.optString("body", ""),
            upvotes = obj.optInt("upvotes", 0).coerceAtLeast(0),
            replyCount = obj.optInt("reply_count", 0).coerceAtLeast(0),
            createdAt = obj.optString("created_at", ""),
            viewerVoted = obj.optBoolean("viewer_voted", false),
            isAuthor = obj.optBoolean("is_author", false),
            mediaUrl = mediaUrl,
            mediaType = mediaType,
        )
    }

    fun parseRepliesResponse(raw: String): List<CommunityReply> {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("replies") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                parseReplyObject(obj)?.let(::add)
            }
        }
    }

    fun parseCreateReplyResponse(raw: String): Pair<CommunityReply, Int>? {
        val root = JSONObject(raw)
        val obj = root.optJSONObject("reply") ?: return null
        val reply = parseReplyObject(obj) ?: return null
        val count = root.optInt("reply_count", 1).coerceAtLeast(1)
        return reply to count
    }

    fun parseReplyObject(obj: JSONObject): CommunityReply? {
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) return null
        return CommunityReply(
            id = id,
            postId = obj.optString("post_id", "").trim(),
            authorHandle = obj.optString("author_handle", "member").trim().ifEmpty { "member" },
            isTeam = obj.optBoolean("is_team", false),
            body = obj.optString("body", ""),
            createdAt = obj.optString("created_at", ""),
        )
    }

    fun parseVoteResponse(raw: String): VoteUpdate? {
        val root = JSONObject(raw)
        val postId = root.optString("post_id", "").trim()
        if (postId.isEmpty()) return null
        return VoteUpdate(
            postId = postId,
            upvotes = root.optInt("upvotes", 0).coerceAtLeast(0),
            viewerVoted = root.optBoolean("viewer_voted", false),
        )
    }

    fun parseMediaUploadResponse(raw: String): MediaUploadResult? {
        val root = JSONObject(raw)
        val url = root.optString("media_url", "").trim()
        val type = root.optString("media_type", "").trim().lowercase()
        if (url.isEmpty() || (type != "image" && type != "video")) return null
        return MediaUploadResult(mediaUrl = url, mediaType = type)
    }

    fun combineTitleAndBody(title: String, body: String): String {
        val t = title.trim()
        val b = body.trim()
        return when {
            t.isEmpty() -> b
            b.isEmpty() -> t
            else -> t + "\n\n" + b
        }
    }

    fun formatRelativeTime(isoTimestamp: String, nowEpochMs: Long = System.currentTimeMillis()): String {
        val createdMs = runCatching { Instant.parse(isoTimestamp).toEpochMilli() }.getOrNull() ?: return "now"
        val diffSec = ((nowEpochMs - createdMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "now"
            diffSec < 3600L -> (diffSec / 60L).toString() + "m"
            diffSec < 86_400L -> (diffSec / 3600L).toString() + "h"
            diffSec < 604_800L -> (diffSec / 86_400L).toString() + "d"
            else -> (diffSec / 604_800L).toString() + "w"
        }
    }

    fun extractErrorMessage(raw: String, fallback: String): String = runCatching {
        JSONObject(raw).optString("error", "").trim().ifEmpty { fallback }
    }.getOrDefault(fallback)
}

class CommunityClient(
    private val baseUrl: String = DEFAULT_BASE_URL,
) {
    suspend fun listPosts(
        token: String,
        category: String = "all",
        sort: String = "latest",
        query: String = "",
        limit: Int = 30,
    ): CommunityResult<List<CommunityPost>> = withContext(Dispatchers.IO) {
        val params = buildString {
            append("?category=").append(URLEncoder.encode(category, "UTF-8"))
            append("&sort=").append(URLEncoder.encode(sort, "UTF-8"))
            append("&limit=").append(limit.coerceIn(1, 50))
            val trimmedQ = query.trim().take(80)
            if (trimmedQ.isNotEmpty()) {
                append("&q=").append(URLEncoder.encode(trimmedQ, "UTF-8"))
            }
        }
        requestJson("GET", "/v1/community/posts" + params, token, null) { raw ->
            CommunityParser.parsePostsResponse(raw)
        }
    }

    suspend fun createPost(
        token: String,
        category: String,
        body: String,
        mediaUrl: String? = null,
        mediaType: String? = null,
        handle: String? = null,
    ): CommunityResult<CommunityPost> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("category", category)
            put("body", body)
            if (!handle.isNullOrBlank()) put("handle", handle.trim())
            if (!mediaUrl.isNullOrBlank() && !mediaType.isNullOrBlank()) {
                put("media_url", mediaUrl)
                put("media_type", mediaType)
            }
        }
        requestJson("POST", "/v1/community/posts", token, payload.toString()) { raw ->
            CommunityParser.parseSinglePostResponse(raw)
                ?: throw IllegalStateException("Unexpected server response.")
        }
    }

    suspend fun uploadMedia(
        token: String,
        bytes: ByteArray,
        mimeType: String,
    ): CommunityResult<MediaUploadResult> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(baseUrl + "/v1/community/media")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer " + token)
                setRequestProperty("Content-Type", mimeType)
                setRequestProperty("Accept", "application/json")
                setFixedLengthStreamingMode(bytes.size)
            }
            conn.outputStream.use { out ->
                out.write(bytes)
                out.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } }.orEmpty()
            if (code == 401) {
                CommunityResult.Err("Sign in required.", statusCode = 401, isUnauthorized = true)
            } else if (code in 200..299) {
                val parsed = CommunityParser.parseMediaUploadResponse(raw)
                if (parsed != null) CommunityResult.Ok(parsed)
                else CommunityResult.Err("Upload response invalid.", statusCode = code)
            } else {
                CommunityResult.Err(
                    CommunityParser.extractErrorMessage(raw, "Upload failed (" + code + ")."),
                    statusCode = code,
                )
            }
        } catch (e: Exception) {
            CommunityResult.Err(e.message ?: "Network error during upload.")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun listReplies(
        token: String,
        postId: String,
    ): CommunityResult<List<CommunityReply>> = withContext(Dispatchers.IO) {
        requestJson("GET", "/v1/community/posts/" + postId + "/replies", token, null) { raw ->
            CommunityParser.parseRepliesResponse(raw)
        }
    }

    suspend fun createReply(
        token: String,
        postId: String,
        body: String,
        handle: String? = null,
    ): CommunityResult<Pair<CommunityReply, Int>> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("body", body)
            if (!handle.isNullOrBlank()) put("handle", handle.trim())
        }
        requestJson("POST", "/v1/community/posts/" + postId + "/replies", token, payload.toString()) { raw ->
            CommunityParser.parseCreateReplyResponse(raw)
                ?: throw IllegalStateException("Unexpected reply response.")
        }
    }

    suspend fun toggleVote(
        token: String,
        postId: String,
    ): CommunityResult<VoteUpdate> = withContext(Dispatchers.IO) {
        requestJson("POST", "/v1/community/posts/" + postId + "/vote", token, "{}") { raw ->
            CommunityParser.parseVoteResponse(raw)
                ?: throw IllegalStateException("Unexpected vote response.")
        }
    }

    suspend fun deletePost(
        token: String,
        postId: String,
    ): CommunityResult<String> = withContext(Dispatchers.IO) {
        requestJson("DELETE", "/v1/community/posts/" + postId, token, null) { postId }
    }

    suspend fun reportPost(
        token: String,
        postId: String,
        reason: String = "Reported by user",
    ): CommunityResult<String> = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("reason", reason)
        requestJson("POST", "/v1/community/posts/" + postId + "/report", token, payload.toString()) { postId }
    }

    private fun <T> requestJson(
        method: String,
        path: String,
        token: String,
        bodyJson: String?,
        parser: (String) -> T,
    ): CommunityResult<T> {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(baseUrl + path)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 12_000
                readTimeout = 18_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer " + token)
                if (bodyJson != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            if (bodyJson != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(bodyJson)
                    writer.flush()
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } }.orEmpty()
            if (code == 401) {
                CommunityResult.Err("Sign in required.", statusCode = 401, isUnauthorized = true)
            } else if (code in 200..299) {
                CommunityResult.Ok(parser(raw))
            } else {
                CommunityResult.Err(
                    CommunityParser.extractErrorMessage(raw, "Request failed (" + code + ")."),
                    statusCode = code,
                )
            }
        } catch (e: Exception) {
            CommunityResult.Err(e.message ?: "Could not reach community server.")
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://auth.solwhalelabs.com"
        const val MAX_IMAGE_BYTES = 10 * 1024 * 1024
        const val MAX_VIDEO_BYTES = 25 * 1024 * 1024
    }
}
