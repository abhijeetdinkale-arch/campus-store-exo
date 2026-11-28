package com.campus.exo.feature.feed

import app.cash.turbine.test
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.DistanceFilter
import com.campus.exo.core.domain.model.DraftListing
import com.campus.exo.core.domain.model.FeedFilter
import com.campus.exo.core.domain.model.FeedMode
import com.campus.exo.core.domain.model.FeedSourceFilter
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingDetail
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.OnboardingInput
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.ReportReason
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ListingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var authRepository: FakeAuthRepository
    private lateinit var listingRepository: FakeListingRepository

    @Before
    fun setUp() {
        authRepository = FakeAuthRepository()
        listingRepository = FakeListingRepository()
    }

    @Test
    fun buyAndSellSection_isDefaultAndIncludesStudentListings() = runTest {
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Ratul", state.firstName)
        assertEquals("campus-vit", state.filter.campusId)
        assertEquals(HomeSection.BUY_SELL, state.activeSection)
        assertEquals(FeedMode.BUY, state.filter.mode)
        assertEquals(
            setOf(ListingType.P2P_SELL, ListingType.P2P_RENT),
            state.filter.listingTypes,
        )
        assertTrue(state.listings.isNotEmpty())
        assertTrue(state.listings.all { it.listingType.isP2p })

        viewModel.selectSection(HomeSection.ROOMS)
        advanceUntilIdle()
        assertEquals(HomeSection.ROOMS, viewModel.uiState.value.activeSection)
        assertEquals("Rooms / PG", viewModel.uiState.value.filter.category)

        viewModel.selectSection(HomeSection.VEHICLES)
        advanceUntilIdle()
        assertEquals(HomeSection.VEHICLES, viewModel.uiState.value.activeSection)
        assertEquals(setOf(ListingType.VENDOR_BIKE, ListingType.VENDOR_CAR), viewModel.uiState.value.filter.listingTypes)
    }

    @Test
    fun buyMode_filtersToP2pSellOnly() = runTest {
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        viewModel.onModeSelected(FeedMode.BUY)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(FeedMode.BUY, state.filter.mode)
        assertEquals(setOf(ListingType.P2P_SELL), state.filter.listingTypes)
        assertTrue(state.listings.isNotEmpty())
        assertTrue(state.listings.all { it.listingType == ListingType.P2P_SELL })
    }

    @Test
    fun sellMode_emitsNavigateToCreateListingWithoutOverwritingBrowseMode() = runTest {
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        viewModel.onModeSelected(FeedMode.BUY)
        advanceUntilIdle()

        viewModel.effects.test {
            viewModel.onModeSelected(FeedMode.SELL)
            assertEquals(FeedEffect.NavigateToCreateListing, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        val stateAfterSell = viewModel.uiState.value
        assertEquals(FeedMode.BUY, stateAfterSell.filter.mode)
        assertEquals(setOf(ListingType.P2P_SELL), stateAfterSell.filter.listingTypes)
    }

    @Test
    fun changingDistanceOrSourceFilter_requeriesRepositoryForActiveCampusId() = runTest {
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        val initialQueryCount = listingRepository.observedFilters.size

        viewModel.onDistanceSelected(DistanceFilter.WITHIN_500M)
        advanceUntilIdle()

        val after500m = listingRepository.observedFilters.last()
        assertEquals("campus-vit", after500m.campusId)
        assertEquals(DistanceFilter.WITHIN_500M, after500m.distance)
        assertTrue(listingRepository.observedFilters.size > initialQueryCount)
        assertTrue(viewModel.uiState.value.listings.all { it.distanceMeters <= 500 })

        viewModel.onDistanceSelected(DistanceFilter.WITHIN_2KM)
        viewModel.onSourceSelected(FeedSourceFilter.LOCAL_PARTNERS)
        advanceUntilIdle()

        val afterVendorFilter = listingRepository.observedFilters.last()
        assertEquals("campus-vit", afterVendorFilter.campusId)
        assertEquals(DistanceFilter.WITHIN_2KM, afterVendorFilter.distance)
        assertEquals(FeedSourceFilter.LOCAL_PARTNERS, afterVendorFilter.source)
        assertTrue(viewModel.uiState.value.listings.all { it.listingType.isVendor && it.distanceMeters <= 2_000 })

        viewModel.onSourceSelected(FeedSourceFilter.STUDENTS)
        advanceUntilIdle()

        val afterStudentFilter = listingRepository.observedFilters.last()
        assertEquals("campus-vit", afterStudentFilter.campusId)
        assertEquals(FeedSourceFilter.STUDENTS, afterStudentFilter.source)
        assertTrue(viewModel.uiState.value.listings.all { it.listingType.isP2p })
    }

    @Test
    fun selectingCampus_updatesActiveCampusAndRefreshesFeed() = runTest {
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        viewModel.onCampusAndDistanceSelected("campus-srm", DistanceFilter.WITHIN_1KM)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("campus-srm", state.filter.campusId)
        assertEquals("SRM KTR", state.activeCampus?.name)
        assertEquals(DistanceFilter.WITHIN_1KM, state.filter.distance)
        assertTrue(listingRepository.refreshedCampusIds.contains("campus-srm"))
        assertTrue(state.listings.all { it.campusId == "campus-srm" })
    }

    @Test
    fun refreshFailure_withCachedListings_showsOfflineBannerWithoutClearingList() = runTest {
        listingRepository.refreshResult = Result.failure(IOException("No internet connection"))
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.listings.isNotEmpty())
        assertTrue(state.isShowingCachedData)
        assertNotNull(state.offlineBannerMessage)
        assertNull(state.errorMessage)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun refreshFailure_withEmptyCache_showsBlockingErrorMessage() = runTest {
        listingRepository.seedListings(emptyList())
        listingRepository.refreshResult = Result.failure(IOException("Server unreachable"))
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.listings.isEmpty())
        assertFalse(state.isShowingCachedData)
        assertEquals("Server unreachable", state.errorMessage)
        assertFalse(state.isLoading)
    }

    @Test
    fun categorySearchAndAdvancedFilters_updateFilterAndQueryRepository() = runTest {
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        viewModel.onModeSelected(FeedMode.BUY)
        viewModel.onCategorySelected("Calculators & Gear")
        viewModel.onSearchQueryChanged("Casio")
        advanceUntilIdle()

        val filteredState = viewModel.uiState.value
        assertEquals("Calculators & Gear", filteredState.filter.category)
        assertEquals("Casio", filteredState.filter.searchQuery)
        assertEquals(1, filteredState.listings.size)
        assertEquals("Casio fx-991EX", filteredState.listings.first().title)

        viewModel.onCategorySelected("All")
        viewModel.onSearchQueryChanged("")
        viewModel.applyAdvancedFilters(
            minPricePaise = 50_000L,
            maxPricePaise = 100_000L,
            condition = ListingCondition.LIKE_NEW,
            targetYear = 2,
            genderPreference = null,
            occupancy = null,
            distance = DistanceFilter.WITHIN_1KM,
        )
        advanceUntilIdle()

        val advFilter = viewModel.uiState.value.filter
        assertNull(advFilter.category)
        assertEquals(50_000L, advFilter.minPricePaise)
        assertEquals(100_000L, advFilter.maxPricePaise)
        assertEquals(ListingCondition.LIKE_NEW, advFilter.condition)
        assertEquals(2, advFilter.targetYear)
        assertEquals(DistanceFilter.WITHIN_1KM, advFilter.distance)
    }

    @Test
    fun savedListings_observesBookmarksAndToggleBookmarkUpdatesState() = runTest {
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        assertEquals(listOf("vit-sell-1"), viewModel.uiState.value.savedListings.map { it.id })

        viewModel.toggleBookmark("vit-sell-1")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.savedListings.isEmpty())
        assertEquals(listOf("vit-sell-1"), listingRepository.toggledBookmarks)
    }

    @Test
    fun swipePass_and_undoSwipe_updateSwipedListingIds() = runTest {
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        val initialDeck = viewModel.uiState.value.deckListings
        assertTrue(initialDeck.size >= 2)
        val firstId = initialDeck.first().id

        viewModel.swipePass(firstId)
        assertEquals(listOf(firstId), viewModel.uiState.value.swipedListingIds)
        assertTrue(viewModel.uiState.value.deckListings.none { it.id == firstId })

        viewModel.undoSwipe()
        assertTrue(viewModel.uiState.value.swipedListingIds.isEmpty())
        assertEquals(firstId, viewModel.uiState.value.deckListings.first().id)
    }

    @Test
    fun swipeSave_bookmarksUnbookmarkedListingAndAdvancesDeck() = runTest {
        val viewModel = FeedViewModel(listingRepository, authRepository)
        advanceUntilIdle()

        val topItem = viewModel.uiState.value.deckListings.first { !it.isBookmarked }
        viewModel.swipeSave(topItem)
        advanceUntilIdle()

        assertTrue(topItem.id in viewModel.uiState.value.swipedListingIds)
        assertTrue(topItem.id in listingRepository.toggledBookmarks)
    }

    private class FakeAuthRepository : AuthRepository {
        val campuses = listOf(
            Campus(
                id = "campus-vit",
                name = "VIT Vellore",
                city = "Vellore",
                state = "Tamil Nadu",
                allowedDomains = listOf("vitstudent.ac.in"),
            ),
            Campus(
                id = "campus-srm",
                name = "SRM KTR",
                city = "Chengalpattu",
                state = "Tamil Nadu",
                allowedDomains = listOf("srmist.edu.in"),
            ),
        )

        val authFlow = MutableStateFlow<AuthState>(
            AuthState.Authenticated(
                Profile(
                    id = "user-1",
                    campusId = "campus-vit",
                    role = UserRole.STUDENT,
                    fullName = "Ratul Sen",
                ),
            ),
        )

        override fun observeAuthState(): Flow<AuthState> = authFlow
        override suspend fun currentUserId(): String = "user-1"
        override suspend fun currentProfile(): Profile? = (authFlow.value as? AuthState.Authenticated)?.profile
        override suspend fun sendEmailOtp(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> = Result.success(Unit)
        override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = Result.success(Unit)
        override suspend fun getActiveCampuses(): Result<List<Campus>> = Result.success(campuses)
        override suspend fun completeOnboarding(input: OnboardingInput): Result<Profile> =
            Result.failure(UnsupportedOperationException())
        override suspend fun updateProfile(input: OnboardingInput): Result<Profile> =
            Result.failure(UnsupportedOperationException())
        override suspend fun getProfile(userId: String): Result<Profile> =
            Result.failure(UnsupportedOperationException())
        override suspend fun signOut(): Result<Unit> = Result.success(Unit)
    }

    private class FakeListingRepository : ListingRepository {
        private val listingsFlow = MutableStateFlow(defaultSampleListings())
        private val bookmarkedIdsFlow = MutableStateFlow(setOf("vit-sell-1"))

        val observedFilters = mutableListOf<FeedFilter>()
        val refreshedCampusIds = mutableListOf<String>()
        val toggledBookmarks = mutableListOf<String>()
        var refreshResult: Result<Unit> = Result.success(Unit)

        fun seedListings(listings: List<ListingSummary>) {
            listingsFlow.value = listings
        }

        override fun observeFeed(filter: FeedFilter): Flow<List<ListingSummary>> {
            observedFilters += filter
            return listingsFlow.map { list ->
                list.filter { item ->
                    item.campusId == filter.campusId &&
                        (filter.listingTypes.isEmpty() || item.listingType in filter.listingTypes) &&
                        when (filter.source) {
                            FeedSourceFilter.ALL -> true
                            FeedSourceFilter.STUDENTS -> item.listingType.isP2p
                            FeedSourceFilter.LOCAL_PARTNERS -> item.listingType.isVendor
                        } &&
                        (filter.category == null || item.category.equals(filter.category, ignoreCase = true)) &&
                        (filter.distance.maxMeters == null || item.distanceMeters <= filter.distance.maxMeters!!) &&
                        (filter.searchQuery.isBlank() || item.title.contains(filter.searchQuery, ignoreCase = true)) &&
                        (filter.minPricePaise == null || item.pricePaise >= filter.minPricePaise!!) &&
                        (filter.maxPricePaise == null || item.pricePaise <= filter.maxPricePaise!!) &&
                        (filter.condition == null || item.condition == filter.condition)
                }
            }
        }

        override fun observeSaved(campusId: String?): Flow<List<ListingSummary>> =
            listingsFlow.map { list ->
                val bookmarked = bookmarkedIdsFlow.value
                list.filter { it.id in bookmarked && (campusId.isNullOrBlank() || it.campusId == campusId) }
                    .map { it.copy(isBookmarked = true) }
            }

        override fun observeMyListings(): Flow<List<ListingSummary>> = MutableStateFlow(emptyList())
        override fun observeListingDetail(listingId: String): Flow<ListingDetail?> = MutableStateFlow(null)
        override fun observeDrafts(): Flow<List<DraftListing>> = MutableStateFlow(emptyList())

        override suspend fun refreshFeed(filter: FeedFilter): Result<Unit> {
            refreshedCampusIds += filter.campusId
            return refreshResult
        }

        override suspend fun refreshMyListings(): Result<Unit> = Result.success(Unit)
        override suspend fun getListingDetail(listingId: String): Result<ListingDetail> =
            Result.failure(NoSuchElementException())

        override suspend fun toggleBookmark(listingId: String): Result<Boolean> {
            toggledBookmarks += listingId
            val current = bookmarkedIdsFlow.value
            val nowBookmarked = listingId !in current
            bookmarkedIdsFlow.value = if (nowBookmarked) current + listingId else current - listingId
            listingsFlow.value = listingsFlow.value.map {
                if (it.id == listingId) it.copy(isBookmarked = nowBookmarked) else it
            }
            return Result.success(nowBookmarked)
        }

        override suspend fun saveDraftAndEnqueueUpload(input: CreateListingInput): Result<String> =
            Result.failure(UnsupportedOperationException())
        override suspend fun retryDraftUpload(localDraftId: String): Result<Unit> = Result.success(Unit)
        override suspend fun updateListing(listingId: String, input: CreateListingInput): Result<ListingDetail> =
            Result.failure(UnsupportedOperationException())
        override suspend fun deleteListing(listingId: String): Result<Unit> = Result.success(Unit)
        override suspend fun relistListing(listingId: String): Result<Unit> = Result.success(Unit)
        override suspend fun reportListing(
            listingId: String,
            reason: ReportReason,
            details: String?,
        ): Result<Unit> = Result.success(Unit)

        companion object {
            fun defaultSampleListings(): List<ListingSummary> = listOf(
                ListingSummary(
                    id = "vit-rent-1",
                    ownerId = "u1",
                    campusId = "campus-vit",
                    listingType = ListingType.P2P_RENT,
                    category = "Calculators & Gear",
                    title = "DSLR Camera Kit",
                    condition = ListingCondition.LIKE_NEW,
                    pricePaise = 40_000L,
                    priceUnit = PriceUnit.DAY,
                    meetupOrArea = "Hostel 2",
                    distanceMeters = 300,
                    ownerRole = UserRole.STUDENT,
                    ownerBadge = "3rd Yr · ECE",
                ),
                ListingSummary(
                    id = "vit-room-1",
                    ownerId = "v1",
                    campusId = "campus-vit",
                    listingType = ListingType.VENDOR_ROOM,
                    category = "Rooms / PG",
                    title = "Sunview Residency Single",
                    pricePaise = 850_000L,
                    priceUnit = PriceUnit.MONTH,
                    meetupOrArea = "North Gate",
                    distanceMeters = 1_500,
                    ownerRole = UserRole.VENDOR,
                    ownerBadge = "Verified Host",
                ),
                ListingSummary(
                    id = "vit-bike-1",
                    ownerId = "v2",
                    campusId = "campus-vit",
                    listingType = ListingType.VENDOR_BIKE,
                    category = "Bikes",
                    title = "Activa 6G Rental",
                    pricePaise = 35_000L,
                    priceUnit = PriceUnit.DAY,
                    meetupOrArea = "Main Gate",
                    distanceMeters = 450,
                    ownerRole = UserRole.VENDOR,
                    ownerBadge = "Verified Host",
                ),
                ListingSummary(
                    id = "vit-sell-1",
                    ownerId = "u2",
                    campusId = "campus-vit",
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
                ListingSummary(
                    id = "srm-rent-1",
                    ownerId = "u3",
                    campusId = "campus-srm",
                    listingType = ListingType.P2P_RENT,
                    category = "Books",
                    title = "Gate Prep Bundle",
                    condition = ListingCondition.GOOD,
                    pricePaise = 15_000L,
                    priceUnit = PriceUnit.WEEK,
                    meetupOrArea = "Tech Park",
                    distanceMeters = 400,
                    ownerRole = UserRole.STUDENT,
                    ownerBadge = "4th Yr · IT",
                ),
            )
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
