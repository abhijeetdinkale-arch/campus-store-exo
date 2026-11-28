package com.campus.exo.core.domain.repository

import com.campus.exo.core.domain.model.AppConfig
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.ChatMessage
import com.campus.exo.core.domain.model.ConversationSummary
import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.DraftListing
import com.campus.exo.core.domain.model.FeedFilter
import com.campus.exo.core.domain.model.ListingDetail
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.Offer
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.OnboardingInput
import com.campus.exo.core.domain.model.PaymentReviewStatus
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.ReportReason
import com.campus.exo.core.domain.model.Review
import com.campus.exo.core.domain.model.SettlementMode
import com.campus.exo.core.domain.model.TransactionRecord
import com.campus.exo.core.domain.model.VendorAdPayment
import kotlinx.coroutines.flow.Flow

/**
 * Auth-gated session, campus selection, and profile onboarding repository.
 */
interface AuthRepository {
    fun observeAuthState(): Flow<AuthState>
    suspend fun currentUserId(): String?
    suspend fun currentProfile(): Profile?
    suspend fun sendEmailOtp(email: String): Result<Unit>
    suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit>
    suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit>
    suspend fun getActiveCampuses(): Result<List<Campus>>
    suspend fun completeOnboarding(input: OnboardingInput): Result<Profile>
    suspend fun updateProfile(input: OnboardingInput): Result<Profile>
    suspend fun getProfile(userId: String): Result<Profile>
    suspend fun signOut(): Result<Unit>
    suspend fun enterGuestMode(): Result<Unit> = Result.success(Unit)
}

/**
 * Campus-scoped marketplace listings, bookmarks, offline drafts, and relist mutations.
 */
interface ListingRepository {
    fun observeFeed(filter: FeedFilter): Flow<List<ListingSummary>>
    fun observeSaved(campusId: String? = null): Flow<List<ListingSummary>>
    fun observeMyListings(): Flow<List<ListingSummary>>
    fun observeListingDetail(listingId: String): Flow<ListingDetail?>
    fun observeDrafts(): Flow<List<DraftListing>>

    suspend fun refreshFeed(filter: FeedFilter): Result<Unit>
    suspend fun refreshMyListings(): Result<Unit>
    suspend fun getListingDetail(listingId: String): Result<ListingDetail>
    suspend fun toggleBookmark(listingId: String): Result<Boolean>
    suspend fun saveDraftAndEnqueueUpload(input: CreateListingInput): Result<String>
    suspend fun retryDraftUpload(localDraftId: String): Result<Unit>
    suspend fun updateListing(listingId: String, input: CreateListingInput): Result<ListingDetail>
    suspend fun deleteListing(listingId: String): Result<Unit>
    suspend fun relistListing(listingId: String): Result<Unit>
    suspend fun reportListing(
        listingId: String,
        reason: ReportReason,
        details: String? = null,
    ): Result<Unit>
}

/**
 * Realtime 1:1 buyer-seller chat, P2P offers, vendor booking inquiries, and post-deal reviews.
 */
interface ChatRepository {
    fun observeConversations(): Flow<List<ConversationSummary>>
    fun observeMessages(conversationId: String): Flow<List<ChatMessage>>

    suspend fun getOrCreateConversation(listingId: String, sellerId: String): Result<String>
    suspend fun sendTextMessage(conversationId: String, body: String): Result<ChatMessage>
    suspend fun sendOffer(
        conversationId: String,
        listingId: String,
        sellerId: String,
        amountPaise: Long,
        rentalDays: Int? = null,
        paymentPreference: SettlementMode = SettlementMode.OFFLINE_MEETUP,
    ): Result<Offer>

    suspend fun sendBookingInquiry(
        conversationId: String,
        listingId: String,
        sellerId: String,
        amountPaise: Long,
        preferredDate: String? = null,
        durationNote: String? = null,
        guestsOrUnit: String? = null,
    ): Result<Offer>

    suspend fun respondToOffer(offerId: String, status: OfferStatus): Result<Unit>
    suspend fun acceptOffer(offerId: String): Result<String>
    suspend fun confirmVendorInquiry(offerId: String): Result<String>
    suspend fun getTransactionForListing(
        listingId: String,
        buyerId: String? = null,
    ): Result<TransactionRecord?>
    suspend fun submitReview(
        transactionId: String,
        revieweeId: String,
        stars: Int,
        comment: String? = null,
    ): Result<Review>
}

/**
 * Escrow-ready settlement actions, physical handoff confirmation, and vendor UPI submissions.
 */
interface PaymentRepository {
    suspend fun getAppConfig(): Result<AppConfig>
    suspend fun getBuyerHandoffCode(transactionId: String): Result<String>
    suspend fun confirmOfflineHandoff(transactionId: String, code: String): Result<Unit>
    suspend fun initiateEscrow(transactionId: String): Result<Unit>
    suspend fun submitVendorAdPayment(
        listingId: String,
        includesBase30d: Boolean,
        includesBoost7d: Boolean,
        amountPaise: Long,
        upiUtr: String,
        proofLocalUri: String? = null,
    ): Result<VendorAdPayment>

    suspend fun getVendorPaymentsForListing(listingId: String): Result<List<VendorAdPayment>>
}

/**
 * Admin-only queue for moderating vendor UPI ad & boost payments.
 */
interface AdminRepository {
    fun observePendingVendorPayments(): Flow<List<VendorAdPayment>>
    suspend fun refreshPendingVendorPayments(): Result<Unit>
    suspend fun reviewVendorPayment(
        paymentId: String,
        decision: PaymentReviewStatus,
        reason: String? = null,
    ): Result<Unit>
}
