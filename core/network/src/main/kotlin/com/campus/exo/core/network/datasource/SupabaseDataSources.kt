package com.campus.exo.core.network.datasource

import com.campus.exo.core.domain.model.MsgType
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.PaymentReviewStatus
import com.campus.exo.core.network.SupabaseProvider
import com.campus.exo.core.network.dto.AppConfigRowDto
import com.campus.exo.core.network.dto.BookmarkDto
import com.campus.exo.core.network.dto.CampusDto
import com.campus.exo.core.network.dto.ConversationDto
import com.campus.exo.core.network.dto.ConversationInsertDto
import com.campus.exo.core.network.dto.ListingDto
import com.campus.exo.core.network.dto.ListingImageInsertDto
import com.campus.exo.core.network.dto.ListingInsertDto
import com.campus.exo.core.network.dto.ListingUpdateDto
import com.campus.exo.core.network.dto.MessageDto
import com.campus.exo.core.network.dto.MessageInsertDto
import com.campus.exo.core.network.dto.OfferDto
import com.campus.exo.core.network.dto.OfferInsertDto
import com.campus.exo.core.network.dto.ProfileDto
import com.campus.exo.core.network.dto.ProfileUpsertDto
import com.campus.exo.core.network.dto.ReportInsertDto
import com.campus.exo.core.network.dto.ReviewDto
import com.campus.exo.core.network.dto.ReviewInsertDto
import com.campus.exo.core.network.dto.TransactionDto
import com.campus.exo.core.network.dto.VendorAdPaymentDto
import com.campus.exo.core.network.dto.VendorAdPaymentInsertDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.providers.builtin.OTP
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.HasRecord
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.decodeRecordOrNull
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

private const val LISTING_SELECT_COLUMNS =
    "*, listing_images(id, listing_id, storage_path, sort_order, created_at), " +
        "owner:profiles(id, campus_id, role, full_name, avatar_url, department, study_year, " +
        "hostel_or_area, business_name, vendor_type, area_landmark, id_verification_status, " +
        "rating_avg, rating_count), " +
        "campus:campuses(id, name, city, state, allowed_domains, is_active)"

private const val CONVERSATION_SELECT_COLUMNS =
    "id, listing_id, buyer_id, seller_id, last_message_at, created_at, " +
        "listing:listings(id, owner_id, campus_id, listing_type, category, title, price_paise, price_unit, meetup_or_area, status, listing_images(id, listing_id, storage_path, sort_order)), " +
        "buyer:profiles!conversations_buyer_id_fkey(id, role, full_name, avatar_url, department, study_year, business_name, vendor_type, id_verification_status, rating_avg, rating_count), " +
        "seller:profiles!conversations_seller_id_fkey(id, role, full_name, avatar_url, department, study_year, business_name, vendor_type, id_verification_status, rating_avg, rating_count)"

private const val MESSAGE_SELECT_COLUMNS =
    "id, conversation_id, sender_id, msg_type, body, offer_id, created_at, offer:offers(*)"

private const val VENDOR_PAYMENT_SELECT_COLUMNS =
    "id, listing_id, vendor_id, includes_base_30d, includes_boost_7d, amount_paise, upi_utr, " +
        "proof_storage_path, status, reviewed_by, rejection_reason, reviewed_at, created_at, " +
        "listing:listings(title), vendor:profiles!vendor_ad_payments_vendor_id_fkey(full_name, business_name)"

private inline fun <T> SupabaseProvider.withClient(block: (SupabaseClient) -> T): Result<T> =
    requireClient().mapCatching(block)

