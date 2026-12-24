package com.solwhalelabs.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.data.Catalog
import com.solwhalelabs.app.data.DomainDetector
import com.solwhalelabs.app.data.RecentChecks
import com.solwhalelabs.app.data.RecentChecks.RecentCheck
import com.solwhalelabs.app.data.ToolCategory
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolEntry
import kotlinx.coroutines.delay

@Composable
fun HomeTopBar(
    onSignIn: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ToolsPalette.ElectricBlue),
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(Glyph.SHIELD, ToolsPalette.White, size = 20.dp)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "SolWhale",
                color = SolWhaleColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
            )
        }
        Box(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(999.dp))
                .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(999.dp))
                .clickable(onClick = onSignIn)
                .padding(horizontal = 18.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Sign in",
                color = SolWhaleColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    recent: List<RecentCheck>,
    checksRun: Int,
    onOpenTool: (ToolEntry) -> Unit,
    onScanDomain: (String) -> Unit,
    onOpenRecent: (RecentCheck) -> Unit,
    onRemoveRecent: (RecentCheck) -> Unit = {},
    onClearRecent: () -> Unit = {},
    onOpenAppsTab: () -> Unit,
    onOpenX: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val searching = query.isNotBlank()
    val domain = remember(query) { DomainDetector.normaliseDomain(query) }

    fun submit() {
        val d = DomainDetector.normaliseDomain(query)
        if (d != null) {
            focusManager.clearFocus()
            onScanDomain(d)
            query = ""
            return
        }
        val first = ToolDirectory.search(query).firstOrNull()
        if (first != null) {
            focusManager.clearFocus()
            onOpenTool(first)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .imePadding(),
    ) {
        AnimatedContent(
            targetState = searching,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "home-state",
            modifier = Modifier.weight(1f),
        ) { isSearching ->
            if (!isSearching) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "What do you want\nto protect today?",
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 28.sp,
                            lineHeight = 36.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            letterSpacing = (-0.4).sp,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        SearchPill(
                            query = query,
                            onQueryChange = { query = it },
                            onPlus = { sheetOpen = true },
                            onSubmit = { submit() },
                            focused = false,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        GroupedContainer {
                            homeQuickActions.forEachIndexed { index, action ->
                                if (index > 0) GroupDivider()
                                GroupedRow(
                                    icon = action.icon,
                                    accent = action.tileColor,
                                    title = action.title,
                                    subtitle = action.subtitle,
                                    tileColor = action.tileColor,
                                    tileBorder = action.tileColor,
                                    glyphColor = ToolsPalette.White,
                                    tileCornerRadius = 12.dp,
                                    onClick = {
                                        if (action.toolId == null) onOpenAppsTab()
                                        else ToolDirectory.byId(action.toolId)?.let(onOpenTool)
                                    },
                                )
                            }
                        }
                        if (recent.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(26.dp))
                            RecentChecksStrip(
                                recent = recent,
                                checksRun = checksRun,
                                onOpenRecent = onOpenRecent,
                                onRemoveRecent = onRemoveRecent,
                                onClearRecent = onClearRecent,
                            )
                        }
                    }
                    XPill(onClick = onOpenX, modifier = Modifier.align(Alignment.CenterHorizontally))
                    Spacer(modifier = Modifier.height(14.dp))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(modifier = Modifier.height(6.dp))
                    SearchPill(
                        query = query,
                        onQueryChange = { query = it },
                        onPlus = { sheetOpen = true },
                        onSubmit = { submit() },
                        focused = true,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    val matches = remember(query, domain) {
                        if (domain != null) ToolDirectory.entries.filter {
                            it.target is com.solwhalelabs.app.data.ToolTarget.NativeCheck &&
                                (it.target as com.solwhalelabs.app.data.ToolTarget.NativeCheck).check.let { c ->
                                    c == com.solwhalelabs.app.data.CheckType.WEBSITE ||
                                        c == com.solwhalelabs.app.data.CheckType.AI_APP ||
                                        c == com.solwhalelabs.app.data.CheckType.STORE
                                }
                        } + ToolDirectory.entries.filter { it.id == "website-watchdog" || it.id == "ddos-bot-lockdown" }
                        else ToolDirectory.search(query)
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                    ) {
                        if (domain != null) {
                            item {
                                ScanDomainCard(domain = domain, onClick = {
                                    focusManager.clearFocus()
                                    onScanDomain(domain)
                                    query = ""
                                })
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                        item {
                            Text(
                                text = "MATCHING TOOLS",
                                color = SolWhaleColors.Placeholder,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.4.sp,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp),
                            )
                        }
                        if (matches.isEmpty()) {
                            item {
                                Text(
                                    text = "No tools match that yet. Try a word like wifi, breach, wallet or shopify, or enter a website to scan it.",
                                    color = SolWhaleColors.TextMuted,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                )
                            }
                        }
                        items(matches, key = { it.id }) { tool ->
                            ToolCard(tool = tool, onClick = {
                                focusManager.clearFocus()
                                onOpenTool(tool)
                            })
                        }
                    }
                }
            }
        }
    }

    if (sheetOpen) {
        ToolSheet(
            recent = recent,
            onDismiss = { sheetOpen = false },
            onOpenTool = {
                sheetOpen = false
                onOpenTool(it)
            },
            onRemoveRecent = onRemoveRecent,
            onClearRecent = onClearRecent,
            onOpenRecent = {
                sheetOpen = false
                onOpenRecent(it)
            },
        )
    }
}

