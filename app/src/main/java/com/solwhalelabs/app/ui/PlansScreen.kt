package com.solwhalelabs.app.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.billing.BillingProducts
import com.solwhalelabs.app.billing.BillingState
import com.solwhalelabs.app.billing.PlanTier
import com.solwhalelabs.app.data.PlansCatalog
import com.solwhalelabs.app.data.SubscriptionPlan
import com.solwhalelabs.app.ui.tools.NativeToolTopBar

@Composable
fun PlansScreen(
    billingState: BillingState,
    onSubscribe: (String) -> Unit,
    onRestorePurchases: () -> Unit,
    onManageInGooglePlay: () -> Unit,
    onClose: () -> Unit,
) {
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
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Subscriptions are billed through Google Play and can be managed or cancelled any time in Play Store settings.",
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            billingState.statusMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SolWhaleColors.GroupSurface)
                        .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = msg,
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            SectionLabel("Personal")
            PlansCatalog.personalPlans.forEach { plan ->
                PlanCard(
                    plan = plan,
                    billingState = billingState,
                    highlighted = plan.tier == PlanTier.SHIELD,
                    onSubscribe = onSubscribe,
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            SectionLabel("Business")
            PlansCatalog.businessPlans.forEach { plan ->
                PlanCard(
                    plan = plan,
                    billingState = billingState,
                    highlighted = false,
                    onSubscribe = onSubscribe,
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            SectionLabel("Google Play billing")
            GroupedContainer {
                GroupedRow(
                    icon = SuiteIcon.LINK,
                    accent = SolWhaleColors.AccentSky,
                    title = "Manage in Google Play",
                    subtitle = "Change or cancel active subscriptions",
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

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PlanCard(
    plan: SubscriptionPlan,
    billingState: BillingState,
    highlighted: Boolean,
    onSubscribe: (String) -> Unit,
) {
    val isCurrent = billingState.activeTier == plan.tier
    val price = BillingProducts.formatPrice(plan.tier, billingState.productPrices)
    val borderColor = when {
        isCurrent -> SolWhaleColors.PillGreenFg.copy(alpha = 0.35f)
        highlighted -> SolWhaleColors.AccentSky.copy(alpha = 0.30f)
        else -> SolWhaleColors.GroupBorder
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SolWhaleColors.GroupSurface)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = plan.name,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (isCurrent) {
                    StatusPill("Current plan", StatusTone.GREEN)
                }
            }
            Text(
                text = price,
                color = if (highlighted && !isCurrent) SolWhaleColors.AccentSky else SolWhaleColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Text(
            text = plan.summary,
            color = SolWhaleColors.TextMuted,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            plan.features.forEach { feat ->
                Text(
                    text = "• $feat",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                )
            }
        }

        val pid = plan.productId
        if (pid != null && !isCurrent) {
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (highlighted) SolWhaleColors.SoftLight else SolWhaleColors.IconTile)
                    .border(
                        width = 1.dp,
                        color = if (highlighted) SolWhaleColors.SoftLight else SolWhaleColors.HairlineStrong,
                        shape = RoundedCornerShape(999.dp),
                    )
                    .clickable { onSubscribe(pid) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Subscribe with Google Play",
                    color = if (highlighted) SolWhaleColors.Canvas else SolWhaleColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