@Singleton
class SupabaseAuthRemoteDataSource @Inject constructor(
    private val supabaseProvider: SupabaseProvider,
) : AuthRemoteDataSource {

    override fun observeSessionState(): Flow<RemoteSessionState> {
        val client = supabaseProvider.clientOrNull
            ?: return flowOf(RemoteSessionState.Unauthenticated)
        return client.auth.sessionStatus.map { status ->
            when (status) {
                is SessionStatus.Authenticated -> {
                    val user = status.session.user ?: client.auth.currentUserOrNull()
                    if (user != null) {
                        RemoteSessionState.Authenticated(userId = user.id, email = user.email)
                    } else {
                        RemoteSessionState.Unauthenticated
                    }
                }
                is SessionStatus.Initializing -> RemoteSessionState.Loading
                is SessionStatus.NotAuthenticated,
                is SessionStatus.RefreshFailure,
                -> RemoteSessionState.Unauthenticated
            }
        }
    }

    override fun currentUserId(): String? =
        supabaseProvider.clientOrNull?.auth?.currentUserOrNull()?.id

    override fun currentUserEmail(): String? =
        supabaseProvider.clientOrNull?.auth?.currentUserOrNull()?.email

    override suspend fun sendEmailOtp(email: String): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.auth.signInWith(OTP) {
                this.email = email.trim()
            }
        }

    override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.auth.verifyEmailOtp(
                type = OtpType.Email.EMAIL,
                email = email.trim(),
                token = otp.trim(),
            )
        }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.auth.signInWith(IDToken) {
                this.idToken = idToken
                this.provider = Google
            }
        }

    override suspend fun getActiveCampuses(): Result<List<CampusDto>> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("campuses")
                .select {
                    filter {
                        eq("is_active", true)
                    }
                    order("name", Order.ASCENDING)
                }
                .decodeList<CampusDto>()
        }

    override suspend fun fetchProfile(userId: String): Result<ProfileDto?> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("profiles")
                .select {
                    filter {
                        eq("id", userId)
                    }
                    limit(1)
                }
                .decodeSingleOrNull<ProfileDto>()
        }

    override suspend fun upsertProfile(dto: ProfileUpsertDto): Result<ProfileDto> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("profiles")
                .upsert(dto) {
                    select()
                }
                .decodeSingle<ProfileDto>()
        }

    override suspend fun signOut(): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.auth.signOut()
        }
}

@Singleton
class SupabaseListingRemoteDataSource @Inject constructor(
    private val supabaseProvider: SupabaseProvider,
) : ListingRemoteDataSource {

    override suspend fun fetchCampusListings(campusId: String): Result<List<ListingDto>> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("listings")
                .select(Columns.raw(LISTING_SELECT_COLUMNS)) {
                    filter {
                        eq("campus_id", campusId)
                        isIn("status", listOf("ACTIVE", "RESERVED"))
                    }
                    order("is_boosted", Order.DESCENDING)
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ListingDto>()
        }

    override suspend fun fetchMyListings(ownerId: String): Result<List<ListingDto>> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("listings")
                .select(Columns.raw(LISTING_SELECT_COLUMNS)) {
                    filter {
                        eq("owner_id", ownerId)
                    }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ListingDto>()
        }

    override suspend fun fetchUserBookmarks(userId: String): Result<List<BookmarkDto>> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("bookmarks")
                .select {
                    filter {
                        eq("user_id", userId)
                    }
                }
                .decodeList<BookmarkDto>()
        }

    override suspend fun fetchListingDetail(listingId: String): Result<ListingDto?> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("listings")
                .select(Columns.raw(LISTING_SELECT_COLUMNS)) {
                    filter {
                        eq("id", listingId)
                    }
                    limit(1)
                }
                .decodeSingleOrNull<ListingDto>()
        }

    override suspend fun addBookmark(userId: String, listingId: String): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("bookmarks")
                .upsert(BookmarkDto(userId = userId, listingId = listingId))
            Unit
        }

    override suspend fun removeBookmark(userId: String, listingId: String): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("bookmarks")
                .delete {
                    filter {
                        eq("user_id", userId)
                        eq("listing_id", listingId)
                    }
                }
            Unit
        }

    override suspend fun insertListing(dto: ListingInsertDto): Result<ListingDto> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("listings")
                .insert(dto) {
                    select(Columns.raw(LISTING_SELECT_COLUMNS))
                }
                .decodeSingle<ListingDto>()
        }

    override suspend fun insertListingImages(images: List<ListingImageInsertDto>): Result<Unit> =
        supabaseProvider.withClient { client ->
            if (images.isNotEmpty()) {
                client.postgrest.from("listing_images").insert(images)
            }
            Unit
        }

    override suspend fun updateListing(listingId: String, dto: ListingUpdateDto): Result<ListingDto> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("listings")
                .update(dto) {
                    filter {
                        eq("id", listingId)
                    }
                    select(Columns.raw(LISTING_SELECT_COLUMNS))
                }
                .decodeSingle<ListingDto>()
        }

    override suspend fun deleteListing(listingId: String): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("listings")
                .delete {
                    filter {
                        eq("id", listingId)
                    }
                }
            Unit
        }

    override suspend fun relistListing(listingId: String): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.postgrest.rpc(
                function = "relist_listing",
                parameters = buildJsonObject {
                    put("p_listing_id", listingId)
                },
            )
            Unit
        }

    override suspend fun reportListing(dto: ReportInsertDto): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("reports").insert(dto)
            Unit
        }

    override suspend fun uploadListingImage(storagePath: String, bytes: ByteArray): Result<String> =
        supabaseProvider.withClient { client ->
            client.storage.from(SupabaseProvider.BUCKET_LISTING_IMAGES).upload(
                path = storagePath,
                data = bytes,
            ) {
                upsert = true
            }
            storagePath
        }

    override fun resolveListingImageUrl(storagePath: String): String =
        supabaseProvider.publicStorageUrl(SupabaseProvider.BUCKET_LISTING_IMAGES, storagePath)
}

