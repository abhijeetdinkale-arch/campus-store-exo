package com.campus.exo.core.data

import android.content.Context
import com.campus.exo.core.common.ImageCompressor
import com.campus.exo.core.data.repository.ChatRepositoryImpl
import com.campus.exo.core.data.repository.InAppEscrowPaymentGateway
import com.campus.exo.core.data.repository.OfflineMeetupPaymentGateway
import com.campus.exo.core.data.repository.PaymentRepositoryImpl
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.MsgType
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.PaymentReviewStatus
import com.campus.exo.core.domain.model.SettlementMode
import com.campus.exo.core.domain.model.TransactionKind
import com.campus.exo.core.domain.model.TransactionStatus
import com.campus.exo.core.network.datasource.AuthRemoteDataSource
import com.campus.exo.core.network.datasource.ChatRemoteDataSource
import com.campus.exo.core.network.datasource.PaymentAndAdminRemoteDataSource
import com.campus.exo.core.network.datasource.RemoteSessionState
import com.campus.exo.core.network.dto.AppConfigRowDto
import com.campus.exo.core.network.dto.CampusDto
import com.campus.exo.core.network.dto.ConversationDto
import com.campus.exo.core.network.dto.ListingDto
import com.campus.exo.core.network.dto.MessageDto
import com.campus.exo.core.network.dto.OfferDto
import com.campus.exo.core.network.dto.OfferInsertDto
import com.campus.exo.core.network.dto.ProfileDto
import com.campus.exo.core.network.dto.ProfileUpsertDto
import com.campus.exo.core.network.dto.ReviewDto
import com.campus.exo.core.network.dto.ReviewInsertDto
import com.campus.exo.core.network.dto.TRANSACTION_SAFE_COLUMN_LIST
import com.campus.exo.core.network.dto.TransactionDto
import com.campus.exo.core.network.dto.VendorAdPaymentDto
import com.campus.exo.core.network.dto.VendorAdPaymentInsertDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import app.cash.turbine.test
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ChatAndPaymentRepositoryTest {

    private lateinit var chatCacheDao: InMemoryChatCacheDao
    private lateinit var listingDao: InMemoryListingDao
    private lateinit var authRemote: FakeAuthRemoteDataSource
    private lateinit var chatRemote: FakeChatRemoteDataSource
    private lateinit var paymentRemote: FakePaymentAndAdminRemoteDataSource
    private lateinit var chatRepository: ChatRepositoryImpl
    private lateinit var paymentRepository: PaymentRepositoryImpl

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        chatCacheDao = InMemoryChatCacheDao()
        listingDao = InMemoryListingDao()
        authRemote = FakeAuthRemoteDataSource()
        chatRemote = FakeChatRemoteDataSource()
        paymentRemote = FakePaymentAndAdminRemoteDataSource()

        chatRepository = ChatRepositoryImpl(
            chatCacheDao = chatCacheDao,
            listingDao = listingDao,
            authRemoteDataSource = authRemote,
            chatRemoteDataSource = chatRemote,
        )
        paymentRepository = PaymentRepositoryImpl(
            authRemoteDataSource = authRemote,
            paymentRemoteDataSource = paymentRemote,
            imageCompressor = ImageCompressor(context),
            gateways = setOf(
                OfflineMeetupPaymentGateway(paymentRemote),
                InAppEscrowPaymentGateway(),
            ),
        )
    }

    @Test
    fun acceptOffer_failsWhenListingIsNotActiveOrIsVendorListing() = runTest {
        authRemote.userId = "seller-1"

        // Case 1: Listing is RESERVED (not ACTIVE).
        chatRemote.listings["l-reserved"] = listingDto("l-reserved", ListingType.P2P_SELL, ListingStatus.RESERVED)
        chatRemote.offers["offer-reserved"] = offerDto("offer-reserved", "l-reserved", sellerId = "seller-1")
        val reservedResult = chatRepository.acceptOffer("offer-reserved")
        assertTrue("acceptOffer must fail when listing is not ACTIVE", reservedResult.isFailure)

        // Case 2: Listing is VENDOR_ROOM (not P2P).
        chatRemote.listings["l-vendor"] = listingDto("l-vendor", ListingType.VENDOR_ROOM, ListingStatus.ACTIVE)
        chatRemote.offers["offer-vendor"] = offerDto("offer-vendor", "l-vendor", sellerId = "seller-1")
        val vendorResult = chatRepository.acceptOffer("offer-vendor")
        assertTrue("acceptOffer must fail for VENDOR_* listings", vendorResult.isFailure)
    }

    @Test
    fun acceptOffer_succeedsForActiveP2pListingAndCreatesReservedDeal() = runTest {
        authRemote.userId = "seller-1"
        chatRemote.listings["l-p2p"] = listingDto("l-p2p", ListingType.P2P_SELL, ListingStatus.ACTIVE)
        chatRemote.offers["offer-1"] = offerDto("offer-1", "l-p2p", buyerId = "buyer-1", sellerId = "seller-1")
        chatRemote.offers["offer-2"] = offerDto("offer-2", "l-p2p", buyerId = "buyer-2", sellerId = "seller-1")

        val txResult = chatRepository.acceptOffer("offer-1")
        assertTrue(txResult.isSuccess)
        val txId = txResult.getOrThrow()

        assertEquals(ListingStatus.RESERVED.name, chatRemote.listings["l-p2p"]?.status)
        assertEquals(OfferStatus.ACCEPTED.name, chatRemote.offers["offer-1"]?.status)
        assertEquals(OfferStatus.DECLINED.name, chatRemote.offers["offer-2"]?.status)

        val tx = chatRemote.transactions[txId]
        assertNotNull(tx)
        assertEquals(TransactionKind.P2P_DEAL.name, tx?.transactionKind)
        assertEquals(TransactionStatus.RESERVED.name, tx?.status)
    }

    @Test
    fun confirmVendorInquiry_createsVendorInquiryTransactionWithoutAlteringListingStatus() = runTest {
        authRemote.userId = "vendor-1"
        chatRemote.listings["l-room"] = listingDto(
            id = "l-room",
            type = ListingType.VENDOR_ROOM,
            status = ListingStatus.ACTIVE,
            ownerId = "vendor-1",
        )
        chatRemote.offers["inq-1"] = offerDto("inq-1", "l-room", buyerId = "student-1", sellerId = "vendor-1")
        chatRemote.offers["inq-2"] = offerDto("inq-2", "l-room", buyerId = "student-2", sellerId = "vendor-1")

        val result1 = chatRepository.confirmVendorInquiry("inq-1")
        assertTrue(result1.isSuccess)
        val tx1 = chatRemote.transactions[result1.getOrThrow()]
        assertNotNull(tx1)
        assertEquals(TransactionKind.VENDOR_INQUIRY.name, tx1?.transactionKind)
        assertEquals(TransactionStatus.COMPLETED.name, tx1?.status)
        assertEquals(0L, tx1?.platformFeePaise)

        // Listing must remain ACTIVE and second inquiry untouched/confirmable.
        assertEquals(ListingStatus.ACTIVE.name, chatRemote.listings["l-room"]?.status)
        assertEquals(OfferStatus.PENDING.name, chatRemote.offers["inq-2"]?.status)

        val result2 = chatRepository.confirmVendorInquiry("inq-2")
        assertTrue(result2.isSuccess)
        assertEquals(ListingStatus.ACTIVE.name, chatRemote.listings["l-room"]?.status)
    }

    @Test
    fun getTransactionForListing_queriesExplicitNonSecretColumns_neverSelectAll() = runTest {
        authRemote.userId = "buyer-1"
        chatRemote.transactions["tx-1"] = TransactionDto(
            id = "tx-1",
            listingId = "l-1",
            offerId = "offer-1",
            buyerId = "buyer-1",
            sellerId = "seller-1",
            transactionKind = TransactionKind.P2P_DEAL.name,
            amountPaise = 50_000L,
            platformFeePaise = 0L,
            settlementMode = SettlementMode.OFFLINE_MEETUP.name,
            status = TransactionStatus.RESERVED.name,
            createdAt = "2026-11-28T10:00:00Z",
            updatedAt = "2026-11-28T10:00:00Z",
        )

        val result = chatRepository.getTransactionForListing("l-1", buyerId = "buyer-1")
        assertTrue(result.isSuccess)
        assertEquals("tx-1", result.getOrThrow()?.id)
        assertFalse(
            "Transactions query must never request handoff_code",
            chatRemote.lastRequestedTransactionColumns.contains("handoff_code"),
        )
        assertEquals(TRANSACTION_SAFE_COLUMN_LIST, chatRemote.lastRequestedTransactionColumns)

        // Two buyers on the same listing must resolve isolated transactions.
        chatRemote.transactions["tx-2"] = TransactionDto(
            id = "tx-2",
            listingId = "l-1",
            offerId = "offer-2",
            buyerId = "buyer-2",
            sellerId = "seller-1",
            transactionKind = TransactionKind.VENDOR_INQUIRY.name,
            amountPaise = 80_000L,
            platformFeePaise = 0L,
            settlementMode = SettlementMode.OFFLINE_MEETUP.name,
            status = TransactionStatus.COMPLETED.name,
            createdAt = "2026-11-28T10:05:00Z",
            updatedAt = "2026-11-28T10:05:00Z",
        )
        assertEquals("tx-1", chatRepository.getTransactionForListing("l-1", "buyer-1").getOrThrow()?.id)
        assertEquals("tx-2", chatRepository.getTransactionForListing("l-1", "buyer-2").getOrThrow()?.id)
        assertEquals(null, chatRepository.getTransactionForListing("l-1", "buyer-3").getOrThrow())
    }

    @Test
    fun paymentRepository_handlesOfflineMeetupAndStubsEscrowCleanly() = runTest {
        authRemote.userId = "buyer-1"
        paymentRemote.handoffCodes["tx-1"] = "4821"

        val codeResult = paymentRepository.getBuyerHandoffCode("tx-1")
        assertEquals(Result.success("4821"), codeResult)

        // Invalid 3-digit code rejected locally before RPC.
        val invalidCodeResult = paymentRepository.confirmOfflineHandoff("tx-1", "123")
        assertTrue(invalidCodeResult.isFailure)

        // Valid 4-digit code confirms handoff.
        val confirmResult = paymentRepository.confirmOfflineHandoff("tx-1", "4821")
        assertTrue(confirmResult.isSuccess)
        assertEquals("tx-1" to "4821", paymentRemote.confirmedHandoff)

        // IN_APP_ESCROW cleanly stubbed.
        val escrowResult = paymentRepository.initiateEscrow("tx-1")
        assertTrue(escrowResult.isFailure)
        assertTrue(escrowResult.exceptionOrNull() is UnsupportedOperationException)
        assertTrue(escrowResult.exceptionOrNull()?.message?.contains("v1.5") == true)

        // AppConfig parses DB rows.
        val config = paymentRepository.getAppConfig().getOrThrow()
        assertEquals(19_900L, config.standard30dPaise)
        assertEquals(9_900L, config.boost7dPaise)
        assertEquals("campusmarket@upi", config.adminUpiVpa)
    }

    @Test
    fun observeMessages_hydratesOfferOnLiveInsert_andPropagatesOfferStatusUpdates() = runTest {
        authRemote.userId = "seller-1"
        chatRemote.offers["offer-live"] = offerDto(
            id = "offer-live",
            listingId = "l-1",
            buyerId = "buyer-1",
            sellerId = "seller-1",
            status = OfferStatus.PENDING,
        )

        chatRepository.observeMessages("conv-1").test {
            assertEquals(emptyList<String>(), awaitItem().map { it.id })

            // Live Realtime insert on messages table arrives WITHOUT nested offer payload.
            chatRemote.liveMessages.emit(
                MessageDto(
                    id = "msg-live-1",
                    conversationId = "conv-1",
                    senderId = "buyer-1",
                    msgType = MsgType.OFFER.name,
                    body = "Offer ₹500",
                    offerId = "offer-live",
                    createdAt = "2026-11-28T10:05:00Z",
                    offer = null,
                ),
            )

            // Wait until message is emitted with hydrated Offer attached.
            var withOffer = awaitItem()
            if (withOffer.isEmpty() || withOffer.first().offer == null) {
                withOffer = awaitItem()
            }
            assertEquals(1, withOffer.size)
            assertEquals("msg-live-1", withOffer.first().id)
            assertNotNull(withOffer.first().offer)
            assertEquals(OfferStatus.PENDING, withOffer.first().offer?.status)

            // Live Realtime update on offers table changes status to COUNTERED.
            chatRemote.liveOffers.emit(
                chatRemote.offers.getValue("offer-live").copy(status = OfferStatus.COUNTERED.name),
            )

            val updated = awaitItem()
            assertEquals(OfferStatus.COUNTERED, updated.first().offer?.status)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun listingDto(
        id: String,
        type: ListingType,
        status: ListingStatus,
        ownerId: String = "seller-1",
    ): ListingDto = ListingDto(
        id = id,
        ownerId = ownerId,
        campusId = "campus-a",
        listingType = type.name,
        category = "General",
        title = "Title $id",
        pricePaise = 50_000L,
        priceUnit = "ITEM",
        meetupOrArea = "Main Gate",
        status = status.name,
    )

    private fun offerDto(
        id: String,
        listingId: String,
        buyerId: String = "buyer-1",
        sellerId: String = "seller-1",
        status: OfferStatus = OfferStatus.PENDING,
    ): OfferDto = OfferDto(
        id = id,
        listingId = listingId,
        conversationId = "conv-$listingId-$buyerId",
        buyerId = buyerId,
        sellerId = sellerId,
        amountPaise = 50_000L,
        paymentPreference = SettlementMode.OFFLINE_MEETUP.name,
        status = status.name,
    )

    private class FakeAuthRemoteDataSource : AuthRemoteDataSource {
        var userId: String? = null
        override fun observeSessionState(): Flow<RemoteSessionState> = emptyFlow()
        override fun currentUserId(): String? = userId
        override fun currentUserEmail(): String? = "user@campus.edu"
        override suspend fun sendEmailOtp(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> = Result.success(Unit)
        override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = Result.success(Unit)
        override suspend fun getActiveCampuses(): Result<List<CampusDto>> = Result.success(emptyList())
        override suspend fun fetchProfile(userId: String): Result<ProfileDto?> = Result.success(null)
        override suspend fun upsertProfile(dto: ProfileUpsertDto): Result<ProfileDto> =
            Result.failure(UnsupportedOperationException())
        override suspend fun signOut(): Result<Unit> = Result.success(Unit)
    }

    private class FakeChatRemoteDataSource : ChatRemoteDataSource {
        val listings = linkedMapOf<String, ListingDto>()
        val offers = linkedMapOf<String, OfferDto>()
        val transactions = linkedMapOf<String, TransactionDto>()
        val liveMessages = MutableSharedFlow<MessageDto>(extraBufferCapacity = 16)
        val liveOffers = MutableSharedFlow<OfferDto>(extraBufferCapacity = 16)
        var lastRequestedTransactionColumns: List<String> = emptyList()
        private var txCounter = 0

        override suspend fun fetchConversations(userId: String): Result<List<ConversationDto>> =
            Result.success(emptyList())

        override fun observeConversationChanges(userId: String): Flow<Unit> = emptyFlow()
        override fun observeMessages(conversationId: String): Flow<MessageDto> = liveMessages
        override fun observeOffers(conversationId: String): Flow<OfferDto> = liveOffers
        override suspend fun fetchMessages(conversationId: String): Result<List<MessageDto>> =
            Result.success(emptyList())

        override suspend fun getOrCreateConversation(
            listingId: String,
            buyerId: String,
            sellerId: String,
        ): Result<String> = Result.success("conv-$listingId-$buyerId")

        override suspend fun sendTextMessage(
            conversationId: String,
            senderId: String,
            body: String,
        ): Result<MessageDto> = Result.failure(UnsupportedOperationException())

        override suspend fun createOfferAndMessage(
            offer: OfferInsertDto,
            msgType: MsgType,
            body: String,
        ): Result<OfferDto> = Result.failure(UnsupportedOperationException())

        override suspend fun respondToOffer(offerId: String, status: OfferStatus): Result<Unit> =
            Result.success(Unit)

        override suspend fun getOfferById(offerId: String): Result<OfferDto?> =
            Result.success(offers[offerId])

        override suspend fun getListingById(listingId: String): Result<ListingDto?> =
            Result.success(listings[listingId])

        override suspend fun acceptOffer(offerId: String): Result<String> {
            val offer = offers[offerId] ?: return Result.failure(IllegalArgumentException("Offer not found"))
            val listing = listings[offer.listingId] ?: return Result.failure(IllegalArgumentException("Listing not found"))
            val type = ListingType.valueOf(listing.listingType)
            if (type.isVendor) return Result.failure(IllegalStateException("P2P only"))
            if (listing.status != ListingStatus.ACTIVE.name) {
                return Result.failure(IllegalStateException("Listing not ACTIVE"))
            }
            listings[listing.id] = listing.copy(status = ListingStatus.RESERVED.name)
            offers[offerId] = offer.copy(status = OfferStatus.ACCEPTED.name)
            offers.entries
                .filter { it.key != offerId && it.value.listingId == listing.id && it.value.status == OfferStatus.PENDING.name }
                .forEach { offers[it.key] = it.value.copy(status = OfferStatus.DECLINED.name) }
            val txId = "tx-p2p-${++txCounter}"
            transactions[txId] = TransactionDto(
                id = txId,
                listingId = listing.id,
                offerId = offerId,
                buyerId = offer.buyerId,
                sellerId = offer.sellerId,
                transactionKind = TransactionKind.P2P_DEAL.name,
                amountPaise = offer.amountPaise,
                platformFeePaise = 0L,
                settlementMode = offer.paymentPreference,
                status = TransactionStatus.RESERVED.name,
            )
            return Result.success(txId)
        }

        override suspend fun confirmVendorInquiry(offerId: String): Result<String> {
            val offer = offers[offerId] ?: return Result.failure(IllegalArgumentException("Offer not found"))
            val listing = listings[offer.listingId] ?: return Result.failure(IllegalArgumentException("Listing not found"))
            val type = ListingType.valueOf(listing.listingType)
            if (!type.isVendor) return Result.failure(IllegalStateException("Vendor only"))
            if (listing.status != ListingStatus.ACTIVE.name) {
                return Result.failure(IllegalStateException("Listing not ACTIVE"))
            }
            offers[offerId] = offer.copy(status = OfferStatus.ACCEPTED.name)
            val txId = "tx-vendor-${++txCounter}"
            transactions[txId] = TransactionDto(
                id = txId,
                listingId = listing.id,
                offerId = offerId,
                buyerId = offer.buyerId,
                sellerId = offer.sellerId,
                transactionKind = TransactionKind.VENDOR_INQUIRY.name,
                amountPaise = offer.amountPaise,
                platformFeePaise = 0L,
                settlementMode = offer.paymentPreference,
                status = TransactionStatus.COMPLETED.name,
            )
            return Result.success(txId)
        }

        override suspend fun getTransactionForListing(
            listingId: String,
            buyerId: String?,
            columns: List<String>,
        ): Result<TransactionDto?> {
            lastRequestedTransactionColumns = columns
            return Result.success(
                transactions.values.firstOrNull {
                    it.listingId == listingId && (buyerId == null || it.buyerId == buyerId)
                },
            )
        }

        override suspend fun submitReview(dto: ReviewInsertDto): Result<ReviewDto> =
            Result.failure(UnsupportedOperationException())
    }

    private class FakePaymentAndAdminRemoteDataSource : PaymentAndAdminRemoteDataSource {
        val handoffCodes = mutableMapOf<String, String>()
        var confirmedHandoff: Pair<String, String>? = null

        override suspend fun fetchAppConfig(): Result<List<AppConfigRowDto>> = Result.success(
            listOf(
                AppConfigRowDto("standard_30d_paise", JsonPrimitive(19900)),
                AppConfigRowDto("boost_7d_paise", JsonPrimitive(9900)),
                AppConfigRowDto("admin_upi_vpa", JsonPrimitive("campusmarket@upi")),
            ),
        )

        override suspend fun getBuyerHandoffCode(transactionId: String): Result<String> =
            handoffCodes[transactionId]?.let { Result.success(it) }
                ?: Result.failure(IllegalArgumentException("Not found"))

        override suspend fun confirmHandoff(transactionId: String, code: String): Result<Unit> {
            confirmedHandoff = transactionId to code
            return Result.success(Unit)
        }

        override suspend fun uploadPaymentProof(storagePath: String, bytes: ByteArray): Result<String> =
            Result.success(storagePath)

        override suspend fun insertVendorAdPayment(dto: VendorAdPaymentInsertDto): Result<VendorAdPaymentDto> =
            Result.failure(UnsupportedOperationException())

        override suspend fun fetchVendorPaymentsForListing(listingId: String): Result<List<VendorAdPaymentDto>> =
            Result.success(emptyList())

        override suspend fun fetchPendingVendorPayments(): Result<List<VendorAdPaymentDto>> =
            Result.success(emptyList())

        override suspend fun reviewVendorPayment(
            paymentId: String,
            decision: PaymentReviewStatus,
            reason: String?,
        ): Result<Unit> = Result.success(Unit)
    }
}
