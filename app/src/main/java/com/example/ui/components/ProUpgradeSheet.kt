package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.billing.BazaarProducts
import com.example.billing.BillingUiState
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SolarAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProUpgradeBottomSheet(
    billingState: BillingUiState,
    hasCustomText: Boolean,
    hasCustomLogo: Boolean,
    highlightedProduct: String?,
    onPurchase: (String) -> Unit,
    onRestore: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allUnlocked = hasCustomText && hasCustomLogo

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = SlateTextPrimary,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = SolarAmber.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = SolarAmber,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.pro_sheet_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = SlateTextPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = stringResource(R.string.pro_sheet_bazaar_badge),
                            style = MaterialTheme.typography.labelSmall.copy(color = SolarAmber),
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_pro_sheet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = SlateTextSecondary,
                    )
                }
            }

            Text(
                text = stringResource(R.string.pro_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(color = SlateTextSecondary),
            )

            // Featured Bundle card
            if (!allUnlocked) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SolarAmber.copy(alpha = 0.10f),
                    border = BorderStroke(1.5.dp, SolarAmber),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = SolarAmber,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = stringResource(R.string.pro_bundle_title),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = SlateTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SolarAmber,
                            ) {
                                Text(
                                    text = stringResource(R.string.pro_bundle_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = ObsidianBackground,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.pro_bundle_desc),
                            style = MaterialTheme.typography.bodySmall.copy(color = SlateTextSecondary),
                        )
                        Button(
                            onClick = { onPurchase(BazaarProducts.PRO_BUNDLE) },
                            enabled = !billingState.isPurchasing && !billingState.isRestoring,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SolarAmber,
                                contentColor = ObsidianBackground,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("buy_pro_bundle_button"),
                        ) {
                            if (billingState.isPurchasing && billingState.activeSku == BazaarProducts.PRO_BUNDLE) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = ObsidianBackground,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.pro_buy_bazaar_bundle),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }
            }

            // Individual feature: Custom Text
            ProFeatureCard(
                icon = Icons.Rounded.TextFields,
                title = stringResource(R.string.pro_custom_text_title),
                description = stringResource(R.string.pro_custom_text_desc),
                unlocked = hasCustomText,
                highlighted = highlightedProduct == BazaarProducts.CUSTOM_TEXT,
                isLoading = billingState.isPurchasing && billingState.activeSku == BazaarProducts.CUSTOM_TEXT,
                enabled = !billingState.isPurchasing && !billingState.isRestoring,
                onBuyClick = { onPurchase(BazaarProducts.CUSTOM_TEXT) },
                testTag = "buy_custom_text_button",
            )

            // Individual feature: Custom Logo
            ProFeatureCard(
                icon = Icons.Rounded.AddPhotoAlternate,
                title = stringResource(R.string.pro_custom_logo_title),
                description = stringResource(R.string.pro_custom_logo_desc),
                unlocked = hasCustomLogo,
                highlighted = highlightedProduct == BazaarProducts.CUSTOM_LOGO,
                isLoading = billingState.isPurchasing && billingState.activeSku == BazaarProducts.CUSTOM_LOGO,
                enabled = !billingState.isPurchasing && !billingState.isRestoring,
                onBuyClick = { onPurchase(BazaarProducts.CUSTOM_LOGO) },
                testTag = "buy_custom_logo_button",
            )

            if (!billingState.statusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianBackground,
                    border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = billingState.statusMessage,
                        style = MaterialTheme.typography.bodySmall.copy(color = SolarAmber),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Restore purchases
            TextButton(
                onClick = onRestore,
                enabled = !billingState.isPurchasing && !billingState.isRestoring,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("restore_purchases_button"),
            ) {
                if (billingState.isRestoring) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = SlateTextSecondary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        tint = SlateTextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = stringResource(R.string.pro_restore_purchases),
                    style = MaterialTheme.typography.labelLarge.copy(color = SlateTextSecondary),
                )
            }
        }
    }
}

@Composable
private fun ProFeatureCard(
    icon: ImageVector,
    title: String,
    description: String,
    unlocked: Boolean,
    highlighted: Boolean,
    isLoading: Boolean,
    enabled: Boolean,
    onBuyClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurfaceHigh,
        border = BorderStroke(
            width = if (highlighted || unlocked) 1.2.dp else 1.dp,
            color = when {
                unlocked -> EmeraldReady.copy(alpha = 0.6f)
                highlighted -> SolarAmber.copy(alpha = 0.85f)
                else -> HairlineBorder
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = if (unlocked) EmeraldReady.copy(alpha = 0.14f) else ObsidianBackground,
                        shape = RoundedCornerShape(10.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (unlocked) Icons.Rounded.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (unlocked) EmeraldReady else SolarAmber,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = SlateTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(color = SlateTextSecondary),
                )
            }
            if (unlocked) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EmeraldReady.copy(alpha = 0.15f),
                ) {
                    Text(
                        text = stringResource(R.string.pro_unlocked_label),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = EmeraldReady,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onBuyClick,
                    enabled = enabled,
                    border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SolarAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(testTag),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = SolarAmber,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.pro_buy_single),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}
