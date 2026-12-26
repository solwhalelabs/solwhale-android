package com.solwhalelabs.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.solwhalelabs.app.auth.AuthSession
import com.solwhalelabs.app.settings.CommunityProfile
import com.solwhalelabs.app.community.CommunityClient
import com.solwhalelabs.app.community.CommunityParser
import com.solwhalelabs.app.community.CommunityPost
import com.solwhalelabs.app.community.CommunityReply
import com.solwhalelabs.app.community.CommunityResult
import com.solwhalelabs.app.community.CommunitySort
import com.solwhalelabs.app.community.Solflaire
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

private data class PendingMediaAttachment(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val previewBitmap: Bitmap? = null,
)

private fun solflaireColor(category: String): Color = when (category.trim().lowercase()) {
    "ideas" -> SolWhaleColors.HudCyan
    "bugs" -> SolWhaleColors.HudRose
    "security" -> SolWhaleColors.HudEmerald
    "general" -> SolWhaleColors.HudViolet
    else -> SolWhaleColors.HudSky
}

private fun avatarColorFor(handle: String, isTeam: Boolean): Color {
    if (isTeam) return SolWhaleColors.HudCyan
    val palette = listOf(
        Color(0xFF38BDF8),
        Color(0xFF818CF8),
        Color(0xFF34D399),
        Color(0xFFFBBF24),
        Color(0xFFA78BFA),
        Color(0xFFFB7185),
    )
    return palette[abs(handle.hashCode()) % palette.size]
}

