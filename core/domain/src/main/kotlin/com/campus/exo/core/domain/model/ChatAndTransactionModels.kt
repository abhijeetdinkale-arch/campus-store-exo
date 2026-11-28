package com.campus.exo.core.domain.model

import kotlinx.serialization.Serializable

/**
 * Message types matching the PostgreSQL `msg_type` enum.
 */
@Serializable
enum class MsgType {
    TEXT,
    OFFER,
    BOOKING_INQUIRY,
    SYSTEM,
}

/**
 * Offer/inquiry status matching the PostgreSQL `offer_status` enum.
 */
@Serializable
enum class OfferStatus {
    PENDING,
    ACCEPTED,
    COUNTERED,
    DECLINED,
    EXPIRED,
}

/**
 * Settlement rail supporting v1 offline meetup handoff and v1.5 in-app escrow.
 */
@Serializable
enum class SettlementMode {
    OFFLINE_MEETUP,
    IN_APP_ESCROW,
}

/**
 * Transaction kind distinguishing single-winner P2P deals from multi-inquiry vendor bookings.
 */
@Serializable
enum class TransactionKind {
    P2P_DEAL,
    VENDOR_INQUIRY,
}

/**
 * Transaction status matching the PostgreSQL `transaction_status` enum.
 */
@Serializable
enum class TransactionStatus {
    RESERVED,
    COMPLETED,
    CANCELLED,
}

/**
 * Admin moderation decision states for offline vendor UPI ad payments.
 */
@Serializable
enum class PaymentReviewStatus {
    PENDING,
    APPROVED,
    REJECTED,
}

/**
 * Inbox row scoped to `(listing_id, buyer_id)`.
 */
@Serializable
data class ConversationSummary(
    val id: String,
    val listingId: String,
    val listingTitle: String,
    val listingType: ListingType,
    val listingStatus: ListingStatus,
    val listingThumbnailUrl: String? = null,
    val listingPricePaise: Long,
    val listingPriceUnit: PriceUnit = PriceUnit.ITEM,
    val buyerId: String,
    val sellerId: String,
    val otherParticipant: ProfileSummary,
    val lastMessageText: String? = null,
    val lastMessageType: MsgType? = null,
    val lastMessageAt: Long = 0L,
    val unreadCount: Int = 0,
)

/**
 * Structured P2P offer or vendor visit/booking inquiry attached to a chat thread.
 */
@Serializable
data class Offer(
    val id: String,
    val listingId: String,
    val conversationId: String,
    val buyerId: String,
    val sellerId: String,
    val amountPaise: Long,
    val rentalDays: Int? = null,
    val preferredDate: String? = null,
    val durationNote: String? = null,
    val guestsOrUnit: String? = null,
    val paymentPreference: SettlementMode = SettlementMode.OFFLINE_MEETUP,
    val status: OfferStatus = OfferStatus.PENDING,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

/**
 * Chat message inside a conversation thread, optionally hydrated with its linked [Offer].
 */
@Serializable
data class ChatMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val msgType: MsgType = MsgType.TEXT,
    val body: String = "",
    val offerId: String? = null,
    val offer: Offer? = null,
    val createdAt: Long = 0L,
)

/**
 * Deal or confirmed vendor inquiry record. Buyer-only handoff codes are fetched via RPC, never
 * embedded on general transaction reads.
 */
@Serializable
data class TransactionRecord(
    val id: String,
    val listingId: String,
    val offerId: String? = null,
    val buyerId: String,
    val sellerId: String,
    val transactionKind: TransactionKind,
    val amountPaise: Long,
    val platformFeePaise: Long = 0L,
    val settlementMode: SettlementMode = SettlementMode.OFFLINE_MEETUP,
    val status: TransactionStatus = TransactionStatus.RESERVED,
    val reservedUntil: Long? = null,
    val completedAt: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

/**
 * Vendor UPI UTR submission awaiting or completed through admin moderation.
 */
@Serializable
data class VendorAdPayment(
    val id: String,
    val listingId: String,
    val vendorId: String,
    val includesBase30d: Boolean = true,
    val includesBoost7d: Boolean = false,
    val amountPaise: Long,
    val upiUtr: String,
    val proofStoragePath: String? = null,
    val status: PaymentReviewStatus = PaymentReviewStatus.PENDING,
    val reviewedBy: String? = null,
    val rejectionReason: String? = null,
    val reviewedAt: Long? = null,
    val createdAt: Long = 0L,
    val listingTitle: String? = null,
    val vendorName: String? = null,
)

/**
 * Post-completion 1-5 star review between transaction participants.
 */
@Serializable
data class Review(
    val id: String,
    val transactionId: String,
    val reviewerId: String,
    val revieweeId: String,
    val stars: Int,
    val comment: String? = null,
    val createdAt: Long = 0L,
)

/**
 * Standardized moderation report categories for listings and users.
 */
@Serializable
enum class ReportReason(val label: String) {
    SPAM_OR_SCAM("Spam or Scam"),
    PROHIBITED_ITEM("Prohibited Item"),
    MISLEADING_PRICE_OR_INFO("Misleading Price or Info"),
    HARASSMENT_OR_ABUSE("Harassment or Abuse"),
    DUPLICATE_LISTING("Duplicate Listing"),
    OTHER("Other"),
}
