package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.android.billingclient.api.ProductDetails
import com.example.R
import com.example.auth.findActivity
import com.example.billing.BillingManager
import com.example.billing.BillingUiState
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.TealTertiary

@Composable
fun PremiumScreen(
    currentStatus: String,
    billingState: BillingUiState,
    lastMessage: String?,
    onConnectBilling: () -> Unit,
    onPurchaseProduct: (android.app.Activity, ProductDetails) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val activity = context.findActivity()

    LaunchedEffect(Unit) {
        onConnectBilling()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Kinetiq Premium", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 48.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_premium_banner_1798311614030)
                    } else null
                    AsyncImage(
                        model = R.drawable.img_premium_banner_1798311614030,
                        contentDescription = "Kinetiq Premium",
                        placeholder = previewPainter,
                        error = previewPainter,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.85f))))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = GoldPremium)
                            Spacer(Modifier.width(8.dp))
                            Text("Status: $currentStatus", style = MaterialTheme.typography.labelLarge, color = GoldPremium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Elevate your Kinetiq experience",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Ad-free platform originals, offline HD downloads, background play.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                }
            }

            // Benefits
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Included with Kinetiq Premium", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        BenefitLine("Ad-free playback on Kinetiq platform originals")
                        BenefitLine("Background & Picture-in-Picture playback")
                        BenefitLine("Offline downloads for authorized Kinetiq videos")
                        BenefitLine("Priority 1080p HD streaming where supported")
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Note: YouTube advertising, background play, and Premium restrictions remain controlled exclusively by YouTube.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (lastMessage != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = lastMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Real Google Play Billing status
            when (billingState) {
                BillingUiState.Idle, BillingUiState.Connecting -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = GoldPremium)
                        }
                    }
                }
                is BillingUiState.Ready -> {
                    if (billingState.products.isEmpty()) {
                        item {
                            PlanConfigCard(
                                title = "Google Play Console SKUs Not Found",
                                description = "Google Play Billing connected, but no active subscription offers were returned for:\n• ${BillingManager.SKU_MONTHLY}\n• ${BillingManager.SKU_ANNUAL}\n\nCreate these subscriptions in Google Play Console and verify purchases server-side before unlocking entitlements.",
                                onRetry = onConnectBilling
                            )
                        }
                    } else {
                        billingState.products.forEach { product ->
                            item(key = product.productId) {
                                val price = product.subscriptionOfferDetails?.firstOrNull()
                                    ?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice ?: "See Play"
                                val active = product.productId in billingState.activePurchaseProductIds
                                PlanCard(
                                    name = product.name,
                                    price = price,
                                    description = product.description,
                                    isActive = active,
                                    onBuy = {
                                        if (activity != null) onPurchaseProduct(activity, product)
                                    }
                                )
                            }
                        }
                    }
                }
                is BillingUiState.Unavailable -> {
                    item {
                        PlanConfigCard(
                            title = "Google Play Billing Unavailable",
                            description = "${billingState.reason}\n\nSimulated/fake purchases are disabled. Configure Play Console SKUs (${BillingManager.SKU_MONTHLY}, ${BillingManager.SKU_ANNUAL}) and install via a Play-enabled test track to purchase.",
                            onRetry = onConnectBilling
                        )
                    }
                }
                is BillingUiState.Error -> {
                    item {
                        PlanConfigCard(
                            title = "Billing Error",
                            description = billingState.message,
                            onRetry = onConnectBilling
                        )
                    }
                }
            }

            // Free plan overview
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Free Tier (Current Default)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Stream Kinetiq originals, vertical Shorts, and live YouTube videos with playlists, subscriptions, and Creator Studio access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BenefitLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TealTertiary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PlanCard(
    name: String,
    price: String,
    description: String,
    isActive: Boolean,
    onBuy: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (isActive) TealTertiary else GoldPremium.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = onBuy,
                enabled = !isActive,
                colors = ButtonDefaults.buttonColors(containerColor = if (isActive) TealTertiary else CoralPrimary)
            ) {
                Text(if (isActive) "Active" else price)
            }
        }
    }
}

@Composable
private fun PlanConfigCard(title: String, description: String, onRetry: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = GoldPremium, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onRetry) { Text("Retry Play Billing") }
        }
    }
}