private suspend fun loadRemoteBitmap(urlString: String, token: String): Bitmap? = withContext(Dispatchers.IO) {
    var conn: HttpURLConnection? = null
    try {
        val url = URL(urlString)
        conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Authorization", "Bearer " + token)
        }
        if (conn.responseCode in 200..299) {
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } else {
            null
        }
    } catch (_: Exception) {
        null
    } finally {
        conn?.disconnect()
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = c.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "media"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    authSession: AuthSession?,
    profile: CommunityProfile = CommunityProfile(),
    onOpenSignIn: () -> Unit,
    onEditProfile: () -> Unit = {},
    onShare: (String, String) -> Unit,
    client: CommunityClient = remember { CommunityClient() },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFlair by remember { mutableStateOf(Solflaire.ALL) }
    var selectedSort by remember { mutableStateOf(CommunitySort.NEW) }
    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }

    var posts by remember { mutableStateOf<List<CommunityPost>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var authRequired by remember { mutableStateOf(authSession == null) }
    var noticeBanner by remember { mutableStateOf<String?>(null) }

    var showComposer by remember { mutableStateOf(false) }
    var expandedPostIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var repliesByPost by remember { mutableStateOf<Map<String, List<CommunityReply>>>(emptyMap()) }
    var loadingRepliesFor by remember { mutableStateOf<Set<String>>(emptySet()) }
    var replyDrafts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var postingReplyFor by remember { mutableStateOf<Set<String>>(emptySet()) }

    val token = authSession?.token?.takeIf { it.isNotBlank() }

    LaunchedEffect(token) {
        authRequired = token == null
    }

    LaunchedEffect(searchQuery) {
        delay(280L)
        debouncedQuery = searchQuery.trim()
    }

    fun fetchPosts(pullRefresh: Boolean = false) {
        val activeToken = token
        if (activeToken == null) {
            authRequired = true
            return
        }
        scope.launch {
            if (pullRefresh) isRefreshing = true else isLoading = true
            errorMessage = null
            when (val res = client.listPosts(activeToken, selectedFlair.id, selectedSort.id, debouncedQuery)) {
                is CommunityResult.Ok -> {
                    posts = res.data
                    authRequired = false
                }
                is CommunityResult.Err -> {
                    if (res.isUnauthorized) {
                        authRequired = true
                    } else {
                        errorMessage = res.message
                    }
                }
            }
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(token, selectedFlair, selectedSort, debouncedQuery) {
        if (token != null) {
            fetchPosts(pullRefresh = false)
        }
    }

    fun loadReplies(postId: String) {
        val activeToken = token ?: return
        scope.launch {
            loadingRepliesFor = loadingRepliesFor + postId
            when (val res = client.listReplies(activeToken, postId)) {
                is CommunityResult.Ok -> {
                    repliesByPost = repliesByPost + (postId to res.data)
                }
                is CommunityResult.Err -> {
                    if (res.isUnauthorized) authRequired = true
                    else noticeBanner = res.message
                }
            }
            loadingRepliesFor = loadingRepliesFor - postId
        }
    }

    fun toggleUpvote(post: CommunityPost) {
        val activeToken = token ?: run {
            authRequired = true
            return
        }
        val optimisticVoted = !post.viewerVoted
        val optimisticVotes = (post.upvotes + if (optimisticVoted) 1 else -1).coerceAtLeast(0)
        posts = posts.map {
            if (it.id == post.id) it.copy(viewerVoted = optimisticVoted, upvotes = optimisticVotes) else it
        }
        scope.launch {
            when (val res = client.toggleVote(activeToken, post.id)) {
                is CommunityResult.Ok -> {
                    posts = posts.map {
                        if (it.id == post.id) it.copy(
                            viewerVoted = res.data.viewerVoted,
                            upvotes = res.data.upvotes,
                        ) else it
                    }
                }
                is CommunityResult.Err -> {
                    posts = posts.map { if (it.id == post.id) post else it }
                    if (res.isUnauthorized) authRequired = true
                    else noticeBanner = res.message
                }
            }
        }
    }

    fun submitReply(postId: String) {
        val activeToken = token ?: run {
            authRequired = true
            return
        }
        val draft = replyDrafts[postId]?.trim().orEmpty()
        if (draft.length < 2) {
            noticeBanner = "Comment must be at least 2 characters"
            return
        }
        scope.launch {
            postingReplyFor = postingReplyFor + postId
            when (val res = client.createReply(activeToken, postId, draft, profile.communityHandle.ifBlank { null })) {
                is CommunityResult.Ok -> {
                    val (reply, newCount) = res.data
                    val existing = repliesByPost[postId].orEmpty()
                    repliesByPost = repliesByPost + (postId to (existing + reply))
                    replyDrafts = replyDrafts - postId
                    posts = posts.map { if (it.id == postId) it.copy(replyCount = newCount) else it }
                }
                is CommunityResult.Err -> {
                    if (res.isUnauthorized) authRequired = true
                    else noticeBanner = res.message
                }
            }
            postingReplyFor = postingReplyFor - postId
        }
    }

    fun deletePost(postId: String) {
        val activeToken = token ?: return
        scope.launch {
            when (val res = client.deletePost(activeToken, postId)) {
                is CommunityResult.Ok -> {
                    posts = posts.filterNot { it.id == postId }
                    noticeBanner = "Post deleted"
                }
                is CommunityResult.Err -> {
                    if (res.isUnauthorized) authRequired = true
                    else noticeBanner = res.message
                }
            }
        }
    }

    fun reportPost(postId: String) {
        val activeToken = token ?: return
        scope.launch {
            when (val res = client.reportPost(activeToken, postId)) {
                is CommunityResult.Ok -> {
                    noticeBanner = "Post reported"
                }
                is CommunityResult.Err -> {
                    if (res.isUnauthorized) authRequired = true
                    else noticeBanner = res.message
                }
            }
        }
    }

    if (authRequired || token == null) {
        CommunitySignInGate(onOpenSignIn = onOpenSignIn)
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        // Reddit-style c/SolWhale header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(SolWhaleColors.HudCyan.copy(alpha = 0.16f))
                        .border(1.dp, SolWhaleColors.HudCyan.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "c/",
                        color = SolWhaleColors.HudCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column {
                    Text(
                        text = "c/SolWhale",
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (profile.communityHandle.isNotBlank()) {
                        Text(
                            text = "u/" + profile.communityHandle,
                            color = parseProfileAccentColor(profile.avatarColorHex),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable(onClick = onEditProfile),
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Sort toggle (New / Top)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SolWhaleColors.GlassCard)
                        .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(999.dp))
                        .padding(2.dp),
                ) {
                    CommunitySort.entries.forEach { sortOption ->
                        val active = selectedSort == sortOption
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) SolWhaleColors.ActionSlate else Color.Transparent)
                                .clickable { selectedSort = sortOption }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = sortOption.label,
                                color = if (active) SolWhaleColors.TextPrimary else SolWhaleColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }

                // + Create pill button
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SolWhaleColors.ButtonPrimaryBg)
                        .clickable { showComposer = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LineIcon(Glyph.PLUS, Color.White, size = 13.dp, strokeWidth = 2.2.dp)
                    Text(
                        text = "Create",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Reddit-style rounded search bar for posts & Solflaires
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(SolWhaleColors.InputSurface)
                .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(999.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineIcon(Glyph.SCAN, SolWhaleColors.TextMuted, size = 16.dp, strokeWidth = 1.8.dp)
            Spacer(Modifier.width(9.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Search posts & Solflaires...",
                        color = SolWhaleColors.Placeholder,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(80) },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 13.sp,
                    ),
                    cursorBrush = SolidColor(SolWhaleColors.HudCyan),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (searchQuery.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(SolWhaleColors.ActionSlate)
                        .clickable { searchQuery = "" },
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(Glyph.CLOSE, SolWhaleColors.TextSecondary, size = 12.dp, strokeWidth = 2.dp)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Solflaire filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Solflaire.entries.forEach { flair ->
                val selected = selectedFlair == flair
                val accent = if (flair == Solflaire.ALL) SolWhaleColors.HudCyan else solflaireColor(flair.id)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) accent.copy(alpha = 0.16f) else SolWhaleColors.GlassCard)
                        .border(
                            1.dp,
                            if (selected) accent.copy(alpha = 0.65f) else SolWhaleColors.GroupBorder,
                            RoundedCornerShape(999.dp),
                        )
                        .clickable { selectedFlair = flair }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = flair.label,
                        color = if (selected) accent else SolWhaleColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = SolWhaleColors.RowDivider, thickness = 1.dp)

        if (noticeBanner != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SolWhaleColors.HudCyan.copy(alpha = 0.10f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = noticeBanner!!,
                    color = SolWhaleColors.HudCyan,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Dismiss",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { noticeBanner = null },
                )
            }
        }

        // Feed content with PullToRefreshBox
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { fetchPosts(pullRefresh = true) },
            modifier = Modifier.weight(1f),
        ) {
            when {
                isLoading && posts.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SolWhaleColors.HudCyan, strokeWidth = 2.5.dp)
                    }
                }
                errorMessage != null && posts.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = errorMessage!!,
                            color = SolWhaleColors.TextSecondary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(SolWhaleColors.ButtonPrimaryBg)
                                .clickable { fetchPosts(pullRefresh = false) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                        ) {
                            Text("Retry", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                posts.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = if (debouncedQuery.isNotEmpty()) "No matching posts" else "No posts yet",
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Start the first thread in c/SolWhale",
                            color = SolWhaleColors.TextMuted,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(SolWhaleColors.ButtonPrimaryBg)
                                .clickable { showComposer = true }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text("+ Create Post", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(posts, key = { it.id }) { post ->
                            val isExpanded = post.id in expandedPostIds
                            RedditPostCard(
                                post = post,
                                token = token,
                                isExpanded = isExpanded,
                                replies = repliesByPost[post.id].orEmpty(),
                                isLoadingReplies = post.id in loadingRepliesFor,
                                replyDraft = replyDrafts[post.id].orEmpty(),
                                isPostingReply = post.id in postingReplyFor,
                                onToggleUpvote = { toggleUpvote(post) },
                                onToggleComments = {
                                    if (isExpanded) {
                                        expandedPostIds = expandedPostIds - post.id
                                    } else {
                                        expandedPostIds = expandedPostIds + post.id
                                        if (repliesByPost[post.id] == null) {
                                            loadReplies(post.id)
                                        }
                                    }
                                },
                                onReplyDraftChange = { text ->
                                    replyDrafts = replyDrafts + (post.id to text.take(400))
                                },
                                onSendReply = { submitReply(post.id) },
                                onShare = {
                                    onShare(
                                        "c/SolWhale",
                                        "https://solwhalelabs.com/community/#post-" + post.id,
                                    )
                                },
                                onDelete = { deletePost(post.id) },
                                onReport = { reportPost(post.id) },
                            )
                            HorizontalDivider(color = Color(0xFF141B29), thickness = 6.dp)
                        }
                    }
                }
            }
        }
    }

    if (showComposer) {
        CreatePostDialog(
            token = token,
            client = client,
            authorHandle = profile.communityHandle.ifBlank { null },
            initialFlair = if (selectedFlair == Solflaire.ALL) Solflaire.IDEAS else selectedFlair,
            onDismiss = { showComposer = false },
            onUnauthorized = {
                showComposer = false
                authRequired = true
            },
            onCreated = { newPost ->
                showComposer = false
                if (selectedFlair == Solflaire.ALL || selectedFlair.id == newPost.category) {
                    posts = listOf(newPost) + posts
                } else {
                    selectedFlair = Solflaire.ALL
                }
                noticeBanner = "Posted to c/SolWhale"
            },
        )
    }
}