@Singleton
class SupabaseChatRemoteDataSource @Inject constructor(
    private val supabaseProvider: SupabaseProvider,
    private val json: Json,
) : ChatRemoteDataSource {

    override suspend fun fetchConversations(userId: String): Result<List<ConversationDto>> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("conversations")
                .select(Columns.raw(CONVERSATION_SELECT_COLUMNS)) {
                    filter {
                        or {
                            eq("buyer_id", userId)
                            eq("seller_id", userId)
                        }
                    }
                    order("last_message_at", Order.DESCENDING)
                }
                .decodeList<ConversationDto>()
        }

    override fun observeConversationChanges(userId: String): Flow<Unit> {
        val client = supabaseProvider.clientOrNull ?: return emptyFlow()
        return callbackFlow {
            val channel = client.realtime.channel("inbox_$userId")
            val msgFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "messages"
            }
            val convFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "conversations"
            }
            val offerFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "offers"
            }
            val collectorJob = launch {
                merge(msgFlow, convFlow, offerFlow).collect {
                    trySend(Unit)
                }
            }
            runCatching { channel.subscribe() }
            awaitClose {
                collectorJob.cancel()
                launch { runCatching { client.realtime.removeChannel(channel) } }
            }
        }
    }

    override fun observeMessages(conversationId: String): Flow<MessageDto> {
        val client = supabaseProvider.clientOrNull ?: return emptyFlow()
        return callbackFlow {
            val channel = client.realtime.channel("chat_$conversationId")
            val inserts = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
                table = "messages"
                filter("conversation_id", FilterOperator.EQ, conversationId)
            }
            val collectorJob = launch {
                inserts.collect { action ->
                    runCatching { action.decodeRecord<MessageDto>() }
                        .getOrNull()
                        ?.let { trySend(it) }
                }
            }
            runCatching { channel.subscribe() }
            awaitClose {
                collectorJob.cancel()
                launch { runCatching { client.realtime.removeChannel(channel) } }
            }
        }
    }

    override fun observeOffers(conversationId: String): Flow<OfferDto> {
        val client = supabaseProvider.clientOrNull ?: return emptyFlow()
        return callbackFlow {
            val channel = client.realtime.channel("offers_$conversationId")
            val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "offers"
                filter("conversation_id", FilterOperator.EQ, conversationId)
            }
            val collectorJob = launch {
                changes.collect { action ->
                    val record = (action as? HasRecord)?.let {
                        runCatching { it.decodeRecordOrNull<OfferDto>() }.getOrNull()
                    }
                    if (record != null) {
                        trySend(record)
                    }
                }
            }
            runCatching { channel.subscribe() }
            awaitClose {
                collectorJob.cancel()
                launch { runCatching { client.realtime.removeChannel(channel) } }
            }
        }
    }

    override suspend fun fetchMessages(conversationId: String): Result<List<MessageDto>> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("messages")
                .select(Columns.raw(MESSAGE_SELECT_COLUMNS)) {
                    filter {
                        eq("conversation_id", conversationId)
                    }
                    order("created_at", Order.ASCENDING)
                }
                .decodeList<MessageDto>()
        }

    override suspend fun getOrCreateConversation(
        listingId: String,
        buyerId: String,
        sellerId: String,
    ): Result<String> = supabaseProvider.withClient { client ->
        val existing = client.postgrest.from("conversations")
            .select(Columns.list("id")) {
                filter {
                    eq("listing_id", listingId)
                    eq("buyer_id", buyerId)
                }
                limit(1)
            }
            .decodeSingleOrNull<IdOnlyDto>()
        if (existing != null) {
            return@withClient existing.id
        }
        client.postgrest.from("conversations")
            .insert(
                ConversationInsertDto(
                    listingId = listingId,
                    buyerId = buyerId,
                    sellerId = sellerId,
                ),
            ) {
                select(Columns.list("id"))
            }
            .decodeSingle<IdOnlyDto>()
            .id
    }

    override suspend fun sendTextMessage(
        conversationId: String,
        senderId: String,
        body: String,
    ): Result<MessageDto> = supabaseProvider.withClient { client ->
        client.postgrest.from("messages")
            .insert(
                MessageInsertDto(
                    conversationId = conversationId,
                    senderId = senderId,
                    msgType = MsgType.TEXT.name,
                    body = body,
                ),
            ) {
                select(Columns.raw(MESSAGE_SELECT_COLUMNS))
            }
            .decodeSingle<MessageDto>()
    }

    override suspend fun createOfferAndMessage(
        offer: OfferInsertDto,
        msgType: MsgType,
        body: String,
    ): Result<OfferDto> = supabaseProvider.withClient { client ->
        val createdOffer = client.postgrest.from("offers")
            .insert(offer) {
                select()
            }
            .decodeSingle<OfferDto>()

        client.postgrest.from("messages")
            .insert(
                MessageInsertDto(
                    conversationId = offer.conversationId,
                    senderId = offer.buyerId,
                    msgType = msgType.name,
                    body = body,
                    offerId = createdOffer.id,
                ),
            )
        createdOffer
    }

    override suspend fun respondToOffer(offerId: String, status: OfferStatus): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("offers")
                .update({
                    set("status", status.name)
                }) {
                    filter {
                        eq("id", offerId)
                    }
                }
            Unit
        }

    override suspend fun getOfferById(offerId: String): Result<OfferDto?> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("offers")
                .select {
                    filter {
                        eq("id", offerId)
                    }
                    limit(1)
                }
                .decodeSingleOrNull<OfferDto>()
        }

    override suspend fun getListingById(listingId: String): Result<ListingDto?> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("listings")
                .select(Columns.raw(LISTING_SELECT_COLUMNS)) {
                    filter {
                        eq("id", listingId)
                    }
                    limit(1)
                }
                .decodeSingleOrNull<ListingDto>()
        }

    override suspend fun acceptOffer(offerId: String): Result<String> =
        supabaseProvider.withClient { client ->
            val result = client.postgrest.rpc(
                function = "accept_offer",
                parameters = buildJsonObject {
                    put("p_offer_id", offerId)
                },
            )
            decodeScalarString(result.data, json)
        }

    override suspend fun confirmVendorInquiry(offerId: String): Result<String> =
        supabaseProvider.withClient { client ->
            val result = client.postgrest.rpc(
                function = "confirm_vendor_inquiry",
                parameters = buildJsonObject {
                    put("p_offer_id", offerId)
                },
            )
            decodeScalarString(result.data, json)
        }

    override suspend fun getTransactionForListing(
        listingId: String,
        buyerId: String?,
        columns: List<String>,
    ): Result<TransactionDto?> = supabaseProvider.withClient { client ->
        client.postgrest.from("transactions")
            .select(Columns.list(columns)) {
                filter {
                    eq("listing_id", listingId)
                    if (!buyerId.isNullOrBlank()) {
                        eq("buyer_id", buyerId)
                    }
                }
                order("created_at", Order.DESCENDING)
                limit(1)
            }
            .decodeSingleOrNull<TransactionDto>()
    }

    override suspend fun submitReview(dto: ReviewInsertDto): Result<ReviewDto> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("reviews")
                .insert(dto) {
                    select()
                }
                .decodeSingle<ReviewDto>()
        }
}

