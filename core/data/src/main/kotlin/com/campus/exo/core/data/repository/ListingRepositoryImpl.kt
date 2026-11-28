package com.campus.exo.core.data.repository

import com.campus.exo.core.data.demo.DemoCampusStore
import com.campus.exo.core.data.worker.ListingUploadScheduler
import com.campus.exo.core.database.dao.BookmarkDao
import com.campus.exo.core.database.dao.DraftDao
import com.campus.exo.core.database.dao.ListingDao
import com.campus.exo.core.database.entity.BookmarkEntity
import com.campus.exo.core.database.entity.DraftListingEntity
import com.campus.exo.core.database.entity.ListingEntity
import com.campus.exo.core.database.entity.toDomain
import com.campus.exo.core.database.entity.toDomainSummary
import com.campus.exo.core.database.entity.toEntity
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.DraftListing
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.model.FeedFilter
import com.campus.exo.core.domain.model.FeedMode
import com.campus.exo.core.domain.model.FeedSourceFilter
import com.campus.exo.core.domain.model.ListingDetail
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.ProfileSummary
import com.campus.exo.core.domain.model.ReportReason
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.repository.ListingRepository
import com.campus.exo.core.domain.validation.ListingValidator
import com.campus.exo.core.network.datasource.AuthRemoteDataSource
import com.campus.exo.core.network.datasource.ListingRemoteDataSource
import com.campus.exo.core.network.dto.ListingDto
import com.campus.exo.core.network.dto.ListingUpdateDto
import com.campus.exo.core.network.dto.ReportInsertDto
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ListingRepositoryImpl @Inject constructor(
    private val listingDao: ListingDao,
    private val draftDao: DraftDao,
    private val bookmarkDao: BookmarkDao,
    private val authRemoteDataSource: AuthRemoteDataSource,
    private val listingRemoteDataSource: ListingRemoteDataSource,
    private val uploadScheduler: ListingUploadScheduler,
    private val demoStore: DemoCampusStore = DemoCampusStore.disabled(),
) : ListingRepository {

    private val detailCache = MutableStateFlow<Map<String, ListingDetail>>(emptyMap())

    override fun observeFeed(filter: FeedFilter): Flow<List<ListingSummary>> = flow {
        val userId = requireAuthenticatedUserId()
        require(filter.campusId.isNotBlank()) { "campusId is required for feed queries" }
        if (demoStore.isDemoActive) {
            listingDao.replaceFeedForCampus(filter.campusId, demoStore.seedEntitiesForCampus(filter.campusId))
        }
        emitAll(
            combine(
                listingDao.observeByCampus(filter.campusId),
                bookmarkDao.observeBookmarkIds(userId),
            ) { entities, bookmarkIds ->
                val bookmarked = bookmarkIds.toHashSet()
                entities
                    .asSequence()
                    .map { it.toDomainSummary(isBookmarked = it.id in bookmarked) }
                    .filter { it.matchesFilter(filter) }
                    .toList()
            },
        )
    }

    override fun observeSaved(campusId: String?): Flow<List<ListingSummary>> = flow {
        val userId = activeUserId()
        if (userId == null) {
            emit(emptyList())
            return@flow
        }
        val sourceFlow = if (!campusId.isNullOrBlank()) {
            combine(
                listingDao.observeByCampus(campusId),
                bookmarkDao.observeBookmarkIds(userId),
            ) { entities, bookmarkIds ->
                val bookmarked = bookmarkIds.toHashSet()
                entities
                    .filter { it.id in bookmarked }
                    .map { it.toDomainSummary(isBookmarked = true) }
            }
        } else {
            bookmarkDao.observeBookmarkIds(userId).map { bookmarkIds ->
                bookmarkIds.mapNotNull { listingId ->
                    listingDao.getById(listingId)?.toDomainSummary(isBookmarked = true)
                }
            }
        }
        emitAll(sourceFlow)
    }

    override fun observeMyListings(): Flow<List<ListingSummary>> = flow {
        val userId = activeUserId()
        if (userId == null) {
            emit(emptyList())
            return@flow
        }
        coroutineScope {
            val syncJob = launch { refreshMyListings() }
            try {
                emitAll(
                    combine(
                        listingDao.observeByOwner(userId),
                        bookmarkDao.observeBookmarkIds(userId),
                    ) { entities, bookmarkIds ->
                        val bookmarked = bookmarkIds.toHashSet()
                        entities.map { it.toDomainSummary(isBookmarked = it.id in bookmarked) }
                    },
                )
            } finally {
                syncJob.cancel()
            }
        }
    }

    override fun observeListingDetail(listingId: String): Flow<ListingDetail?> = flow {
        val userId = activeUserId()
        if (userId == null) {
            emit(null)
            return@flow
        }
        emitAll(
            combine(
                listingDao.observeById(listingId),
                detailCache,
                bookmarkDao.observeBookmarkIds(userId).map { listingId in it },
            ) { entity, cachedMap, isBookmarked ->
                val cached = cachedMap[listingId] ?: if (demoStore.isDemoActive) demoStore.detailsMap.value[listingId] else null
                when {
                    cached != null -> cached.copy(isBookmarked = isBookmarked)
                    entity != null -> entity.toFallbackDetail(isBookmarked)
                    else -> null
                }
            },
        )
    }

    override fun observeDrafts(): Flow<List<DraftListing>> = flow {
        val userId = activeUserId()
        if (userId == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            draftDao.observeDrafts(userId).map { drafts ->
                drafts.map { it.toDomain() }
            },
        )
    }

    override suspend fun refreshFeed(filter: FeedFilter): Result<Unit> {
        val userId = activeUserId()
            ?: return Result.failure(IllegalStateException("Authentication required to read feed"))
        if (filter.campusId.isBlank()) {
            return Result.failure(IllegalArgumentException("campusId is required"))
        }
        if (demoStore.isDemoActive) {
            listingDao.replaceFeedForCampus(filter.campusId, demoStore.seedEntitiesForCampus(filter.campusId))
            return Result.success(Unit)
        }

        val remoteListingsResult = listingRemoteDataSource.fetchCampusListings(filter.campusId)
        val dtos = remoteListingsResult.getOrElse { return Result.failure(it) }

        val entities = dtos.map { it.toCachedEntity(listingRemoteDataSource::resolveListingImageUrl) }
        listingDao.replaceFeedForCampus(filter.campusId, entities)

        val remoteBookmarks = listingRemoteDataSource.fetchUserBookmarks(userId).getOrNull()
        if (remoteBookmarks != null) {
            val remoteBookmarkedIds = remoteBookmarks.map { it.listingId }.toHashSet()
            entities.forEach { entity ->
                val existsLocally = bookmarkDao.isBookmarked(userId, entity.id)
                if (entity.id in remoteBookmarkedIds && !existsLocally) {
                    bookmarkDao.insertBookmark(
                        BookmarkEntity(
                            userId = userId,
                            listingId = entity.id,
                            createdAtEpochMillis = System.currentTimeMillis(),
                        ),
                    )
                } else if (entity.id !in remoteBookmarkedIds && existsLocally) {
                    bookmarkDao.deleteBookmark(userId, entity.id)
                }
            }
        }
        return Result.success(Unit)
    }

    override suspend fun refreshMyListings(): Result<Unit> {
        val userId = activeUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (demoStore.isDemoActive) return Result.success(Unit)
        val dtos = listingRemoteDataSource.fetchMyListings(userId)
            .getOrElse { return Result.failure(it) }
        val entities = dtos.map { it.toCachedEntity(listingRemoteDataSource::resolveListingImageUrl) }
        listingDao.replaceForOwner(userId, entities)
        return Result.success(Unit)
    }

    override suspend fun getListingDetail(listingId: String): Result<ListingDetail> {
        val userId = activeUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (listingId.isBlank()) {
            return Result.failure(IllegalArgumentException("listingId cannot be blank"))
        }
        if (demoStore.isDemoActive) {
            val detail = demoStore.detailsMap.value[listingId]
                ?: return Result.failure(NoSuchElementException("Listing $listingId not found"))
            val isBookmarked = bookmarkDao.isBookmarked(userId, listingId)
            return Result.success(detail.copy(isBookmarked = isBookmarked))
        }

        val remote = listingRemoteDataSource.fetchListingDetail(listingId)
            .getOrElse { return Result.failure(it) }
            ?: return Result.failure(NoSuchElementException("Listing $listingId not found"))

        val isBookmarked = bookmarkDao.isBookmarked(userId, listingId)
        val detail = remote.toDomainDetail(
            isBookmarked = isBookmarked,
            urlResolver = listingRemoteDataSource::resolveListingImageUrl,
        )
        listingDao.upsert(remote.toCachedEntity(listingRemoteDataSource::resolveListingImageUrl))
        detailCache.update { it + (listingId to detail) }
        return Result.success(detail)
    }

    override suspend fun toggleBookmark(listingId: String): Result<Boolean> {
        val userId = activeUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (listingId.isBlank()) {
            return Result.failure(IllegalArgumentException("listingId cannot be blank"))
        }

        val currentlyBookmarked = bookmarkDao.isBookmarked(userId, listingId)
        if (demoStore.isDemoActive) {
            return if (currentlyBookmarked) {
                bookmarkDao.deleteBookmark(userId, listingId)
                Result.success(false)
            } else {
                bookmarkDao.insertBookmark(
                    BookmarkEntity(
                        userId = userId,
                        listingId = listingId,
                        createdAtEpochMillis = System.currentTimeMillis(),
                    ),
                )
                Result.success(true)
            }
        }
        return if (currentlyBookmarked) {
            listingRemoteDataSource.removeBookmark(userId, listingId).map {
                bookmarkDao.deleteBookmark(userId, listingId)
                false
            }
        } else {
            listingRemoteDataSource.addBookmark(userId, listingId).map {
                bookmarkDao.insertBookmark(
                    BookmarkEntity(
                        userId = userId,
                        listingId = listingId,
                        createdAtEpochMillis = System.currentTimeMillis(),
                    ),
                )
                true
            }
        }
    }

    override suspend fun saveDraftAndEnqueueUpload(input: CreateListingInput): Result<String> {
        val userId = activeUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (demoStore.isDemoActive) {
            val validation = ListingValidator.validate(input, demoStore.guestProfile.role)
            if (!validation.isValid) {
                return Result.failure(IllegalArgumentException(validation.errors.values.first()))
            }
            val created = demoStore.addLocalListing(input)
            listingDao.replaceFeedForCampus(created.campus.id, demoStore.seedEntitiesForCampus(created.campus.id))
            return Result.success(created.id)
        }
        val role = authRemoteDataSource.fetchProfile(userId)
            .getOrNull()
            ?.let { dto -> UserRole.entries.firstOrNull { it.name == dto.role } }
            ?: return Result.failure(IllegalStateException("User profile required before posting"))

        val validation = ListingValidator.validate(input, role)
        if (!validation.isValid) {
            val firstError = validation.errors.values.firstOrNull() ?: "Invalid listing input"
            return Result.failure(IllegalArgumentException(firstError))
        }

        val localId = input.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val draftEntity = DraftListingEntity(
            localId = localId,
            ownerId = userId,
            remoteListingId = input.id,
            campusId = input.campusId,
            listingType = input.listingType,
            category = input.category.trim(),
            title = input.title.trim(),
            description = input.description.trim(),
            condition = input.condition,
            pricePaise = input.pricePaise,
            priceUnit = input.priceUnit,
            isNegotiable = input.isNegotiable,
            meetupOrArea = input.meetupOrArea.trim(),
            distanceMeters = input.distanceMeters,
            attributes = input.attributes,
            localPhotoUris = input.localPhotoUris,
            remoteImagePaths = input.remoteImagePaths,
            uploadState = DraftUploadState.PENDING_UPLOAD,
            errorMessage = null,
            updatedAtEpochMillis = System.currentTimeMillis(),
        )
        draftDao.upsertDraft(draftEntity)
        uploadScheduler.enqueueUpload(localId)
        return Result.success(localId)
    }

    override suspend fun retryDraftUpload(localDraftId: String): Result<Unit> {
        val userId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        val draft = draftDao.getDraftById(localDraftId)
            ?: return Result.failure(NoSuchElementException("Draft $localDraftId not found"))
        if (draft.ownerId != userId) {
            return Result.failure(SecurityException("Cannot retry another user's draft"))
        }
        draftDao.updateUploadState(localDraftId, DraftUploadState.PENDING_UPLOAD, null)
        uploadScheduler.enqueueUpload(localDraftId)
        return Result.success(Unit)
    }

    override suspend fun updateListing(listingId: String, input: CreateListingInput): Result<ListingDetail> {
        val userId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        val role = authRemoteDataSource.fetchProfile(userId)
            .getOrNull()
            ?.let { dto -> UserRole.entries.firstOrNull { it.name == dto.role } }
            ?: return Result.failure(IllegalStateException("User profile required"))

        val validation = ListingValidator.validate(input, role)
        if (!validation.isValid) {
            return Result.failure(IllegalArgumentException(validation.errors.values.first()))
        }

        val dto = ListingUpdateDto(
            category = input.category.trim(),
            title = input.title.trim(),
            description = input.description.trim(),
            condition = input.condition?.name,
            pricePaise = input.pricePaise,
            priceUnit = input.priceUnit.name,
            isNegotiable = input.isNegotiable,
            meetupOrArea = input.meetupOrArea.trim(),
            distanceMeters = input.distanceMeters,
            attributes = input.attributes,
        )
        return listingRemoteDataSource.updateListing(listingId, dto).map { updated ->
            val isBookmarked = bookmarkDao.isBookmarked(userId, listingId)
            val detail = updated.toDomainDetail(
                isBookmarked = isBookmarked,
                urlResolver = listingRemoteDataSource::resolveListingImageUrl,
            )
            listingDao.upsert(updated.toCachedEntity(listingRemoteDataSource::resolveListingImageUrl))
            detailCache.update { it + (listingId to detail) }
            detail
        }
    }

    override suspend fun deleteListing(listingId: String): Result<Unit> {
        authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        return listingRemoteDataSource.deleteListing(listingId).onSuccess {
            listingDao.deleteById(listingId)
            detailCache.update { it - listingId }
        }
    }

    override suspend fun relistListing(listingId: String): Result<Unit> {
        authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        return listingRemoteDataSource.relistListing(listingId).onSuccess {
            listingRemoteDataSource.fetchListingDetail(listingId).getOrNull()?.let { refreshed ->
                listingDao.upsert(refreshed.toCachedEntity(listingRemoteDataSource::resolveListingImageUrl))
            }
        }
    }

    override suspend fun reportListing(
        listingId: String,
        reason: ReportReason,
        details: String?,
    ): Result<Unit> {
        val userId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        val reasonText = buildString {
            append(reason.label)
            if (!details.isNullOrBlank()) {
                append(": ")
                append(details.trim())
            }
        }
        return listingRemoteDataSource.reportListing(
            ReportInsertDto(
                reporterId = userId,
                targetListingId = listingId,
                reason = reasonText,
            ),
        )
    }

    private fun activeUserId(): String? =
        if (demoStore.isDemoActive && demoStore.guestSessionEnabled.value) {
            demoStore.guestProfile.id
        } else {
            authRemoteDataSource.currentUserId()
        }

    private fun requireAuthenticatedUserId(): String =
        activeUserId()
            ?: throw IllegalStateException("Authentication required to read feed")

    private fun ListingSummary.matchesFilter(filter: FeedFilter): Boolean {
        if (campusId != filter.campusId) return false
        if (status != ListingStatus.ACTIVE && status != ListingStatus.RESERVED) return false

        val matchesTypeOrMode = if (filter.listingTypes.isNotEmpty()) {
            listingType in filter.listingTypes
        } else {
            when (filter.mode) {
                FeedMode.RENT -> listingType != ListingType.P2P_SELL
                FeedMode.BUY -> listingType == ListingType.P2P_SELL
                FeedMode.SELL -> listingType.isP2p
            }
        }
        if (!matchesTypeOrMode) return false

        val matchesSource = when (filter.source) {
            FeedSourceFilter.ALL -> true
            FeedSourceFilter.STUDENTS -> listingType.isP2p
            FeedSourceFilter.LOCAL_PARTNERS -> listingType.isVendor
        }
        if (!matchesSource) return false

        val filterCategory = filter.category?.trim()?.takeIf { it.isNotEmpty() }
        if (filterCategory != null && !category.equals(filterCategory, ignoreCase = true)) {
            return false
        }
        filter.distance.maxMeters?.let { maxMeters ->
            if (distanceMeters > maxMeters) return false
        }
        if (filter.searchQuery.isNotBlank()) {
            val q = filter.searchQuery.trim()
            val hit = title.contains(q, ignoreCase = true) ||
                category.contains(q, ignoreCase = true) ||
                meetupOrArea.contains(q, ignoreCase = true) ||
                ownerName.contains(q, ignoreCase = true)
            if (!hit) return false
        }
        filter.minPricePaise?.let { min ->
            if (pricePaise < min) return false
        }
        filter.maxPricePaise?.let { max ->
            if (pricePaise > max) return false
        }
        filter.condition?.let { cond ->
            if (condition != cond) return false
        }
        filter.targetYear?.let { year ->
            val attrYear = attributes["target_year"]?.toIntOrNull() ?: attributes["year"]?.toIntOrNull()
            if (attrYear != year) return false
        }
        val filterGender = filter.genderPreference?.trim()?.takeIf { it.isNotEmpty() }
        if (filterGender != null) {
            val attrGender = attributes["gender"]
            if (!attrGender.equals(filterGender, ignoreCase = true)) return false
        }
        val filterOccupancy = filter.occupancy?.trim()?.takeIf { it.isNotEmpty() }
        if (filterOccupancy != null) {
            val attrOccupancy = attributes["occupancy"]
            if (!attrOccupancy.equals(filterOccupancy, ignoreCase = true)) return false
        }
        return true
    }

    private fun ListingEntity.toFallbackDetail(isBookmarked: Boolean): ListingDetail =
        ListingDetail(
            id = id,
            owner = ProfileSummary(
                id = ownerId,
                role = ownerRole,
                fullName = ownerName,
                ratingAvg = ownerRatingAvg,
                ratingCount = ownerRatingCount,
            ),
            campus = Campus(
                id = campusId,
                name = "",
                city = "",
                state = "",
            ),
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
            boostedUntil = boostedUntilEpochMillis,
            reservedUntil = reservedUntilEpochMillis,
            expiresAt = expiresAtEpochMillis,
            imageUrls = imageUrls,
            isBookmarked = isBookmarked,
            createdAt = createdAtEpochMillis,
            updatedAt = updatedAtEpochMillis,
        )
}

internal fun ListingDto.toCachedEntity(urlResolver: (String) -> String): ListingEntity =
    toDomainSummary(urlResolver = urlResolver).toEntity(
        description = description,
        ownerRatingCount = owner?.ratingCount ?: 0,
        updatedAtEpochMillis = com.campus.exo.core.network.dto.parseSupabaseTimestampMillis(updatedAt),
    )
