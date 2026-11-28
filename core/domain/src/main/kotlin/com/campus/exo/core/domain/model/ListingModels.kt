package com.campus.exo.core.domain.model

import kotlinx.serialization.Serializable

/**
 * Six marketplace verticals split between free Student P2P and paid Vendor ads.
 */
@Serializable
enum class ListingType {
    P2P_SELL,
    P2P_RENT,
    VENDOR_ROOM,
    VENDOR_BIKE,
    VENDOR_CAR,
    VENDOR_SERVICE,
    ;

    val isVendor: Boolean
        get() = this != P2P_SELL && this != P2P_RENT

    val isP2p: Boolean
        get() = !isVendor
}

/**
 * Lifecycle states matching the PostgreSQL `listing_status` enum.
 */
@Serializable
enum class ListingStatus {
    DRAFT,
    PENDING_REVIEW,
    ACTIVE,
    RESERVED,
    SOLD,
    RENTED_OUT,
    EXPIRED,
    REJECTED,
}

/**
 * Pricing unit matching the PostgreSQL `price_unit` enum.
 */
@Serializable
enum class PriceUnit(val suffix: String) {
    ITEM(""),
    HOUR("/hr"),
    DAY("/day"),
    WEEK("/wk"),
    MONTH("/mo"),
}

/**
 * Condition options for physical student P2P items.
 */
@Serializable
enum class ListingCondition(val label: String) {
    NEW("New"),
    LIKE_NEW("Like New"),
    GOOD("Good"),
    FAIR("Fair"),
    ;

    companion object {
        fun fromWire(value: String?): ListingCondition? =
            entries.firstOrNull {
                it.name.equals(value?.trim(), ignoreCase = true) ||
                    it.label.equals(value?.trim(), ignoreCase = true)
            }
    }
}

/**
 * Top segmented mode pills in the home feed (`Rent | Buy | Sell`).
 */
@Serializable
enum class FeedMode {
    RENT,
    BUY,
    SELL,
}

/**
 * Secondary source filter for isolating student P2P items vs. local partner ads.
 */
@Serializable
enum class FeedSourceFilter(val label: String) {
    ALL("All"),
    STUDENTS("Students"),
    LOCAL_PARTNERS("Local Partners"),
}

/**
 * Self-reported distance filter relative to the campus main gate.
 */
@Serializable
enum class DistanceFilter(val maxMeters: Int?, val label: String) {
    ALL(null, "All distances"),
    WITHIN_500M(500, "≤ 500m"),
    WITHIN_1KM(1_000, "≤ 1 km"),
    WITHIN_2KM(2_000, "≤ 2 km"),
    WITHIN_5KM(5_000, "≤ 5 km"),
}

/**
 * Query parameters for campus-scoped home feed filtering and sorting.
 */
@Serializable
data class FeedFilter(
    val campusId: String,
    val mode: FeedMode = FeedMode.RENT,
    val source: FeedSourceFilter = FeedSourceFilter.ALL,
    val listingTypes: Set<ListingType> = emptySet(),
    val category: String? = null,
    val distance: DistanceFilter = DistanceFilter.ALL,
    val searchQuery: String = "",
    val minPricePaise: Long? = null,
    val maxPricePaise: Long? = null,
    val condition: ListingCondition? = null,
    val targetYear: Int? = null,
    val genderPreference: String? = null,
    val occupancy: String? = null,
)

/**
 * Feed & saved card projection of a listing. Contains zero phone-number fields.
 */
@Serializable
data class ListingSummary(
    val id: String,
    val ownerId: String,
    val campusId: String,
    val listingType: ListingType,
    val category: String,
    val title: String,
    val condition: ListingCondition? = null,
    val pricePaise: Long,
    val priceUnit: PriceUnit = PriceUnit.ITEM,
    val isNegotiable: Boolean = false,
    val meetupOrArea: String,
    val distanceMeters: Int = 0,
    val attributes: Map<String, String> = emptyMap(),
    val status: ListingStatus = ListingStatus.ACTIVE,
    val isBoosted: Boolean = false,
    val thumbnailUrl: String? = null,
    val imageUrls: List<String> = emptyList(),
    val ownerRole: UserRole = UserRole.STUDENT,
    val ownerBadge: String = "",
    val ownerName: String = "",
    val ownerRatingAvg: Double = 0.0,
    val isBookmarked: Boolean = false,
    val createdAt: Long = 0L,
    val expiresAt: Long? = null,
    val reservedUntil: Long? = null,
    val boostedUntil: Long? = null,
)

/**
 * Full listing view with seller summary, campus metadata, description, and ordered gallery URLs.
 */
@Serializable
data class ListingDetail(
    val id: String,
    val owner: ProfileSummary,
    val campus: Campus,
    val listingType: ListingType,
    val category: String,
    val title: String,
    val description: String = "",
    val condition: ListingCondition? = null,
    val pricePaise: Long,
    val priceUnit: PriceUnit = PriceUnit.ITEM,
    val isNegotiable: Boolean = false,
    val meetupOrArea: String,
    val distanceMeters: Int = 0,
    val attributes: Map<String, String> = emptyMap(),
    val status: ListingStatus = ListingStatus.ACTIVE,
    val isBoosted: Boolean = false,
    val boostedUntil: Long? = null,
    val reservedUntil: Long? = null,
    val expiresAt: Long? = null,
    val rejectionReason: String? = null,
    val imageUrls: List<String> = emptyList(),
    val isBookmarked: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

/**
 * Input payload validated before local draft persistence and remote upload.
 */
@Serializable
data class CreateListingInput(
    val id: String? = null,
    val campusId: String,
    val listingType: ListingType,
    val category: String,
    val title: String,
    val description: String = "",
    val condition: ListingCondition? = null,
    val pricePaise: Long,
    val priceUnit: PriceUnit = PriceUnit.ITEM,
    val isNegotiable: Boolean = false,
    val meetupOrArea: String,
    val distanceMeters: Int = 0,
    val attributes: Map<String, String> = emptyMap(),
    val localPhotoUris: List<String> = emptyList(),
    val remoteImagePaths: List<String> = emptyList(),
) {
    val photoCount: Int
        get() = localPhotoUris.size + remoteImagePaths.size
}

/**
 * Server-configured vendor pricing and UPI destination loaded from `app_config`.
 */
@Serializable
data class AppConfig(
    val standard30dPaise: Long = 19_900L,
    val boost7dPaise: Long = 9_900L,
    val adminUpiVpa: String = "campusmarket@upi",
)

/**
 * Background WorkManager sync status for offline-saved listing drafts.
 */
@Serializable
enum class DraftUploadState {
    LOCAL_DRAFT,
    PENDING_UPLOAD,
    UPLOADING,
    SYNCED,
    FAILED,
}

/**
 * Offline draft representation exposed from Room for retry/status UI.
 */
@Serializable
data class DraftListing(
    val localId: String,
    val input: CreateListingInput,
    val uploadState: DraftUploadState = DraftUploadState.LOCAL_DRAFT,
    val errorMessage: String? = null,
    val updatedAt: Long = 0L,
)