@Composable
private fun SearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    onPlus: () -> Unit,
    onSubmit: () -> Unit,
    focused: Boolean,
) {
    var hasFocus by remember { mutableStateOf(false) }
    val active = query.isNotBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(SolWhaleColors.SurfaceLow)
            .border(
                1.dp,
                if (focused || hasFocus) SolWhaleColors.FocusBorder else SolWhaleColors.HairlineStrong,
                RoundedCornerShape(28.dp),
            )
            .padding(start = 8.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onPlus)
                .semantics { contentDescription = "Browse all tools" },
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(Glyph.PLUS, SolWhaleColors.TextSecondary, size = 22.dp)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                RotatingPlaceholder(paused = hasFocus)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = SolWhaleColors.TextPrimary, fontSize = 16.sp),
                cursorBrush = SolidColor(SolWhaleColors.TextPrimary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }, onGo = { onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { hasFocus = it.isFocused }
                    .semantics { contentDescription = "Search a tool or website" },
            )
        }
        if (active) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") }
                    .semantics { contentDescription = "Clear search" },
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
            }
            Spacer(modifier = Modifier.width(4.dp))
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (active) ToolsPalette.ElectricBlue else SolWhaleColors.ArrowIdleBg)
                .clickable(onClick = onSubmit)
                .semantics { contentDescription = "Go" },
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(
                Glyph.ARROW_UP,
                if (active) ToolsPalette.White else SolWhaleColors.ArrowIdleFg,
                size = 18.dp,
                strokeWidth = 2.dp,
            )
        }
    }
}

@Composable
private fun RotatingPlaceholder(paused: Boolean) {
    val hints = ToolDirectory.placeholderHints
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(paused) {
        if (paused) return@LaunchedEffect
        while (true) {
            delay(3500)
            index = (index + 1) % hints.size
        }
    }
    Crossfade(targetState = index, animationSpec = tween(600), label = "placeholder") { i ->
        Text(
            text = hints[i],
            color = SolWhaleColors.Placeholder,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ShortcutPill(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(SolWhaleColors.SurfaceLow)
            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = SolWhaleColors.TextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun XPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .semantics { contentDescription = "SolWhale Labs on X" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(Glyph.X_LOGO, SolWhaleColors.TextSecondary, size = 13.dp, strokeWidth = 1.6.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "@solwhalelabs",
            color = SolWhaleColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun RecentChecksStrip(
    recent: List<RecentCheck>,
    checksRun: Int,
    onOpenRecent: (RecentCheck) -> Unit,
    onRemoveRecent: (RecentCheck) -> Unit,
    onClearRecent: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Recent checks",
                color = SolWhaleColors.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            val label = RecentChecks.counterLabel(checksRun)
            if (label.isNotEmpty()) {
                Text(
                    text = "  \u00B7  $label",
                    color = SolWhaleColors.Placeholder,
                    fontSize = 12.sp,
                )
            }
          }
          Text(
                    text = "Clear",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onClearRecent)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            recent.take(6).forEach { item ->
                Row(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(SolWhaleColors.SurfaceLow)
                        .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(999.dp))
                        .padding(start = 14.dp, end = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.target,
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clickable { onOpenRecent(item) }
                            .padding(vertical = 9.dp),
                    )
                    Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onRemoveRecent(item) }
                                .semantics { contentDescription = "Remove recent check" },
                            contentAlignment = Alignment.Center,
                        ) {
                            LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
                        }
                }
            }
        }
    }
}

