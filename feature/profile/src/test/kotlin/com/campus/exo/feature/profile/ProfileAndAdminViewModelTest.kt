package com.campus.exo.feature.profile

import com.campus.exo.core.domain.model.AppConfig
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.DraftListing
import com.campus.exo.core.domain.model.FeedFilter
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
import com.campus.exo.core.domain.repository.AdminRepository
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ListingRepository
import com.campus.exo.core.domain.repository.PaymentRepository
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
class ProfileAndAdminViewModelTest {

    @get:Rule
    val mainDispatcherRule = ProfileMainDispatcherRule()

    private lateinit var authRepo: FakeProfileAuthRepo
    private lateinit var listingRepo: FakeProfileListingRepo
    private lateinit var paymentRepo: FakeProfilePaymentRepo
    private lateinit var adminRepo: FakeAdminRepo

    @Before
    fun setUp() {
        authRepo = FakeProfileAuthRepo()
        listingRepo = FakeProfileListingRepo()
        paymentRepo = FakeProfilePaymentRepo()
        adminRepo = FakeAdminRepo()
    }

    @Test
    fun studentAndVendorMyListings_supportsRelistOnRentedOutP2pAndBoostOnActiveVendor() = runTest {
        authRepo.setProfile(Profile(id = "u1", campusId = "vit", role = UserRole.STUDENT, fullName = "Ratul"))
        listingRepo.myListingsFlow.value = listOf(
            ListingSummary(
                id = "rent-1",
                ownerId = "u1",
                campusId = "vit",
                listingType = ListingType.P2P_RENT,
                category = "Calculators & Gear",
                title = "Casio fx-991EX",
                pricePaise = 5_000L,
                priceUnit = PriceUnit.DAY,
                meetupOrArea = "Hostel 4",
                status = ListingStatus.RENTED_OUT,
            ),
            ListingSummary(
                id = "sell-1",
                ownerId = "u1",
                campusId = "vit",
                listingType = ListingType.P2P_SELL,
                category = "Books",
                title = "DSA Book",
                pricePaise = 20_000L,
                meetupOrArea = "Library",
                status = ListingStatus.SOLD,
            ),
            ListingSummary(
                id = "room-1",
                ownerId = "u1",
                campusId = "vit",
                listingType = ListingType.VENDOR_ROOM,
                category = "Rooms / PG",
                title = "Sunview Room",
                pricePaise = 850_000L,
                priceUnit = PriceUnit.MONTH,
                meetupOrArea = "North Gate",
                status = ListingStatus.ACTIVE,
            ),
        )

        val vm = ProfileViewModel(authRepo, listingRepo, paymentRepo, adminRepo)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isAdmin)
        vm.relistListing("rent-1")
        advanceUntilIdle()
        assertEquals(listOf("rent-1"), listingRepo.relistedIds)

