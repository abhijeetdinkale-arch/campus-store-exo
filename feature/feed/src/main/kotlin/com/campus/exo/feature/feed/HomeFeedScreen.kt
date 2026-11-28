package com.campus.exo.feature.feed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campus.exo.core.designsystem.components.ListingCard
import com.campus.exo.core.designsystem.components.ModePillRow
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.DistanceFilter
import com.campus.exo.core.domain.model.FeedFilter
import com.campus.exo.core.domain.model.FeedMode
import com.campus.exo.core.domain.model.FeedSourceFilter
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.UserRole

@Composable
fun HomeFeedRoute(
    onNavigateToDetail: (String) -> Unit,
    onNavigateToSell: () -> Unit,
    modifier: Modifier = Modifier,
    onMenuClick: () -> Unit = {},
    onNotificationClick: () -> Unit = {},
    viewModel: FeedViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentNavigateToSell by rememberUpdatedState(onNavigateToSell)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                FeedEffect.NavigateToCreateListing -> currentNavigateToSell()
            }
        }
    }

    HomeFeedScreen(
        uiState = uiState,
        onModeSelected = viewModel::onModeSelected,
        onSourceSelected = viewModel::onSourceSelected,
        onCategorySelected = viewModel::onCategorySelected,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onRefresh = viewModel::refresh,
        onOpenCampusPicker = viewModel::openCampusPicker,
        onDismissCampusPicker = viewModel::dismissCampusPicker,
        onApplyCampusAndDistance = viewModel::onCampusAndDistanceSelected,
        onOpenFilterSheet = viewModel::openFilterSheet,
        onDismissFilterSheet = viewModel::dismissFilterSheet,
        onApplyAdvancedFilters = viewModel::applyAdvancedFilters,
        onResetAdvancedFilters = viewModel::resetAdvancedFilters,
        onListingClick = onNavigateToDetail,
        onMenuClick = onMenuClick,
        onNotificationClick = onNotificationClick,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    uiState: FeedUiState,
    onModeSelected: (FeedMode) -> Unit,
    onSourceSelected: (FeedSourceFilter) -> Unit,
    onCategorySelected: (String) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenCampusPicker: () -> Unit,
    onDismissCampusPicker: () -> Unit,
    onApplyCampusAndDistance: (campusId: String, distance: DistanceFilter) -> Unit,
    onOpenFilterSheet: () -> Unit,
    onDismissFilterSheet: () -> Unit,
    onApplyAdvancedFilters: (
        minPricePaise: Long?,
        maxPricePaise: Long?,
        condition: ListingCondition?,
        targetYear: Int?,
        genderPreference: String?,
        occupancy: String?,
        distance: DistanceFilter,
    ) -> Unit,
    onResetAdvancedFilters: () -> Unit,
    onListingClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onMenuClick: () -> Unit = {},
    onNotificationClick: () -> Unit = {},
) {
    var categoryExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CampusColors.canvasBackground),
    ) {
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "top_bar") {
                    FeedTopBar(
                        campusLabel = formatCampusDistanceLabel(uiState.activeCampus, uiState.filter.distance),
                        onMenuClick = onMenuClick,
                        onCampusClick = onOpenCampusPicker,
                        onNotificationClick = onNotificationClick,
                    )
                }

                item(key = "greeting") {
                    val greetingName = uiState.firstName.ifBlank { "there" }
                    Text(
                        text = CampusTypography.greetingAnnotatedString(highlight = greetingName),
                        style = CampusTypography.displayGreeting,
                        color = CampusColors.textPrimary,
                    )
                }

                item(key = "mode_and_category") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ModePillRow(
                            selectedMode = uiState.filter.mode,
                            onSelectMode = onModeSelected,
                        )
                        Box {
                            val selectedCategory = uiState.filter.category ?: "All"
                            Surface(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .semantics { contentDescription = "Category filter" }
                                    .clickable { categoryExpanded = true },
                                shape = RoundedCornerShape(50),
                                color = CampusColors.cardSurface,
                                border = BorderStroke(1.dp, CampusColors.cardBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = selectedCategory,
                                        style = CampusTypography.pillLabel,
                                        color = CampusColors.textPrimary,
                                        maxLines = 1,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = CampusColors.textPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = categoryExpanded,
                                onDismissRequest = { categoryExpanded = false },
                            ) {
                                FEED_CATEGORIES.forEach { category ->
                                    DropdownMenuItem(
                                        text = { Text(category) },
                                        onClick = {
                                            categoryExpanded = false
                                            onCategorySelected(category)
                                        },
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = "Open advanced filters" }
                                .clickable(onClick = onOpenFilterSheet),
                            shape = CircleShape,
                            color = if (uiState.activeAdvancedFilterCount > 0) CampusColors.accentCta else CampusColors.cardSurface,
                            border = BorderStroke(1.dp, CampusColors.cardBorder),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = CampusColors.textPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                item(key = "source_and_search") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FeedSourceFilter.entries.forEach { source ->
                                FilterOptionPill(
                                    label = source.label,
                                    selected = uiState.filter.source == source,
                                    onClick = { onSourceSelected(source) },
                                )
                            }
                        }

                        OutlinedTextField(
                            value = uiState.filter.searchQuery,
                            onValueChange = onSearchQueryChanged,
                            placeholder = {
                                Text(
                                    text = "Search calculators, PGs, bikes, books...",
                                    style = CampusTypography.subtitle,
                                    color = CampusColors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = CampusColors.textSecondary,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(50),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CampusColors.cardSurface,
                                unfocusedContainerColor = CampusColors.cardSurface,
                                focusedBorderColor = CampusColors.primaryPill,
                                unfocusedBorderColor = CampusColors.cardBorder,
                                focusedTextColor = CampusColors.textPrimary,
                                unfocusedTextColor = CampusColors.textPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Search listings" },
                        )
                    }
                }

                if (uiState.isShowingCachedData && !uiState.offlineBannerMessage.isNullOrBlank()) {
                    item(key = "offline_banner") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CampusColors.chipSurface,
                            border = BorderStroke(1.dp, CampusColors.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = uiState.offlineBannerMessage,
                                style = CampusTypography.chipLabel,
                                color = CampusColors.textSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }

                when {
                    uiState.isLoading && uiState.listings.isEmpty() -> {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = CampusColors.primaryPill)
                            }
                        }
                    }

                    uiState.errorMessage != null && uiState.listings.isEmpty() -> {
                        item(key = "error") {
                            FeedStatusCard(
                                title = uiState.errorMessage,
                                actionLabel = "Retry",
                                onActionClick = onRefresh,
                            )
                        }
                    }

                    uiState.listings.isEmpty() -> {
                        item(key = "empty") {
                            FeedStatusCard(
                                title = "No listings match your filters",
                                actionLabel = "Reset filters",
                                onActionClick = onResetAdvancedFilters,
                            )
                        }
                    }

                    else -> {
                        items(items = uiState.listings, key = { it.id }) { listing ->
                            ListingCard(
                                listing = listing,
                                onDetailsClick = onListingClick,
                            )
                        }
                    }
                }
            }
        }

        if (uiState.isCampusPickerVisible) {
            CampusPickerSheet(
                campuses = uiState.campuses,
                selectedCampusId = uiState.filter.campusId,
                selectedDistance = uiState.filter.distance,
                onDismiss = onDismissCampusPicker,
                onApply = onApplyCampusAndDistance,
            )
        }

        if (uiState.isFilterSheetVisible) {
            FilterBottomSheet(
                currentFilter = uiState.filter,
                onDismiss = onDismissFilterSheet,
                onApply = onApplyAdvancedFilters,
                onReset = onResetAdvancedFilters,
            )
        }
    }
}

