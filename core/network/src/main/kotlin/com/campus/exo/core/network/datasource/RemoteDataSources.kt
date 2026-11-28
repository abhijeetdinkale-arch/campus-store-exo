package com.campus.exo.core.network.datasource

import com.campus.exo.core.domain.model.MsgType
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.PaymentReviewStatus
import com.campus.exo.core.network.dto.AppConfigRowDto
import com.campus.exo.core.network.dto.BookmarkDto
import com.campus.exo.core.network.dto.CampusDto
import com.campus.exo.core.network.dto.ConversationDto
import com.campus.exo.core.network.dto.ListingDto
import com.campus.exo.core.network.dto.ListingImageInsertDto
import com.campus.exo.core.network.dto.ListingInsertDto
import com.campus.exo.core.network.dto.ListingUpdateDto
import com.campus.exo.core.network.dto.MessageDto
import com.campus.exo.core.network.dto.OfferDto
import com.campus.exo.core.network.dto.OfferInsertDto
import com.campus.exo.core.network.dto.ProfileDto
import com.campus.exo.core.network.dto.ProfileUpsertDto
import com.campus.exo.core.network.dto.ReportInsertDto
import com.campus.exo.core.network.dto.ReviewDto
import com.campus.exo.core.network.dto.ReviewInsertDto
import com.campus.exo.core.network.dto.TRANSACTION_SAFE_COLUMN_LIST
import com.campus.exo.core.network.dto.TransactionDto
import com.campus.exo.core.network.dto.VendorAdPaymentDto
import com.campus.exo.core.network.dto.VendorAdPaymentInsertDto
import kotlinx.coroutines.flow.Flow

sealed interface RemoteSessionState {
    data object Loading : RemoteSessionState
    data object Unauthenticated : RemoteSessionState
    data class Authenticated(val userId: String, val email: String?) : RemoteSessionState
}

interface AuthRemoteDataSource {
    fun observeSessionState(): Flow<RemoteSessionState>
    fun currentUserId(): String?
    fun currentUserEmail(): String?
    suspend fun sendEmailOtp(email: String): Result<Unit>
    suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit>
    suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit>
    suspend fun getActiveCampuses(): Result<List<CampusDto>>
    suspend fun fetchProfile(userId: String): Result<ProfileDto?>
    suspend fun upsertProfile(dto: ProfileUpsertDto): Result<ProfileDto>
    suspend fun signOut(): Result<Unit>
}

interface ListingRemoteDataSource {
    suspend fun fetchCampusListings(campusId: String): Result<List<ListingDto>>
    suspend fun fetchMyListings(ownerId: String): Result<List<ListingDto>>
    suspend fun fetchUserBookmarks(userId: String): Result<List<BookmarkDto>>
    suspend fun fetchListingDetail(listingId: String): Result<ListingDto?>
    suspend fun addBookmark(userId: String, listingId: String): Result<Unit>
    suspend fun removeBookmark(userId: String, listingId: String): Result<Unit>
    suspend fun insertListing(dto: ListingInsertDto): Result<ListingDto>
    suspend fun insertListingImages(images: List<ListingImageInsertDto>): Result<Unit>
    suspend fun updateListing(listingId: String, dto: ListingUpdateDto): Result<ListingDto>
    suspend fun deleteListing(listingId: String): Result<Unit>
    suspend fun relistListing(listingId: String): Result<Unit>
    suspend fun reportListing(dto: ReportInsertDto): Result<Unit>
    suspend fun uploadListingImage(storagePath: String, bytes: ByteArray): Result<String>
    fun resolveListingImageUrl(storagePath: String): String
}

interface ChatRemoteDataSource {
    suspend fun fetchConversations(userId: String): Result<List<ConversationDto>>
    fun observeConversationChanges(userId: String): Flow<Unit>
    fun observeMessages(conversationId: String): Flow<MessageDto>
    fun observeOffers(conversationId: String): Flow<OfferDto>
    suspend fun fetchMessages(conversationId: String): Result<List<MessageDto>>
    suspend fun getOrCreateConversation(listingId: String, buyerId: String, sellerId: String): Result<String>
    suspend fun sendTextMessage(conversationId: String, senderId: String, body: String): Result<MessageDto>
    suspend fun createOfferAndMessage(offer: OfferInsertDto, msgType: MsgType, body: String): Result<OfferDto>
    suspend fun respondToOffer(offerId: String, status: OfferStatus): Result<Unit>
    suspend fun getOfferById(offerId: String): Result<OfferDto?>
    suspend fun getListingById(listingId: String): Result<ListingDto?>
    suspend fun acceptOffer(offerId: String): Result<String>
    suspend fun confirmVendorInquiry(offerId: String): Result<String>
    suspend fun getTransactionForListing(
        listingId: String,
        buyerId: String? = null,
        columns: List<String> = TRANSACTION_SAFE_COLUMN_LIST,
    ): Result<TransactionDto?>

    suspend fun submitReview(dto: ReviewInsertDto): Result<ReviewDto>
}

interface PaymentAndAdminRemoteDataSource {
    suspend fun fetchAppConfig(): Result<List<AppConfigRowDto>>
    suspend fun getBuyerHandoffCode(transactionId: String): Result<String>
    suspend fun confirmHandoff(transactionId: String, code: String): Result<Unit>
    suspend fun uploadPaymentProof(storagePath: String, bytes: ByteArray): Result<String>
    suspend fun insertVendorAdPayment(dto: VendorAdPaymentInsertDto): Result<VendorAdPaymentDto>
    suspend fun fetchVendorPaymentsForListing(listingId: String): Result<List<VendorAdPaymentDto>>
    suspend fun fetchPendingVendorPayments(): Result<List<VendorAdPaymentDto>>
    suspend fun reviewVendorPayment(
        paymentId: String,
        decision: PaymentReviewStatus,
        reason: String? = null,
    ): Result<Unit>
}
