package com.campus.exo.feature.listing.create

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.campus.exo.core.designsystem.components.SpecChip
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.util.MoneyUtils

@Composable
fun VendorPaymentScreen(
    uiState: CreateListingUiState,
    onToggleBoost: (Boolean) -> Unit,
    onUtrChanged: (String) -> Unit,
    onPickProof: () -> Unit,
    onSubmitPayment: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRetryUpload: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CampusColors.canvasBackground,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = CampusColors.textPrimary,
                    )
                }
                Text(
                    text = "Partner Listing Payment",
                    style = CampusTypography.displayGreeting,
                    color = CampusColors.textPrimary,
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CampusColors.cardSurface,
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val syncStatusLabel = when (uiState.draftUploadState) {
                        DraftUploadState.SYNCED -> "Listing uploaded · Ready for UTR verification"
                        DraftUploadState.FAILED -> "Upload failed — check connection"
                        else -> "Uploading photos in background..."
                    }
                    SpecChip(syncStatusLabel)

                    if (uiState.draftUploadState == DraftUploadState.FAILED) {
                        OutlinedButton(
                            onClick = onRetryUpload,
                            enabled = !uiState.isSubmitting,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Retry Upload", style = CampusTypography.pillLabel)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("30-Day Standard Listing", style = CampusTypography.subtitle, color = CampusColors.textPrimary)
                        Text(MoneyUtils.formatInr(uiState.appConfig.standard30dPaise), style = CampusTypography.pillLabel, color = CampusColors.textPrimary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("7-Day Featured Boost", style = CampusTypography.subtitle, color = CampusColors.textPrimary)
                            Text(
                                text = "Pin above regular listings (+${MoneyUtils.formatInr(uiState.appConfig.boost7dPaise)})",
                                style = CampusTypography.chipLabel,
                                color = CampusColors.textSecondary,
                            )
                        }
                        Switch(checked = uiState.includesBoost7d, onCheckedChange = onToggleBoost)
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CampusColors.chipSurface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Total Payable: ${MoneyUtils.formatInr(uiState.totalPaymentPaise)}",
                                style = CampusTypography.cardPrice,
                                color = CampusColors.textPrimary,
                            )
                            Text(
                                text = "Pay via UPI to: ${uiState.appConfig.adminUpiVpa}",
                                style = CampusTypography.subtitle,
                                color = CampusColors.textSecondary,
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.upiUtr,
                        onValueChange = onUtrChanged,
                        label = { Text("UPI Transaction Reference / UTR") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedButton(
                        onClick = onPickProof,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (uiState.proofLocalUri != null) "Screenshot Attached" else "Attach Payment Screenshot (Optional)")
                    }

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.errorMessage,
                            style = CampusTypography.subtitle,
                            color = CampusColors.error,
                        )
                    }

                    Button(
                        onClick = onSubmitPayment,
                        enabled = !uiState.isSubmitting && uiState.syncedListingId != null,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CampusColors.accentCta,
                            contentColor = CampusColors.onAccentCta,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Submit for Admin Approval", style = CampusTypography.pillLabel)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Preview(name = "VendorPayment Light", showBackground = true)
@Composable
private fun VendorPaymentLightPreview() {
    CampusTheme(darkTheme = false) {
        VendorPaymentScreen(
            uiState = CreateListingUiState(
                showPaymentStep = true,
                syncedListingId = "l1",
                draftUploadState = DraftUploadState.SYNCED,
                includesBoost7d = true,
            ),
            onToggleBoost = {},
            onUtrChanged = {},
            onPickProof = {},
            onSubmitPayment = {},
            onBack = {},
        )
    }
}