@Composable
private fun FeedTopBar(
    campusLabel: String,
    onMenuClick: () -> Unit,
    onCampusClick: () -> Unit,
    onNotificationClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = CampusColors.cardSurface,
            border = BorderStroke(1.dp, CampusColors.cardBorder),
        ) {
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Menu",
                    tint = CampusColors.textPrimary,
                )
            }
        }

        Surface(
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onCampusClick),
            shape = RoundedCornerShape(50),
            color = CampusColors.cardSurface,
            border = BorderStroke(1.dp, CampusColors.cardBorder),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = campusLabel,
                    style = CampusTypography.pillLabel,
                    color = CampusColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Switch campus",
                    tint = CampusColors.textPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = CampusColors.cardSurface,
            border = BorderStroke(1.dp, CampusColors.cardBorder),
        ) {
            IconButton(
                onClick = onNotificationClick,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsNone,
                    contentDescription = "Notifications",
                    tint = CampusColors.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun FeedStatusCard(
    title: String,
    actionLabel: String,
    onActionClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = CampusTypography.cardTitle,
                color = CampusColors.textPrimary,
            )
            Button(
                onClick = onActionClick,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CampusColors.accentCta,
                    contentColor = CampusColors.onAccentCta,
                ),
            ) {
                Text(text = actionLabel, style = CampusTypography.pillLabel)
            }
        }
    }
}

