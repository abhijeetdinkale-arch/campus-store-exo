package com.campus.exo.core.data.repository

import com.campus.exo.core.data.demo.DemoCampusStore
import com.campus.exo.core.database.dao.ChatCacheDao
import com.campus.exo.core.database.dao.ListingDao
import com.campus.exo.core.database.entity.toDomain
import com.campus.exo.core.database.entity.toEntity
import com.campus.exo.core.domain.model.ChatMessage
import com.campus.exo.core.domain.model.ConversationSummary
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.MsgType
import com.campus.exo.core.domain.model.Offer
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.ProfileSummary
import com.campus.exo.core.domain.model.Review
import com.campus.exo.core.domain.model.SettlementMode
import com.campus.exo.core.domain.model.TransactionRecord
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.repository.ChatRepository
import com.campus.exo.core.network.datasource.AuthRemoteDataSource
import com.campus.exo.core.network.datasource.ChatRemoteDataSource
import com.campus.exo.core.network.dto.ConversationDto
import com.campus.exo.core.network.dto.OfferInsertDto
import com.campus.exo.core.network.dto.ReviewInsertDto
import com.campus.exo.core.network.dto.TRANSACTION_SAFE_COLUMN_LIST
import com.campus.exo.core.network.dto.parseSupabaseTimestampMillis
import com.campus.exo.core.network.dto.parseSupabaseTimestampMillisOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val chatCacheDao: ChatCacheDao,
    private val listingDao: ListingDao,
    private val authRemoteDataSource: AuthRemoteDataSource,
    private val chatRemoteDataSource: ChatRemoteDataSource,
    private val demoStore: DemoCampusStore = DemoCampusStore.disabled(),
) : ChatRepository {

    private val hydratedOffers = MutableStateFlow<Map<String, Offer>>(emptyMap())

    override fun observeConversations(): Flow<List<ConversationSummary>> {
        if (demoStore.isDemoActive) {
            return demoStore.conversations
        }
        return flow {
            val userId = authRemoteDataSource.currentUserId()
            if (userId == null) {
                emit(emptyList())
                return@flow
            }
            emitAll(
                chatRemoteDataSource.observeConversationChanges(userId)
                    .onStart { emit(Unit) }
                    .map {
                        chatRemoteDataSource.fetchConversations(userId)
                            .getOrDefault(emptyList())
                            .map { it.toDomainSummary(currentUserId = userId) }
                    },
            )
        }
    }

    override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> {
        if (demoStore.isDemoActive) {
            return demoStore.messagesByConversation.map { it[conversationId].orEmpty() }
        }
        return flow {
        coroutineScope {
            val msgSyncJob = launch {
                chatRemoteDataSource.fetchMessages(conversationId).getOrNull()?.let { remoteMessages ->
                    val offers = remoteMessages.mapNotNull { it.offer?.toDomain() }.associateBy { it.id }
                    if (offers.isNotEmpty()) {
                        hydratedOffers.update { it + offers }
                    }
                    chatCacheDao.upsertMessages(remoteMessages.map { it.toDomain().toEntity() })
                }
                chatRemoteDataSource.observeMessages(conversationId).collect { incoming ->
                    val hydratedOffer = incoming.offer?.toDomain()
                        ?: incoming.offerId?.let { offerId ->
                            hydratedOffers.value[offerId]
                                ?: chatRemoteDataSource.getOfferById(offerId).getOrNull()?.toDomain()
                        }
                    if (hydratedOffer != null) {
                        hydratedOffers.update { existing -> existing + (hydratedOffer.id to hydratedOffer) }
                    }
                    chatCacheDao.upsertMessage(incoming.toDomain().toEntity())
                }
            }
            val offerSyncJob = launch {
                chatRemoteDataSource.observeOffers(conversationId).collect { offerDto ->
                    val offer = offerDto.toDomain()
                    hydratedOffers.update { existing -> existing + (offer.id to offer) }
                }
            }

            try {
                emitAll(
                    combine(
                        chatCacheDao.observeMessages(conversationId),
                        hydratedOffers,
                    ) { entities, offerMap ->
                        entities.map { entity ->
                            val domain = entity.toDomain()
                            val linkedOffer = domain.offerId?.let { offerMap[it] }
                            domain.copy(offer = linkedOffer)
                        }
                    },
                )
            } finally {
                msgSyncJob.cancel()
                offerSyncJob.cancel()
            }
        }
        }
    }

    override suspend fun getOrCreateConversation(listingId: String, sellerId: String): Result<String> {
        if (demoStore.isDemoActive) {
            return Result.success(demoStore.getOrCreateConversation(listingId, sellerId))
        }
        val buyerId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (buyerId == sellerId) {
            return Result.failure(IllegalArgumentException("Cannot start a conversation with yourself"))
        }
        return chatRemoteDataSource.getOrCreateConversation(
            listingId = listingId,
            buyerId = buyerId,
            sellerId = sellerId,
        )
    }

    override suspend fun sendTextMessage(conversationId: String, body: String): Result<ChatMessage> {
        val trimmed = body.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty"))
        }
        if (demoStore.isDemoActive) {
            val msg = ChatMessage(
                id = "demo-msg-${System.currentTimeMillis()}",
                conversationId = conversationId,
                senderId = demoStore.guestProfile.id,
                msgType = MsgType.TEXT,
                body = trimmed,
                createdAt = System.currentTimeMillis(),
            )
            demoStore.appendMessage(conversationId, msg)
            return Result.success(msg)
        }
        val senderId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        return chatRemoteDataSource.sendTextMessage(conversationId, senderId, trimmed).map { dto ->
            dto.toDomain().also { msg ->
                chatCacheDao.upsertMessage(msg.toEntity())
            }
        }
    }

    override suspend fun sendOffer(
        conversationId: String,
        listingId: String,
        sellerId: String,
        amountPaise: Long,
        rentalDays: Int?,
        paymentPreference: SettlementMode,
    ): Result<Offer> {
        if (demoStore.isDemoActive) {
            return Result.success(
                demoStore.addOfferMessage(
                    conversationId = conversationId,
                    listingId = listingId,
                    sellerId = sellerId,
                    amountPaise = amountPaise,
                    msgType = MsgType.OFFER,
                    rentalDays = rentalDays,
                    paymentPreference = paymentPreference,
                ),
            )
        }
        val buyerId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (amountPaise <= 0L) {
            return Result.failure(IllegalArgumentException("Offer amount must be positive"))
        }
        if (buyerId == sellerId) {
            return Result.failure(IllegalArgumentException("Cannot send offer to yourself"))
        }
        val dto = OfferInsertDto(
            listingId = listingId,
            conversationId = conversationId,
            buyerId = buyerId,
            sellerId = sellerId,
            amountPaise = amountPaise,
            rentalDays = rentalDays,
            paymentPreference = paymentPreference.name,
            status = OfferStatus.PENDING.name,
        )
        return chatRemoteDataSource.createOfferAndMessage(
            offer = dto,
            msgType = MsgType.OFFER,
            body = "Sent an offer",
        ).map { created ->
            created.toDomain().also { domain ->
                hydratedOffers.update { it + (domain.id to domain) }
            }
        }
    }

    override suspend fun sendBookingInquiry(
        conversationId: String,
        listingId: String,
        sellerId: String,
        amountPaise: Long,
        preferredDate: String?,
        durationNote: String?,
        guestsOrUnit: String?,
    ): Result<Offer> {
        if (demoStore.isDemoActive) {
            return Result.success(
                demoStore.addOfferMessage(
                    conversationId = conversationId,
                    listingId = listingId,
                    sellerId = sellerId,
                    amountPaise = amountPaise,
                    msgType = MsgType.BOOKING_INQUIRY,
                    preferredDate = preferredDate,
                    durationNote = durationNote,
                    guestsOrUnit = guestsOrUnit,
                ),
            )
        }
        val buyerId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (amountPaise <= 0L) {
            return Result.failure(IllegalArgumentException("Inquiry amount must be positive"))
        }
        if (buyerId == sellerId) {
            return Result.failure(IllegalArgumentException("Cannot send inquiry to yourself"))
        }
        val dto = OfferInsertDto(
            listingId = listingId,
            conversationId = conversationId,
            buyerId = buyerId,
            sellerId = sellerId,
            amountPaise = amountPaise,
            preferredDate = preferredDate?.takeIf { it.isNotBlank() },
            durationNote = durationNote?.takeIf { it.isNotBlank() },
            guestsOrUnit = guestsOrUnit?.takeIf { it.isNotBlank() },
            paymentPreference = SettlementMode.OFFLINE_MEETUP.name,
            status = OfferStatus.PENDING.name,
        )
        return chatRemoteDataSource.createOfferAndMessage(
            offer = dto,
            msgType = MsgType.BOOKING_INQUIRY,
            body = "Sent a booking inquiry",
        ).map { created ->
            created.toDomain().also { domain ->
                hydratedOffers.update { it + (domain.id to domain) }
            }
        }
    }

    override suspend fun respondToOffer(offerId: String, status: OfferStatus): Result<Unit> {
        authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (status != OfferStatus.COUNTERED && status != OfferStatus.DECLINED) {
            return Result.failure(
                IllegalArgumentException("Direct offer responses only allow COUNTERED or DECLINED"),
            )
        }
        return chatRemoteDataSource.respondToOffer(offerId, status).onSuccess {
            hydratedOffers.update { existing ->
                val current = existing[offerId]
                if (current != null) existing + (offerId to current.copy(status = status)) else existing
            }
        }
    }

    override suspend fun acceptOffer(offerId: String): Result<String> {
        val callerId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))

        val offer = chatRemoteDataSource.getOfferById(offerId)
            .getOrElse { return Result.failure(it) }
            ?: return Result.failure(NoSuchElementException("Offer $offerId not found"))

        if (offer.sellerId != callerId) {
            return Result.failure(SecurityException("Only the seller can accept this offer"))
        }
        if (offer.status != OfferStatus.PENDING.name) {
            return Result.failure(IllegalStateException("Offer is not PENDING (status: ${offer.status})"))
        }

        val listing = chatRemoteDataSource.getListingById(offer.listingId)
            .getOrElse { return Result.failure(it) }
            ?: return Result.failure(NoSuchElementException("Listing ${offer.listingId} not found"))

        val listingType = ListingType.entries.firstOrNull { it.name == listing.listingType }
        if (listingType == null || listingType.isVendor) {
            return Result.failure(IllegalStateException("acceptOffer is only supported for P2P listings"))
        }
        if (listing.status != ListingStatus.ACTIVE.name) {
            return Result.failure(IllegalStateException("Listing is not ACTIVE (status: ${listing.status})"))
        }

        return chatRemoteDataSource.acceptOffer(offerId).onSuccess {
            hydratedOffers.update { existing ->
                val domain = offer.toDomain().copy(status = OfferStatus.ACCEPTED)
                existing + (offerId to domain)
            }
            listingDao.getById(listing.id)?.let { cached ->
                listingDao.upsert(cached.copy(status = ListingStatus.RESERVED))
            }
        }
    }

    override suspend fun confirmVendorInquiry(offerId: String): Result<String> {
        val callerId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))

        val offer = chatRemoteDataSource.getOfferById(offerId)
            .getOrElse { return Result.failure(it) }
            ?: return Result.failure(NoSuchElementException("Inquiry $offerId not found"))

        if (offer.sellerId != callerId) {
            return Result.failure(SecurityException("Only the vendor owner can confirm this inquiry"))
        }
        if (offer.status != OfferStatus.PENDING.name) {
            return Result.failure(IllegalStateException("Inquiry is not PENDING (status: ${offer.status})"))
        }

        val listing = chatRemoteDataSource.getListingById(offer.listingId)
            .getOrElse { return Result.failure(it) }
            ?: return Result.failure(NoSuchElementException("Listing ${offer.listingId} not found"))

        val listingType = ListingType.entries.firstOrNull { it.name == listing.listingType }
        if (listingType == null || !listingType.isVendor) {
            return Result.failure(IllegalStateException("confirmVendorInquiry is only supported for VENDOR_* listings"))
        }
        if (listing.status != ListingStatus.ACTIVE.name) {
            return Result.failure(IllegalStateException("Vendor listing must be ACTIVE (status: ${listing.status})"))
        }

        return chatRemoteDataSource.confirmVendorInquiry(offerId).onSuccess {
            hydratedOffers.update { existing ->
                val domain = offer.toDomain().copy(status = OfferStatus.ACCEPTED)
                existing + (offerId to domain)
            }
            // Deliberately do NOT alter listing.status (vendor listings remain ACTIVE across inquiries).
        }
    }

    override suspend fun getTransactionForListing(
        listingId: String,
        buyerId: String?,
    ): Result<TransactionRecord?> {
        if (demoStore.isDemoActive) {
            return Result.success(null)
        }
        authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        return chatRemoteDataSource.getTransactionForListing(
            listingId = listingId,
            buyerId = buyerId,
            columns = TRANSACTION_SAFE_COLUMN_LIST,
        ).map { txDto ->
            val reservedUntil = listingDao.getById(listingId)?.reservedUntilEpochMillis
            txDto?.toDomain(reservedUntil = reservedUntil)
        }
    }

    override suspend fun submitReview(
        transactionId: String,
        revieweeId: String,
        stars: Int,
        comment: String?,
    ): Result<Review> {
        val reviewerId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (stars !in 1..5) {
            return Result.failure(IllegalArgumentException("Rating must be between 1 and 5 stars"))
        }
        if (reviewerId == revieweeId) {
            return Result.failure(IllegalArgumentException("Cannot review yourself"))
        }
        return chatRemoteDataSource.submitReview(
            ReviewInsertDto(
                transactionId = transactionId,
                reviewerId = reviewerId,
                revieweeId = revieweeId,
                stars = stars,
                comment = comment?.trim()?.takeIf { it.isNotBlank() },
            ),
        ).map { it.toDomain() }
    }

    private fun ConversationDto.toDomainSummary(currentUserId: String): ConversationSummary {
        val otherProfile = if (currentUserId == buyerId) {
            seller?.toSummary() ?: ProfileSummary(id = sellerId, role = UserRole.STUDENT, fullName = "")
        } else {
            buyer?.toSummary() ?: ProfileSummary(id = buyerId, role = UserRole.STUDENT, fullName = "")
        }
        val listingType = ListingType.entries.firstOrNull { it.name == listing?.listingType } ?: ListingType.P2P_SELL
        val listingStatus = ListingStatus.entries.firstOrNull { it.name == listing?.status } ?: ListingStatus.ACTIVE
        val priceUnit = PriceUnit.entries.firstOrNull { it.name == listing?.priceUnit } ?: PriceUnit.ITEM
        val thumbnail = listing?.listingImages?.minByOrNull { it.sortOrder }?.storagePath

        return ConversationSummary(
            id = id,
            listingId = listingId,
            listingTitle = listing?.title.orEmpty(),
            listingType = listingType,
            listingStatus = listingStatus,
            listingThumbnailUrl = thumbnail,
            listingPricePaise = listing?.pricePaise ?: 0L,
            listingPriceUnit = priceUnit,
            buyerId = buyerId,
            sellerId = sellerId,
            otherParticipant = otherProfile,
            lastMessageAt = parseSupabaseTimestampMillis(lastMessageAt),
        )
    }
}
