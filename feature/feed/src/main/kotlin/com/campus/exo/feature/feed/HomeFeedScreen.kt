package com.campus.exo.feature.feed

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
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
        onToggleViewMode = viewModel::toggleViewMode,
        onSwipePass = viewModel::swipePass,
        onSwipeSave = viewModel::swipeSave,
        onUndoSwipe = viewModel::undoSwipe,
        onResetDeck = viewModel::resetDeck,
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
    onToggleViewMode: () -> Unit = {},
    onSwipePass: (String) -> Unit = {},
    onSwipeSave: (ListingSummary) -> Unit = {},
    onUndoSwipe: () -> Unit = {},
    onResetDeck: () -> Unit = {},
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
                                color = CampusColors.tonalControlSurface,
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
                            color = if (uiState.activeAdvancedFilterCount > 0) CampusColors.accentCta else CampusColors.tonalControlSurface,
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

                        Surface(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .semantics {
                                    contentDescription = if (uiState.isSwipeDeckMode) "Switch to list view" else "Switch to swipe cards"
                                }
                                .clickable(onClick = onToggleViewMode),
                            shape = CircleShape,
                            color = CampusColors.tonalControlSurface,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (uiState.isSwipeDeckMode) Icons.Rounded.ViewAgenda else Icons.Rounded.ViewCarousel,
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
                                    unselectedColor = CampusColors.tonalControlSurface,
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
                                unfocusedContainerColor = CampusColors.tonalControlSurface.copy(alpha = 0.72f),
                                focusedBorderColor = CampusColors.primaryPill,
                                unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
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

                    uiState.isSwipeDeckMode -> {
                        item(key = "swipe_deck") {
                            SwipeListingDeck(
                                listings = uiState.deckListings,
                                totalCount = uiState.listings.size,
                                swipedCount = uiState.swipedListingIds.size,
                                onPass = onSwipePass,
                                onSave = onSwipeSave,
                                onUndo = onUndoSwipe,
                                onResetDeck = onResetDeck,
                                onSwitchToList = onToggleViewMode,
                                onDetailsClick = onListingClick,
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
private fun SwipeListingDeck(
    listings: List<ListingSummary>,
    totalCount: Int,
    swipedCount: Int,
    onPass: (String) -> Unit,
    onSave: (ListingSummary) -> Unit,
    onUndo: () -> Unit,
    onResetDeck: () -> Unit,
    onSwitchToList: () -> Unit,
    onDetailsClick: (String) -> Unit,
) {
    if (listings.isEmpty()) {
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
                    text = "You've swiped through all $totalCount listings",
                    style = CampusTypography.cardTitle,
                    color = CampusColors.textPrimary,
                )
                Text(
                    text = "Check your Saved tab for liked items or reload the deck.",
                    style = CampusTypography.subtitle,
                    color = CampusColors.textSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (swipedCount > 0) {
                        Button(
                            onClick = onUndo,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CampusColors.chipSurface,
                                contentColor = CampusColors.textPrimary,
                            ),
                        ) {
                            Text("Undo", style = CampusTypography.pillLabel)
                        }
                    }
                    Button(
                        onClick = onResetDeck,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CampusColors.accentCta,
                            contentColor = CampusColors.onAccentCta,
                        ),
                    ) {
                        Text("Reload deck", style = CampusTypography.pillLabel)
                    }
                    Button(
                        onClick = onSwitchToList,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CampusColors.primaryPill,
                            contentColor = CampusColors.onPrimaryPill,
                        ),
                    ) {
                        Text("List view", style = CampusTypography.pillLabel)
                    }
                }
            }
        }
        return
    }

    val topListing = listings.first()
    val nextListing = listings.getOrNull(1)
    val scope = rememberCoroutineScope()
    val swipeThresholdPx = with(LocalDensity.current) { 110.dp.toPx() }
    val flyOutPx = with(LocalDensity.current) { 420.dp.toPx() }
    val offsetX = remember(topListing.id) { Animatable(0f) }
    var isExiting by remember(topListing.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Swipe right to save · left to pass",
                style = CampusTypography.chipLabel,
                color = CampusColors.textSecondary,
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = CampusColors.tonalControlSurface,
            ) {
                Text(
                    text = "${minOf(swipedCount + 1, totalCount)} / $totalCount",
                    style = CampusTypography.chipLabel,
                    color = CampusColors.textPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            if (nextListing != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = 0.94f
                            scaleY = 0.94f
                            translationY = 16.dp.toPx()
                            alpha = 0.72f
                        },
                ) {
                    ListingCard(
                        listing = nextListing,
                        onDetailsClick = {},
                    )
                }
            }

            key(topListing.id) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(topListing.id) {
                            detectHorizontalDragGestures(
                                onDragCancel = {
                                    scope.launch {
                                        offsetX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 420f))
                                    }
                                },
                                onDragEnd = {
                                    scope.launch {
                                        when {
                                            offsetX.value > swipeThresholdPx -> {
                                                offsetX.animateTo(flyOutPx, tween(200))
                                                onSave(topListing)
                                            }
                                            offsetX.value < -swipeThresholdPx -> {
                                                offsetX.animateTo(-flyOutPx, tween(200))
                                                onPass(topListing.id)
                                            }
                                            else -> {
                                                offsetX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 420f))
                                            }
                                        }
                                    }
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    scope.launch { offsetX.snapTo(offsetX.value + dragAmount) }
                                },
                            )
                        }
                        .graphicsLayer {
                            translationX = offsetX.value
                            rotationZ = (offsetX.value / 28f).coerceIn(-12f, 12f)
                        },
                ) {
                    ListingCard(
                        listing = topListing,
                        onDetailsClick = onDetailsClick,
                    )

                    val swipeProgress = (abs(offsetX.value) / swipeThresholdPx).coerceIn(0f, 1f)
                    if (offsetX.value > 20f) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CampusColors.success.copy(alpha = 0.92f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(16.dp)
                                .graphicsLayer { alpha = swipeProgress },
                        ) {
                            Text(
                                text = "SAVE",
                                style = CampusTypography.pillLabel,
                                color = CampusColors.overlayBadgeContent,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    } else if (offsetX.value < -20f) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CampusColors.error.copy(alpha = 0.92f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                                .graphicsLayer { alpha = swipeProgress },
                        ) {
                            Text(
                                text = "PASS",
                                style = CampusTypography.pillLabel,
                                color = CampusColors.overlayBadgeContent,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isExiting) {
                        isExiting = true
                        scope.launch {
                            offsetX.animateTo(-flyOutPx, tween(180))
                            onPass(topListing.id)
                        }
                    },
                shape = CircleShape,
                color = CampusColors.cardSurface,
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                shadowElevation = 2.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Pass listing",
                        tint = CampusColors.textPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(enabled = swipedCount > 0 && !isExiting, onClick = onUndo),
                shape = CircleShape,
                color = CampusColors.tonalControlSurface.copy(alpha = if (swipedCount > 0) 1f else 0.45f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = "Undo swipe",
                        tint = CampusColors.textPrimary.copy(alpha = if (swipedCount > 0) 1f else 0.45f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isExiting) {
                        isExiting = true
                        scope.launch {
                            offsetX.animateTo(flyOutPx, tween(180))
                            onSave(topListing)
                        }
                    },
                shape = CircleShape,
                color = CampusColors.accentCta,
                shadowElevation = 2.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Save listing",
                        tint = CampusColors.onAccentCta,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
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
            color = CampusColors.tonalControlSurface,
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
            color = androidx.compose.ui.graphics.Color.Transparent,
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
            color = CampusColors.tonalControlSurface,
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
