package com.solwhalelabs.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.billing.BillingProducts
import com.solwhalelabs.app.billing.BillingState
import com.solwhalelabs.app.data.PlansCatalog
import com.solwhalelabs.app.data.PricingCard
import com.solwhalelabs.app.ui.tools.NativeToolTopBar

private val PopularBlue = Color(0xFF2563EB)
private val CardBorder = Color(0xFF262933)
private val OutlineBorder = Color(0xFF3A3F4B)
private val CardTitle = Color(0xFFF3F4F6)
private val BulletText = Color(0xFFD1D5DB)
private val CaptionMuted = Color(0xFF8B92A0)

@Composable
fun PlansScreen(
    billingState: BillingState,
    onSubscribe: (String) -> Unit,
    onRestorePurchases: () -> Unit,
    onManageInGooglePlay: () -> Unit,
    onClose: () -> Unit,
) {
    val cards = PlansCatalog.carouselCards
    val pagerState = rememberPagerState(initialPage = PlansCatalog.INITIAL_PAGE) { cards.size }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Plans & Upgrade", onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Compact current-plan pill
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SolWhaleColors.GroupSurface)
                    .border(1.dp, CardBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = "Current plan: ${billingState.activeTier.displayName}",
                    color = BulletText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            billingState.statusMessage?.let { msg ->
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SolWhaleColors.GroupSurface)
                        .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(text = msg, color = CardTitle, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 44.dp),
                pageSpacing = 12.dp,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
            ) { page ->
                PricingCardView(
                    card = cards[page],
                    billingState = billingState,
                    onSubscribe = onSubscribe,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                cards.indices.forEach { i ->
                    val active = pagerState.currentPage == i
                    Box(
                        modifier = Modifier
                            .size(if (active) 8.dp else 7.dp)
                            .clip(CircleShape)
                            .background(if (active) PopularBlue else OutlineBorder),
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Column(modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                GroupedContainer {
                    GroupedRow(
                        icon = SuiteIcon.LINK,
                        accent = SolWhaleColors.AccentSky,
                        title = "Manage in Google Play",
                        subtitle = "Change or cancel your subscription",
                        onClick = onManageInGooglePlay,
                    )
                    GroupDivider()
                    GroupedRow(
                        icon = SuiteIcon.SHIELD_EYE,
                        accent = SolWhaleColors.AccentEmerald,
                        title = "Restore purchases",
                        subtitle = if (billingState.isLoading) "Checking Google Play…" else "Sync active plans on this device",
                        showChevron = false,
                        onClick = onRestorePurchases,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = PlansCatalog.BILLING_CAPTION,
                    color = CaptionMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PricingCardView(
    card: PricingCard,
    billingState: BillingState,
    onSubscribe: (String) -> Unit,
) {
    val isCurrent = billingState.activeTier == card.tier
    val pid = card.productId
    val canTap = !isCurrent && pid != null
    val price = BillingProducts.formatPrice(card.tier, billingState.productPrices)
    val highlighted = card.mostPopular
    val shape = RoundedCornerShape(24.dp)

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
                .clip(shape)
                .background(SolWhaleColors.GroupSurface)
                .border(
                    width = if (highlighted) 1.5.dp else 1.dp,
                    color = if (highlighted) Color.White.copy(alpha = 0.28f) else CardBorder,
                    shape = shape,
                )
                .clickable(enabled = canTap) { if (pid != null) onSubscribe(pid) }
                .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            Text(text = card.name, color = CardTitle, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = price, color = BulletText, fontSize = 16.sp, fontWeight = FontWeight.Medium)

            Spacer(modifier = Modifier.height(20.dp))
            val buttonShape = RoundedCornerShape(999.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(buttonShape)
                    .then(
                        when {
                            isCurrent -> Modifier.background(SolWhaleColors.GroupSurface).border(1.dp, CardBorder, buttonShape)
                            highlighted -> Modifier.background(Color.White)
                            else -> Modifier.background(SolWhaleColors.GroupSurface).border(1.dp, OutlineBorder, buttonShape)
                        },
                    )
                    .clickable(enabled = !isCurrent && pid != null) { if (pid != null) onSubscribe(pid) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isCurrent) PlansCatalog.CURRENT_PLAN_LABEL else card.ctaLabel,
                    color = when {
                        isCurrent -> CaptionMuted
                        highlighted -> SolWhaleColors.Canvas
                        else -> CardTitle
                    },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                card.bullets.forEach { bullet ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text(text = "✓", color = BulletText, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(text = bullet, color = BulletText, fontSize = 13.5.sp, lineHeight = 18.sp)
                    }
                }
            }
        }

        if (highlighted) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(999.dp))
                    .background(PopularBlue)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            ) {
                Text(
                    text = PlansCatalog.MOST_POPULAR_LABEL,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