@Composable
private fun CommunitySignInGate(
    onOpenSignIn: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(SolWhaleColors.HudCyan.copy(alpha = 0.14f))
                .border(1.5.dp, SolWhaleColors.HudCyan.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(Glyph.COMMUNITY, SolWhaleColors.HudCyan, size = 32.dp, strokeWidth = 1.9.dp)
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Sign in to join c/SolWhale",
            color = SolWhaleColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Ideas, bugs, and Solflaires",
            color = SolWhaleColors.TextMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SolWhaleColors.ButtonPrimaryBg)
                .clickable(onClick = onOpenSignIn),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Sign in",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun RedditPostCard(
    post: CommunityPost,
    token: String,
    isExpanded: Boolean,
    replies: List<CommunityReply>,
    isLoadingReplies: Boolean,
    replyDraft: String,
    isPostingReply: Boolean,
    onToggleUpvote: () -> Unit,
    onToggleComments: () -> Unit,
    onReplyDraftChange: (String) -> Unit,
    onSendReply: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    val (headline, detailBody) = remember(post.body) { post.splitHeadlineAndBody() }
    val flairAccent = solflaireColor(post.category)
    val flairLabel = Solflaire.fromId(post.category).label
    val avatarColor = avatarColorFor(post.authorHandle, post.isTeam)
    val initial = post.authorHandle.firstOrNull()?.uppercaseChar()?.toString() ?: "U"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SolWhaleColors.Canvas)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Meta row: mini avatar + u/author + SolWhale Labs badge + timestamp + Solflaire pill + overflow
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(avatarColor.copy(alpha = 0.20f))
                    .border(1.dp, avatarColor.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    color = avatarColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "u/" + post.authorHandle,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (post.isTeam) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(SolWhaleColors.HudCyan.copy(alpha = 0.18f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "SolWhale Labs",
                            color = SolWhaleColors.HudCyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    text = "· " + CommunityParser.formatRelativeTime(post.createdAt),
                    color = SolWhaleColors.TextMuted,
                    fontSize = 11.sp,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(flairAccent.copy(alpha = 0.15f))
                        .border(0.8.dp, flairAccent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = flairLabel,
                        color = flairAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Box {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { showMenu = true },
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(Glyph.MORE_HORIZ, SolWhaleColors.TextMuted, size = 16.dp, strokeWidth = 1.8.dp)
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = SolWhaleColors.GroupSurface,
                ) {
                    if (post.isAuthor) {
                        DropdownMenuItem(
                            text = { Text("Delete", color = ToolsPalette.RiskCoral, fontSize = 13.sp) },
                            onClick = {
                                showMenu = false
                                onDelete()
                            },
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Report", color = SolWhaleColors.TextPrimary, fontSize = 13.sp) },
                            onClick = {
                                showMenu = false
                                onReport()
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Bold Reddit headline + detail body
        Text(
            text = headline,
            color = SolWhaleColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 22.sp,
        )
        if (!detailBody.isNullOrBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = detailBody,
                color = SolWhaleColors.TextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }

        // Inline Image or Video Media
        if (!post.mediaUrl.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            PostMediaAttachment(
                mediaUrl = post.mediaUrl,
                mediaType = post.mediaType ?: "image",
                token = token,
                onOpenExternal = { url ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                },
            )
        }

        Spacer(Modifier.height(12.dp))

        // Bottom Reddit pill action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Upvote pill
            val upColor = if (post.viewerVoted) SolWhaleColors.HudCyan else SolWhaleColors.TextSecondary
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (post.viewerVoted) SolWhaleColors.HudCyan.copy(alpha = 0.16f)
                        else SolWhaleColors.GlassCard,
                    )
                    .border(
                        1.dp,
                        if (post.viewerVoted) SolWhaleColors.HudCyan.copy(alpha = 0.55f)
                        else SolWhaleColors.GroupBorder,
                        RoundedCornerShape(999.dp),
                    )
                    .clickable(onClick = onToggleUpvote)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                LineIcon(Glyph.UPVOTE, upColor, size = 14.dp, strokeWidth = 1.9.dp)
                Text(
                    text = post.upvotes.toString(),
                    color = upColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Comments pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isExpanded) SolWhaleColors.ActionSlate else SolWhaleColors.GlassCard)
                    .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleComments)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                LineIcon(Glyph.COMMENT, SolWhaleColors.TextSecondary, size = 14.dp, strokeWidth = 1.8.dp)
                Text(
                    text = post.replyCount.toString(),
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            // Share pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SolWhaleColors.GlassCard)
                    .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(999.dp))
                    .clickable(onClick = onShare)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                LineIcon(Glyph.SHARE, SolWhaleColors.TextSecondary, size = 14.dp, strokeWidth = 1.8.dp)
                Text(
                    text = "Share",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Indented vertical-line Reddit comment thread
        if (isExpanded) {
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isLoadingReplies) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = SolWhaleColors.HudCyan,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Loading comments...", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                    }
                } else if (replies.isEmpty()) {
                    Text("No comments yet", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                } else {
                    replies.forEach { reply ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .heightIn(min = 40.dp)
                                    .background(SolWhaleColors.HudCyan.copy(alpha = 0.28f)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "u/" + reply.authorHandle,
                                        color = SolWhaleColors.TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (reply.isTeam) {
                                        Text(
                                            text = "SolWhale Labs",
                                            color = SolWhaleColors.HudCyan,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Text(
                                        text = "· " + CommunityParser.formatRelativeTime(reply.createdAt),
                                        color = SolWhaleColors.TextMuted,
                                        fontSize = 11.sp,
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = reply.body,
                                    color = SolWhaleColors.TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }
                }

                // "Add a comment" bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .background(SolWhaleColors.InputSurface)
                        .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(999.dp))
                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (replyDraft.isEmpty()) {
                            Text(
                                text = "Add a comment",
                                color = SolWhaleColors.Placeholder,
                                fontSize = 13.sp,
                            )
                        }
                        BasicTextField(
                            value = replyDraft,
                            onValueChange = onReplyDraftChange,
                            textStyle = TextStyle(color = SolWhaleColors.TextPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(SolWhaleColors.HudCyan),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (replyDraft.trim().length >= 2 && !isPostingReply) SolWhaleColors.ButtonPrimaryBg
                                else SolWhaleColors.ActionSlate,
                            )
                            .clickable(enabled = replyDraft.trim().length >= 2 && !isPostingReply, onClick = onSendReply)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (isPostingReply) "..." else "Reply",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PostMediaAttachment(
    mediaUrl: String,
    mediaType: String,
    token: String,
    onOpenExternal: (String) -> Unit,
) {
    if (mediaType == "video") {
        var playingInline by remember(mediaUrl) { mutableStateOf(false) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SolWhaleColors.GlassCard)
                .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (playingInline) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoURI(Uri.parse(mediaUrl), mapOf("Authorization" to ("Bearer " + token)))
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                start()
                            }
                            setOnErrorListener { _, _, _ ->
                                playingInline = false
                                onOpenExternal(mediaUrl)
                                true
                            }
                        }
                    },
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { playingInline = true },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(SolWhaleColors.HudCyan.copy(alpha = 0.20f))
                            .border(1.5.dp, SolWhaleColors.HudCyan, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        LineIcon(Glyph.PLAY, SolWhaleColors.HudCyan, size = 24.dp, strokeWidth = 2.dp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Tap to play video",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    } else {
        var bitmap by remember(mediaUrl) { mutableStateOf<Bitmap?>(null) }
        var failed by remember(mediaUrl) { mutableStateOf(false) }

        LaunchedEffect(mediaUrl, token) {
            val loaded = loadRemoteBitmap(mediaUrl, token)
            bitmap = loaded
            failed = loaded == null
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp, max = 280.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SolWhaleColors.GlassCard)
                .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                bitmap != null -> {
                    Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = "Post image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 280.dp),
                    )
                }
                failed -> {
                    Text(
                        text = "Image unavailable",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 12.sp,
                    )
                }
                else -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = SolWhaleColors.HudCyan,
                        strokeWidth = 2.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatePostDialog(
    token: String,
    client: CommunityClient,
    authorHandle: String?,
    initialFlair: Solflaire,
    onDismiss: () -> Unit,
    onUnauthorized: () -> Unit,
    onCreated: (CommunityPost) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var flair by remember { mutableStateOf(initialFlair) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var attachment by remember { mutableStateOf<PendingMediaAttachment?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var statusLabel by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val combined = CommunityParser.combineTitleAndBody(title, body)
    val charCount = combined.length
    val canPost = charCount in 3..600 && !submitting

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val isVideo = mime.startsWith("video/")
            val name = queryDisplayName(context, uri)
            val thumb = if (!isVideo) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                            BitmapFactory.decodeStream(stream, null, opts)
                        }
                    }.getOrNull()
                }
            } else {
                null
            }
            attachment = PendingMediaAttachment(
                uri = uri,
                displayName = name,
                mimeType = mime,
                isVideo = isVideo,
                previewBitmap = thumb,
            )
            errorMsg = null
        }
    }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        containerColor = SolWhaleColors.GroupSurface,
        title = {
            Text(
                text = "Create Post",
                color = SolWhaleColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Solflaire",
                    color = SolWhaleColors.TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Solflaire.postFlaires.forEach { option ->
                        val active = flair == option
                        val accent = solflaireColor(option.id)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) accent.copy(alpha = 0.18f) else SolWhaleColors.GlassCardAlt)
                                .border(
                                    1.dp,
                                    if (active) accent else SolWhaleColors.GroupBorder,
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable { flair = option }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = option.label,
                                color = if (active) accent else SolWhaleColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Title (optional)", color = SolWhaleColors.TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SolWhaleColors.TextPrimary,
                        unfocusedTextColor = SolWhaleColors.TextPrimary,
                        focusedBorderColor = SolWhaleColors.HudCyan,
                        unfocusedBorderColor = SolWhaleColors.GroupBorder,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(600) },
                    label = { Text("Body", color = SolWhaleColors.TextMuted) },
                    minLines = 3,
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SolWhaleColors.TextPrimary,
                        unfocusedTextColor = SolWhaleColors.TextPrimary,
                        focusedBorderColor = SolWhaleColors.HudCyan,
                        unfocusedBorderColor = SolWhaleColors.GroupBorder,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Photo / Video attachment picker row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SolWhaleColors.GlassCardAlt)
                            .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(999.dp))
                            .clickable(enabled = !submitting) {
                                mediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LineIcon(Glyph.MEDIA, SolWhaleColors.HudCyan, size = 15.dp, strokeWidth = 1.8.dp)
                        Text(
                            text = "Photo / Video",
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text(
                        text = charCount.toString() + " / 600",
                        color = if (charCount > 600) ToolsPalette.RiskCoral else SolWhaleColors.TextMuted,
                        fontSize = 11.sp,
                    )
                }

                // Selected attachment preview
                val currentAttachment = attachment
                if (currentAttachment != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SolWhaleColors.GlassCardAlt)
                            .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(12.dp))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (currentAttachment.previewBitmap != null) {
                            Image(
                                bitmap = currentAttachment.previewBitmap.asImageBitmap(),
                                contentDescription = currentAttachment.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SolWhaleColors.HudCyan.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                LineIcon(
                                    if (currentAttachment.isVideo) Glyph.PLAY else Glyph.MEDIA,
                                    SolWhaleColors.HudCyan,
                                    size = 18.dp,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentAttachment.displayName,
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (currentAttachment.isVideo) "Video attached" else "Image attached",
                                color = SolWhaleColors.TextMuted,
                                fontSize = 11.sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(SolWhaleColors.ActionSlate)
                                .clickable(enabled = !submitting) { attachment = null },
                            contentAlignment = Alignment.Center,
                        ) {
                            LineIcon(Glyph.CLOSE, SolWhaleColors.TextSecondary, size = 13.dp, strokeWidth = 2.dp)
                        }
                    }
                }

                if (statusLabel != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = SolWhaleColors.HudCyan,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(statusLabel!!, color = SolWhaleColors.HudCyan, fontSize = 12.sp)
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canPost,
                onClick = {
                    scope.launch {
                        submitting = true
                        errorMsg = null
                        var uploadedUrl: String? = null
                        var uploadedType: String? = null
                        val pending = attachment
                        if (pending != null) {
                            statusLabel = if (pending.isVideo) "Uploading video..." else "Uploading image..."
                            val maxBytes = if (pending.isVideo) CommunityClient.MAX_VIDEO_BYTES else CommunityClient.MAX_IMAGE_BYTES
                            val bytes = withContext(Dispatchers.IO) {
                                runCatching {
                                    context.contentResolver.openInputStream(pending.uri)?.use { it.readBytes() }
                                }.getOrNull()
                            }
                            if (bytes == null || bytes.isEmpty()) {
                                errorMsg = "Could not read selected file."
                                submitting = false
                                statusLabel = null
                                return@launch
                            }
                            if (bytes.size > maxBytes) {
                                val mb = maxBytes / (1024 * 1024)
                                errorMsg = "File exceeds " + mb + " MB limit."
                                submitting = false
                                statusLabel = null
                                return@launch
                            }
                            when (val up = client.uploadMedia(token, bytes, pending.mimeType)) {
                                is CommunityResult.Ok -> {
                                    uploadedUrl = up.data.mediaUrl
                                    uploadedType = up.data.mediaType
                                }
                                is CommunityResult.Err -> {
                                    if (up.isUnauthorized) {
                                        onUnauthorized()
                                    } else {
                                        errorMsg = up.message
                                    }
                                    submitting = false
                                    statusLabel = null
                                    return@launch
                                }
                            }
                        }
                        statusLabel = "Publishing..."
                        when (val res = client.createPost(token, flair.id, combined, uploadedUrl, uploadedType, authorHandle)) {
                            is CommunityResult.Ok -> onCreated(res.data)
                            is CommunityResult.Err -> {
                                if (res.isUnauthorized) onUnauthorized()
                                else errorMsg = res.message
                            }
                        }
                        submitting = false
                        statusLabel = null
                    }
                },
            ) {
                Text(
                    text = if (submitting) "Posting..." else "Post",
                    color = if (canPost) SolWhaleColors.HudCyan else SolWhaleColors.TextMuted,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !submitting, onClick = onDismiss) {
                Text("Cancel", color = SolWhaleColors.TextSecondary)
            }
        },
    )
}
