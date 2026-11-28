package com.campus.exo.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.util.MoneyUtils

@Composable
fun ProfileRoute(
    onOpenListing: (String) -> Unit,
    onEditListing: (String) -> Unit,
    onOpenAdminQueue: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ProfileScreen(
        uiState = uiState,
        onOpenListing = onOpenListing,
        onEditListing = onEditListing,
        onRelistListing = viewModel::relistListing,
        onDeleteListing = viewModel::deleteListing,
        onOpenBoostDialog = viewModel::openBoostDialog,
        onDismissBoostDialog = viewModel::dismissBoostDialog,
        onSubmitBoost = viewModel::submitBoost,
        onOpenAdminQueue = onOpenAdminQueue,
        onSignOut = viewModel::signOut,
        modifier = modifier,
    )
}

@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    onOpenListing: (String) -> Unit,
    onEditListing: (String) -> Unit,
    onRelistListing: (String) -> Unit,
    onDeleteListing: (String) -> Unit,
    onOpenBoostDialog: (String) -> Unit,
    onDismissBoostDialog: () -> Unit,
    onSubmitBoost: (listingId: String, upiUtr: String) -> Unit,
    onOpenAdminQueue: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = uiState.profile

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CampusColors.canvasBackground),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Profile",
                        style = CampusTypography.displayGreeting,
                        color = CampusColors.textPrimary,
                    )
                    OutlinedButton(onClick = onSignOut, shape = RoundedCornerShape(50)) {
                        Text("Sign out", color = CampusColors.textPrimary)
                    }
                }
            }

            if (profile != null) {
                item(key = "profile_card") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = CampusColors.cardSurface,
                        border = BorderStroke(1.dp, CampusColors.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = profile.businessName?.takeIf { it.isNotBlank() } ?: profile.fullName,
                                style = CampusTypography.cardTitle,
                                color = CampusColors.textPrimary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SpecChip(profile.toSummary().badgeLabel)
                                if (profile.ratingCount > 0) {
                                    SpecChip("${"%.1f".format(profile.ratingAvg)} ★ (${profile.ratingCount})")
                                }
                            }
                            profile.hostelOrArea?.takeIf { it.isNotBlank() }?.let { area ->
                                Text(text = area, style = CampusTypography.subtitle, color = CampusColors.textSecondary)
                            }
                        }
                    }
                }
            }

            if (uiState.isAdmin) {
                item(key = "admin_cta") {
                    Button(
                        onClick = onOpenAdminQueue,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CampusColors.accentCta,
                            contentColor = CampusColors.onAccentCta,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(
                            text = "Admin Payment Queue (${uiState.pendingPayments.size} pending)",
                            style = CampusTypography.pillLabel,
                        )
                    }
                }
            }

            if (!uiState.statusMessage.isNullOrBlank()) {
                item(key = "status_msg") {
                    SpecChip(uiState.statusMessage)
                }
            }

            item(key = "my_listings_header") {
                Text(
                    text = "My Listings",
                    style = CampusTypography.cardTitle,
                    color = CampusColors.textPrimary,
                )
            }

            if (uiState.myListings.isEmpty()) {
                item(key = "empty_listings") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = CampusColors.cardSurface,
                        border = BorderStroke(1.dp, CampusColors.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "You haven't posted any listings yet.",
                            style = CampusTypography.subtitle,
                            color = CampusColors.textSecondary,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
            } else {
                items(items = uiState.myListings, key = { it.id }) { listing ->
                    MyListingManageCard(
                        listing = listing,
                        isSubmitting = uiState.isSubmitting,
                        onOpen = { onOpenListing(listing.id) },
                        onEdit = { onEditListing(listing.id) },
                        onRelist = { onRelistListing(listing.id) },
                        onBoost = { onOpenBoostDialog(listing.id) },
                        onDelete = { onDeleteListing(listing.id) },
                    )
                }
            }
        }
    }

    val boostTargetId = uiState.boostTargetListingId
    if (boostTargetId != null) {
        BoostListingDialog(
            boostPricePaise = uiState.appConfig.boost7dPaise,
            adminUpiVpa = uiState.appConfig.adminUpiVpa,
            errorMessage = uiState.errorMessage,
            isSubmitting = uiState.isSubmitting,
            onDismiss = onDismissBoostDialog,
            onSubmit = { utr -> onSubmitBoost(boostTargetId, utr) },
        )
    }
}

