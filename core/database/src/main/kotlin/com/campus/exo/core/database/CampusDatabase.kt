package com.campus.exo.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.campus.exo.core.database.dao.BookmarkDao
import com.campus.exo.core.database.dao.ChatCacheDao
import com.campus.exo.core.database.dao.DraftDao
import com.campus.exo.core.database.dao.ListingDao
import com.campus.exo.core.database.entity.BookmarkEntity
import com.campus.exo.core.database.entity.CachedMessageEntity
import com.campus.exo.core.database.entity.DraftListingEntity
import com.campus.exo.core.database.entity.ListingEntity
import kotlinx.serialization.json.Json

/**
 * Room [TypeConverter]s backed by Kotlinx Serialization for structured attributes and photo lists.
 */
class CampusTypeConverters {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @TypeConverter
    fun fromStringList(value: List<String>): String = json.encodeToString(value)

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isBlank()) emptyList() else json.decodeFromString(value)

    @TypeConverter
    fun fromStringMap(value: Map<String, String>): String = json.encodeToString(value)

    @TypeConverter
    fun toStringMap(value: String): Map<String, String> =
        if (value.isBlank()) emptyMap() else json.decodeFromString(value)
}

/**
 * Local Room database storing campus-scoped listing caches, offline drafts, bookmarks, and messages.
 */
@Database(
    entities = [
        ListingEntity::class,
        DraftListingEntity::class,
        BookmarkEntity::class,
        CachedMessageEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(CampusTypeConverters::class)
abstract class CampusDatabase : RoomDatabase() {
    abstract fun listingDao(): ListingDao
    abstract fun draftDao(): DraftDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun chatCacheDao(): ChatCacheDao

    companion object {
        const val DATABASE_NAME = "campus_exo.db"
    }
}
