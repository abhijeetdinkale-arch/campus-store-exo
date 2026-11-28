package com.campus.exo.feature.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.DistanceFilter
import com.campus.exo.core.domain.model.FeedFilter
import com.campus.exo.core.domain.model.FeedMode
import com.campus.exo.core.domain.model.FeedSourceFilter
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ListingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HomeSection(val label: String) {
    BUY_SELL("Buy & Sell"),
    ROOMS("Rooms"),
    VEHICLES("Bikes & Cars"),
}

data class FeedUiState(
    val firstName: String = "",
    val campuses: List<Campus> = emptyList(),
    val activeCampus: Campus? = null,
    val activeSection: HomeSection = HomeSection.BUY_SELL,
    val filter: FeedFilter = FeedFilter(
        campusId = "",
        mode = FeedMode.BUY,
        listingTypes = STUDENT_MARKET_TYPES,
    ),
    val listings: List<ListingSummary> = emptyList(),
    val savedListings: List<ListingSummary> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isShowingCachedData: Boolean = false,
    val offlineBannerMessage: String? = null,
    val errorMessage: String? = null,
    val isCampusPickerVisible: Boolean = false,
    val isFilterSheetVisible: Boolean = false,
    val isSwipeDeckMode: Boolean = true,
    val swipedListingIds: List<String> = emptyList(),
) {
    val deckListings: List<ListingSummary>
        get() = listings.filterNot { it.id in swipedListingIds }

    val activeAdvancedFilterCount: Int
        get() = listOfNotNull(
            filter.minPricePaise,
            filter.maxPricePaise,
            filter.condition,
            filter.targetYear,
            filter.genderPreference,
            filter.occupancy,
            filter.distance.takeIf { it != DistanceFilter.ALL },
        ).size
}

sealed interface FeedEffect {
    data object NavigateToCreateListing : FeedEffect
}

val STUDENT_MARKET_TYPES: Set<ListingType> = setOf(
    ListingType.P2P_SELL,
    ListingType.P2P_RENT,
)

val RENT_LISTING_TYPES: Set<ListingType> = setOf(
    ListingType.P2P_RENT,
    ListingType.VENDOR_ROOM,
    ListingType.VENDOR_BIKE,
    ListingType.VENDOR_CAR,
    ListingType.VENDOR_SERVICE,
)

val BUY_LISTING_TYPES: Set<ListingType> = setOf(ListingType.P2P_SELL)

val VEHICLE_LISTING_TYPES: Set<ListingType> = setOf(
    ListingType.VENDOR_BIKE,
    ListingType.VENDOR_CAR,
)

