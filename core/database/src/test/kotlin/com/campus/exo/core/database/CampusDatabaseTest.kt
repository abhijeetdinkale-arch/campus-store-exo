package com.campus.exo.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.campus.exo.core.database.entity.BookmarkEntity
import com.campus.exo.core.database.entity.CachedMessageEntity
import com.campus.exo.core.database.entity.DraftListingEntity
import com.campus.exo.core.database.entity.ListingEntity
import com.campus.exo.core.database.entity.toDomain
import com.campus.exo.core.database.entity.toDomainSummary
import com.campus.exo.core.database.entity.toEntity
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class CampusDatabaseTest {

    private lateinit var context: Context
    private lateinit var database: CampusDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, CampusDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        if (::database.isInitialized) {
            database.close()
        }
    }

    @Test
    fun observeByCampus_andListingType_scopesToCampusAndOrdersBoostedFirst() = runTest {
        val listingDao = database.listingDao()
        val listings = listOf(
            sampleListing(
                id = "l-old-normal",
                campusId = "campus-a",
                listingType = ListingType.VENDOR_ROOM,
                isBoosted = false,
                createdAtEpochMillis = 1_000L,
            ),
            sampleListing(
                id = "l-new-normal",
                campusId = "campus-a",
                listingType = ListingType.VENDOR_ROOM,
                isBoosted = false,
                createdAtEpochMillis = 3_000L,
            ),
            sampleListing(
                id = "l-boosted",
                campusId = "campus-a",
                listingType = ListingType.VENDOR_ROOM,
                isBoosted = true,
                createdAtEpochMillis = 500L,
            ),
            sampleListing(
                id = "l-other-type",
                campusId = "campus-a",
                listingType = ListingType.P2P_SELL,
                isBoosted = true,
                createdAtEpochMillis = 4_000L,
            ),
            sampleListing(
                id = "l-other-campus",
                campusId = "campus-b",
                listingType = ListingType.VENDOR_ROOM,
                isBoosted = true,
                createdAtEpochMillis = 5_000L,
            ),
        )

        listingDao.upsertAll(listings)

        val allCampusA = listingDao.observeByCampus("campus-a").first()
        assertEquals(
            listOf("l-other-type", "l-boosted", "l-new-normal", "l-old-normal"),
            allCampusA.map { it.id },
        )

        val campusARooms = listingDao.observeByCampusAndType("campus-a", ListingType.VENDOR_ROOM).first()
        assertEquals(
            listOf("l-boosted", "l-new-normal", "l-old-normal"),
            campusARooms.map { it.id },
        )

        val fetched = listingDao.getById("l-boosted")
        assertNotNull(fetched)
        assertEquals(mapOf("AC" to "Yes", "Occupancy" to "Single"), fetched?.attributes)
        assertEquals(listOf("https://cdn.example.com/1.webp"), fetched?.imageUrls)

        // replaceForCampus replaces only campus-a rows and preserves campus-b rows.
        listingDao.replaceForCampus(
            campusId = "campus-a",
            listings = listOf(
                sampleListing(
                    id = "l-replaced",
                    campusId = "campus-a",
                    listingType = ListingType.P2P_RENT,
                    isBoosted = false,
                    createdAtEpochMillis = 9_000L,
                ),
            ),
        )
        assertEquals(listOf("l-replaced"), listingDao.observeByCampus("campus-a").first().map { it.id })
        assertEquals(listOf("l-other-campus"), listingDao.observeByCampus("campus-b").first().map { it.id })
    }

    @Test
    fun draftListing_withLocalPhotos_survivesDbReopen_andUpdatesUploadState() = runTest {
        val dbFile: File = context.getDatabasePath("draft_persistence_test.db")
        if (dbFile.exists()) dbFile.delete()

        val db1 = Room.databaseBuilder(context, CampusDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()

        val draft = DraftListingEntity(
            localId = "draft-1",
            ownerId = "user-1",
            campusId = "campus-a",
            listingType = ListingType.P2P_SELL,
            category = "Books",
            title = "Discrete Mathematics Textbook",
            description = "Clean copy with no markings",
            condition = ListingCondition.LIKE_NEW,
            pricePaise = 45_000L,
            priceUnit = PriceUnit.ITEM,
            isNegotiable = true,
            meetupOrArea = "Main Library",
            distanceMeters = 200,
            attributes = linkedMapOf("Edition" to "8th", "Subject" to "CSE"),
            localPhotoUris = listOf("content://media/photo/1", "content://media/photo/2"),
            remoteImagePaths = emptyList(),
            uploadState = DraftUploadState.PENDING_UPLOAD,
            errorMessage = "Waiting for network",
            updatedAtEpochMillis = 10_000L,
        )

        db1.draftDao().upsertDraft(draft)
        db1.close()

        // Re-open the file-backed database and verify persistence + state transition.
        val db2 = Room.databaseBuilder(context, CampusDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()

        try {
            val loaded = db2.draftDao().getDraftById("draft-1")
            assertNotNull(loaded)
            assertEquals(DraftUploadState.PENDING_UPLOAD, loaded?.uploadState)
            assertEquals(
                listOf("content://media/photo/1", "content://media/photo/2"),
                loaded?.localPhotoUris,
            )
            assertEquals(linkedMapOf("Edition" to "8th", "Subject" to "CSE"), loaded?.attributes)

            db2.draftDao().updateUploadState(
                localId = "draft-1",
                uploadState = DraftUploadState.SYNCED,
                errorMessage = null,
                updatedAtEpochMillis = 20_000L,
            )

            val draftsForOwner = db2.draftDao().observeDrafts("user-1").first()
            assertEquals(1, draftsForOwner.size)
            assertEquals(DraftUploadState.SYNCED, draftsForOwner.first().uploadState)
            assertNull(draftsForOwner.first().errorMessage)
            assertEquals(20_000L, draftsForOwner.first().updatedAtEpochMillis)

            db2.draftDao().deleteDraft("draft-1")
            assertNull(db2.draftDao().getDraftById("draft-1"))
        } finally {
            db2.close()
            dbFile.delete()
        }
    }

    @Test
    fun entitiesAndSchema_exposeZeroPhoneNumberFields() {
        val forbiddenTokens = listOf("phone", "mobile", "telephone", "whatsapp", "contact_number")
        val entityClasses = listOf(
            ListingEntity::class,
            DraftListingEntity::class,
            BookmarkEntity::class,
            CachedMessageEntity::class,
        )

        entityClasses.forEach { kClass ->
            val propertyNames = kClass.java.declaredFields.map { it.name.lowercase() }
            propertyNames.forEach { fieldName ->
                forbiddenTokens.forEach { token ->
                    assertFalse(
                        "Entity ${kClass.simpleName} must not expose phone field '$fieldName'",
                        fieldName.contains(token),
                    )
                }
            }
        }

        val tables = listOf("listings", "draft_listings", "bookmarks", "cached_messages")
        val writableDb = database.openHelper.writableDatabase
        tables.forEach { table ->
            writableDb.query("PRAGMA table_info($table)").use { cursor ->
                val nameCol = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) {
                    val columnName = cursor.getString(nameCol).lowercase()
                    forbiddenTokens.forEach { token ->
                        assertFalse(
                            "Table $table must not have phone column '$columnName'",
                            columnName.contains(token),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun bookmarksAndCachedMessages_insertObserveAndDeleteWork() = runTest {
        val bookmarkDao = database.bookmarkDao()
        val chatDao = database.chatCacheDao()

        bookmarkDao.insertBookmark(
            BookmarkEntity(userId = "u-1", listingId = "l-1", createdAtEpochMillis = 100L),
        )
        bookmarkDao.insertBookmark(
            BookmarkEntity(userId = "u-1", listingId = "l-2", createdAtEpochMillis = 200L),
        )

        assertTrue(bookmarkDao.isBookmarked("u-1", "l-1"))
        assertFalse(bookmarkDao.isBookmarked("u-2", "l-1"))
        assertEquals(listOf("l-2", "l-1"), bookmarkDao.observeBookmarkIds("u-1").first())

        bookmarkDao.deleteBookmark("u-1", "l-1")
        assertFalse(bookmarkDao.isBookmarked("u-1", "l-1"))
        assertEquals(listOf("l-2"), bookmarkDao.observeBookmarkIds("u-1").first())

        chatDao.upsertMessages(
            listOf(
                CachedMessageEntity(
                    id = "m-2",
                    conversationId = "conv-1",
                    senderId = "u-2",
                    msgType = MsgType.OFFER,
                    body = "Offer ₹500",
                    offerId = "offer-1",
                    createdAtEpochMillis = 200L,
                ),
                CachedMessageEntity(
                    id = "m-1",
                    conversationId = "conv-1",
                    senderId = "u-1",
                    msgType = MsgType.TEXT,
                    body = "Hi, is this available?",
                    offerId = null,
                    createdAtEpochMillis = 100L,
                ),
            ),
        )

        val messages = chatDao.observeMessages("conv-1").first()
        assertEquals(listOf("m-1", "m-2"), messages.map { it.id })
        assertEquals(MsgType.OFFER, messages[1].msgType)
        assertEquals("offer-1", messages[1].offerId)
    }

    @Test
    fun entityMappers_roundTripDomainModelsFaithfully() {
        val summary = ListingSummary(
            id = "listing-rt-1",
            ownerId = "owner-1",
            campusId = "campus-a",
            listingType = ListingType.P2P_RENT,
            category = "Electronics",
            title = "Scientific Calculator",
            condition = ListingCondition.GOOD,
            pricePaise = 5_000L,
            priceUnit = PriceUnit.WEEK,
            isNegotiable = true,
            meetupOrArea = "LH-2",
            distanceMeters = 150,
            attributes = mapOf("Model" to "fx-991EX"),
            status = ListingStatus.ACTIVE,
            isBoosted = false,
            imageUrls = listOf("https://cdn.example.com/calc.webp"),
            ownerRole = UserRole.STUDENT,
            ownerBadge = "2nd Yr · ECE",
            ownerName = "Meera",
            ownerRatingAvg = 4.9,
            isBookmarked = true,
            createdAt = 12_345L,
        )
        assertEquals(
            summary,
            summary.toEntity().toDomainSummary(isBookmarked = true),
        )

        val draft = DraftListing(
            localId = "draft-rt-1",
            input = CreateListingInput(
                campusId = "campus-a",
                listingType = ListingType.P2P_SELL,
                category = "Cycles",
                title = "Hero Sprint",
                pricePaise = 350_000L,
                meetupOrArea = "Hostel 3",
                localPhotoUris = listOf("content://photo/1"),
            ),
            uploadState = DraftUploadState.FAILED,
            errorMessage = "Timeout",
            updatedAt = 99_999L,
        )
        assertEquals(draft, draft.toEntity(ownerId = "owner-1").toDomain())

        val msg = ChatMessage(
            id = "msg-rt-1",
            conversationId = "conv-1",
            senderId = "user-1",
            msgType = MsgType.TEXT,
            body = "Meet at 5pm?",
            createdAt = 55_555L,
        )
        assertEquals(msg, msg.toEntity().toDomain())

        val converters = CampusTypeConverters()
        assertEquals(emptyList<String>(), converters.toStringList("   "))
        assertEquals(emptyMap<String, String>(), converters.toStringMap(""))
    }

    private fun sampleListing(
        id: String,
        campusId: String,
        listingType: ListingType,
        isBoosted: Boolean,
        createdAtEpochMillis: Long,
    ): ListingEntity = ListingEntity(
        id = id,
        ownerId = "owner-1",
        campusId = campusId,
        listingType = listingType,
        category = if (listingType.isVendor) "Rooms" else "Books",
        title = "Listing $id",
        description = "Sample description",
        condition = if (listingType.isP2p) ListingCondition.GOOD else null,
        pricePaise = 50_000L,
        priceUnit = if (listingType.isVendor) PriceUnit.MONTH else PriceUnit.ITEM,
        isNegotiable = true,
        meetupOrArea = "North Gate",
        distanceMeters = 400,
        attributes = linkedMapOf("AC" to "Yes", "Occupancy" to "Single"),
        status = ListingStatus.ACTIVE,
        isBoosted = isBoosted,
        thumbnailUrl = "https://cdn.example.com/1.webp",
        imageUrls = listOf("https://cdn.example.com/1.webp"),
        ownerRole = if (listingType.isVendor) UserRole.VENDOR else UserRole.STUDENT,
        ownerBadge = if (listingType.isVendor) "Verified Host" else "3rd Yr · CSE",
        ownerName = "Aarav",
        ownerRatingAvg = 4.7,
        createdAtEpochMillis = createdAtEpochMillis,
    )
}
