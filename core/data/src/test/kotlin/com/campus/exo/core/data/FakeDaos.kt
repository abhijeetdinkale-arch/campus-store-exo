package com.campus.exo.core.data

import com.campus.exo.core.database.dao.BookmarkDao
import com.campus.exo.core.database.dao.ChatCacheDao
import com.campus.exo.core.database.dao.DraftDao
import com.campus.exo.core.database.dao.ListingDao
import com.campus.exo.core.database.entity.BookmarkEntity
import com.campus.exo.core.database.entity.CachedMessageEntity
import com.campus.exo.core.database.entity.DraftListingEntity
import com.campus.exo.core.database.entity.ListingEntity
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class InMemoryListingDao : ListingDao {
    private val rows = MutableStateFlow<Map<String, ListingEntity>>(emptyMap())

    override fun observeByCampus(campusId: String): Flow<List<ListingEntity>> =
        rows.map { map ->
            map.values
                .filter { it.campusId == campusId }
                .sortedWith(
                    compareByDescending<ListingEntity> { it.isBoosted }
                        .thenByDescending { it.createdAtEpochMillis },
                )
        }

    override fun observeByCampusAndType(
        campusId: String,
        listingType: ListingType,
    ): Flow<List<ListingEntity>> =
        observeByCampus(campusId).map { list -> list.filter { it.listingType == listingType } }

    override fun observeByOwner(ownerId: String): Flow<List<ListingEntity>> =
        rows.map { map ->
            map.values
                .filter { it.ownerId == ownerId }
                .sortedByDescending { it.createdAtEpochMillis }
        }

    override fun observeById(listingId: String): Flow<ListingEntity?> =
        rows.map { map -> map[listingId] }

    override suspend fun getById(listingId: String): ListingEntity? = rows.value[listingId]

    override suspend fun upsert(listing: ListingEntity) {
        rows.update { it + (listing.id to listing) }
    }

    override suspend fun upsertAll(listings: List<ListingEntity>) {
        rows.update { existing -> existing + listings.associateBy { it.id } }
    }

    override suspend fun deleteByCampus(campusId: String) {
        rows.update { existing -> existing.filterValues { it.campusId != campusId } }
    }

    override suspend fun deleteFeedCacheForCampus(campusId: String) {
        rows.update { existing ->
            existing.filterValues { entity ->
                !(entity.campusId == campusId && (entity.status == ListingStatus.ACTIVE || entity.status == ListingStatus.RESERVED))
            }
        }
    }

    override suspend fun deleteByOwner(ownerId: String) {
        rows.update { existing -> existing.filterValues { it.ownerId != ownerId } }
    }

    override suspend fun deleteById(listingId: String) {
        rows.update { existing -> existing - listingId }
    }

    override suspend fun clearAll() {
        rows.value = emptyMap()
    }

    override suspend fun replaceForCampus(campusId: String, listings: List<ListingEntity>) {
        rows.update { existing ->
            existing.filterValues { it.campusId != campusId } + listings.associateBy { it.id }
        }
    }

    override suspend fun replaceFeedForCampus(campusId: String, listings: List<ListingEntity>) {
        deleteFeedCacheForCampus(campusId)
        upsertAll(listings)
    }

    override suspend fun replaceForOwner(ownerId: String, listings: List<ListingEntity>) {
        deleteByOwner(ownerId)
        upsertAll(listings)
    }
}

internal class InMemoryDraftDao : DraftDao {
    private val rows = MutableStateFlow<Map<String, DraftListingEntity>>(emptyMap())

    override fun observeDrafts(ownerId: String): Flow<List<DraftListingEntity>> =
        rows.map { map ->
            map.values
                .filter { it.ownerId == ownerId }
                .sortedByDescending { it.updatedAtEpochMillis }
        }

    override suspend fun upsertDraft(draft: DraftListingEntity) {
        rows.update { it + (draft.localId to draft) }
    }

    override suspend fun updateUploadState(
        localId: String,
        uploadState: DraftUploadState,
        errorMessage: String?,
        updatedAtEpochMillis: Long,
    ) {
        rows.update { existing ->
            val current = existing[localId] ?: return@update existing
            existing + (
                localId to current.copy(
                    uploadState = uploadState,
                    errorMessage = errorMessage,
                    updatedAtEpochMillis = updatedAtEpochMillis,
                )
            )
        }
    }

    override suspend fun getDraftById(localId: String): DraftListingEntity? = rows.value[localId]

    override suspend fun deleteDraft(localId: String) {
        rows.update { it - localId }
    }
}

internal class InMemoryBookmarkDao : BookmarkDao {
    private val rows = MutableStateFlow<Map<Pair<String, String>, BookmarkEntity>>(emptyMap())

    override fun observeBookmarkIds(userId: String): Flow<List<String>> =
        rows.map { map ->
            map.values
                .filter { it.userId == userId }
                .sortedByDescending { it.createdAtEpochMillis }
                .map { it.listingId }
        }

    override suspend fun insertBookmark(bookmark: BookmarkEntity) {
        rows.update { it + ((bookmark.userId to bookmark.listingId) to bookmark) }
    }

    override suspend fun deleteBookmark(userId: String, listingId: String) {
        rows.update { it - (userId to listingId) }
    }

    override suspend fun isBookmarked(userId: String, listingId: String): Boolean =
        (userId to listingId) in rows.value

    override suspend fun clearAll() {
        rows.value = emptyMap()
    }
}

internal class InMemoryChatCacheDao : ChatCacheDao {
    private val rows = MutableStateFlow<Map<String, CachedMessageEntity>>(emptyMap())

    override fun observeMessages(conversationId: String): Flow<List<CachedMessageEntity>> =
        rows.map { map ->
            map.values
                .filter { it.conversationId == conversationId }
                .sortedBy { it.createdAtEpochMillis }
        }

    override suspend fun upsertMessages(messages: List<CachedMessageEntity>) {
        rows.update { existing -> existing + messages.associateBy { it.id } }
    }

    override suspend fun upsertMessage(message: CachedMessageEntity) {
        rows.update { existing -> existing + (message.id to message) }
    }

    override suspend fun clearConversation(conversationId: String) {
        rows.update { existing -> existing.filterValues { it.conversationId != conversationId } }
    }

    override suspend fun clearAll() {
        rows.value = emptyMap()
    }
}
