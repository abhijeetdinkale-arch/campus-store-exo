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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PersonOutline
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.campus.exo.core.designsystem.util.WhatsAppLauncher
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.campus.exo.core.designsystem.components.GlassSurface
import com.campus.exo.core.designsystem.components.ListingCard
import com.campus.exo.core.designsystem.components.ModePillRow
import com.campus.exo.core.designsystem.components.SpecChip
import com.campus.exo.core.domain.util.MoneyUtils
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kotlin.math.abs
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
    onNavigateToSaved: () -> Unit = {},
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

    val context = LocalContext.current

    HomeFeedScreen(
        uiState = uiState,
        onModeSelected = viewModel::onModeSelected,
        onSectionSelected = viewModel::selectSection,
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
        onSellClick = onNavigateToSell,
        onSavedClick = onNavigateToSaved,
        onToggleViewMode = viewModel::toggleViewMode,
        onSwipePass = viewModel::swipePass,
        onSwipeSave = viewModel::swipeSave,
        onUndoSwipe = viewModel::undoSwipe,
        onResetDeck = viewModel::resetDeck,
        onBookmarkClick = viewModel::toggleBookmark,
        onWhatsAppClick = { listing ->
            WhatsAppLauncher.openListingWhatsApp(
                context = context,
                rawWhatsappNumber = listing.attributes["whatsapp"],
                listingType = listing.listingType,
                sellerName = listing.ownerName.ifBlank { listing.ownerBadge },
                title = listing.title,
                pricePaise = listing.pricePaise,
                priceUnitSuffix = listing.priceUnit.suffix,
            )
        },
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
    onSellClick: () -> Unit = {},
    onSavedClick: () -> Unit = {},
    onToggleViewMode: () -> Unit = {},
    onSwipePass: (String) -> Unit = {},
    onSwipeSave: (ListingSummary) -> Unit = {},
    onUndoSwipe: () -> Unit = {},
    onResetDeck: () -> Unit = {},
    onBookmarkClick: (String) -> Unit = {},
    onSectionSelected: (HomeSection) -> Unit = {},
    onWhatsAppClick: (ListingSummary) -> Unit = {},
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
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "top_bar") {
                    FeedTopBar(
                        onProfileClick = onMenuClick,
                        onNotificationClick = onNotificationClick,
                        onSellClick = onSellClick,
                        onSavedClick = onSavedClick,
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

                item(key = "search_and_controls") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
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
                                focusedContainerColor = CampusColors.cardSurface.copy(alpha = 0.85f),
                                unfocusedContainerColor = CampusColors.glassSurface,
                                focusedBorderColor = CampusColors.primaryPill,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.55f),
                                focusedTextColor = CampusColors.textPrimary,
                                unfocusedTextColor = CampusColors.textPrimary,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = "Search listings" },
                        )

                        GlassSurface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = "Open advanced filters" }
                                .clickable(onClick = onOpenFilterSheet),
                            shape = CircleShape,
                            tintColor = if (uiState.activeAdvancedFilterCount > 0) CampusColors.accentCta else CampusColors.glassSurface,
                            shadowElevation = 1.dp,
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

                        GlassSurface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .semantics {
                                    contentDescription = if (uiState.isSwipeDeckMode) "Switch to list view" else "Switch to swipe cards"
                                }
                                .clickable(onClick = onToggleViewMode),
                            shape = CircleShape,
                            tintColor = CampusColors.glassSurface,
                            shadowElevation = 1.dp,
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

                    uiState.activeSection == HomeSection.ROOMS || uiState.filter.category == "Rooms / PG" -> {
                        item(key = "rooms_section") {
                            RoomsSection(
                                rooms = uiState.listings,
                                onListingClick = onListingClick,
                                onBookmarkClick = onBookmarkClick,
                                onWhatsAppRentClick = onWhatsAppClick,
                            )
                        }
                    }

                    uiState.activeSection == HomeSection.VEHICLES -> {
                        item(key = "vehicles_section") {
                            VehiclesSection(
                                vehicles = uiState.listings,
                                onListingClick = onListingClick,
                                onBookmarkClick = onBookmarkClick,
                                onWhatsAppRentClick = onWhatsAppClick,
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
                                onWhatsAppClick = onWhatsAppClick,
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

        // Main Bottom Deck Pill matching user reference image
        MainSectionBottomDeckPill(
            activeSection = uiState.activeSection,
            onSectionSelected = onSectionSelected,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        )

        if (uiState.isFilterSheetVisible) {
            FilterBottomSheet(
                currentFilter = uiState.filter,
                onDismiss = onDismissFilterSheet,
                onApply = onApplyAdvancedFilters,
                onReset = onResetAdvancedFilters,
                onSelectSource = onSourceSelected,
                onSelectCategory = onCategorySelected,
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
    onWhatsAppClick: (ListingSummary) -> Unit,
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
    val swipeThresholdPx = with(LocalDensity.current) { 100.dp.toPx() }
    val flyOutPx = with(LocalDensity.current) { 420.dp.toPx() }
    val offsetX = remember(topListing.id) { Animatable(0f) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassSurface(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = "Undo swipe" }
                        .clickable(enabled = swipedCount > 0, onClick = onUndo),
                    shape = CircleShape,
                    tintColor = CampusColors.glassSurface.copy(alpha = if (swipedCount > 0) 0.78f else 0.35f),
                    shadowElevation = 1.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = null,
                            tint = CampusColors.textPrimary.copy(alpha = if (swipedCount > 0) 1f else 0.4f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                GlassSurface(
                    shape = RoundedCornerShape(50),
                    tintColor = CampusColors.glassSurface,
                    shadowElevation = 1.dp,
                ) {
                    Text(
                        text = "${minOf(swipedCount + 1, totalCount)} / $totalCount",
                        style = CampusTypography.chipLabel,
                        color = CampusColors.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            if (nextListing != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = 0.95f
                            scaleY = 0.95f
                            translationY = 14.dp.toPx()
                            alpha = 0.76f
                        },
                ) {
                    TallSwipeShoppingCard(
                        listing = nextListing,
                        onDetailsClick = {},
                        onWhatsAppClick = {},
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
                            rotationZ = (offsetX.value / 26f).coerceIn(-12f, 12f)
                        },
                ) {
                    TallSwipeShoppingCard(
                        listing = topListing,
                        onDetailsClick = onDetailsClick,
                        onWhatsAppClick = onWhatsAppClick,
                    )

                    val swipeProgress = (abs(offsetX.value) / swipeThresholdPx).coerceIn(0f, 1f)
                    if (offsetX.value > 20f) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CampusColors.success.copy(alpha = 0.92f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(18.dp)
                                .graphicsLayer { alpha = swipeProgress },
                        ) {
                            Text(
                                text = "SAVE",
                                style = CampusTypography.pillLabel,
                                color = CampusColors.overlayBadgeContent,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                            )
                        }
                    } else if (offsetX.value < -20f) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CampusColors.error.copy(alpha = 0.92f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(18.dp)
                                .graphicsLayer { alpha = swipeProgress },
                        ) {
                            Text(
                                text = "PASS",
                                style = CampusTypography.pillLabel,
                                color = CampusColors.overlayBadgeContent,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TallSwipeShoppingCard(
    listing: ListingSummary,
    onDetailsClick: (String) -> Unit,
    onWhatsAppClick: (ListingSummary) -> Unit,
) {
    val imageUrl = listing.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: listing.imageUrls.firstOrNull { it.isNotBlank() }
    val distanceLabel = if (listing.distanceMeters >= 1000) {
        "${"%.1f".format(listing.distanceMeters / 1000.0)} km"
    } else {
        "${listing.distanceMeters}m"
    }
    val typeTag = when (listing.listingType) {
        ListingType.P2P_SELL -> "Buy Item"
        ListingType.P2P_RENT -> "Peer Rent"
        ListingType.VENDOR_ROOM -> "Rent Room"
        ListingType.VENDOR_BIKE -> "Bike Rent"
        ListingType.VENDOR_CAR -> "Car Rent"
        ListingType.VENDOR_SERVICE -> "Campus Service"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(448.dp)
            .clip(RoundedCornerShape(30.dp))
            .clickable { onDetailsClick(listing.id) },
        shape = RoundedCornerShape(30.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Large rectangular upper photo hero (~60% of card)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(CampusColors.mediaPlaceholder),
            ) {
                if (imageUrl != null) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = listing.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = listing.category,
                            style = CampusTypography.cardTitle,
                            color = CampusColors.textSecondary,
                        )
                    }
                }

                // Bottom subtle scrim
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.24f)),
                            ),
                        ),
                )

                // Listing type glass pill top-right
                GlassSurface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp),
                    shape = RoundedCornerShape(50),
                    tintColor = CampusColors.cardSurface.copy(alpha = 0.84f),
                    shadowElevation = 1.dp,
                ) {
                    Text(
                        text = typeTag,
                        style = CampusTypography.badgeLabel,
                        color = CampusColors.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                // Location glass pill bottom-left
                GlassSurface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                    shape = RoundedCornerShape(50),
                    tintColor = CampusColors.cardSurface.copy(alpha = 0.88f),
                    shadowElevation = 2.dp,
                ) {
                    Text(
                        text = "${listing.meetupOrArea} · $distanceLabel",
                        style = CampusTypography.chipLabel,
                        color = CampusColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            // Bold price + large product title info footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = MoneyUtils.formatInr(listing.pricePaise, listing.priceUnit),
                        style = CampusTypography.displayGreeting.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = CampusColors.textPrimary,
                        maxLines = 1,
                    )
                    if (listing.isNegotiable) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CampusColors.accentCta,
                        ) {
                            Text(
                                text = "Negotiable",
                                style = CampusTypography.badgeLabel,
                                color = CampusColors.onAccentCta,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                Text(
                    text = listing.title,
                    style = CampusTypography.cardTitle.copy(
                        fontSize = 21.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = CampusColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listing.condition?.let { SpecChip(text = it.label) }
                        listing.attributes.entries
                            .filterNot { it.key.equals("whatsapp", ignoreCase = true) }
                            .take(2)
                            .forEach { (k, v) ->
                                if (v.isNotBlank()) SpecChip(text = "$k: $v")
                            }
                    }

                    Spacer(modifier = Modifier.size(8.dp))

                    Surface(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(role = Role.Button) { onWhatsAppClick(listing) },
                        shape = RoundedCornerShape(50),
                        color = CampusColors.accentCta,
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (listing.listingType == ListingType.P2P_SELL) "Buy" else "Rent",
                                style = CampusTypography.pillLabel,
                                color = CampusColors.onAccentCta,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = CampusColors.onAccentCta,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedTopBar(
    onProfileClick: () -> Unit,
    onNotificationClick: () -> Unit,
    onSellClick: () -> Unit = {},
    onSavedClick: () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassSurface(
            shape = RoundedCornerShape(50),
            tintColor = CampusColors.glassSurface,
            shadowElevation = 2.dp,
        ) {
            Text(
                text = "Campus Store",
                style = CampusTypography.pillLabel,
                color = CampusColors.textPrimary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }

        GlassSurface(
            shape = RoundedCornerShape(50),
            tintColor = CampusColors.glassSurface,
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onSavedClick,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkBorder,
                        contentDescription = "Saved listings",
                        tint = CampusColors.textPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onSellClick,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCircleOutline,
                        contentDescription = "Post listing",
                        tint = CampusColors.textPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onNotificationClick,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = "Notifications",
                        tint = CampusColors.textPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onProfileClick,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonOutline,
                        contentDescription = "Profile",
                        tint = CampusColors.textPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

/**
 * Main floating bottom deck pill matching the user's reference image:
 * - Solid black pill container (#0F1015) with crisp white border outline
 * - Elevated floating shadow
 * - Selected section: Pure white rounded pill with violet accent icon and bold black text
 * - Unselected sections: Muted gray icon and text on the dark capsule
 */
@Composable
fun MainSectionBottomDeckPill(
    activeSection: HomeSection,
    onSectionSelected: (HomeSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillBorder = BorderStroke(1.5.dp, Color.White)
    val containerShape = RoundedCornerShape(50)

    Surface(
        modifier = modifier
            .clip(containerShape),
        shape = containerShape,
        color = Color(0xFF0F1015),
        border = pillBorder,
        shadowElevation = 14.dp,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeSection.entries.forEach { section ->
                val isSelected = activeSection == section
                val icon = when (section) {
                    HomeSection.BUY_SELL -> Icons.Rounded.ShoppingBag
                    HomeSection.ROOMS -> Icons.Rounded.Home
                    HomeSection.VEHICLES -> Icons.Rounded.TwoWheeler
                }
                val itemShape = RoundedCornerShape(50)

                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 42.dp)
                        .clip(itemShape)
                        .semantics {
                            selected = isSelected
                            contentDescription = section.label
                        }
                        .clickable(role = Role.Tab) { onSectionSelected(section) },
                    shape = itemShape,
                    color = if (isSelected) Color.White else Color.Transparent,
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = if (isSelected) 18.dp else 13.dp,
                            vertical = 10.dp,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) Color(0xFF432889) else Color(0xFF8E93A0),
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = section.label,
                            style = CampusTypography.pillLabel.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                            ),
                            color = if (isSelected) Color(0xFF111318) else Color(0xFF8E93A0),
                            maxLines = 1,
                        )
                    }
                }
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
