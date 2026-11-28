package com.campus.exo.feature.feed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campus.exo.core.designsystem.components.ListingCard
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.UserRole

@Composable
fun SavedListingsRoute(
    onNavigateToDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FeedViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SavedListingsScreen(
        savedListings = uiState.savedListings,
        errorMessage = uiState.errorMessage,
        onListingClick = onNavigateToDetail,
        onRemoveBookmark = viewModel::toggleBookmark,
        onDismissError = viewModel::dismissError,
        modifier = modifier,
    )
}

@Composable
fun SavedListingsScreen(
    savedListings: List<ListingSummary>,
    errorMessage: String?,
    onListingClick: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                Text(
                    text = "Saved",
                    style = CampusTypography.displayGreeting,
                    color = CampusColors.textPrimary,
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                item(key = "error_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CampusColors.cardSurface,
                        border = BorderStroke(1.dp, CampusColors.error),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = errorMessage,
                                style = CampusTypography.subtitle,
                                color = CampusColors.error,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onDismissError) {
                                Text("Dismiss", color = CampusColors.textPrimary)
                            }
                        }
                    }
                }
            }

            if (savedListings.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = CampusColors.cardSurface,
                        border = BorderStroke(1.dp, CampusColors.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "No saved listings yet",
                                style = CampusTypography.cardTitle,
                                color = CampusColors.textPrimary,
                            )
                            Text(
                                text = "Bookmark calculators, PGs, or bikes from the feed to compare them later.",
                                style = CampusTypography.subtitle,
                                color = CampusColors.textSecondary,
                            )
                        }
                    }
                }
            } else {
                items(items = savedListings, key = { it.id }) { listing ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ListingCard(
                            listing = listing,
                            onDetailsClick = onListingClick,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = { onRemoveBookmark(listing.id) }) {
                                Text(
                                    text = "Remove",
                                    style = CampusTypography.pillLabel,
                                    color = CampusColors.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Saved Light", showBackground = true)
@Composable
private fun SavedListingsLightPreview() {
    CampusTheme(darkTheme = false) {
        SavedListingsScreen(
            savedListings = listOf(
                ListingSummary(
                    id = "saved-1",
                    ownerId = "u1",
                    campusId = "vit",
                    listingType = ListingType.P2P_SELL,
                    category = "Calculators & Gear",
                    title = "Casio fx-991EX",
                    condition = ListingCondition.LIKE_NEW,
                    pricePaise = 75_000L,
                    priceUnit = PriceUnit.ITEM,
                    meetupOrArea = "Hostel 4",
                    distanceMeters = 250,
                    ownerRole = UserRole.STUDENT,
                    ownerBadge = "2nd Yr · CSE",
                    isBookmarked = true,
                ),
            ),
            errorMessage = null,
            onListingClick = {},
            onRemoveBookmark = {},
            onDismissError = {},
        )
    }
}

@Preview(name = "Saved Dark", showBackground = true)
@Composable
private fun SavedListingsDarkPreview() {
    CampusTheme(darkTheme = true) {
        SavedListingsScreen(
            savedListings = emptyList(),
            errorMessage = null,
            onListingClick = {},
            onRemoveBookmark = {},
            onDismissError = {},
        )
    }
}
