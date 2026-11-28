package com.campus.exo.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campus.exo.core.designsystem.components.SpecChip
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.VendorAdPayment
import com.campus.exo.core.domain.util.MoneyUtils

@Composable
fun AdminQueueRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AdminQueueScreen(
        uiState = uiState,
        onBack = onBack,
        onApprove = viewModel::approvePayment,
        onReject = viewModel::rejectPayment,
        modifier = modifier,
    )
}

@Composable
fun AdminQueueScreen(
    uiState: ProfileUiState,
    onBack: () -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var rejectingPaymentId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CampusColors.canvasBackground,
    ) { innerPadding ->
        if (!uiState.isAdmin) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Admin access required",
                    style = CampusTypography.cardTitle,
                    color = CampusColors.error,
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = CampusColors.textPrimary,
                        )
                    }
                    Text(
                        text = "Admin Payment Queue",
                        style = CampusTypography.displayGreeting,
                        color = CampusColors.textPrimary,
                    )
                }
            }

            if (uiState.pendingPayments.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = CampusColors.cardSurface,
                        border = BorderStroke(1.dp, CampusColors.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "No pending vendor UPI submissions.",
                            style = CampusTypography.subtitle,
                            color = CampusColors.textSecondary,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
            } else {
                items(items = uiState.pendingPayments, key = { it.id }) { payment ->
                    PendingPaymentCard(
                        payment = payment,
                        isSubmitting = uiState.isSubmitting,
                        onApprove = { onApprove(payment.id) },
                        onReject = { rejectingPaymentId = payment.id },
                    )
                }
            }
        }
    }

    val targetRejectId = rejectingPaymentId
    if (targetRejectId != null) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectingPaymentId = null },
            title = { Text("Reject Vendor Payment") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Rejection reason") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        rejectingPaymentId = null
                        onReject(targetRejectId, reason)
                    },
                ) {
                    Text("Reject")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingPaymentId = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PendingPaymentCard(
    payment: VendorAdPayment,
    isSubmitting: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = payment.listingTitle ?: "Listing ${payment.listingId}",
                style = CampusTypography.cardTitle,
                color = CampusColors.textPrimary,
            )
            Text(
                text = "Vendor: ${payment.vendorName ?: payment.vendorId}",
                style = CampusTypography.subtitle,
                color = CampusColors.textSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpecChip(MoneyUtils.formatInr(payment.amountPaise))
                if (payment.includesBase30d) SpecChip("30-Day Base")
                if (payment.includesBoost7d) SpecChip("7-Day Boost")
            }
            Text(
                text = "UTR: ${payment.upiUtr}",
                style = CampusTypography.pillLabel,
                color = CampusColors.textPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onReject, enabled = !isSubmitting, modifier = Modifier.weight(1f)) {
                    Text("Reject", color = CampusColors.error)
                }
                Button(
                    onClick = onApprove,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CampusColors.accentCta,
                        contentColor = CampusColors.onAccentCta,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Approve")
                }
            }
        }
    }
}

@Preview(name = "AdminQueue Light", showBackground = true)
@Composable
private fun AdminQueueLightPreview() {
    CampusTheme(darkTheme = false) {
        AdminQueueScreen(
            uiState = ProfileUiState(
                profile = com.campus.exo.core.domain.model.Profile(
                    id = "admin",
                    campusId = "vit",
                    role = com.campus.exo.core.domain.model.UserRole.ADMIN,
                    fullName = "Admin",
                ),
                pendingPayments = listOf(
                    VendorAdPayment(
                        id = "p1",
                        listingId = "l1",
                        vendorId = "v1",
                        includesBase30d = true,
                        includesBoost7d = true,
                        amountPaise = 29_800L,
                        upiUtr = "UTR4123456",
                        listingTitle = "Sunview Single AC Room",
                        vendorName = "Arjun Rao",
                    ),
                ),
            ),
            onBack = {},
            onApprove = {},
            onReject = { _, _ -> },
        )
    }
}
