package com.campus.exo.core.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.campus.exo.core.common.ImageCompressor
import com.campus.exo.core.data.worker.ListingUploadWorker
import com.campus.exo.core.database.entity.DraftListingEntity
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.network.datasource.AuthRemoteDataSource
import com.campus.exo.core.network.datasource.ListingRemoteDataSource
import com.campus.exo.core.network.datasource.RemoteSessionState
import com.campus.exo.core.network.dto.BookmarkDto
import com.campus.exo.core.network.dto.CampusDto
import com.campus.exo.core.network.dto.ListingDto
import com.campus.exo.core.network.dto.ListingImageInsertDto
import com.campus.exo.core.network.dto.ListingInsertDto
import com.campus.exo.core.network.dto.ListingUpdateDto
import com.campus.exo.core.network.dto.ProfileDto
import com.campus.exo.core.network.dto.ProfileUpsertDto
import com.campus.exo.core.network.dto.ReportInsertDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
class ListingUploadWorkerTest {

    private lateinit var context: Context
    private lateinit var draftDao: InMemoryDraftDao
    private lateinit var listingDao: InMemoryListingDao
    private lateinit var authRemote: WorkerFakeAuthRemote
    private lateinit var listingRemote: WorkerFakeListingRemote

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        draftDao = InMemoryDraftDao()
        listingDao = InMemoryListingDao()
        authRemote = WorkerFakeAuthRemote()
        listingRemote = WorkerFakeListingRemote()
    }

    @Test
    fun buildWorkRequest_setsConnectedNetworkConstraintAndExponentialBackoff() {
        val request = ListingUploadWorker.buildWorkRequest("draft-123")
        assertEquals(NetworkType.CONNECTED, request.workSpec.constraints.requiredNetworkType)
        assertEquals(BackoffPolicy.EXPONENTIAL, request.workSpec.backoffPolicy)
        assertEquals(
            "draft-123",
            request.workSpec.input.getString(ListingUploadWorker.KEY_DRAFT_LOCAL_ID),
        )
    }

    @Test
    fun doWork_compressesPhotoUploadsToStorageInsertsListingAndMarksSynced() = runTest {
        authRemote.userId = "student-1"
        val photoFile = File(context.cacheDir, "worker_photo_${System.nanoTime()}.png")
        val bitmap = Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888)
        FileOutputStream(photoFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()

        try {
            draftDao.upsertDraft(
                DraftListingEntity(
                    localId = "draft-1",
                    ownerId = "student-1",
                    campusId = "campus-a",
                    listingType = ListingType.P2P_SELL,
                    category = "Books",
                    title = "Operating Systems",
                    description = "Clean",
                    condition = ListingCondition.GOOD,
                    pricePaise = 35_000L,
                    priceUnit = PriceUnit.ITEM,
                    meetupOrArea = "Hostel 2",
                    localPhotoUris = listOf(Uri.fromFile(photoFile).toString()),
                    uploadState = DraftUploadState.PENDING_UPLOAD,
                ),
            )

            val worker = TestListenableWorkerBuilder<ListingUploadWorker>(context)
                .setInputData(androidx.work.workDataOf(ListingUploadWorker.KEY_DRAFT_LOCAL_ID to "draft-1"))
                .setWorkerFactory(
                    object : WorkerFactory() {
                        override fun createWorker(
                            appContext: Context,
                            workerClassName: String,
                            workerParameters: WorkerParameters,
                        ): ListenableWorker = ListingUploadWorker(
                            appContext = appContext,
                            workerParams = workerParameters,
                            draftDao = draftDao,
                            listingDao = listingDao,
                            authRemoteDataSource = authRemote,
                            listingRemoteDataSource = listingRemote,
                            imageCompressor = ImageCompressor(context),
                        )
                    },
                )
                .build()

            val result = worker.doWork()
            assertTrue(result is ListenableWorker.Result.Success)
            assertEquals(1, listingRemote.uploadedImages.size)
            assertEquals(1, listingRemote.insertedImages.size)
            assertEquals(ListingStatus.ACTIVE.name, listingRemote.insertedListing?.status)

            val updatedDraft = draftDao.getDraftById("draft-1")
            assertEquals(DraftUploadState.SYNCED, updatedDraft?.uploadState)
            assertNotNull(listingDao.getById("remote-listing-1"))
        } finally {
            photoFile.delete()
        }
    }

    private class WorkerFakeAuthRemote : AuthRemoteDataSource {
        var userId: String? = null
        override fun observeSessionState(): Flow<RemoteSessionState> = emptyFlow()
        override fun currentUserId(): String? = userId
        override fun currentUserEmail(): String? = null
        override suspend fun sendEmailOtp(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> = Result.success(Unit)
        override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = Result.success(Unit)
        override suspend fun getActiveCampuses(): Result<List<CampusDto>> = Result.success(emptyList())
        override suspend fun fetchProfile(userId: String): Result<ProfileDto?> = Result.success(null)
        override suspend fun upsertProfile(dto: ProfileUpsertDto): Result<ProfileDto> =
            Result.failure(UnsupportedOperationException())
        override suspend fun signOut(): Result<Unit> = Result.success(Unit)
    }

    private class WorkerFakeListingRemote : ListingRemoteDataSource {
        val uploadedImages = mutableListOf<Pair<String, ByteArray>>()
        var insertedListing: ListingInsertDto? = null
        var insertedImages: List<ListingImageInsertDto> = emptyList()

        override suspend fun fetchCampusListings(campusId: String): Result<List<ListingDto>> =
            Result.success(emptyList())

        override suspend fun fetchMyListings(ownerId: String): Result<List<ListingDto>> =
            Result.success(emptyList())

        override suspend fun fetchUserBookmarks(userId: String): Result<List<BookmarkDto>> =
            Result.success(emptyList())

        override suspend fun fetchListingDetail(listingId: String): Result<ListingDto?> =
            Result.success(null)

        override suspend fun addBookmark(userId: String, listingId: String): Result<Unit> =
            Result.success(Unit)

        override suspend fun removeBookmark(userId: String, listingId: String): Result<Unit> =
            Result.success(Unit)

        override suspend fun insertListing(dto: ListingInsertDto): Result<ListingDto> {
            insertedListing = dto
            return Result.success(
                ListingDto(
                    id = "remote-listing-1",
                    ownerId = dto.ownerId,
                    campusId = dto.campusId,
                    listingType = dto.listingType,
                    category = dto.category,
                    title = dto.title,
                    description = dto.description,
                    condition = dto.condition,
                    pricePaise = dto.pricePaise,
                    priceUnit = dto.priceUnit,
                    isNegotiable = dto.isNegotiable,
                    meetupOrArea = dto.meetupOrArea,
                    distanceMeters = dto.distanceMeters,
                    status = dto.status,
                ),
            )
        }

        override suspend fun insertListingImages(images: List<ListingImageInsertDto>): Result<Unit> {
            insertedImages = images
            return Result.success(Unit)
        }

        override suspend fun updateListing(listingId: String, dto: ListingUpdateDto): Result<ListingDto> =
            Result.failure(UnsupportedOperationException())

        override suspend fun deleteListing(listingId: String): Result<Unit> = Result.success(Unit)
        override suspend fun relistListing(listingId: String): Result<Unit> = Result.success(Unit)
        override suspend fun reportListing(dto: ReportInsertDto): Result<Unit> = Result.success(Unit)
        override suspend fun uploadListingImage(storagePath: String, bytes: ByteArray): Result<String> {
            uploadedImages.add(storagePath to bytes)
            return Result.success(storagePath)
        }

        override fun resolveListingImageUrl(storagePath: String): String = storagePath
    }
}
