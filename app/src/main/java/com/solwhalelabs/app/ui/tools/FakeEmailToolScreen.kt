package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.GroupedRow
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.StatusTone
import com.solwhalelabs.app.ui.SuiteIcon

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.solwhalelabs.app.tools.emailcheck.EmailCheckLevel
import com.solwhalelabs.app.tools.emailcheck.EmailCheckResult
import com.solwhalelabs.app.tools.emailcheck.FakeEmailEngine
import kotlinx.coroutines.launch

@Composable
fun FakeEmailToolScreen(
    onShare: (String, String) -> Unit,
    onClose: () -> Unit,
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

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(
            title = "Fake Email Check",
            onClose = onClose,
            onShare = result?.let { r ->
                { onShare("Fake Email Check", "Fake Email Check\n${r.target}\n${r.headline}\nhttps://solwhalelabs.com/\n@solwhalelabs") }
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Check a sender domain's email protection, or paste raw email headers to spot spoofed senders.",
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
                onValueChange = { input = it },
                minLines = if (mode == 1) 6 else 1,
                maxLines = if (mode == 1) 12 else 1,
                singleLine = mode == 0,
                placeholder = {
                    Text(
                        if (mode == 0) "example.com or billing@example.com" else "Paste raw email headers here...",
                        color = SolWhaleColors.Placeholder,
                        fontSize = 13.sp,
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = DarkFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                CompactAction("Check", enabled = input.isNotBlank(), loading = loading, onClick = ::run)
            }
            error?.let { Text(it, color = SolWhaleColors.BadgeHighFg, fontSize = 13.sp) }
            result?.let { r ->
                GroupedContainer {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(r.target, color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            com.solwhalelabs.app.ui.StatusPill(r.level.label, if (r.level == EmailCheckLevel.NO_RED_FLAGS) StatusTone.GREEN else StatusTone.SLATE)
                        }
                        Text(r.headline, color = SolWhaleColors.TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
                com.solwhalelabs.app.ui.SectionLabel("Details")
                GroupedContainer {
                    r.facts.forEachIndexed { i, (k, v) ->
                        if (i > 0) com.solwhalelabs.app.ui.GroupDivider(inset = 18.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(k, color = SolWhaleColors.TextMuted, fontSize = 13.sp)
                            Text(v, color = SolWhaleColors.TextPrimary, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
                if (r.indicators.isNotEmpty()) {
                    com.solwhalelabs.app.ui.SectionLabel("Red flags")
                    GroupedContainer {
                        r.indicators.forEachIndexed { i, ind ->
                            if (i > 0) com.solwhalelabs.app.ui.GroupDivider(inset = 18.dp)
                            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(ind.title, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    com.solwhalelabs.app.ui.StatusPill(ind.level.label, StatusTone.SLATE)
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(ind.detail, color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
