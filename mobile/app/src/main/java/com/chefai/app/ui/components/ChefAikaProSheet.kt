package com.chefai.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chefai.app.data.monetization.BillingUiState
import com.chefai.app.data.monetization.ProPlanTier
import com.chefai.app.data.monetization.RewardedAdUiState
import com.chefai.app.domain.vision.ScanQuotaPolicy
import com.chefai.app.ui.theme.ChefPalette

@Composable
fun ChefAikaProDialog(
    billingState: BillingUiState,
    rewardedAdState: RewardedAdUiState,
    remainingScansToday: Int,
    canWatchRewardedAd: Boolean,
    adFeedbackMessage: String? = null,
    onWatchRewardedAd: () -> Unit,
    onSelectPlan: (ProPlanTier) -> Unit,
    onRestorePurchases: () -> Unit,
    onUseOfflineTools: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = ChefPalette.RoastSurface,
            border = BorderStroke(1.dp, ChefPalette.Gold.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ChefPalette.Gold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = ChefPalette.GoldLight,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Chef Aika Pro",
                                style = MaterialTheme.typography.titleLarge,
                                color = ChefPalette.GoldLight,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (billingState.isProActive) {
                                    "Active • Unlimited AI Vision Scans"
                                } else if (remainingScansToday <= 0) {
                                    "Daily 3 free AI scans used today"
                                } else {
                                    "$remainingScansToday AI scan(s) remaining today"
                                },
                                fontSize = 12.sp,
                                color = ChefPalette.MutedSand
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ChefPalette.MutedSand)
                    }
                }

                // Benefit Highlights
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                    border = BorderStroke(1.dp, ChefPalette.WarmBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProBenefitRow("Unlimited AI Fridge & Produce Scans (detects 10+ items at once)")
                        ProBenefitRow("Unlimited AI Dish Recognition for Indian & global home meals")
                        ProBenefitRow("100% Ad-Free kitchen experience")
                        ProBenefitRow("All 412 recipes, Cook-Along voice & live stock stay offline")
                    }
                }

                // Free Instant Option: Watch 1 Short Ad for +3 Bonus Scans
                if (!billingState.isProActive && canWatchRewardedAd) {
                    Button(
                        onClick = onWatchRewardedAd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChefPalette.SageGreen,
                            contentColor = ChefPalette.EspressoBg
                        )
                    ) {
                        if (rewardedAdState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ChefPalette.EspressoBg
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Loading Short Ad...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Watch 1 Short Ad → +${ScanQuotaPolicy.REWARDED_AD_BONUS} Free AI Scans",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp
                            )
                        }
                    }
                }

                if (!adFeedbackMessage.isNullOrBlank()) {
                    Text(
                        text = adFeedbackMessage,
                        fontSize = 12.sp,
                        color = ChefPalette.Amber,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!billingState.isProActive) {
                    HorizontalDivider(color = ChefPalette.SubtleBorder)

                    Text(
                        text = "Or unlock Unlimited Scans with Chef Aika Pro",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ChefPalette.Cream
                    )

                    // Best-value Yearly Plan
                    Button(
                        onClick = { onSelectPlan(ProPlanTier.YEARLY) },
                        enabled = !billingState.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChefPalette.Gold,
                            contentColor = ChefPalette.EspressoBg
                        )
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = billingState.yearlyPriceLabel,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Best Value • Cancel anytime in Google Play",
                                fontSize = 10.5.sp,
                                color = ChefPalette.EspressoBg.copy(alpha = 0.8f)
                            )
                        }
                    }

                    // Monthly Plan
                    OutlinedButton(
                        onClick = { onSelectPlan(ProPlanTier.MONTHLY) },
                        enabled = !billingState.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ChefPalette.Gold)
                    ) {
                        Text(
                            text = billingState.monthlyPriceLabel,
                            color = ChefPalette.GoldLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                    }
                }

                if (!billingState.statusMessage.isNullOrBlank()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCardElevated),
                        border = BorderStroke(1.dp, ChefPalette.Amber.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = billingState.statusMessage,
                            modifier = Modifier.padding(10.dp),
                            fontSize = 12.sp,
                            color = ChefPalette.Cream
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onRestorePurchases) {
                        Text("Restore Purchases", color = ChefPalette.MutedSand, fontSize = 12.sp)
                    }
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://sanjaygitdutta.github.io/ChefAI/privacy-policy.html")
                                )
                            )
                        }
                    }) {
                        Text("Privacy Policy", color = ChefPalette.MutedSand, fontSize = 12.sp)
                    }
                    TextButton(onClick = onUseOfflineTools) {
                        Text("Free Offline OCR", color = ChefPalette.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Text(
                    text = "Subscriptions auto-renew via Google Play unless cancelled at least 24 hours before the end of the current period in Google Play → Payments & subscriptions. Offline Receipt/Label OCR, Barcode Memory & all 412 recipes remain 100% free with zero limits.",
                    fontSize = 10.5.sp,
                    color = ChefPalette.MutedSand,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ProBenefitRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = ChefPalette.SageGreen,
            modifier = Modifier.size(16.dp)
        )
        Text(text = text, fontSize = 12.5.sp, color = ChefPalette.Cream)
    }
}
