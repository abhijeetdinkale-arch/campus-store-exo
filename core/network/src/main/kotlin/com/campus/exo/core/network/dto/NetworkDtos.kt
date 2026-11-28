package com.campus.exo.core.network.dto

import com.campus.exo.core.domain.model.AppConfig
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.ChatMessage
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingDetail
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.MsgType
import com.campus.exo.core.domain.model.Offer
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.PaymentReviewStatus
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
import com.campus.exo.core.domain.model.VendorType
import com.campus.exo.core.domain.model.IdVerificationStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.OffsetDateTime

/**
 * Explicit non-secret column projection for `public.transactions`.
 *
 * `handoff_code` is revoked at the PostgreSQL column level for `authenticated`, so `SELECT *`
 * fails with insufficient_privilege. Every PostgREST query on `transactions` MUST project only
 * these non-secret columns.
 */
val TRANSACTION_SAFE_COLUMN_LIST: List<String> = listOf(
    "id",
    "listing_id",
    "offer_id",
    "buyer_id",
    "seller_id",
    "transaction_kind",
    "amount_paise",
    "platform_fee_paise",
    "settlement_mode",
    "status",
    "completed_at",
    "created_at",
    "updated_at",
)

/**
 * Parses Postgres ISO-8601 TIMESTAMPTZ strings into UTC epoch millis safely.
 */
fun parseSupabaseTimestampMillis(iso: String?): Long {
    if (iso.isNullOrBlank()) return 0L
    return runCatching { Instant.parse(iso).toEpochMilli() }
        .recoverCatching { OffsetDateTime.parse(iso).toInstant().toEpochMilli() }
        .getOrDefault(0L)
}

fun parseSupabaseTimestampMillisOrNull(iso: String?): Long? =
    if (iso.isNullOrBlank()) null else parseSupabaseTimestampMillis(iso).takeIf { it > 0L }

// ============================================================================
// Campuses & Profiles (Zero phone-number fields anywhere)
// ============================================================================

@Serializable
data class CampusDto(
    val id: String,
    val name: String,
    val city: String,
    val state: String,
    @SerialName("allowed_domains")
    val allowedDomains: List<String> = emptyList(),
    @SerialName("is_active")
    val isActive: Boolean = true,
    @SerialName("created_at")
    val createdAt: String? = null,
) {
    fun toDomain(): Campus = Campus(
        id = id,
        name = name,
        city = city,
        state = state,
        allowedDomains = allowedDomains,
        isActive = isActive,
    )
}

@Serializable
data class ProfileDto(
    val id: String,
    @SerialName("campus_id")
    val campusId: String? = null,
    val role: String = UserRole.STUDENT.name,
    @SerialName("full_name")
    val fullName: String = "",
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    val department: String? = null,
    @SerialName("study_year")
    val studyYear: Int? = null,
    @SerialName("hostel_or_area")
    val hostelOrArea: String? = null,
    @SerialName("business_name")
    val businessName: String? = null,
    @SerialName("vendor_type")
    val vendorType: String? = null,
    @SerialName("area_landmark")
    val areaLandmark: String? = null,
    @SerialName("id_verification_status")
    val idVerificationStatus: String = IdVerificationStatus.UNVERIFIED_V1.name,
    @SerialName("id_card_storage_path")
    val idCardStoragePath: String? = null,
    @SerialName("rating_avg")
    val ratingAvg: Double = 0.0,
    @SerialName("rating_count")
    val ratingCount: Int = 0,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
) {
    fun toDomain(): Profile = Profile(
        id = id,
        campusId = campusId,
        role = enumOrDefault(role, UserRole.STUDENT),
        fullName = fullName,
        avatarUrl = avatarUrl,
        department = department,
        studyYear = studyYear,
        hostelOrArea = hostelOrArea,
        businessName = businessName,
        vendorType = vendorType?.let { enumOrNull<VendorType>(it) },
        areaLandmark = areaLandmark,
        idVerificationStatus = enumOrDefault(idVerificationStatus, IdVerificationStatus.UNVERIFIED_V1),
        idCardStoragePath = idCardStoragePath,
        ratingAvg = ratingAvg,
        ratingCount = ratingCount,
        createdAt = parseSupabaseTimestampMillis(createdAt),
        updatedAt = parseSupabaseTimestampMillis(updatedAt),
    )

    fun toSummary(): ProfileSummary = toDomain().toSummary()
}

