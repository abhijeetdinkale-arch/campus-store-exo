package com.campus.exo.feature.chat

import com.campus.exo.core.domain.model.AppConfig
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.ChatMessage
import com.campus.exo.core.domain.model.ConversationSummary
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.MsgType
import com.campus.exo.core.domain.model.Offer
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.OnboardingInput
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.ProfileSummary
import com.campus.exo.core.domain.model.Review
import com.campus.exo.core.domain.model.SettlementMode
import com.campus.exo.core.domain.model.TransactionKind
import com.campus.exo.core.domain.model.TransactionRecord
import com.campus.exo.core.domain.model.TransactionStatus
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.model.VendorAdPayment
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ChatRepository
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class ChatThreadViewModelTest {

    @get:Rule
    val mainDispatcherRule = ChatMainDispatcherRule()

    private lateinit var authRepo: FakeChatAuthRepo
    private lateinit var chatRepo: FakeChatRepo
    private lateinit var paymentRepo: FakeChatPaymentRepo

    @Before
    fun setUp() {
        authRepo = FakeChatAuthRepo()
        chatRepo = FakeChatRepo()
        paymentRepo = FakeChatPaymentRepo()
    }

    @Test
    fun sellerAcceptsP2pOffer_transitionsToReserved_andBuyerSeesHandoffCode() = runTest {
        authRepo.setUser("seller-1", UserRole.STUDENT)
        chatRepo.seedP2pConversation()
        val sellerVm = ChatThreadViewModel(chatRepo, paymentRepo, authRepo)
        sellerVm.load("conv-1")
        advanceUntilIdle()

        sellerVm.acceptOffer("offer-1")
        advanceUntilIdle()

        val sellerState = sellerVm.uiState.value
        assertEquals(TransactionStatus.RESERVED, sellerState.transaction?.status)
        assertTrue(sellerState.canSellerConfirmHandoff)
        assertNull(sellerState.buyerHandoffCode)

        // Buyer view fetches buyer-only 4-digit handoff code via RPC
        authRepo.setUser("buyer-1", UserRole.STUDENT)
        val buyerVm = ChatThreadViewModel(chatRepo, paymentRepo, authRepo)
        buyerVm.load("conv-1")
        advanceUntilIdle()

        assertEquals("4829", buyerVm.uiState.value.buyerHandoffCode)
    }

    @Test
    fun wrongOrExpiredHandoffCode_showsErrorWithoutCompleting_validCodeCompletesAndOpensRating() = runTest {
        authRepo.setUser("seller-1", UserRole.STUDENT)
        chatRepo.seedP2pConversation()
        val vm = ChatThreadViewModel(chatRepo, paymentRepo, authRepo)
        vm.load("conv-1")
        advanceUntilIdle()

        vm.acceptOffer("offer-1")
        advanceUntilIdle()

        vm.openHandoffDialog()
        vm.submitHandoffCode("0000")
        advanceUntilIdle()

        assertEquals(TransactionStatus.RESERVED, vm.uiState.value.transaction?.status)
        assertFalse(vm.uiState.value.showRatingDialog)
        assertEquals("Invalid or expired handoff code", vm.uiState.value.handoffError)

        vm.submitHandoffCode("4829")
        advanceUntilIdle()

        assertEquals(TransactionStatus.COMPLETED, vm.uiState.value.transaction?.status)
        assertTrue(vm.uiState.value.showRatingDialog)
        assertTrue(vm.uiState.value.canLeaveReview)
        assertNull(vm.uiState.value.handoffError)
    }

    @Test
    fun vendorConfirmInquiry_completesVendorInquiryWithoutLockingListing_andUnlocksStudentRating() = runTest {
        authRepo.setUser("vendor-1", UserRole.VENDOR)
        chatRepo.seedVendorInquiryConversation()
        val vendorVm = ChatThreadViewModel(chatRepo, paymentRepo, authRepo)
        vendorVm.load("conv-vendor")
        advanceUntilIdle()

        vendorVm.confirmVendorInquiry("inq-1")
        advanceUntilIdle()

        assertEquals(listOf("inq-1"), chatRepo.confirmedVendorInquiries)
        assertEquals(ListingStatus.ACTIVE, chatRepo.conversationsFlow.value.first().listingStatus)
        assertEquals(TransactionKind.VENDOR_INQUIRY, vendorVm.uiState.value.transaction?.transactionKind)
        assertEquals(TransactionStatus.COMPLETED, vendorVm.uiState.value.transaction?.status)
        assertFalse(vendorVm.uiState.value.canLeaveReview)

        // Student views confirmed vendor inquiry -> rating unlocked
        authRepo.setUser("buyer-1", UserRole.STUDENT)
        val studentVm = ChatThreadViewModel(chatRepo, paymentRepo, authRepo)
        studentVm.load("conv-vendor")
        advanceUntilIdle()

        assertEquals(TransactionKind.VENDOR_INQUIRY, studentVm.uiState.value.transaction?.transactionKind)
        assertEquals(TransactionStatus.COMPLETED, studentVm.uiState.value.transaction?.status)
        assertTrue(studentVm.uiState.value.canLeaveReview)
    }

    @Test
    fun twoBuyersOnSameVendorListing_getIsolatedTransactions() = runTest {
        chatRepo.seedTwoBuyerVendorConversations()

        // Vendor confirms buyer-1's inquiry only.
        authRepo.setUser("vendor-1", UserRole.VENDOR)
        val vendorConv1Vm = ChatThreadViewModel(chatRepo, paymentRepo, authRepo)
        vendorConv1Vm.load("conv-vendor-1")
        advanceUntilIdle()
        vendorConv1Vm.confirmVendorInquiry("inq-1")
        advanceUntilIdle()

        assertEquals("buyer-1", vendorConv1Vm.uiState.value.transaction?.buyerId)

        // Vendor opening buyer-2's thread must NOT see buyer-1's transaction.
        val vendorConv2Vm = ChatThreadViewModel(chatRepo, paymentRepo, authRepo)
        vendorConv2Vm.load("conv-vendor-2")
        advanceUntilIdle()
        assertNull(vendorConv2Vm.uiState.value.transaction)

        // Buyer-1 sees their completed transaction and can leave a review.
        authRepo.setUser("buyer-1", UserRole.STUDENT)
        val buyer1Vm = ChatThreadViewModel(chatRepo, paymentRepo, authRepo)
        buyer1Vm.load("conv-vendor-1")
        advanceUntilIdle()
        assertEquals("buyer-1", buyer1Vm.uiState.value.transaction?.buyerId)
        assertTrue(buyer1Vm.uiState.value.canLeaveReview)

        // Buyer-2 on the same VENDOR_ROOM listing must NOT see buyer-1's transaction.
        authRepo.setUser("buyer-2", UserRole.STUDENT)
        val buyer2Vm = ChatThreadViewModel(chatRepo, paymentRepo, authRepo)
        buyer2Vm.load("conv-vendor-2")
        advanceUntilIdle()
        assertNull(buyer2Vm.uiState.value.transaction)
        assertFalse(buyer2Vm.uiState.value.canLeaveReview)
    }

    private class FakeChatAuthRepo : AuthRepository {
        private val authFlow = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
        fun setUser(id: String, role: UserRole) {
            authFlow.value = AuthState.Authenticated(
                Profile(id = id, campusId = "vit", role = role, fullName = "User $id"),
            )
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
        override suspend fun signOut(): Result<Unit> = Result.success(Unit)
    }

    private class FakeChatRepo : ChatRepository {
        val conversationsFlow = MutableStateFlow<List<ConversationSummary>>(emptyList())
        val messagesFlow = MutableStateFlow<List<ChatMessage>>(emptyList())
        val transactions = mutableListOf<TransactionRecord>()
        val confirmedVendorInquiries = mutableListOf<String>()
        val submittedReviews = mutableListOf<Review>()

        fun seedP2pConversation() {
            conversationsFlow.value = listOf(
                ConversationSummary(
                    id = "conv-1",
                    listingId = "listing-p2p",
                    listingTitle = "Casio fx-991EX",
                    listingType = ListingType.P2P_SELL,
                    listingStatus = ListingStatus.ACTIVE,
                    listingPricePaise = 75_000L,
                    buyerId = "buyer-1",
                    sellerId = "seller-1",
                    otherParticipant = ProfileSummary("buyer-1", UserRole.STUDENT, "Ratul"),
                ),
            )
            messagesFlow.value = listOf(
                ChatMessage(
                    id = "m1",
                    conversationId = "conv-1",
                    senderId = "buyer-1",
                    msgType = MsgType.OFFER,
                    body = "Offered ₹700",
                    offerId = "offer-1",
                    offer = Offer(
                        id = "offer-1",
                        listingId = "listing-p2p",
                        conversationId = "conv-1",
                        buyerId = "buyer-1",
                        sellerId = "seller-1",
                        amountPaise = 70_000L,
                        status = OfferStatus.PENDING,
                    ),
                ),
            )
            transactions.clear()
        }

        fun seedVendorInquiryConversation() {
            conversationsFlow.value = listOf(
                ConversationSummary(
                    id = "conv-vendor",
                    listingId = "listing-room",
                    listingTitle = "Sunview Single AC Room",
                    listingType = ListingType.VENDOR_ROOM,
                    listingStatus = ListingStatus.ACTIVE,
                    listingPricePaise = 850_000L,
                    listingPriceUnit = PriceUnit.MONTH,
                    buyerId = "buyer-1",
                    sellerId = "vendor-1",
                    otherParticipant = ProfileSummary("vendor-1", UserRole.VENDOR, "Sunview Residency"),
                ),
            )
            messagesFlow.value = listOf(
                ChatMessage(
                    id = "mv1",
                    conversationId = "conv-vendor",
                    senderId = "buyer-1",
                    msgType = MsgType.BOOKING_INQUIRY,
                    body = "Visit request",
                    offerId = "inq-1",
                    offer = Offer(
                        id = "inq-1",
                        listingId = "listing-room",
                        conversationId = "conv-vendor",
                        buyerId = "buyer-1",
                        sellerId = "vendor-1",
                        amountPaise = 850_000L,
                        preferredDate = "Tomorrow 5 PM",
                        status = OfferStatus.PENDING,
                    ),
                ),
            )
            transactions.clear()
        }

        fun seedTwoBuyerVendorConversations() {
            conversationsFlow.value = listOf(
                ConversationSummary(
                    id = "conv-vendor-1",
                    listingId = "listing-room",
                    listingTitle = "Sunview Single AC Room",
                    listingType = ListingType.VENDOR_ROOM,
                    listingStatus = ListingStatus.ACTIVE,
                    listingPricePaise = 850_000L,
                    listingPriceUnit = PriceUnit.MONTH,
                    buyerId = "buyer-1",
                    sellerId = "vendor-1",
                    otherParticipant = ProfileSummary("vendor-1", UserRole.VENDOR, "Sunview Residency"),
                ),
                ConversationSummary(
                    id = "conv-vendor-2",
                    listingId = "listing-room",
                    listingTitle = "Sunview Single AC Room",
                    listingType = ListingType.VENDOR_ROOM,
                    listingStatus = ListingStatus.ACTIVE,
                    listingPricePaise = 850_000L,
                    listingPriceUnit = PriceUnit.MONTH,
                    buyerId = "buyer-2",
                    sellerId = "vendor-1",
                    otherParticipant = ProfileSummary("vendor-1", UserRole.VENDOR, "Sunview Residency"),
                ),
            )
            messagesFlow.value = listOf(
                ChatMessage(
                    id = "mv1",
                    conversationId = "conv-vendor-1",
                    senderId = "buyer-1",
                    msgType = MsgType.BOOKING_INQUIRY,
                    body = "Visit request 1",
                    offerId = "inq-1",
                    offer = Offer(
                        id = "inq-1",
                        listingId = "listing-room",
                        conversationId = "conv-vendor-1",
                        buyerId = "buyer-1",
                        sellerId = "vendor-1",
                        amountPaise = 850_000L,
                        preferredDate = "Tomorrow 5 PM",
                        status = OfferStatus.PENDING,
                    ),
                ),
                ChatMessage(
                    id = "mv2",
                    conversationId = "conv-vendor-2",
                    senderId = "buyer-2",
                    msgType = MsgType.BOOKING_INQUIRY,
                    body = "Visit request 2",
                    offerId = "inq-2",
                    offer = Offer(
                        id = "inq-2",
                        listingId = "listing-room",
                        conversationId = "conv-vendor-2",
                        buyerId = "buyer-2",
                        sellerId = "vendor-1",
                        amountPaise = 850_000L,
                        preferredDate = "Friday 3 PM",
                        status = OfferStatus.PENDING,
                    ),
                ),
            )
            transactions.clear()
        }

        override fun observeConversations(): Flow<List<ConversationSummary>> = conversationsFlow
        override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = messagesFlow
        override suspend fun getOrCreateConversation(listingId: String, sellerId: String): Result<String> = Result.success("conv-1")
        override suspend fun sendTextMessage(conversationId: String, body: String): Result<ChatMessage> =
            Result.success(ChatMessage("m-new", conversationId, "buyer-1", MsgType.TEXT, body))
        override suspend fun sendOffer(
            conversationId: String,
            listingId: String,
            sellerId: String,
            amountPaise: Long,
            rentalDays: Int?,
            paymentPreference: SettlementMode,
        ): Result<Offer> = Result.failure(UnsupportedOperationException())
        override suspend fun sendBookingInquiry(
            conversationId: String,
            listingId: String,
            sellerId: String,
            amountPaise: Long,
            preferredDate: String?,
            durationNote: String?,
            guestsOrUnit: String?,
        ): Result<Offer> = Result.failure(UnsupportedOperationException())
        override suspend fun respondToOffer(offerId: String, status: OfferStatus): Result<Unit> = Result.success(Unit)
        override suspend fun acceptOffer(offerId: String): Result<String> {
            val tx = TransactionRecord(
                id = "tx-1",
                listingId = "listing-p2p",
                offerId = offerId,
                buyerId = "buyer-1",
                sellerId = "seller-1",
                transactionKind = TransactionKind.P2P_DEAL,
                amountPaise = 70_000L,
                status = TransactionStatus.RESERVED,
                reservedUntil = System.currentTimeMillis() + 86_400_000L,
            )
            transactions += tx
            messagesFlow.value = messagesFlow.value.map { msg ->
                if (msg.offerId == offerId && msg.offer != null) {
                    msg.copy(offer = msg.offer!!.copy(status = OfferStatus.ACCEPTED))
                } else msg
            }
            return Result.success(tx.id)
        }
        override suspend fun confirmVendorInquiry(offerId: String): Result<String> {
            confirmedVendorInquiries += offerId
            val offerBuyerId = messagesFlow.value.firstOrNull { it.offerId == offerId }?.offer?.buyerId ?: "buyer-1"
            val tx = TransactionRecord(
                id = "tx-v-${transactions.size + 1}",
                listingId = "listing-room",
                offerId = offerId,
                buyerId = offerBuyerId,
                sellerId = "vendor-1",
                transactionKind = TransactionKind.VENDOR_INQUIRY,
                amountPaise = 850_000L,
                status = TransactionStatus.COMPLETED,
            )
            transactions += tx
            return Result.success(tx.id)
        }
        override suspend fun getTransactionForListing(listingId: String, buyerId: String?): Result<TransactionRecord?> =
            Result.success(
                transactions.lastOrNull {
                    it.listingId == listingId && (buyerId == null || it.buyerId == buyerId)
                },
            )
        override suspend fun submitReview(transactionId: String, revieweeId: String, stars: Int, comment: String?): Result<Review> {
            val review = Review("rev-1", transactionId, "buyer-1", revieweeId, stars, comment)
            submittedReviews += review
            return Result.success(review)
        }
    }

    private inner class FakeChatPaymentRepo : PaymentRepository {
        override suspend fun getAppConfig(): Result<AppConfig> = Result.success(AppConfig())
        override suspend fun getBuyerHandoffCode(transactionId: String): Result<String> = Result.success("4829")
        override suspend fun confirmOfflineHandoff(transactionId: String, code: String): Result<Unit> {
            return if (code == "4829") {
                val idx = chatRepo.transactions.indexOfFirst { it.id == transactionId }
                if (idx >= 0) {
                    chatRepo.transactions[idx] = chatRepo.transactions[idx].copy(status = TransactionStatus.COMPLETED)
                }
                Result.success(Unit)
            } else {
                Result.failure(IllegalArgumentException("Invalid or expired handoff code"))
            }
        }
        override suspend fun initiateEscrow(transactionId: String): Result<Unit> = Result.failure(UnsupportedOperationException())
        override suspend fun submitVendorAdPayment(
            listingId: String,
            includesBase30d: Boolean,
            includesBoost7d: Boolean,
            amountPaise: Long,
            upiUtr: String,
            proofLocalUri: String?,
        ): Result<VendorAdPayment> = Result.failure(UnsupportedOperationException())
        override suspend fun getVendorPaymentsForListing(listingId: String): Result<List<VendorAdPayment>> = Result.success(emptyList())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatMainDispatcherRule(
    private val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
