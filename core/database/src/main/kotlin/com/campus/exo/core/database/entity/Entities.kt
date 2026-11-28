package com.campus.exo.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.campus.exo.core.domain.model.ChatMessage
import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.DraftListing
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.MsgType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.UserRole

/**
 * Cached marketplace listing row scoped by [campusId]. Deliberately contains zero phone fields.
 */
@Entity(
    tableName = "listings",
    indices = [
        Index(value = ["campus_id", "is_boosted", "created_at_epoch_millis"]),
        Index(value = ["campus_id", "listing_type", "is_boosted", "created_at_epoch_millis"]),
        Index(value = ["owner_id"]),
    ],
)
data class ListingEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "campus_id")
    val campusId: String,
    @ColumnInfo(name = "listing_type")
    val listingType: ListingType,
    @ColumnInfo(name = "category")
    val category: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "description")
    val description: String = "",
    @ColumnInfo(name = "condition")
    val condition: ListingCondition? = null,
    @ColumnInfo(name = "price_paise")
    val pricePaise: Long,
    @ColumnInfo(name = "price_unit")
    val priceUnit: PriceUnit = PriceUnit.ITEM,
    @ColumnInfo(name = "is_negotiable")
    val isNegotiable: Boolean = false,
    @ColumnInfo(name = "meetup_or_area")
    val meetupOrArea: String,
    @ColumnInfo(name = "distance_meters")
    val distanceMeters: Int = 0,
    @ColumnInfo(name = "attributes_json")
    val attributes: Map<String, String> = emptyMap(),
    @ColumnInfo(name = "status")
    val status: ListingStatus = ListingStatus.ACTIVE,
    @ColumnInfo(name = "is_boosted")
    val isBoosted: Boolean = false,
    @ColumnInfo(name = "thumbnail_url")
    val thumbnailUrl: String? = null,
    @ColumnInfo(name = "image_urls_json")
    val imageUrls: List<String> = emptyList(),
    @ColumnInfo(name = "owner_role")
    val ownerRole: UserRole = UserRole.STUDENT,
    @ColumnInfo(name = "owner_badge")
    val ownerBadge: String = "",
    @ColumnInfo(name = "owner_name")
    val ownerName: String = "",
    @ColumnInfo(name = "owner_rating_avg")
    val ownerRatingAvg: Double = 0.0,
    @ColumnInfo(name = "owner_rating_count")
    val ownerRatingCount: Int = 0,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long = 0L,
    @ColumnInfo(name = "expires_at_epoch_millis")
    val expiresAtEpochMillis: Long? = null,
    @ColumnInfo(name = "reserved_until_epoch_millis")
    val reservedUntilEpochMillis: Long? = null,
    @ColumnInfo(name = "boosted_until_epoch_millis")
    val boostedUntilEpochMillis: Long? = null,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long = 0L,
)

/**
 * Offline listing draft queued for WorkManager compression & upload.
 */
@Entity(
    tableName = "draft_listings",
    indices = [
        Index(value = ["owner_id", "updated_at_epoch_millis"]),
    ],
)
data class DraftListingEntity(
    @PrimaryKey
    @ColumnInfo(name = "local_id")
    val localId: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "remote_listing_id")
    val remoteListingId: String? = null,
    @ColumnInfo(name = "campus_id")
    val campusId: String,
    @ColumnInfo(name = "listing_type")
    val listingType: ListingType,
    @ColumnInfo(name = "category")
    val category: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "description")
    val description: String = "",
    @ColumnInfo(name = "condition")
    val condition: ListingCondition? = null,
    @ColumnInfo(name = "price_paise")
    val pricePaise: Long,
    @ColumnInfo(name = "price_unit")
    val priceUnit: PriceUnit = PriceUnit.ITEM,
    @ColumnInfo(name = "is_negotiable")
    val isNegotiable: Boolean = false,
    @ColumnInfo(name = "meetup_or_area")
    val meetupOrArea: String,
    @ColumnInfo(name = "distance_meters")
    val distanceMeters: Int = 0,
    @ColumnInfo(name = "attributes_json")
    val attributes: Map<String, String> = emptyMap(),
    @ColumnInfo(name = "local_photo_uris_json")
    val localPhotoUris: List<String> = emptyList(),
    @ColumnInfo(name = "remote_image_paths_json")
    val remoteImagePaths: List<String> = emptyList(),
    @ColumnInfo(name = "upload_state")
    val uploadState: DraftUploadState = DraftUploadState.LOCAL_DRAFT,
    @ColumnInfo(name = "error_message")
    val errorMessage: String? = null,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long = 0L,
)

/**
 * User-scoped listing bookmark cache.
 */
@Entity(
    tableName = "bookmarks",
    primaryKeys = ["user_id", "listing_id"],
    indices = [
        Index(value = ["user_id"]),
        Index(value = ["listing_id"]),
    ],
)
data class BookmarkEntity(
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "listing_id")
    val listingId: String,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long,
)

/**
 * Cached chat message row. Deliberately contains zero phone fields.
 */