@Serializable
data class ProfileUpsertDto(
    val id: String,
    @SerialName("campus_id")
    val campusId: String,
    val role: String,
    @SerialName("full_name")
    val fullName: String,
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    val department: String? = null,
    @SerialName("study_year")
    val studyYear: Int? = null,
    @SerialName("hostel_or_area")
    val hostelOrArea: String? = null,
    @SerialName("business_name")
    val businessName: String? = null,
    @SerialName("vendor_type")
    val vendorType: String? = null,
    @SerialName("area_landmark")
    val areaLandmark: String? = null,
)

// ============================================================================
// Listings & Images & Bookmarks
// ============================================================================

@Serializable
data class ListingImageDto(
    val id: String,
    @SerialName("listing_id")
    val listingId: String,
    @SerialName("storage_path")
    val storagePath: String,
    @SerialName("sort_order")
    val sortOrder: Int = 0,
    @SerialName("created_at")
    val createdAt: String? = null,
)

@Serializable
data class ListingImageInsertDto(
    @SerialName("listing_id")
    val listingId: String,
    @SerialName("storage_path")
    val storagePath: String,
    @SerialName("sort_order")
    val sortOrder: Int = 0,
)

@Serializable
data class ListingDto(
    val id: String,
    @SerialName("owner_id")
    val ownerId: String,
    @SerialName("campus_id")
    val campusId: String,
    @SerialName("listing_type")
    val listingType: String,
    val category: String,
    val title: String,
    val description: String = "",
    val condition: String? = null,
    @SerialName("price_paise")
    val pricePaise: Long,
    @SerialName("price_unit")
    val priceUnit: String = PriceUnit.ITEM.name,
    @SerialName("is_negotiable")
    val isNegotiable: Boolean = false,
    @SerialName("meetup_or_area")
    val meetupOrArea: String,
    @SerialName("distance_meters")
    val distanceMeters: Int = 0,
    val attributes: Map<String, JsonElement> = emptyMap(),
    val status: String = ListingStatus.ACTIVE.name,
    @SerialName("is_boosted")
    val isBoosted: Boolean = false,
    @SerialName("boosted_until")
    val boostedUntil: String? = null,
    @SerialName("reserved_until")
    val reservedUntil: String? = null,
    @SerialName("expires_at")
    val expiresAt: String? = null,
    @SerialName("rejection_reason")
    val rejectionReason: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
    @SerialName("listing_images")
    val listingImages: List<ListingImageDto> = emptyList(),
    val owner: ProfileDto? = null,
    val campus: CampusDto? = null,
) {
    fun attributesAsStrings(): Map<String, String> = attributes.mapNotNull { (key, value) ->
        val str = (value as? JsonPrimitive)?.contentOrNull ?: value.toString()
        if (str.isBlank()) null else key to str
    }.toMap()

    fun orderedImageUrls(urlResolver: (String) -> String): List<String> =
        listingImages.sortedBy { it.sortOrder }.map { urlResolver(it.storagePath) }

    fun toDomainSummary(
        isBookmarked: Boolean = false,
        urlResolver: (String) -> String = { it },
    ): ListingSummary {
        val ownerSummary = owner?.toSummary()
        val resolvedImages = orderedImageUrls(urlResolver)
        return ListingSummary(
            id = id,
            ownerId = ownerId,
            campusId = campusId,
            listingType = enumOrDefault(listingType, ListingType.P2P_SELL),
            category = category,
            title = title,
            condition = ListingCondition.fromWire(condition),
            pricePaise = pricePaise,
            priceUnit = enumOrDefault(priceUnit, PriceUnit.ITEM),
            isNegotiable = isNegotiable,
            meetupOrArea = meetupOrArea,
            distanceMeters = distanceMeters,
            attributes = attributesAsStrings(),
            status = enumOrDefault(status, ListingStatus.ACTIVE),
            isBoosted = isBoosted,
            thumbnailUrl = resolvedImages.firstOrNull(),
            imageUrls = resolvedImages,
            ownerRole = ownerSummary?.role ?: if (enumOrDefault(listingType, ListingType.P2P_SELL).isVendor) {
                UserRole.VENDOR
            } else {
                UserRole.STUDENT
            },
            ownerBadge = ownerSummary?.badgeLabel.orEmpty(),
            ownerName = ownerSummary?.fullName.orEmpty(),
            ownerRatingAvg = ownerSummary?.ratingAvg ?: 0.0,
            isBookmarked = isBookmarked,
            createdAt = parseSupabaseTimestampMillis(createdAt),
            expiresAt = parseSupabaseTimestampMillisOrNull(expiresAt),
            reservedUntil = parseSupabaseTimestampMillisOrNull(reservedUntil),
            boostedUntil = parseSupabaseTimestampMillisOrNull(boostedUntil),
        )
    }

    fun toDomainDetail(
        isBookmarked: Boolean = false,
        urlResolver: (String) -> String = { it },
    ): ListingDetail {
        val type = enumOrDefault(listingType, ListingType.P2P_SELL)
        val ownerSummary = owner?.toSummary() ?: ProfileSummary(
            id = ownerId,
            role = if (type.isVendor) UserRole.VENDOR else UserRole.STUDENT,
            fullName = "",
        )
        val resolvedCampus = campus?.toDomain() ?: Campus(
            id = campusId,
            name = "",
            city = "",
            state = "",
        )
        return ListingDetail(
            id = id,
            owner = ownerSummary,
            campus = resolvedCampus,
            listingType = type,
            category = category,
            title = title,
            description = description,
            condition = ListingCondition.fromWire(condition),
            pricePaise = pricePaise,
            priceUnit = enumOrDefault(priceUnit, PriceUnit.ITEM),
            isNegotiable = isNegotiable,
            meetupOrArea = meetupOrArea,
            distanceMeters = distanceMeters,
            attributes = attributesAsStrings(),
            status = enumOrDefault(status, ListingStatus.ACTIVE),
            isBoosted = isBoosted,
            boostedUntil = parseSupabaseTimestampMillisOrNull(boostedUntil),
            reservedUntil = parseSupabaseTimestampMillisOrNull(reservedUntil),
            expiresAt = parseSupabaseTimestampMillisOrNull(expiresAt),
            rejectionReason = rejectionReason,
            imageUrls = orderedImageUrls(urlResolver),
            isBookmarked = isBookmarked,
            createdAt = parseSupabaseTimestampMillis(createdAt),
            updatedAt = parseSupabaseTimestampMillis(updatedAt),
        )
    }
}