private fun formatCampusDistanceLabel(campus: Campus?, distance: DistanceFilter): String {
    val campusName = campus?.name ?: "Select Campus"
    val radiusText = when (distance) {
        DistanceFilter.ALL -> "All"
        DistanceFilter.WITHIN_500M -> "500m"
        DistanceFilter.WITHIN_1KM -> "1 km"
        DistanceFilter.WITHIN_2KM -> "2 km"
        DistanceFilter.WITHIN_5KM -> "5 km"
    }
    return "$campusName · $radiusText"
}

@Preview(name = "HomeFeed Light", showBackground = true)
@Composable
private fun HomeFeedLightPreview() {
    CampusTheme(darkTheme = false) {
        HomeFeedScreen(
            uiState = previewFeedUiState(),
            onModeSelected = {},
            onSourceSelected = {},
            onCategorySelected = {},
            onSearchQueryChanged = {},
            onRefresh = {},
            onOpenCampusPicker = {},
            onDismissCampusPicker = {},
            onApplyCampusAndDistance = { _, _ -> },
            onOpenFilterSheet = {},
            onDismissFilterSheet = {},
            onApplyAdvancedFilters = { _, _, _, _, _, _, _ -> },
            onResetAdvancedFilters = {},
            onListingClick = {},
        )
    }
}

@Preview(name = "HomeFeed Dark", showBackground = true)
@Composable
private fun HomeFeedDarkPreview() {
    CampusTheme(darkTheme = true) {
        HomeFeedScreen(
            uiState = previewFeedUiState(),
            onModeSelected = {},
            onSourceSelected = {},
            onCategorySelected = {},
            onSearchQueryChanged = {},
            onRefresh = {},
            onOpenCampusPicker = {},
            onDismissCampusPicker = {},
            onApplyCampusAndDistance = { _, _ -> },
            onOpenFilterSheet = {},
            onDismissFilterSheet = {},
            onApplyAdvancedFilters = { _, _, _, _, _, _, _ -> },
            onResetAdvancedFilters = {},
            onListingClick = {},
        )
    }
}

private fun previewFeedUiState(): FeedUiState = FeedUiState(
    firstName = "Ratul",
    activeCampus = Campus("vit", "VIT Vellore", "Vellore", "Tamil Nadu"),
    filter = FeedFilter(campusId = "vit", distance = DistanceFilter.WITHIN_2KM),
    listings = listOf(
        ListingSummary(
            id = "1",
            ownerId = "u1",
            campusId = "vit",
            listingType = ListingType.VENDOR_ROOM,
            category = "Rooms / PG",
            title = "Sunview Residency Single",
            pricePaise = 850_000L,
            priceUnit = PriceUnit.MONTH,
            meetupOrArea = "North Gate",
            distanceMeters = 350,
            attributes = mapOf("occupancy" to "Single", "gender" to "Boys", "wifi" to "Yes"),
            ownerRole = UserRole.VENDOR,
            ownerBadge = "Verified Host",
        ),
    ),
    isLoading = false,
)
