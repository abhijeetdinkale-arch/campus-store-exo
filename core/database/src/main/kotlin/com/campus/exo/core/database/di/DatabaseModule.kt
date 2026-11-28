package com.campus.exo.core.database.di

import android.content.Context
import androidx.room.Room
import com.campus.exo.core.database.CampusDatabase
import com.campus.exo.core.database.dao.BookmarkDao
import com.campus.exo.core.database.dao.ChatCacheDao
import com.campus.exo.core.database.dao.DraftDao
import com.campus.exo.core.database.dao.ListingDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt bindings for [CampusDatabase] and all Room DAOs.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideCampusDatabase(
        @ApplicationContext context: Context,
    ): CampusDatabase = Room.databaseBuilder(
        context,
        CampusDatabase::class.java,
        CampusDatabase.DATABASE_NAME,
    )
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    @Provides
    fun provideListingDao(database: CampusDatabase): ListingDao = database.listingDao()

    @Provides
    fun provideDraftDao(database: CampusDatabase): DraftDao = database.draftDao()

    @Provides
    fun provideBookmarkDao(database: CampusDatabase): BookmarkDao = database.bookmarkDao()

    @Provides
    fun provideChatCacheDao(database: CampusDatabase): ChatCacheDao = database.chatCacheDao()
}