@Serializable
data class ListingInsertDto(
    @SerialName("owner_id")
    val ownerId: String,
    @SerialName("campus_id")
    val campusId: String,
    @SerialName("listing_type")
    val listingType: String,
    val category: String,
    val title: String,
    val description: String = "",
    val condition: String? = null,
    @SerialName("price_paise")
    val pricePaise: Long,
    @SerialName("price_unit")
    val priceUnit: String = PriceUnit.ITEM.name,
    @SerialName("is_negotiable")
    val isNegotiable: Boolean = false,
    @SerialName("meetup_or_area")
    val meetupOrArea: String,
    @SerialName("distance_meters")
    val distanceMeters: Int = 0,
    val attributes: Map<String, String> = emptyMap(),
    val status: String,
)

@Serializable
data class ListingUpdateDto(
    val category: String,
    val title: String,
    val description: String = "",
    val condition: String? = null,
    @SerialName("price_paise")
    val pricePaise: Long,
    @SerialName("price_unit")
    val priceUnit: String,
    @SerialName("is_negotiable")
    val isNegotiable: Boolean = false,
    @SerialName("meetup_or_area")
    val meetupOrArea: String,
    @SerialName("distance_meters")
    val distanceMeters: Int = 0,
    val attributes: Map<String, String> = emptyMap(),
)

