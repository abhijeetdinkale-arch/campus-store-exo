package com.campus.exo.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.campus.exo.core.database.entity.BookmarkEntity
import com.campus.exo.core.database.entity.CachedMessageEntity
import com.campus.exo.core.database.entity.DraftListingEntity
import com.campus.exo.core.database.entity.ListingEntity
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.model.ListingType
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for campus-scoped marketplace feed and detail caching.
 */
@Dao
interface ListingDao {

    @Query(
        """
        SELECT * FROM listings
        WHERE campus_id = :campusId
        ORDER BY is_boosted DESC, created_at_epoch_millis DESC
        """,
    )
    fun observeByCampus(campusId: String): Flow<List<ListingEntity>>

    @Query(
        """
        SELECT * FROM listings
        WHERE campus_id = :campusId AND listing_type = :listingType
        ORDER BY is_boosted DESC, created_at_epoch_millis DESC
        """,
    )
    fun observeByCampusAndType(campusId: String, listingType: ListingType): Flow<List<ListingEntity>>

    @Query(
        """
        SELECT * FROM listings
        WHERE owner_id = :ownerId
        ORDER BY created_at_epoch_millis DESC
        """,
    )
    fun observeByOwner(ownerId: String): Flow<List<ListingEntity>>

    @Query("SELECT * FROM listings WHERE id = :listingId LIMIT 1")
    fun observeById(listingId: String): Flow<ListingEntity?>

    @Query("SELECT * FROM listings WHERE id = :listingId LIMIT 1")
    suspend fun getById(listingId: String): ListingEntity?

    @Upsert
    suspend fun upsert(listing: ListingEntity)

    @Upsert
    suspend fun upsertAll(listings: List<ListingEntity>)

    @Query("DELETE FROM listings WHERE campus_id = :campusId")
    suspend fun deleteByCampus(campusId: String)

    @Query("DELETE FROM listings WHERE campus_id = :campusId AND status IN ('ACTIVE', 'RESERVED')")
    suspend fun deleteFeedCacheForCampus(campusId: String)

    @Query("DELETE FROM listings WHERE owner_id = :ownerId")
    suspend fun deleteByOwner(ownerId: String)

    @Query("DELETE FROM listings WHERE id = :listingId")
    suspend fun deleteById(listingId: String)

    @Query("DELETE FROM listings")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceForCampus(campusId: String, listings: List<ListingEntity>) {
        deleteByCampus(campusId)
        upsertAll(listings)
    }

    @Transaction
    suspend fun replaceFeedForCampus(campusId: String, listings: List<ListingEntity>) {
        deleteFeedCacheForCampus(campusId)
        upsertAll(listings)
    }

    @Transaction
    suspend fun replaceForOwner(ownerId: String, listings: List<ListingEntity>) {
        deleteByOwner(ownerId)
        upsertAll(listings)
    }
}

/**
 * Room DAO for offline listing drafts and WorkManager upload state transitions.
 */
@Dao
interface DraftDao {

    @Query(
        """
        SELECT * FROM draft_listings
        WHERE owner_id = :ownerId
        ORDER BY updated_at_epoch_millis DESC
        """,
    )
    fun observeDrafts(ownerId: String): Flow<List<DraftListingEntity>>

    @Upsert
    suspend fun upsertDraft(draft: DraftListingEntity)

    @Query(
        """
        UPDATE draft_listings
        SET upload_state = :uploadState,
            error_message = :errorMessage,
            updated_at_epoch_millis = :updatedAtEpochMillis
        WHERE local_id = :localId
        """,
    )
    suspend fun updateUploadState(
        localId: String,
        uploadState: DraftUploadState,
        errorMessage: String? = null,
        updatedAtEpochMillis: Long = System.currentTimeMillis(),
    )

    @Query("SELECT * FROM draft_listings WHERE local_id = :localId LIMIT 1")
    suspend fun getDraftById(localId: String): DraftListingEntity?

    @Query("DELETE FROM draft_listings WHERE local_id = :localId")
    suspend fun deleteDraft(localId: String)
}

/**
 * Room DAO for user-scoped listing bookmarks.
 */
@Dao
interface BookmarkDao {

    @Query(
        """
        SELECT listing_id FROM bookmarks
        WHERE user_id = :userId
        ORDER BY created_at_epoch_millis DESC
        """,
    )
    fun observeBookmarkIds(userId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE user_id = :userId AND listing_id = :listingId")
    suspend fun deleteBookmark(userId: String, listingId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE user_id = :userId AND listing_id = :listingId)")
    suspend fun isBookmarked(userId: String, listingId: String): Boolean

    @Query("DELETE FROM bookmarks")
    suspend fun clearAll()
}

/**
 * Room DAO for caching conversation messages offline.
 */
@Dao
interface ChatCacheDao {

    @Query(
        """
        SELECT * FROM cached_messages
        WHERE conversation_id = :conversationId
        ORDER BY created_at_epoch_millis ASC
        """,
    )
    fun observeMessages(conversationId: String): Flow<List<CachedMessageEntity>>

    @Upsert
    suspend fun upsertMessages(messages: List<CachedMessageEntity>)

    @Upsert
    suspend fun upsertMessage(message: CachedMessageEntity)

    @Query("DELETE FROM cached_messages WHERE conversation_id = :conversationId")
    suspend fun clearConversation(conversationId: String)

    @Query("DELETE FROM cached_messages")
    suspend fun clearAll()
}