@Composable
fun ToolCard(
    tool: ToolEntry,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SolWhaleColors.SurfaceLow)
            .border(
                1.dp,
                if (highlighted) SolWhaleColors.FocusBorder else SolWhaleColors.Hairline,
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tool.title,
                color = SolWhaleColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = tool.subtitle,
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        LineIcon(Glyph.ARROW_RIGHT, SolWhaleColors.TextMuted, size = 18.dp)
    }
}

@Composable
private fun ScanDomainCard(domain: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SolWhaleColors.SurfaceElevated)
            .border(1.dp, SolWhaleColors.FocusBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(ToolsPalette.ElectricBlue),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(Glyph.SCAN, ToolsPalette.White, size = 18.dp)
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Scan $domain now",
                color = SolWhaleColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Launch live website hack check",
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
            )
        }
        LineIcon(Glyph.ARROW_RIGHT, SolWhaleColors.TextPrimary, size = 18.dp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolSheet(
    recent: List<RecentCheck>,
    onDismiss: () -> Unit,
    onOpenTool: (ToolEntry) -> Unit,
    onOpenRecent: (RecentCheck) -> Unit,
    onRemoveRecent: (RecentCheck) -> Unit = {},
    onClearRecent: () -> Unit = {},
) {
    var category by rememberSaveable { mutableStateOf(ToolCategory.ALL) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SolWhaleColors.SurfaceLow,
        contentColor = SolWhaleColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "All tools & apps",
                color = SolWhaleColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ToolCategory.entries.forEach { cat ->
                    val active = cat == category
                    Box(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) SolWhaleColors.ButtonPrimaryBg else Color.Transparent)
                            .border(
                                1.dp,
                                if (active) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.HairlineStrong,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { category = cat }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cat.label,
                            color = if (active) SolWhaleColors.ButtonPrimaryFg else SolWhaleColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (recent.isNotEmpty() && category == ToolCategory.ALL) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "RECENT CHECKS",
                                color = SolWhaleColors.Placeholder,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.4.sp,
                                modifier = Modifier.weight(1f).padding(start = 4.dp, bottom = 2.dp),
                            )
                            Text(
                    text = "Clear",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onClearRecent)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recent.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(999.dp))
                                        .padding(start = 14.dp, end = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        item.target,
                                        color = SolWhaleColors.TextSecondary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clickable { onOpenRecent(item) }
                                            .padding(vertical = 9.dp),
                                    )
                                    Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onRemoveRecent(item) }
                                .semantics { contentDescription = "Remove recent check" },
                            contentAlignment = Alignment.Center,
                        ) {
                            LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
                        }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                items(ToolDirectory.inCategory(category), key = { it.id }) { tool ->
                    ToolCard(tool = tool, onClick = { onOpenTool(tool) })
                }
            }
        }
    }
}

/** Home quick actions with vibrant solid icon tiles, matching the Tools tab colours (v1.5.5). */
internal data class HomeQuickAction(
    val toolId: String?,
    val title: String,
    val subtitle: String,
    val icon: SuiteIcon,
    val tileColor: androidx.compose.ui.graphics.Color,
)

internal val homeQuickActions: List<HomeQuickAction> = listOf(
    HomeQuickAction("website-hack-check", "Website & Email", "Check hijacking, spoofing & DDoS", SuiteIcon.LINK, ToolsPalette.ElectricBlue),
    HomeQuickAction("room-sweep", "Room Sweep", "Spot hidden cameras & Wi-Fi devices", SuiteIcon.ROOM, ToolsPalette.ElectricBlue),
    HomeQuickAction("wiretap-check", "Phone Wiretap Check", "Scan for taps, spyware & risky settings", SuiteIcon.TAP, ToolsPalette.CoralRed),
    HomeQuickAction("scam-scanner", "Scam Shield", "Check messages, QR codes & emails", SuiteIcon.SCAM, ToolsPalette.WarmOrange),
    HomeQuickAction("passgen", "PassGen", "Passwords, passphrases & leak check", SuiteIcon.KEY, ToolsPalette.PunchyViolet),
)