@Entity(
    tableName = "cached_messages",
    indices = [
        Index(value = ["conversation_id", "created_at_epoch_millis"]),
    ],
)
data class CachedMessageEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "conversation_id")
    val conversationId: String,
    @ColumnInfo(name = "sender_id")
    val senderId: String,
    @ColumnInfo(name = "msg_type")
    val msgType: MsgType,
    @ColumnInfo(name = "body")
    val body: String,
    @ColumnInfo(name = "offer_id")
    val offerId: String? = null,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long,
)

/** Maps a cached [ListingEntity] to a domain [ListingSummary]. */
fun ListingEntity.toDomainSummary(isBookmarked: Boolean = false): ListingSummary = ListingSummary(
    id = id,
    ownerId = ownerId,
    campusId = campusId,
    listingType = listingType,
    category = category,
    title = title,
    condition = condition,
    pricePaise = pricePaise,
    priceUnit = priceUnit,
    isNegotiable = isNegotiable,
    meetupOrArea = meetupOrArea,
    distanceMeters = distanceMeters,
    attributes = attributes,
    status = status,
    isBoosted = isBoosted,
    thumbnailUrl = thumbnailUrl,
    imageUrls = imageUrls,
    ownerRole = ownerRole,
    ownerBadge = ownerBadge,
    ownerName = ownerName,
    ownerRatingAvg = ownerRatingAvg,
    isBookmarked = isBookmarked,
    createdAt = createdAtEpochMillis,
    expiresAt = expiresAtEpochMillis,
    reservedUntil = reservedUntilEpochMillis,
    boostedUntil = boostedUntilEpochMillis,
)

/** Maps a domain [ListingSummary] into a Room [ListingEntity]. */
fun ListingSummary.toEntity(
    description: String = "",
    ownerRatingCount: Int = 0,
    updatedAtEpochMillis: Long = createdAt,
): ListingEntity = ListingEntity(
    id = id,
    ownerId = ownerId,
    campusId = campusId,
    listingType = listingType,
    category = category,
    title = title,
    description = description,
    condition = condition,
    pricePaise = pricePaise,
    priceUnit = priceUnit,
    isNegotiable = isNegotiable,
    meetupOrArea = meetupOrArea,
    distanceMeters = distanceMeters,
    attributes = attributes,
    status = status,
    isBoosted = isBoosted,
    thumbnailUrl = thumbnailUrl,
    imageUrls = imageUrls,
    ownerRole = ownerRole,
    ownerBadge = ownerBadge,
    ownerName = ownerName,
    ownerRatingAvg = ownerRatingAvg,
    ownerRatingCount = ownerRatingCount,
    createdAtEpochMillis = createdAt,
    expiresAtEpochMillis = expiresAt,
    reservedUntilEpochMillis = reservedUntil,
    boostedUntilEpochMillis = boostedUntil,
    updatedAtEpochMillis = updatedAtEpochMillis,
)

/** Maps a Room [DraftListingEntity] to a domain [DraftListing]. */
fun DraftListingEntity.toDomain(): DraftListing = DraftListing(
    localId = localId,
    input = CreateListingInput(
        id = remoteListingId,
        campusId = campusId,
        listingType = listingType,
        category = category,
        title = title,
        description = description,
        condition = condition,
        pricePaise = pricePaise,
        priceUnit = priceUnit,
        isNegotiable = isNegotiable,
        meetupOrArea = meetupOrArea,
        distanceMeters = distanceMeters,
        attributes = attributes,
        localPhotoUris = localPhotoUris,
        remoteImagePaths = remoteImagePaths,
    ),
    uploadState = uploadState,
    errorMessage = errorMessage,
    updatedAt = updatedAtEpochMillis,
)

/** Maps a domain [DraftListing] to a Room [DraftListingEntity] owned by [ownerId]. */
fun DraftListing.toEntity(ownerId: String): DraftListingEntity = DraftListingEntity(
    localId = localId,
    ownerId = ownerId,
    remoteListingId = input.id,
    campusId = input.campusId,
    listingType = input.listingType,
    category = input.category,
    title = input.title,
    description = input.description,
    condition = input.condition,
    pricePaise = input.pricePaise,
    priceUnit = input.priceUnit,
    isNegotiable = input.isNegotiable,
    meetupOrArea = input.meetupOrArea,
    distanceMeters = input.distanceMeters,
    attributes = input.attributes,
    localPhotoUris = input.localPhotoUris,
    remoteImagePaths = input.remoteImagePaths,
    uploadState = uploadState,
    errorMessage = errorMessage,
    updatedAtEpochMillis = updatedAt,
)

/** Maps a Room [CachedMessageEntity] to a domain [ChatMessage]. */
fun CachedMessageEntity.toDomain(): ChatMessage = ChatMessage(
    id = id,
    conversationId = conversationId,
    senderId = senderId,
    msgType = msgType,
    body = body,
    offerId = offerId,
    offer = null,
    createdAt = createdAtEpochMillis,
)

/** Maps a domain [ChatMessage] to a Room [CachedMessageEntity]. */
fun ChatMessage.toEntity(): CachedMessageEntity = CachedMessageEntity(
    id = id,
    conversationId = conversationId,
    senderId = senderId,
    msgType = msgType,
    body = body,
    offerId = offerId,
    createdAtEpochMillis = createdAt,
)