@Serializable
data class BookmarkDto(
    @SerialName("user_id")
    val userId: String,
    @SerialName("listing_id")
    val listingId: String,
    @SerialName("created_at")
    val createdAt: String? = null,
)

// ============================================================================
// Chat, Offers, Transactions, Vendor Ad Payments, Reviews, Reports, Config
// ============================================================================

@Serializable
data class ConversationDto(
    val id: String,
    @SerialName("listing_id")
    val listingId: String,
    @SerialName("buyer_id")
    val buyerId: String,
    @SerialName("seller_id")
    val sellerId: String,
    @SerialName("last_message_at")
    val lastMessageAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    val listing: ListingDto? = null,
    val buyer: ProfileDto? = null,
    val seller: ProfileDto? = null,
)

@Serializable
data class ConversationInsertDto(
    @SerialName("listing_id")
    val listingId: String,
    @SerialName("buyer_id")
    val buyerId: String,
    @SerialName("seller_id")
    val sellerId: String,
)

@Serializable
data class OfferDto(
    val id: String,
    @SerialName("listing_id")
    val listingId: String,
    @SerialName("conversation_id")
    val conversationId: String,
    @SerialName("buyer_id")
    val buyerId: String,
    @SerialName("seller_id")
    val sellerId: String,
    @SerialName("amount_paise")
    val amountPaise: Long,
    @SerialName("rental_days")
    val rentalDays: Int? = null,
    @SerialName("preferred_date")
    val preferredDate: String? = null,
    @SerialName("duration_note")
    val durationNote: String? = null,
    @SerialName("guests_or_unit")
    val guestsOrUnit: String? = null,
    @SerialName("payment_preference")
    val paymentPreference: String = SettlementMode.OFFLINE_MEETUP.name,
    val status: String = OfferStatus.PENDING.name,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
) {
    fun toDomain(): Offer = Offer(
        id = id,
        listingId = listingId,
        conversationId = conversationId,
        buyerId = buyerId,
        sellerId = sellerId,
        amountPaise = amountPaise,
        rentalDays = rentalDays,
        preferredDate = preferredDate,
        durationNote = durationNote,
        guestsOrUnit = guestsOrUnit,
        paymentPreference = enumOrDefault(paymentPreference, SettlementMode.OFFLINE_MEETUP),
        status = enumOrDefault(status, OfferStatus.PENDING),
        createdAt = parseSupabaseTimestampMillis(createdAt),
        updatedAt = parseSupabaseTimestampMillis(updatedAt),
    )
}

@Serializable
data class OfferInsertDto(
    @SerialName("listing_id")
    val listingId: String,
    @SerialName("conversation_id")
    val conversationId: String,
    @SerialName("buyer_id")
    val buyerId: String,
    @SerialName("seller_id")
    val sellerId: String,
    @SerialName("amount_paise")
    val amountPaise: Long,
    @SerialName("rental_days")
    val rentalDays: Int? = null,
    @SerialName("preferred_date")
    val preferredDate: String? = null,
    @SerialName("duration_note")
    val durationNote: String? = null,
    @SerialName("guests_or_unit")
    val guestsOrUnit: String? = null,
    @SerialName("payment_preference")
    val paymentPreference: String = SettlementMode.OFFLINE_MEETUP.name,
    val status: String = OfferStatus.PENDING.name,
)