@Singleton
class SupabasePaymentAndAdminRemoteDataSource @Inject constructor(
    private val supabaseProvider: SupabaseProvider,
    private val json: Json,
) : PaymentAndAdminRemoteDataSource {

    override suspend fun fetchAppConfig(): Result<List<AppConfigRowDto>> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("app_config")
                .select()
                .decodeList<AppConfigRowDto>()
        }

    override suspend fun getBuyerHandoffCode(transactionId: String): Result<String> =
        supabaseProvider.withClient { client ->
            val result = client.postgrest.rpc(
                function = "get_buyer_handoff_code",
                parameters = buildJsonObject {
                    put("p_transaction_id", transactionId)
                },
            )
            decodeScalarString(result.data, json)
        }

    override suspend fun confirmHandoff(transactionId: String, code: String): Result<Unit> =
        supabaseProvider.withClient { client ->
            client.postgrest.rpc(
                function = "confirm_handoff",
                parameters = buildJsonObject {
                    put("p_transaction_id", transactionId)
                    put("p_code", code.trim())
                },
            )
            Unit
        }

    override suspend fun uploadPaymentProof(storagePath: String, bytes: ByteArray): Result<String> =
        supabaseProvider.withClient { client ->
            client.storage.from(SupabaseProvider.BUCKET_PAYMENT_PROOFS).upload(
                path = storagePath,
                data = bytes,
            ) {
                upsert = true
            }
            storagePath
        }

    override suspend fun insertVendorAdPayment(dto: VendorAdPaymentInsertDto): Result<VendorAdPaymentDto> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("vendor_ad_payments")
                .insert(dto) {
                    select(Columns.raw(VENDOR_PAYMENT_SELECT_COLUMNS))
                }
                .decodeSingle<VendorAdPaymentDto>()
        }

    override suspend fun fetchVendorPaymentsForListing(listingId: String): Result<List<VendorAdPaymentDto>> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("vendor_ad_payments")
                .select(Columns.raw(VENDOR_PAYMENT_SELECT_COLUMNS)) {
                    filter {
                        eq("listing_id", listingId)
                    }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<VendorAdPaymentDto>()
        }

    override suspend fun fetchPendingVendorPayments(): Result<List<VendorAdPaymentDto>> =
        supabaseProvider.withClient { client ->
            client.postgrest.from("vendor_ad_payments")
                .select(Columns.raw(VENDOR_PAYMENT_SELECT_COLUMNS)) {
                    filter {
                        eq("status", PaymentReviewStatus.PENDING.name)
                    }
                    order("created_at", Order.ASCENDING)
                }
                .decodeList<VendorAdPaymentDto>()
        }

    override suspend fun reviewVendorPayment(
        paymentId: String,
        decision: PaymentReviewStatus,
        reason: String?,
    ): Result<Unit> = supabaseProvider.withClient { client ->
        client.postgrest.rpc(
            function = "review_vendor_payment",
            parameters = buildJsonObject {
                put("p_payment_id", paymentId)
                put("p_decision", decision.name)
                if (!reason.isNullOrBlank()) {
                    put("p_reason", reason.trim())
                }
            },
        )
        Unit
    }
}

@kotlinx.serialization.Serializable
private data class IdOnlyDto(val id: String)

private fun decodeScalarString(raw: String, json: Json): String {
    val trimmed = raw.trim()
    val parsed = runCatching { json.decodeFromString<JsonPrimitive>(trimmed).content }.getOrNull()
    return (parsed ?: trimmed.trim('"')).also {
        require(it.isNotBlank()) { "RPC returned blank response" }
    }
}
