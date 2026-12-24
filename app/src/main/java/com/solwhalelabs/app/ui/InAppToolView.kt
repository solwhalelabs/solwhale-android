package com.solwhalelabs.app.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.solwhalelabs.app.data.ShareText

data class WebTarget(val title: String, val url: String)

/** Returns true when [url] should stay inside the in-app view. */
fun staysInApp(url: String): Boolean {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "https") return false
    val host = uri.host?.lowercase() ?: return false
    return host == "solwhalelabs.com" ||
        host.endsWith(".solwhalelabs.com") ||
        host == "gumroad.com" ||
        host.endsWith(".gumroad.com")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppToolView(
    target: WebTarget,
    onClose: () -> Unit,
    onShare: (String, String) -> Unit,
    onOpenExternal: (String) -> Unit,
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    var currentUrl by remember(target) { mutableStateOf(target.url) }

    fun goBack() {
        val wv = webView
        if (wv != null && wv.canGoBack()) wv.goBack() else onClose()
    }

    BackHandler { goBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopBarIcon(Glyph.BACK, "Back") { goBack() }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = target.title,
                color = SolWhaleColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TopBarIcon(Glyph.SHARE, "Share") { onShare(target.title, ShareText.build(target.title, currentUrl)) }
            TopBarIcon(Glyph.RELOAD, "Reload") { webView?.reload() }
        }
        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = SolWhaleColors.TextPrimary,
                trackColor = SolWhaleColors.Hairline,
            )
        } else {
            HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.NavHairline)
        }
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(android.graphics.Color.parseColor("#0B0C0F"))
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.setSupportMultipleWindows(false)
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val url = request.url.toString()
                            if (staysInApp(url)) return false
                            val scheme = request.url.scheme?.lowercase()
                            if (scheme == "https" || scheme == "mailto") onOpenExternal(url)
                            return true
                        }

                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                            loading = true
                            if (url != null) currentUrl = url
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            loading = false
                            if (url != null) currentUrl = url
                        }
                    }
                    loadUrl(target.url)
                    webView = this
                }
            },
            onRelease = { view ->
                view.stopLoading()
                view.destroy()
                if (webView === view) webView = null
            },
        )
    }
}

@Composable
fun TopBarIcon(glyph: Glyph, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(glyph, SolWhaleColors.TextPrimary, size = 21.dp)
    }
}