val FEED_CATEGORIES: List<String> = listOf(
    "All",
    "Calculators & Gear",
    "Books",
    "Electronics",
    "Rooms / PG",
    "Bikes",
    "Cars",
    "Services",
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FeedViewModel @Inject constructor(
    private val listingRepository: ListingRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FeedUiState())
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<FeedEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<FeedEffect> = _effects.asSharedFlow()

    private var refreshGeneration = 0L
    private val lastRefreshError = MutableStateFlow<String?>(null)

    init {
        observeUserContext()
        observeListingsForFilter()
        observeSavedListings()
    }

    private fun observeUserContext() {
        viewModelScope.launch {
            val campuses = authRepository.getActiveCampuses().getOrDefault(emptyList())
            _uiState.update { state ->
                val resolvedCampus = campuses.firstOrNull { it.id == state.filter.campusId }
                    ?: state.activeCampus
                state.copy(campuses = campuses, activeCampus = resolvedCampus)
            }

            authRepository.observeAuthState().collect { auth ->
                if (auth is AuthState.Authenticated) {
                    val profile = auth.profile
                    val firstName = profile.fullName.trim().substringBefore(' ').ifBlank { "there" }
                    val campusId = _uiState.value.filter.campusId
                        .ifBlank { profile.campusId.orEmpty() }
                        .ifBlank { _uiState.value.campuses.firstOrNull()?.id.orEmpty() }
                    val activeCampus = _uiState.value.campuses.firstOrNull { it.id == campusId }
                        ?: _uiState.value.activeCampus
                    val shouldRefresh = _uiState.value.filter.campusId != campusId ||
                        _uiState.value.isLoading
                    _uiState.update { state ->
                        state.copy(
                            firstName = firstName,
                            activeCampus = activeCampus,
                            filter = state.filter.copy(campusId = campusId),
                        )
                    }
                    if (shouldRefresh && campusId.isNotBlank()) {
                        triggerRefresh(_uiState.value.filter)
                    }
                }
            }
        }
    }

    private fun observeListingsForFilter() {
        viewModelScope.launch {
            _uiState
                .map { it.filter }
                .distinctUntilChanged()
                .flatMapLatest { filter ->
                    if (filter.campusId.isBlank()) {
                        flowOf(emptyList())
                    } else {
                        listingRepository.observeFeed(filter)
                    }
                }
                .collect { items ->
                    val refreshErr = lastRefreshError.value
                    _uiState.update { state ->
                        val showingCached = items.isNotEmpty() && refreshErr != null
                        state.copy(
                            listings = items,
                            isLoading = false,
                            isShowingCachedData = showingCached,
                            offlineBannerMessage = if (showingCached) "Showing cached listings · Offline" else null,
                            errorMessage = if (items.isEmpty()) refreshErr else null,
                        )
                    }
                }
        }
    }

    private fun observeSavedListings() {
        viewModelScope.launch {
            _uiState
                .map { it.filter.campusId }
                .distinctUntilChanged()
                .flatMapLatest { campusId ->
                    listingRepository.observeSaved(campusId.takeIf { it.isNotBlank() })
                }
                .collect { saved ->
                    _uiState.update { it.copy(savedListings = saved) }
                }
        }
    }

    fun selectSection(section: HomeSection) {
        val (targetMode, targetTypes, targetCategory) = when (section) {
            HomeSection.BUY_SELL -> Triple(FeedMode.BUY, STUDENT_MARKET_TYPES, null)
            HomeSection.ROOMS -> Triple(FeedMode.RENT, setOf(ListingType.VENDOR_ROOM), "Rooms / PG")
            HomeSection.VEHICLES -> Triple(FeedMode.RENT, VEHICLE_LISTING_TYPES, null)
        }
        _uiState.update { state ->
            state.copy(
                activeSection = section,
                swipedListingIds = emptyList(),
                filter = state.filter.copy(
                    mode = targetMode,
                    listingTypes = targetTypes,
                    category = targetCategory,
                ),
            )
        }
        val updated = _uiState.value.filter
        if (updated.campusId.isNotBlank()) {
            triggerRefresh(updated)
        }
    }

    fun onModeSelected(mode: FeedMode) {
        if (mode == FeedMode.SELL) {
            _effects.tryEmit(FeedEffect.NavigateToCreateListing)
            return
        }
        val targetTypes = when (mode) {
            FeedMode.RENT -> RENT_LISTING_TYPES
            FeedMode.BUY -> BUY_LISTING_TYPES
            FeedMode.SELL -> return
        }
        updateFilterAndRefresh {
            copy(mode = mode, listingTypes = targetTypes)
        }
    }

    fun onSourceSelected(source: FeedSourceFilter) {
        updateFilterAndRefresh { copy(source = source) }
    }

    fun onCategorySelected(category: String) {
        val normalized = category.takeUnless { it.equals("All", ignoreCase = true) || it.isBlank() }
        updateFilterAndRefresh { copy(category = normalized) }
    }

    fun onDistanceSelected(distance: DistanceFilter) {
        updateFilterAndRefresh { copy(distance = distance) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(filter = it.filter.copy(searchQuery = query)) }
    }

    fun onCampusAndDistanceSelected(campusId: String, distance: DistanceFilter) {
        val selectedCampus = _uiState.value.campuses.firstOrNull { it.id == campusId }
        _uiState.update { state ->
            state.copy(
                activeCampus = selectedCampus ?: state.activeCampus,
                isCampusPickerVisible = false,
                filter = state.filter.copy(campusId = campusId, distance = distance),
            )
        }
        triggerRefresh(_uiState.value.filter)
    }

    fun applyAdvancedFilters(
        minPricePaise: Long?,
        maxPricePaise: Long?,
        condition: ListingCondition?,
        targetYear: Int?,
        genderPreference: String?,
        occupancy: String?,
        distance: DistanceFilter,
    ) {
        _uiState.update { state ->
            state.copy(
                isFilterSheetVisible = false,
                filter = state.filter.copy(
                    minPricePaise = minPricePaise,
                    maxPricePaise = maxPricePaise,
                    condition = condition,
                    targetYear = targetYear,
                    genderPreference = genderPreference,
                    occupancy = occupancy,
                    distance = distance,
                ),
            )
        }
        triggerRefresh(_uiState.value.filter)
    }

    fun resetAdvancedFilters() {
        updateFilterAndRefresh {
            copy(
                source = FeedSourceFilter.ALL,
                category = null,
                distance = DistanceFilter.ALL,
                searchQuery = "",
                minPricePaise = null,
                maxPricePaise = null,
                condition = null,
                targetYear = null,
                genderPreference = null,
                occupancy = null,
            )
        }
    }

    fun openCampusPicker() {
        _uiState.update { it.copy(isCampusPickerVisible = true) }
    }

    fun dismissCampusPicker() {
        _uiState.update { it.copy(isCampusPickerVisible = false) }
    }

    fun openFilterSheet() {
        _uiState.update { it.copy(isFilterSheetVisible = true) }
    }

    fun dismissFilterSheet() {
        _uiState.update { it.copy(isFilterSheetVisible = false) }
    }

    fun refresh() {
        val filter = _uiState.value.filter
        if (filter.campusId.isNotBlank()) {
            triggerRefresh(filter)
        }
    }

    fun toggleBookmark(listingId: String) {
        viewModelScope.launch {
            listingRepository.toggleBookmark(listingId).onFailure { error ->
                _uiState.update { it.copy(errorMessage = error.message ?: "Failed to update bookmark") }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun toggleViewMode() {
        _uiState.update { it.copy(isSwipeDeckMode = !it.isSwipeDeckMode) }
    }

    fun swipePass(listingId: String) {
        _uiState.update { state ->
            if (listingId in state.swipedListingIds) {
                state
            } else {
                state.copy(swipedListingIds = state.swipedListingIds + listingId)
            }
        }
    }

    fun swipeSave(listing: ListingSummary) {
        _uiState.update { state ->
            if (listing.id in state.swipedListingIds) {
                state
            } else {
                state.copy(swipedListingIds = state.swipedListingIds + listing.id)
            }
        }
        if (!listing.isBookmarked) {
            toggleBookmark(listing.id)
        }
    }

    fun undoSwipe() {
        _uiState.update { state ->
            if (state.swipedListingIds.isEmpty()) {
                state
            } else {
                state.copy(swipedListingIds = state.swipedListingIds.dropLast(1))
            }
        }
    }

    fun resetDeck() {
        _uiState.update { it.copy(swipedListingIds = emptyList()) }
    }

    private fun updateFilterAndRefresh(transform: FeedFilter.() -> FeedFilter) {
        _uiState.update { state ->
            state.copy(
                filter = state.filter.transform(),
                swipedListingIds = emptyList(),
            )
        }
        val updated = _uiState.value.filter
        if (updated.campusId.isNotBlank()) {
            triggerRefresh(updated)
        }
    }

    private fun triggerRefresh(filter: FeedFilter) {
        val token = ++refreshGeneration
        viewModelScope.launch {
            lastRefreshError.value = null
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            val result = listingRepository.refreshFeed(filter)
            if (token != refreshGeneration) return@launch
            result.fold(
                onSuccess = {
                    lastRefreshError.value = null
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            isLoading = false,
                            isShowingCachedData = false,
                            offlineBannerMessage = null,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { err ->
                    val message = err.message ?: "Unable to load listings"
                    lastRefreshError.value = message
                    _uiState.update { state ->
                        val hasCached = state.listings.isNotEmpty()
                        state.copy(
                            isRefreshing = false,
                            isLoading = false,
                            isShowingCachedData = hasCached,
                            offlineBannerMessage = if (hasCached) "Showing cached listings · Offline" else null,
                            errorMessage = if (!hasCached) message else null,
                        )
                    }
                },
            )
        }
    }
}
