package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.emailcheck.EmailCheckLevel
import com.solwhalelabs.app.tools.emailcheck.EmailCheckResult
import com.solwhalelabs.app.tools.emailcheck.FakeEmailEngine
import com.solwhalelabs.app.ui.Glyph
import com.solwhalelabs.app.ui.GroupDivider
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.LineIcon
import com.solwhalelabs.app.ui.SectionLabel
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.launch

@Composable
fun FakeEmailToolScreen(
    onShare: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "Fake Email Check", onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FakeEmailContent(onShare = onShare)
        }
    }
}

@Composable
fun FakeEmailContent(
    onShare: (String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<EmailCheckResult?>(null) }

    fun run() {
        error = null
        result = null
        if (mode == 1) {
            if (input.isBlank()) return
            result = FakeEmailEngine.analyseHeaders(input)
            return
        }
        val domain = FakeEmailEngine.normaliseDomain(input)
        if (domain == null) {
            error = "Enter a sender domain or email address, for example example.com."
            return
        }
        loading = true
        scope.launch {
            runCatching { FakeEmailEngine.checkDomain(domain) }
                .onSuccess { result = it }
                .onFailure { error = "Could not look up DNS records. Check your connection and try again." }
            loading = false
        }
    }

    Text(
        text = if (mode == 0) "Checks a sender domain's SPF and DMARC protection via DNS over HTTPS."
        else "Analyses pasted email headers on your phone. Headers never leave this device.",
        color = SolWhaleColors.TextMuted,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )
    ToolSegmentRow(
        labels = listOf("Sender domain", "Paste headers"),
        selectedIndex = mode,
        onSelect = { mode = it; result = null; error = null },
    )
    OutlinedTextField(
        value = input,
        onValueChange = {
            input = it
            if (mode == 0 && FakeEmailEngine.looksLikeHeaders(it)) mode = 1
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = mode == 0,
        minLines = if (mode == 1) 4 else 1,
        maxLines = if (mode == 1) 8 else 1,
        placeholder = {
            Text(
                if (mode == 0) "billing@example.com or example.com" else "Paste raw email headers (From:, Reply-To:, Authentication-Results:)...",
                color = SolWhaleColors.Placeholder,
                fontSize = 13.sp,
            )
        },
        trailingIcon = if (input.isNotEmpty()) {
            {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            input = ""
                            result = null
                            error = null
                        }
                        .semantics { contentDescription = "Clear email input" },
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
                }
            }
        } else null,
        shape = RoundedCornerShape(14.dp),
        colors = DarkFieldColors(),
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        CompactAction(
            label = if (mode == 0) "Check domain" else "Analyse headers",
            enabled = input.isNotBlank() && !loading,
            loading = loading,
            onClick = { run() },
        )
    }
    error?.let {
        Text(it, color = SolWhaleColors.BadgeHighFg, fontSize = 13.sp, lineHeight = 18.sp)
    }
    result?.let { res ->
        GroupedContainer {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(res.target, color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    ResultLevelPill(
                        label = when (res.level) {
                            EmailCheckLevel.HIGH -> "High risk"
                            EmailCheckLevel.CAUTION -> "Caution"
                            EmailCheckLevel.NO_RED_FLAGS -> "Looks fine"
                        },
                        high = res.level == EmailCheckLevel.HIGH,
                        caution = res.level == EmailCheckLevel.CAUTION,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(res.headline, color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Share result",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                onShare("Fake Email Check", "Fake Email Check\n${res.target}\n${res.headline}\nhttps://solwhalelabs.com/\n@solwhalelabs")
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Text(
                        text = "Clear",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { result = null }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        if (res.facts.isNotEmpty()) {
            SectionLabel("Details")
            GroupedContainer {
                res.facts.forEachIndexed { i, (k, v) ->
                    if (i > 0) GroupDivider(inset = 18.dp)
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(k, color = SolWhaleColors.TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(v, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                    }
                }
            }
        }
        if (res.indicators.isNotEmpty()) {
            SectionLabel("What stood out")
            GroupedContainer {
                res.indicators.forEachIndexed { i, ind ->
                    if (i > 0) GroupDivider(inset = 18.dp)
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(ind.title, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(ind.detail, color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
}