@Composable
private fun MyListingManageCard(
    listing: ListingSummary,
    isSubmitting: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onRelist: () -> Unit,
    onBoost: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(listing.title, style = CampusTypography.cardTitle, color = CampusColors.textPrimary)
                    Text(
                        text = MoneyUtils.formatInr(listing.pricePaise, listing.priceUnit),
                        style = CampusTypography.subtitle,
                        color = CampusColors.textSecondary,
                    )
                }
                SpecChip(listing.status.name)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpen, modifier = Modifier.weight(1f)) {
                    Text("View")
                }
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text("Edit")
                }
                TextButton(onClick = onDelete, enabled = !isSubmitting) {
                    Text("Delete", color = CampusColors.error)
                }
            }

            if (listing.listingType == ListingType.P2P_RENT && listing.status == ListingStatus.RENTED_OUT) {
                Button(
                    onClick = onRelist,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CampusColors.accentCta,
                        contentColor = CampusColors.onAccentCta,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Relist Item", style = CampusTypography.pillLabel)
                }
            }

            if (listing.listingType.isVendor && listing.status == ListingStatus.ACTIVE && !listing.isBoosted) {
                Button(
                    onClick = onBoost,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CampusColors.accentCta,
                        contentColor = CampusColors.onAccentCta,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Boost 7 Days", style = CampusTypography.pillLabel)
                }
            }
        }
    }
}

@Composable
private fun BoostListingDialog(
    boostPricePaise: Long,
    adminUpiVpa: String,
    errorMessage: String?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var utr by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Boost Listing for 7 Days") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pay ${MoneyUtils.formatInr(boostPricePaise)} via UPI to $adminUpiVpa and enter your UTR.",
                    style = CampusTypography.subtitle,
                )
                OutlinedTextField(
                    value = utr,
                    onValueChange = { utr = it },
                    label = { Text("UPI UTR Reference") },
                    singleLine = true,
                    isError = !errorMessage.isNullOrBlank(),
                    supportingText = errorMessage?.let { msg -> { Text(msg) } },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(utr) },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CampusColors.accentCta,
                    contentColor = CampusColors.onAccentCta,
                ),
            ) {
                Text("Submit Boost UTR")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Preview(name = "Profile Light", showBackground = true)
@Composable
private fun ProfileLightPreview() {
    CampusTheme(darkTheme = false) {
        ProfileScreen(
            uiState = ProfileUiState(
                profile = Profile(id = "u1", campusId = "vit", role = UserRole.STUDENT, fullName = "Ratul Sen", department = "CSE", studyYear = 2),
                myListings = listOf(
                    ListingSummary(
                        id = "r1",
                        ownerId = "u1",
                        campusId = "vit",
                        listingType = ListingType.P2P_RENT,
                        category = "Calculators & Gear",
                        title = "Casio fx-991EX",
                        pricePaise = 5_000L,
                        meetupOrArea = "Hostel 4",
                        status = ListingStatus.RENTED_OUT,
                    ),
                ),
                isLoading = false,
            ),
            onOpenListing = {},
            onEditListing = {},
            onRelistListing = {},
            onDeleteListing = {},
            onOpenBoostDialog = {},
            onDismissBoostDialog = {},
            onSubmitBoost = { _, _ -> },
            onOpenAdminQueue = {},
            onSignOut = {},
        )
    }
}