@Serializable
data class MessageDto(
    val id: String,
    @SerialName("conversation_id")
    val conversationId: String,
    @SerialName("sender_id")
    val senderId: String,
    @SerialName("msg_type")
    val msgType: String = MsgType.TEXT.name,
    val body: String = "",
    @SerialName("offer_id")
    val offerId: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    val offer: OfferDto? = null,
) {
    fun toDomain(): ChatMessage = ChatMessage(
        id = id,
        conversationId = conversationId,
        senderId = senderId,
        msgType = enumOrDefault(msgType, MsgType.TEXT),
        body = body,
        offerId = offerId,
        offer = offer?.toDomain(),
        createdAt = parseSupabaseTimestampMillis(createdAt),
    )
}

@Serializable
data class MessageInsertDto(
    @SerialName("conversation_id")
    val conversationId: String,
    @SerialName("sender_id")
    val senderId: String,
    @SerialName("msg_type")
    val msgType: String,
    val body: String,
    @SerialName("offer_id")
    val offerId: String? = null,
)

/**
 * Non-secret projection of `public.transactions`. Deliberately omits `handoff_code` so
 * PostgREST queries comply with column-level REVOKE/GRANT restrictions.
 */
@Serializable
data class TransactionDto(
    val id: String,
    @SerialName("listing_id")
    val listingId: String,
    @SerialName("offer_id")
    val offerId: String? = null,
    @SerialName("buyer_id")
    val buyerId: String,
    @SerialName("seller_id")
    val sellerId: String,
    @SerialName("transaction_kind")
    val transactionKind: String,
    @SerialName("amount_paise")
    val amountPaise: Long,
    @SerialName("platform_fee_paise")
    val platformFeePaise: Long = 0L,
    @SerialName("settlement_mode")
    val settlementMode: String = SettlementMode.OFFLINE_MEETUP.name,
    val status: String = TransactionStatus.RESERVED.name,
    @SerialName("completed_at")
    val completedAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
) {
    fun toDomain(reservedUntil: Long? = null): TransactionRecord = TransactionRecord(
        id = id,
        listingId = listingId,
        offerId = offerId,
        buyerId = buyerId,
        sellerId = sellerId,
        transactionKind = enumOrDefault(transactionKind, TransactionKind.P2P_DEAL),
        amountPaise = amountPaise,
        platformFeePaise = platformFeePaise,
        settlementMode = enumOrDefault(settlementMode, SettlementMode.OFFLINE_MEETUP),
        status = enumOrDefault(status, TransactionStatus.RESERVED),
        reservedUntil = reservedUntil,
        completedAt = parseSupabaseTimestampMillisOrNull(completedAt),
        createdAt = parseSupabaseTimestampMillis(createdAt),
        updatedAt = parseSupabaseTimestampMillis(updatedAt),
    )
}

@Serializable
data class VendorAdPaymentDto(
    val id: String,
    @SerialName("listing_id")
    val listingId: String,
    @SerialName("vendor_id")
    val vendorId: String,
    @SerialName("includes_base_30d")
    val includesBase30d: Boolean = true,
    @SerialName("includes_boost_7d")
    val includesBoost7d: Boolean = false,
    @SerialName("amount_paise")
    val amountPaise: Long,
    @SerialName("upi_utr")
    val upiUtr: String,
    @SerialName("proof_storage_path")
    val proofStoragePath: String? = null,
    val status: String = PaymentReviewStatus.PENDING.name,
    @SerialName("reviewed_by")
    val reviewedBy: String? = null,
    @SerialName("rejection_reason")
    val rejectionReason: String? = null,
    @SerialName("reviewed_at")
    val reviewedAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    val listing: ListingTitleRefDto? = null,
    val vendor: VendorNameRefDto? = null,
) {
    fun toDomain(): VendorAdPayment = VendorAdPayment(
        id = id,
        listingId = listingId,
        vendorId = vendorId,
        includesBase30d = includesBase30d,
        includesBoost7d = includesBoost7d,
        amountPaise = amountPaise,
        upiUtr = upiUtr,
        proofStoragePath = proofStoragePath,
        status = enumOrDefault(status, PaymentReviewStatus.PENDING),
        reviewedBy = reviewedBy,
        rejectionReason = rejectionReason,
        reviewedAt = parseSupabaseTimestampMillisOrNull(reviewedAt),
        createdAt = parseSupabaseTimestampMillis(createdAt),
        listingTitle = listing?.title,
        vendorName = vendor?.businessName?.takeIf { it.isNotBlank() } ?: vendor?.fullName,
    )
}