        vm.submitBoost("room-1", "UTR99887766")
        advanceUntilIdle()
        val boostPayment = paymentRepo.submitted.single()
        assertEquals("room-1", boostPayment.listingId)
        assertFalse(boostPayment.includesBase30d)
        assertTrue(boostPayment.includesBoost7d)
        assertEquals(9_900L, boostPayment.amountPaise)
    }

    @Test
    fun adminRole_exposesAdminQueueAndCallsReviewVendorPayment() = runTest {
        authRepo.setProfile(Profile(id = "admin-1", campusId = "vit", role = UserRole.ADMIN, fullName = "Campus Admin"))
        adminRepo.pendingFlow.value = listOf(
            VendorAdPayment(
                id = "pay-1",
                listingId = "room-1",
                vendorId = "vendor-1",
                includesBase30d = true,
                includesBoost7d = true,
                amountPaise = 29_800L,
                upiUtr = "UTR123456",
                status = PaymentReviewStatus.PENDING,
                listingTitle = "Sunview Single AC",
                vendorName = "Arjun Rao",
            ),
        )

        val vm = ProfileViewModel(authRepo, listingRepo, paymentRepo, adminRepo)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isAdmin)
        assertEquals(1, vm.uiState.value.pendingPayments.size)

        vm.approvePayment("pay-1")
        advanceUntilIdle()
        assertEquals(Triple("pay-1", PaymentReviewStatus.APPROVED, null), adminRepo.decisions.last())

        vm.rejectPayment("pay-1", "UTR mismatch")
        advanceUntilIdle()
        assertEquals(Triple("pay-1", PaymentReviewStatus.REJECTED, "UTR mismatch"), adminRepo.decisions.last())
    }

    private class FakeProfileAuthRepo : AuthRepository {
        val authFlow = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
        fun setProfile(profile: Profile) {
            authFlow.value = AuthState.Authenticated(profile)
        }
        override fun observeAuthState(): Flow<AuthState> = authFlow
        override suspend fun currentUserId(): String? = (authFlow.value as? AuthState.Authenticated)?.profile?.id
        override suspend fun currentProfile(): Profile? = (authFlow.value as? AuthState.Authenticated)?.profile
        override suspend fun sendEmailOtp(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> = Result.success(Unit)
        override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = Result.success(Unit)
        override suspend fun getActiveCampuses(): Result<List<Campus>> = Result.success(emptyList())
        override suspend fun completeOnboarding(input: OnboardingInput): Result<Profile> = Result.failure(UnsupportedOperationException())
        override suspend fun updateProfile(input: OnboardingInput): Result<Profile> = Result.failure(UnsupportedOperationException())
        override suspend fun getProfile(userId: String): Result<Profile> = Result.failure(UnsupportedOperationException())
        override suspend fun signOut(): Result<Unit> {
            authFlow.value = AuthState.Unauthenticated
            return Result.success(Unit)
        }
    }

    private class FakeProfileListingRepo : ListingRepository {
        val myListingsFlow = MutableStateFlow<List<ListingSummary>>(emptyList())
        val relistedIds = mutableListOf<String>()

        override fun observeFeed(filter: FeedFilter): Flow<List<ListingSummary>> = MutableStateFlow(emptyList())
        override fun observeSaved(campusId: String?): Flow<List<ListingSummary>> = MutableStateFlow(emptyList())
        override fun observeMyListings(): Flow<List<ListingSummary>> = myListingsFlow
        override fun observeListingDetail(listingId: String): Flow<ListingDetail?> = MutableStateFlow(null)
        override fun observeDrafts(): Flow<List<DraftListing>> = MutableStateFlow(emptyList())
        override suspend fun refreshFeed(filter: FeedFilter): Result<Unit> = Result.success(Unit)
        override suspend fun refreshMyListings(): Result<Unit> = Result.success(Unit)
        override suspend fun getListingDetail(listingId: String): Result<ListingDetail> = Result.failure(NoSuchElementException())
        override suspend fun toggleBookmark(listingId: String): Result<Boolean> = Result.success(true)
        override suspend fun saveDraftAndEnqueueUpload(input: CreateListingInput): Result<String> = Result.success("d1")
        override suspend fun retryDraftUpload(localDraftId: String): Result<Unit> = Result.success(Unit)
        override suspend fun updateListing(listingId: String, input: CreateListingInput): Result<ListingDetail> = Result.failure(UnsupportedOperationException())
        override suspend fun deleteListing(listingId: String): Result<Unit> = Result.success(Unit)
        override suspend fun relistListing(listingId: String): Result<Unit> {
            relistedIds += listingId
            return Result.success(Unit)
        }
        override suspend fun reportListing(listingId: String, reason: ReportReason, details: String?): Result<Unit> = Result.success(Unit)
    }

    private class FakeProfilePaymentRepo : PaymentRepository {
        val submitted = mutableListOf<VendorAdPayment>()
        override suspend fun getAppConfig(): Result<AppConfig> = Result.success(AppConfig())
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
            val payment = VendorAdPayment(
                id = "pay-${submitted.size + 1}",
                listingId = listingId,
                vendorId = "u1",
                includesBase30d = includesBase30d,
                includesBoost7d = includesBoost7d,
                amountPaise = amountPaise,
                upiUtr = upiUtr,
            )
            submitted += payment
            return Result.success(payment)
        }
        override suspend fun getVendorPaymentsForListing(listingId: String): Result<List<VendorAdPayment>> = Result.success(emptyList())
    }

    private class FakeAdminRepo : AdminRepository {
        val pendingFlow = MutableStateFlow<List<VendorAdPayment>>(emptyList())
        val decisions = mutableListOf<Triple<String, PaymentReviewStatus, String?>>()

        override fun observePendingVendorPayments(): Flow<List<VendorAdPayment>> = pendingFlow
        override suspend fun refreshPendingVendorPayments(): Result<Unit> = Result.success(Unit)
        override suspend fun reviewVendorPayment(
            paymentId: String,
            decision: PaymentReviewStatus,
            reason: String?,
        ): Result<Unit> {
            decisions += Triple(paymentId, decision, reason)
            return Result.success(Unit)
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileMainDispatcherRule(
    private val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
