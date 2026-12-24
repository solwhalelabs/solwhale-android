package com.solwhalelabs.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.billing.BillingProducts
import com.solwhalelabs.app.billing.BillingState
import com.solwhalelabs.app.billing.PlanTier

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpgradeBottomSheet(
    featureName: String,
    billingState: BillingState,
    onSubscribeShield: () -> Unit,
    requiredTier: PlanTier = PlanTier.SHIELD,
    onComparePlans: () -> Unit,
    onRestorePurchases: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val shieldPrice = BillingProducts.formatPrice(requiredTier, billingState.productPrices)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SolWhaleColors.GroupSurface,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        text = "Upgrade to ${requiredTier.displayName}",
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    StatusPill("Shield", StatusTone.GREEN)
                }
                Text(
                    text = shieldPrice,
                    color = SolWhaleColors.AccentSky,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Text(
                text = "$featureName is included in SolWhale Shield. Unlock Live Scam Shield alerts and Room Sweep hidden camera & Wi-Fi scans.",
                color = SolWhaleColors.TextMuted,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SolWhaleColors.Canvas)
                    .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• Live Scam Shield for incoming SMS & WhatsApp alerts", color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                    Text("• Room Sweep Magnetic & Wi-Fi camera scans", color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                    Text("• Cancel any time in Google Play settings", color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                }
            }

            billingState.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(SolWhaleColors.SoftLight)
                    .clickable(onClick = onSubscribeShield)
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = com.solwhalelabs.app.data.PlansCatalog.UPGRADE_SHEET_CTA,
                    color = SolWhaleColors.Canvas,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Compare all plans",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onComparePlans)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
                Text(
                    text = "Restore purchases",
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onRestorePurchases)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}