@Serializable
data class ListingTitleRefDto(
    val title: String? = null,
)

@Serializable
data class VendorNameRefDto(
    @SerialName("full_name")
    val fullName: String? = null,
    @SerialName("business_name")
    val businessName: String? = null,
)

@Serializable
data class VendorAdPaymentInsertDto(
    @SerialName("listing_id")
    val listingId: String,
    @SerialName("vendor_id")
    val vendorId: String,
    @SerialName("includes_base_30d")
    val includesBase30d: Boolean,
    @SerialName("includes_boost_7d")
    val includesBoost7d: Boolean,
    @SerialName("amount_paise")
    val amountPaise: Long,
    @SerialName("upi_utr")
    val upiUtr: String,
    @SerialName("proof_storage_path")
    val proofStoragePath: String? = null,
    val status: String = PaymentReviewStatus.PENDING.name,
)

@Serializable
data class ReviewDto(
    val id: String,
    @SerialName("transaction_id")
    val transactionId: String,
    @SerialName("reviewer_id")
    val reviewerId: String,
    @SerialName("reviewee_id")
    val revieweeId: String,
    val stars: Int,
    val comment: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
) {
    fun toDomain(): Review = Review(
        id = id,
        transactionId = transactionId,
        reviewerId = reviewerId,
        revieweeId = revieweeId,
        stars = stars,
        comment = comment,
        createdAt = parseSupabaseTimestampMillis(createdAt),
    )
}

@Serializable
data class ReviewInsertDto(
    @SerialName("transaction_id")
    val transactionId: String,
    @SerialName("reviewer_id")
    val reviewerId: String,
    @SerialName("reviewee_id")
    val revieweeId: String,
    val stars: Int,
    val comment: String? = null,
)

@Serializable
data class ReportInsertDto(
    @SerialName("reporter_id")
    val reporterId: String,
    @SerialName("target_listing_id")
    val targetListingId: String? = null,
    @SerialName("target_user_id")
    val targetUserId: String? = null,
    val reason: String,
    val status: String = "OPEN",
)

@Serializable
data class AppConfigRowDto(
    val key: String,
    @SerialName("value_json")
    val valueJson: JsonElement,
    @SerialName("updated_at")
    val updatedAt: String? = null,
)

fun List<AppConfigRowDto>.toAppConfig(): AppConfig {
    val map = associateBy { it.key }
    val standard = (map["standard_30d_paise"]?.valueJson as? JsonPrimitive)?.longOrNull ?: 19_900L
    val boost = (map["boost_7d_paise"]?.valueJson as? JsonPrimitive)?.longOrNull ?: 9_900L
    val upi = (map["admin_upi_vpa"]?.valueJson as? JsonPrimitive)?.contentOrNull
        ?.takeIf { it.isNotBlank() }
        ?: "campusmarket@upi"
    return AppConfig(
        standard30dPaise = standard,
        boost7dPaise = boost,
        adminUpiVpa = upi,
    )
}

private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T =
    enumOrNull<T>(raw) ?: default

private inline fun <reified T : Enum<T>> enumOrNull(raw: String?): T? {
    if (raw.isNullOrBlank()) return null
    return enumValues<T>().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
}
