package com.campus.exo.feature.listing

import app.cash.turbine.test
import com.campus.exo.core.domain.model.AppConfig
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.DraftListing
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.model.FeedFilter
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingDetail
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.OnboardingInput
import com.campus.exo.core.domain.model.PaymentReviewStatus
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.ReportReason
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.model.VendorAdPayment
import com.campus.exo.core.domain.model.VendorType
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ListingRepository
import com.campus.exo.core.domain.repository.PaymentRepository
import com.campus.exo.feature.listing.create.CreateListingEffect
import com.campus.exo.feature.listing.create.CreateListingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class CreateListingViewModelTest {

    @get:Rule
    val mainDispatcherRule = ListingMainDispatcherRule()

    private lateinit var authRepository: FakeAuthRepo
    private lateinit var listingRepository: FakeListingRepo
    private lateinit var paymentRepository: FakePaymentRepo

    @Before
    fun setUp() {
        authRepository = FakeAuthRepo()
        listingRepository = FakeListingRepo()
        paymentRepository = FakePaymentRepo()
    }

    @Test
    fun studentListing_blocksInvalidAttributesAndPublishesValidP2pImmediately() = runTest {
        authRepository.setProfile(
            Profile(
                id = "student-1",
                campusId = "campus-vit",
                role = UserRole.STUDENT,
                fullName = "Ratul Sen",
            ),
        )
        val vm = CreateListingViewModel(listingRepository, authRepository, paymentRepository)
        advanceUntilIdle()

        vm.onTitleChanged("Ca") // too short (< 3)
        vm.onPriceChanged("0")
        vm.submitListing()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.fieldErrors.containsKey("title"))
        assertTrue(vm.uiState.value.fieldErrors.containsKey("pricePaise"))
        assertTrue(vm.uiState.value.fieldErrors.containsKey("photos"))
        assertTrue(vm.uiState.value.fieldErrors.containsKey("whatsapp"))
        assertTrue(listingRepository.savedDraftInputs.isEmpty())

        vm.onListingTypeSelected(ListingType.P2P_SELL)
        vm.onCategorySelected("Calculators & Gear")
        vm.onTitleChanged("Casio fx-991EX")
        vm.onPriceChanged("750")
        vm.onMeetupOrAreaChanged("Hostel 4")
        vm.onAttributeChanged("whatsapp", "9876543210")
        vm.onPhotosAdded(listOf("content://photo/1.jpg"))

        vm.effects.test {
            vm.submitListing()
            assertEquals(CreateListingEffect.ListingCreated, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(1, listingRepository.savedDraftInputs.size)
        assertFalse(vm.uiState.value.showPaymentStep)
    }

    @Test
    fun vendorRoom_requiresGenderAndOccupancyAndRoutesToPaymentStepWithAppConfigPricing() = runTest {
        authRepository.setProfile(
            Profile(
                id = "vendor-1",
                campusId = "campus-vit",
                role = UserRole.VENDOR,
                fullName = "Arjun Rao",
                businessName = "Sunview Residency",
                vendorType = VendorType.LANDLORD,
            ),
        )
        paymentRepository.appConfig = AppConfig(
            standard30dPaise = 19_900L,
            boost7dPaise = 9_900L,
            adminUpiVpa = "campus@upi",
        )
        val vm = CreateListingViewModel(listingRepository, authRepository, paymentRepository)
        advanceUntilIdle()

        vm.onListingTypeSelected(ListingType.VENDOR_ROOM)
        vm.onTitleChanged("Sunview Single AC Room")
        vm.onPriceChanged("8500")
        vm.onPriceUnitSelected(PriceUnit.MONTH)
        vm.onMeetupOrAreaChanged("North Gate")
        vm.onDistanceMetersChanged("350")
        vm.onPhotosAdded(listOf("content://room/1.jpg"))

        // Missing gender & occupancy must be blocked by ListingValidator
        vm.submitListing()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.fieldErrors.containsKey("gender"))
        assertTrue(vm.uiState.value.fieldErrors.containsKey("occupancy"))
        assertFalse(vm.uiState.value.showPaymentStep)

        // Supply required room attributes -> submits draft & opens VendorPaymentScreen
        vm.onAttributeChanged("gender", "Boys")
        vm.onAttributeChanged("occupancy", "Single")
        vm.onAttributeChanged("whatsapp", "9876543210")
        vm.submitListing()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.showPaymentStep)
        assertEquals(19_900L, state.totalPaymentPaise)
        assertEquals("campus@upi", state.appConfig.adminUpiVpa)

        vm.onToggleBoost(true)
        assertEquals(29_800L, vm.uiState.value.totalPaymentPaise)

        // Simulate draft upload completing with remote listing ID
        listingRepository.markDraftSynced("draft-1", "remote-room-1")
        advanceUntilIdle()

        vm.onUpiUtrChanged("UTR412398765")
        vm.effects.test {
            vm.submitVendorPayment()
            assertEquals(CreateListingEffect.ListingCreated, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        val submitted = paymentRepository.submittedPayments.single()
        assertEquals("remote-room-1", submitted.listingId)
        assertTrue(submitted.includesBase30d)
        assertTrue(submitted.includesBoost7d)
        assertEquals(29_800L, submitted.amountPaise)
        assertEquals("UTR412398765", submitted.upiUtr)
    }

    @Test
    fun loadUserAndConfig_preservesCategoryAndPriceUnitWhenEditingOrUserChanged() = runTest {
        // Case 1: Editing an existing listing must not overwrite loaded category/priceUnit when auth emits.
        listingRepository.detailById["edit-1"] = ListingDetail(
            id = "edit-1",
            owner = com.campus.exo.core.domain.model.ProfileSummary("student-1", UserRole.STUDENT, "Ratul"),
            campus = Campus("campus-vit", "VIT Vellore", "Vellore", "Tamil Nadu"),
            listingType = ListingType.P2P_RENT,
            category = "Cameras",
            title = "Sony Alpha",
            description = "Clean",
            condition = ListingCondition.GOOD,
            pricePaise = 120_000L,
            priceUnit = PriceUnit.WEEK,
            meetupOrArea = "Main Gate",
            distanceMeters = 200,
        )
        val editVm = CreateListingViewModel(listingRepository, authRepository, paymentRepository)
        editVm.loadForEdit("edit-1")
        advanceUntilIdle()
        authRepository.setProfile(
            Profile(id = "student-1", campusId = "campus-vit", role = UserRole.STUDENT, fullName = "Ratul"),
        )
        advanceUntilIdle()

        assertEquals("edit-1", editVm.uiState.value.editingListingId)
        assertEquals("Cameras", editVm.uiState.value.category)
        assertEquals(PriceUnit.WEEK, editVm.uiState.value.priceUnit)

        // Case 2: User-changed listingType / category / priceUnit must survive auth emission.
        val createAuthRepo = FakeAuthRepo()
        val createVm = CreateListingViewModel(listingRepository, createAuthRepo, paymentRepository)
        createVm.onListingTypeSelected(ListingType.P2P_RENT)
        createVm.onCategorySelected("Cycles")
        createVm.onPriceUnitSelected(PriceUnit.WEEK)
        createAuthRepo.setProfile(
            Profile(id = "student-1", campusId = "campus-vit", role = UserRole.STUDENT, fullName = "Ratul"),
        )
        advanceUntilIdle()

        assertEquals(ListingType.P2P_RENT, createVm.uiState.value.listingType)
        assertEquals("Cycles", createVm.uiState.value.category)
        assertEquals(PriceUnit.WEEK, createVm.uiState.value.priceUnit)
    }

    @Test
    fun vendorRetryDraftUpload_reEnqueuesFailedActiveDraft() = runTest {
        authRepository.setProfile(
            Profile(
                id = "vendor-1",
                campusId = "campus-vit",
                role = UserRole.VENDOR,
                fullName = "Arjun Rao",
                businessName = "Sunview Residency",
                vendorType = VendorType.LANDLORD,
            ),
        )
        val vm = CreateListingViewModel(listingRepository, authRepository, paymentRepository)
        advanceUntilIdle()

        vm.onListingTypeSelected(ListingType.VENDOR_ROOM)
        vm.onTitleChanged("Sunview Single AC Room")
        vm.onPriceChanged("8500")
        vm.onMeetupOrAreaChanged("North Gate")
        vm.onDistanceMetersChanged("350")
        vm.onPhotosAdded(listOf("content://room/1.jpg"))
        vm.onAttributeChanged("gender", "Boys")
        vm.onAttributeChanged("occupancy", "Single")
        vm.onAttributeChanged("whatsapp", "9876543210")
        vm.submitListing()
        advanceUntilIdle()

        listingRepository.markDraftFailed("draft-1", "Network timeout")
        advanceUntilIdle()
        assertEquals(DraftUploadState.FAILED, vm.uiState.value.draftUploadState)

        vm.retryDraftUpload()
        advanceUntilIdle()

        assertEquals(listOf("draft-1"), listingRepository.retriedDraftIds)
        assertEquals(DraftUploadState.PENDING_UPLOAD, vm.uiState.value.draftUploadState)
        assertEquals(null, vm.uiState.value.errorMessage)
    }

    private class FakeAuthRepo : AuthRepository {
        private val authFlow = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
        fun setProfile(profile: Profile) {
            authFlow.value = AuthState.Authenticated(profile)
        }
        override fun observeAuthState(): Flow<AuthState> = authFlow
        override suspend fun currentUserId(): String? = (authFlow.value as? AuthState.Authenticated)?.profile?.id
        override suspend fun currentProfile(): Profile? = (authFlow.value as? AuthState.Authenticated)?.profile
        override suspend fun sendEmailOtp(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> = Result.success(Unit)
        override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = Result.success(Unit)
        override suspend fun getActiveCampuses(): Result<List<Campus>> = Result.success(
            listOf(Campus("campus-vit", "VIT Vellore", "Vellore", "Tamil Nadu")),
        )
        override suspend fun completeOnboarding(input: OnboardingInput): Result<Profile> = Result.failure(UnsupportedOperationException())
        override suspend fun updateProfile(input: OnboardingInput): Result<Profile> = Result.failure(UnsupportedOperationException())
        override suspend fun getProfile(userId: String): Result<Profile> = Result.failure(UnsupportedOperationException())
        override suspend fun signOut(): Result<Unit> = Result.success(Unit)
    }

    private class FakeListingRepo : ListingRepository {
        val savedDraftInputs = mutableListOf<CreateListingInput>()
        val retriedDraftIds = mutableListOf<String>()
        val detailById = mutableMapOf<String, ListingDetail>()
        private val draftsFlow = MutableStateFlow<List<DraftListing>>(emptyList())

        override fun observeFeed(filter: FeedFilter): Flow<List<ListingSummary>> = MutableStateFlow(emptyList())
        override fun observeSaved(campusId: String?): Flow<List<ListingSummary>> = MutableStateFlow(emptyList())
        override fun observeMyListings(): Flow<List<ListingSummary>> = MutableStateFlow(emptyList())
        override fun observeListingDetail(listingId: String): Flow<ListingDetail?> = MutableStateFlow(null)
        override fun observeDrafts(): Flow<List<DraftListing>> = draftsFlow

        override suspend fun refreshFeed(filter: FeedFilter): Result<Unit> = Result.success(Unit)
        override suspend fun refreshMyListings(): Result<Unit> = Result.success(Unit)
        override suspend fun getListingDetail(listingId: String): Result<ListingDetail> =
            detailById[listingId]?.let { Result.success(it) } ?: Result.failure(NoSuchElementException())
        override suspend fun toggleBookmark(listingId: String): Result<Boolean> = Result.success(true)
        override suspend fun saveDraftAndEnqueueUpload(input: CreateListingInput): Result<String> {
            val localId = "draft-${savedDraftInputs.size + 1}"
            savedDraftInputs += input
            draftsFlow.value = draftsFlow.value + DraftListing(
                localId = localId,
                input = input,
                uploadState = DraftUploadState.PENDING_UPLOAD,
            )
            return Result.success(localId)
        }

        override suspend fun retryDraftUpload(localDraftId: String): Result<Unit> {
            retriedDraftIds += localDraftId
            draftsFlow.value = draftsFlow.value.map { draft ->
                if (draft.localId == localDraftId) {
                    draft.copy(uploadState = DraftUploadState.PENDING_UPLOAD, errorMessage = null)
                } else {
                    draft
                }
            }
            return Result.success(Unit)
        }

        fun markDraftSynced(localId: String, remoteId: String) {
            draftsFlow.value = draftsFlow.value.map { draft ->
                if (draft.localId == localId) {
                    draft.copy(
                        input = draft.input.copy(id = remoteId),
                        uploadState = DraftUploadState.SYNCED,
                    )
                } else {
                    draft
                }
            }
        }

        fun markDraftFailed(localId: String, message: String) {
            draftsFlow.value = draftsFlow.value.map { draft ->
                if (draft.localId == localId) {
                    draft.copy(
                        uploadState = DraftUploadState.FAILED,
                        errorMessage = message,
                    )
                } else {
                    draft
                }
            }
        }

        override suspend fun updateListing(listingId: String, input: CreateListingInput): Result<ListingDetail> =
            Result.failure(UnsupportedOperationException())
        override suspend fun deleteListing(listingId: String): Result<Unit> = Result.success(Unit)
        override suspend fun relistListing(listingId: String): Result<Unit> = Result.success(Unit)
        override suspend fun reportListing(listingId: String, reason: ReportReason, details: String?): Result<Unit> = Result.success(Unit)
    }

    private class FakePaymentRepo : PaymentRepository {
        var appConfig = AppConfig()
        val submittedPayments = mutableListOf<VendorAdPayment>()

        override suspend fun getAppConfig(): Result<AppConfig> = Result.success(appConfig)
        override suspend fun getBuyerHandoffCode(transactionId: String): Result<String> = Result.success("1234")
        override suspend fun confirmOfflineHandoff(transactionId: String, code: String): Result<Unit> = Result.success(Unit)
        override suspend fun initiateEscrow(transactionId: String): Result<Unit> = Result.failure(UnsupportedOperationException())
        override suspend fun submitVendorAdPayment(
            listingId: String,
            includesBase30d: Boolean,
            includesBoost7d: Boolean,
            amountPaise: Long,
            upiUtr: String,
            proofLocalUri: String?,
        ): Result<VendorAdPayment> {
            val record = VendorAdPayment(
                id = "pay-${submittedPayments.size + 1}",
                listingId = listingId,
                vendorId = "vendor-1",
                includesBase30d = includesBase30d,
                includesBoost7d = includesBoost7d,
                amountPaise = amountPaise,
                upiUtr = upiUtr,
                proofStoragePath = proofLocalUri,
                status = PaymentReviewStatus.PENDING,
            )
            submittedPayments += record
            return Result.success(record)
        }
        override suspend fun getVendorPaymentsForListing(listingId: String): Result<List<VendorAdPayment>> = Result.success(emptyList())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ListingMainDispatcherRule(
    private val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
