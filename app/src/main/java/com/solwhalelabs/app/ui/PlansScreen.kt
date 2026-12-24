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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.data.PlanAudience
import com.solwhalelabs.app.data.PlansCatalog
import com.solwhalelabs.app.ui.tools.NativeToolTopBar
import com.solwhalelabs.app.ui.tools.ToolSegmentRow

@Composable
fun PlansScreen(
    onOpenCheckout: (String) -> Unit,
    onClose: () -> Unit,
) {
    var billingIndex by remember { mutableIntStateOf(0) } // 0 = Monthly, 1 = One-time
    var audienceIndex by remember { mutableIntStateOf(0) } // 0 = Personal, 1 = Business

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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToolSegmentRow(
                labels = listOf("Monthly", "One-time"),
                selectedIndex = billingIndex,
                onSelect = { billingIndex = it },
            )

            if (billingIndex == 0) {
                ToolSegmentRow(
                    labels = listOf("Personal", "Business"),
                    selectedIndex = audienceIndex,
                    onSelect = { audienceIndex = it },
                )

                val audience = if (audienceIndex == 0) PlanAudience.PERSONAL else PlanAudience.BUSINESS
                val plans = PlansCatalog.plansFor(audience)

                SectionLabel(if (audience == PlanAudience.PERSONAL) "Personal plans" else "Business plans")
                GroupedContainer {
                    plans.forEachIndexed { idx, plan ->
                        if (idx > 0) GroupDivider(inset = 18.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = plan.name,
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = plan.price,
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (plan.isCurrent) {
                                    Spacer(modifier = Modifier.padding(start = 8.dp))
                                    StatusPill("Current", StatusTone.GREEN)
                                }
                            }
                            Text(
                                text = plan.summary,
                                color = SolWhaleColors.TextMuted,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                            )
                            val action = plan.actionLabel
                            val url = plan.url
                            if (action != null && url != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(SolWhaleColors.IconTile)
                                            .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(50))
                                            .clickable { onOpenCheckout(url) }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = action,
                                            color = SolWhaleColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                SectionLabel("One-time hands-on lockdowns")
                GroupedContainer {
                    PlansCatalog.oneTimeLockdowns.forEachIndexed { idx, item ->
                        if (idx > 0) GroupDivider(inset = 18.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenCheckout(item.url) }
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = item.name,
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = item.summary,
                                    color = SolWhaleColors.TextMuted,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                            Text(
                                text = item.price,
                                color = SolWhaleColors.TextSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 12.dp, end = 8.dp),
                            )
                            Chevron()
                        }
                    }
                }
            }

            Text(
                text = "Checkout opens on solwhalelabs.com/services/ with card and Solana Pay options.",
                color = SolWhaleColors.TextMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
