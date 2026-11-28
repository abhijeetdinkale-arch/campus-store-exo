package com.campus.exo.core.data

import app.cash.turbine.test
import com.campus.exo.core.data.repository.ListingRepositoryImpl
import com.campus.exo.core.data.worker.ListingUploadScheduler
import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.DistanceFilter
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.model.FeedFilter
import com.campus.exo.core.domain.model.FeedMode
import com.campus.exo.core.domain.model.FeedSourceFilter
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.network.datasource.AuthRemoteDataSource
import com.campus.exo.core.network.datasource.ListingRemoteDataSource
import com.campus.exo.core.network.datasource.RemoteSessionState
import com.campus.exo.core.network.dto.BookmarkDto
import com.campus.exo.core.network.dto.CampusDto
import com.campus.exo.core.network.dto.ListingDto
import com.campus.exo.core.network.dto.ListingImageDto
import com.campus.exo.core.network.dto.ListingImageInsertDto
import com.campus.exo.core.network.dto.ListingInsertDto
import com.campus.exo.core.network.dto.ListingUpdateDto
import com.campus.exo.core.network.dto.ProfileDto
import com.campus.exo.core.network.dto.ProfileUpsertDto
import com.campus.exo.core.network.dto.ReportInsertDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ListingRepositoryImplTest {

    private lateinit var listingDao: InMemoryListingDao
    private lateinit var draftDao: InMemoryDraftDao
    private lateinit var bookmarkDao: InMemoryBookmarkDao
    private lateinit var authRemote: FakeAuthRemoteDataSource
    private lateinit var listingRemote: FakeListingRemoteDataSource
    private lateinit var uploadScheduler: FakeListingUploadScheduler
    private lateinit var repository: ListingRepositoryImpl

    @Before
    fun setUp() {
        listingDao = InMemoryListingDao()
        draftDao = InMemoryDraftDao()
        bookmarkDao = InMemoryBookmarkDao()
        authRemote = FakeAuthRemoteDataSource()
        listingRemote = FakeListingRemoteDataSource()
        uploadScheduler = FakeListingUploadScheduler()
        repository = ListingRepositoryImpl(
            listingDao = listingDao,
            draftDao = draftDao,
            bookmarkDao = bookmarkDao,
            authRemoteDataSource = authRemote,
            listingRemoteDataSource = listingRemote,
            uploadScheduler = uploadScheduler,
        )
    }

    @Test
    fun unauthenticatedFeedRead_isRejectedForRefreshAndObserve() = runTest {
        authRemote.userId = null

        val refreshResult = repository.refreshFeed(FeedFilter(campusId = "campus-a"))
        assertTrue("refreshFeed must fail when unauthenticated", refreshResult.isFailure)

        var observeFailed = false
        try {
            repository.observeFeed(FeedFilter(campusId = "campus-a")).first()
        } catch (_: Throwable) {
            observeFailed = true
        }
        assertTrue("observeFeed must reject unauthenticated reads", observeFailed)
    }

    @Test
    fun observeListingDetail_emitsNullWhenUnauthenticated() = runTest {
        authRemote.userId = "user-1"
        listingRemote.listings = listOf(
            sampleListingDto(
                id = "l-detail-1",
                campusId = "campus-a",
                listingType = ListingType.P2P_SELL,
                title = "Engineering Mechanics Book",
                pricePaise = 25_000L,
                priceUnit = PriceUnit.ITEM,
            ),
        )
        assertTrue(repository.getListingDetail("l-detail-1").isSuccess)
        assertEquals("l-detail-1", repository.observeListingDetail("l-detail-1").first()?.id)

        // Sign out / lose auth -> cached detail must NOT be emitted
        authRemote.userId = null
        assertEquals(null, repository.observeListingDetail("l-detail-1").first())
    }

    @Test
    fun refreshFeed_syncsRemoteListingsIntoRoom_scopedToActiveCampusId() = runTest {
        authRemote.userId = "user-1"
        listingRemote.listings = listOf(
            sampleListingDto(
                id = "l-a-1",
                campusId = "campus-a",
                listingType = ListingType.VENDOR_ROOM,
                title = "Single AC Room near Gate",
                pricePaise = 850_000L,
                priceUnit = PriceUnit.MONTH,
                isBoosted = false,
                distanceMeters = 300,
                attributes = mapOf("gender" to "Boys", "occupancy" to "Single"),
            ),
            sampleListingDto(
                id = "l-a-2",
                campusId = "campus-a",
                listingType = ListingType.P2P_RENT,
                title = "DSLR Camera for Fest",
                pricePaise = 40_000L,
                priceUnit = PriceUnit.DAY,
                isBoosted = true,
                distanceMeters = 150,
            ),
            sampleListingDto(
                id = "l-a-sell",
                campusId = "campus-a",
                listingType = ListingType.P2P_SELL,
                title = "Engineering Mechanics Book",
                pricePaise = 25_000L,
                priceUnit = PriceUnit.ITEM,
                isBoosted = false,
                distanceMeters = 100,
            ),
            sampleListingDto(
                id = "l-b-1",
                campusId = "campus-b",
                listingType = ListingType.VENDOR_ROOM,
                title = "Other Campus Hostel",
                pricePaise = 600_000L,
                priceUnit = PriceUnit.MONTH,
                isBoosted = true,
                distanceMeters = 200,
            ),
        )
        listingRemote.bookmarks = mutableSetOf("user-1" to "l-a-2")

        val refreshResult = repository.refreshFeed(FeedFilter(campusId = "campus-a"))
        assertTrue(refreshResult.isSuccess)

        // Campus A feed (RENT mode) must exclude campus B and P2P_SELL, and place boosted l-a-2 first.
        val rentFeed = repository.observeFeed(
            FeedFilter(campusId = "campus-a", mode = FeedMode.RENT),
        ).first()
        assertEquals(listOf("l-a-2", "l-a-1"), rentFeed.map { it.id })
        assertTrue(rentFeed.first().isBookmarked)
        assertFalse(rentFeed.last().isBookmarked)

        // Source & attribute filters further narrow results.
        val vendorRoomFiltered = repository.observeFeed(
            FeedFilter(
                campusId = "campus-a",
                mode = FeedMode.RENT,
                source = FeedSourceFilter.LOCAL_PARTNERS,
                distance = DistanceFilter.WITHIN_500M,
                genderPreference = "Boys",
                occupancy = "Single",
            ),
        ).first()
        assertEquals(listOf("l-a-1"), vendorRoomFiltered.map { it.id })

        // BUY mode returns P2P_SELL only.
        val buyFeed = repository.observeFeed(
            FeedFilter(campusId = "campus-a", mode = FeedMode.BUY),
        ).first()
        assertEquals(listOf("l-a-sell"), buyFeed.map { it.id })

        // Refreshing campus B does not leak into campus A Room cache.
        assertTrue(repository.refreshFeed(FeedFilter(campusId = "campus-b")).isSuccess)
        val campusBFeed = repository.observeFeed(FeedFilter(campusId = "campus-b", mode = FeedMode.RENT)).first()
        assertEquals(listOf("l-b-1"), campusBFeed.map { it.id })
        val campusAAfter = repository.observeFeed(FeedFilter(campusId = "campus-a", mode = FeedMode.RENT)).first()
        assertEquals(listOf("l-a-2", "l-a-1"), campusAAfter.map { it.id })
    }

    @Test
    fun toggleBookmark_updatesSavedFlowAndRemoteBookmarks() = runTest {
        authRemote.userId = "user-1"
        listingRemote.listings = listOf(
            sampleListingDto(
                id = "l-1",
                campusId = "campus-a",
                listingType = ListingType.P2P_SELL,
                title = "Cycle",
                pricePaise = 300_000L,
                priceUnit = PriceUnit.ITEM,
            ),
        )
        repository.refreshFeed(FeedFilter(campusId = "campus-a"))

        repository.observeSaved("campus-a").test {
            assertEquals(emptyList<String>(), awaitItem().map { it.id })

            val added = repository.toggleBookmark("l-1")
            assertEquals(Result.success(true), added)
            assertEquals(listOf("l-1"), awaitItem().map { it.id })

            val removed = repository.toggleBookmark("l-1")
            assertEquals(Result.success(false), removed)
            assertEquals(emptyList<String>(), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun saveDraftAndEnqueueUpload_persistsPendingDraftAndEnqueuesWorker() = runTest {
        authRemote.userId = "student-1"
        authRemote.profile = ProfileDto(
            id = "student-1",
            campusId = "campus-a",
            role = "STUDENT",
            fullName = "Aarav",
        )

        val validInput = CreateListingInput(
            campusId = "campus-a",
            listingType = ListingType.P2P_SELL,
            category = "Books",
            title = "CLRS Algorithms",
            description = "Hardcover",
            condition = ListingCondition.GOOD,
            pricePaise = 40_000L,
            priceUnit = PriceUnit.ITEM,
            meetupOrArea = "Central Library",
            distanceMeters = 100,
            localPhotoUris = listOf("file:///tmp/photo1.jpg"),
        )

        val result = repository.saveDraftAndEnqueueUpload(validInput)
        assertTrue(result.isSuccess)
        val localId = result.getOrThrow()

        val savedDraft = draftDao.getDraftById(localId)
        assertEquals(DraftUploadState.PENDING_UPLOAD, savedDraft?.uploadState)
        assertEquals(listOf(localId), uploadScheduler.enqueuedDraftIds)

        // Role violation (student posting VENDOR_ROOM) must fail validation and not enqueue.
        val invalidResult = repository.saveDraftAndEnqueueUpload(
            validInput.copy(listingType = ListingType.VENDOR_ROOM),
        )
        assertTrue(invalidResult.isFailure)
        assertEquals(1, uploadScheduler.enqueuedDraftIds.size)

        // Failed draft can be retried without creating a duplicate draft or fake remoteListingId.
        draftDao.updateUploadState(localId, DraftUploadState.FAILED, "Network error")
        val retryResult = repository.retryDraftUpload(localId)
        assertTrue(retryResult.isSuccess)
        val retriedDraft = draftDao.getDraftById(localId)
        assertEquals(DraftUploadState.PENDING_UPLOAD, retriedDraft?.uploadState)
        assertEquals(null, retriedDraft?.errorMessage)
        assertEquals(null, retriedDraft?.remoteListingId)
        assertEquals(listOf(localId, localId), uploadScheduler.enqueuedDraftIds)
    }

    @Test
    fun refreshFeed_preservesOwnerNonFeedListings_andObserveMyListingsTriggersFetchMyListings() = runTest {
        authRemote.userId = "owner-1"
        val ownerListings = listOf(
            sampleListingDto("mine-active", "campus-a", ListingType.P2P_SELL, "Active Item", 10_000L, PriceUnit.ITEM)
                .copy(status = ListingStatus.ACTIVE.name),
            sampleListingDto("mine-pending", "campus-a", ListingType.VENDOR_ROOM, "Pending Room", 500_000L, PriceUnit.MONTH)
                .copy(status = ListingStatus.PENDING_REVIEW.name),
            sampleListingDto("mine-rented", "campus-a", ListingType.P2P_RENT, "Rented Camera", 30_000L, PriceUnit.DAY)
                .copy(status = ListingStatus.RENTED_OUT.name),
            sampleListingDto("mine-expired", "campus-a", ListingType.P2P_SELL, "Expired Book", 15_000L, PriceUnit.ITEM)
                .copy(status = ListingStatus.EXPIRED.name),
            sampleListingDto("mine-rejected", "campus-a", ListingType.VENDOR_BIKE, "Rejected Bike", 80_000L, PriceUnit.DAY)
                .copy(status = ListingStatus.REJECTED.name),
        )
        val otherFeedListing = sampleListingDto(
            id = "other-active",
            campusId = "campus-a",
            listingType = ListingType.P2P_SELL,
            title = "Other Active",
            pricePaise = 20_000L,
            priceUnit = PriceUnit.ITEM,
            ownerId = "owner-2",
        )
        listingRemote.listings = ownerListings + otherFeedListing

        // Observing my listings must trigger fetchMyListings(ownerId) and populate all 5 owner rows.
        repository.observeMyListings().test {
            var latest = awaitItem()
            if (latest.isEmpty()) {
                latest = awaitItem()
            }
            assertEquals(1, listingRemote.fetchMyListingsCalls)
            assertEquals(
                setOf("mine-active", "mine-pending", "mine-rented", "mine-expired", "mine-rejected"),
                latest.map { it.id }.toSet(),
            )
            cancelAndIgnoreRemainingEvents()
        }

        // Now run refreshFeed (which fetches only ACTIVE/RESERVED feed rows).
        assertTrue(repository.refreshFeed(FeedFilter(campusId = "campus-a")).isSuccess)

        // All non-feed owner statuses must still be retained in Room!
        val afterRefresh = listingDao.observeByOwner("owner-1").first()
        assertEquals(
            setOf("mine-active", "mine-pending", "mine-rented", "mine-expired", "mine-rejected"),
            afterRefresh.map { it.id }.toSet(),
        )
    }

    private fun sampleListingDto(
        id: String,
        campusId: String,
        listingType: ListingType,
        title: String,
        pricePaise: Long,
        priceUnit: PriceUnit,
        isBoosted: Boolean = false,
        distanceMeters: Int = 250,
        attributes: Map<String, String> = emptyMap(),
        ownerId: String = "owner-1",
    ): ListingDto = ListingDto(
        id = id,
        ownerId = ownerId,
        campusId = campusId,
        listingType = listingType.name,
        category = if (listingType.isVendor) "Rooms" else "Books",
        title = title,
        description = "Sample",
        condition = if (listingType.isP2p) ListingCondition.GOOD.name else null,
        pricePaise = pricePaise,
        priceUnit = priceUnit.name,
        isNegotiable = true,
        meetupOrArea = "Main Gate",
        distanceMeters = distanceMeters,
        attributes = attributes.mapValues { JsonPrimitive(it.value) },
        status = ListingStatus.ACTIVE.name,
        isBoosted = isBoosted,
        createdAt = "2026-11-28T10:00:00Z",
        updatedAt = "2026-11-28T10:00:00Z",
        listingImages = listOf(
            ListingImageDto(
                id = "img-$id",
                listingId = id,
                storagePath = "https://cdn.example.com/$id.webp",
                sortOrder = 0,
            ),
        ),
        owner = ProfileDto(
            id = ownerId,
            campusId = campusId,
            role = if (listingType.isVendor) UserRole.VENDOR.name else UserRole.STUDENT.name,
            fullName = "Owner One",
            businessName = if (listingType.isVendor) "Host Homes" else null,
            studyYear = if (listingType.isP2p) 3 else null,
            department = if (listingType.isP2p) "CSE" else null,
        ),
        campus = CampusDto(
            id = campusId,
            name = "Campus $campusId",
            city = "City",
            state = "State",
            allowedDomains = listOf("campus.edu"),
        ),
    )

    private class FakeAuthRemoteDataSource : AuthRemoteDataSource {
        var userId: String? = null
        var profile: ProfileDto? = null
        private val sessionState = MutableStateFlow<RemoteSessionState>(RemoteSessionState.Unauthenticated)

        override fun observeSessionState(): Flow<RemoteSessionState> = sessionState
        override fun currentUserId(): String? = userId
        override fun currentUserEmail(): String? = "user@campus.edu"
        override suspend fun sendEmailOtp(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> = Result.success(Unit)
        override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = Result.success(Unit)
        override suspend fun getActiveCampuses(): Result<List<CampusDto>> = Result.success(emptyList())
        override suspend fun fetchProfile(userId: String): Result<ProfileDto?> = Result.success(profile)
        override suspend fun upsertProfile(dto: ProfileUpsertDto): Result<ProfileDto> =
            Result.failure(UnsupportedOperationException())
        override suspend fun signOut(): Result<Unit> = Result.success(Unit)
    }

    private class FakeListingRemoteDataSource : ListingRemoteDataSource {
        var listings: List<ListingDto> = emptyList()
        var bookmarks: MutableSet<Pair<String, String>> = mutableSetOf()
        var fetchMyListingsCalls: Int = 0

        override suspend fun fetchCampusListings(campusId: String): Result<List<ListingDto>> =
            Result.success(
                listings.filter {
                    it.campusId == campusId &&
                        (it.status == ListingStatus.ACTIVE.name || it.status == ListingStatus.RESERVED.name)
                },
            )

        override suspend fun fetchMyListings(ownerId: String): Result<List<ListingDto>> {
            fetchMyListingsCalls += 1
            return Result.success(listings.filter { it.ownerId == ownerId })
        }

        override suspend fun fetchUserBookmarks(userId: String): Result<List<BookmarkDto>> =
            Result.success(
                bookmarks.filter { it.first == userId }.map { BookmarkDto(userId = it.first, listingId = it.second) },
            )

        override suspend fun fetchListingDetail(listingId: String): Result<ListingDto?> =
            Result.success(listings.firstOrNull { it.id == listingId })

        override suspend fun addBookmark(userId: String, listingId: String): Result<Unit> {
            bookmarks.add(userId to listingId)
            return Result.success(Unit)
        }

        override suspend fun removeBookmark(userId: String, listingId: String): Result<Unit> {
            bookmarks.remove(userId to listingId)
            return Result.success(Unit)
        }

        override suspend fun insertListing(dto: ListingInsertDto): Result<ListingDto> =
            Result.failure(UnsupportedOperationException())

        override suspend fun insertListingImages(images: List<ListingImageInsertDto>): Result<Unit> =
            Result.success(Unit)

        override suspend fun updateListing(listingId: String, dto: ListingUpdateDto): Result<ListingDto> =
            Result.failure(UnsupportedOperationException())

        override suspend fun deleteListing(listingId: String): Result<Unit> = Result.success(Unit)
        override suspend fun relistListing(listingId: String): Result<Unit> = Result.success(Unit)
        override suspend fun reportListing(dto: ReportInsertDto): Result<Unit> = Result.success(Unit)
        override suspend fun uploadListingImage(storagePath: String, bytes: ByteArray): Result<String> =
            Result.success(storagePath)

        override fun resolveListingImageUrl(storagePath: String): String = storagePath
    }

    private class FakeListingUploadScheduler : ListingUploadScheduler {
        val enqueuedDraftIds = mutableListOf<String>()
        override fun enqueueUpload(localDraftId: String) {
            enqueuedDraftIds.add(localDraftId)
        }
    }
}
