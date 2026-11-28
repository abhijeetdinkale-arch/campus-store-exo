package com.campus.exo.core.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.campus.exo.core.common.ImageCompressor
import com.campus.exo.core.data.repository.toCachedEntity
import com.campus.exo.core.database.dao.DraftDao
import com.campus.exo.core.database.dao.ListingDao
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.network.SupabaseNotConfiguredException
import com.campus.exo.core.network.datasource.AuthRemoteDataSource
import com.campus.exo.core.network.datasource.ListingRemoteDataSource
import com.campus.exo.core.network.dto.ListingImageInsertDto
import com.campus.exo.core.network.dto.ListingInsertDto
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Abstraction for scheduling offline draft uploads so repositories remain unit-testable
 * without requiring WorkManager singleton initialization.
 */
interface ListingUploadScheduler {
    fun enqueueUpload(localDraftId: String)
}

@Singleton
class WorkManagerListingUploadScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ListingUploadScheduler {
    override fun enqueueUpload(localDraftId: String) {
        val request = ListingUploadWorker.buildWorkRequest(localDraftId)
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName(localDraftId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    companion object {
        fun uniqueWorkName(localDraftId: String): String = "listing_upload_$localDraftId"
    }
}

/**
 * Compresses local draft photos sequentially to WebP (`<= 1280px`), uploads them to Supabase
 * Storage, inserts the `listings` and `listing_images` rows, and updates [DraftDao] state.
 */
@HiltWorker
class ListingUploadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val draftDao: DraftDao,
    private val listingDao: ListingDao,
    private val authRemoteDataSource: AuthRemoteDataSource,
    private val listingRemoteDataSource: ListingRemoteDataSource,
    private val imageCompressor: ImageCompressor,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val localId = inputData.getString(KEY_DRAFT_LOCAL_ID)
            ?: return Result.failure(workDataOf(KEY_ERROR_MESSAGE to "Missing draft ID"))

        var currentDraft = draftDao.getDraftById(localId)
            ?: return Result.failure(workDataOf(KEY_ERROR_MESSAGE to "Draft $localId not found"))

        val activeUserId = authRemoteDataSource.currentUserId()
        if (activeUserId == null || activeUserId != currentDraft.ownerId) {
            val message = "Authentication required to upload listing draft"
            draftDao.updateUploadState(localId, DraftUploadState.FAILED, message)
            return Result.failure(workDataOf(KEY_ERROR_MESSAGE to message))
        }

        currentDraft = currentDraft.copy(
            uploadState = DraftUploadState.UPLOADING,
            errorMessage = null,
            updatedAtEpochMillis = System.currentTimeMillis(),
        )
        draftDao.upsertDraft(currentDraft)

        for ((index, uriString) in currentDraft.localPhotoUris.withIndex()) {
            val storagePath = "${currentDraft.ownerId}/$localId/local_${index}.webp"
            if (storagePath in currentDraft.remoteImagePaths) {
                continue
            }

            val webpBytes = try {
                imageCompressor.compressToWebp(uriString, ImageCompressor.DEFAULT_MAX_DIMENSION_PX)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.message ?: "Failed to read or compress image"
                draftDao.updateUploadState(localId, DraftUploadState.FAILED, message)
                return Result.failure(workDataOf(KEY_ERROR_MESSAGE to message))
            }

            val uploadResult = listingRemoteDataSource.uploadListingImage(storagePath, webpBytes)
            if (uploadResult.isFailure) {
                val err = uploadResult.exceptionOrNull()
                if (err is CancellationException) throw err
                return handleTransientOrPermanentFailure(
                    localId = localId,
                    throwable = err,
                )
            }

            val uploadedPath = uploadResult.getOrThrow()
            currentDraft = currentDraft.copy(
                remoteImagePaths = currentDraft.remoteImagePaths + uploadedPath,
                updatedAtEpochMillis = System.currentTimeMillis(),
            )
            draftDao.upsertDraft(currentDraft)
        }

        val initialStatus = if (currentDraft.listingType.isVendor) {
            ListingStatus.PENDING_REVIEW
        } else {
            ListingStatus.ACTIVE
        }

        val existingRemoteId = currentDraft.remoteListingId
        val remoteListingId: String
        var createdListingDto = if (existingRemoteId != null) {
            remoteListingId = existingRemoteId
            listingRemoteDataSource.fetchListingDetail(existingRemoteId).getOrNull()
        } else {
            val insertResult = listingRemoteDataSource.insertListing(
                ListingInsertDto(
                    ownerId = currentDraft.ownerId,
                    campusId = currentDraft.campusId,
                    listingType = currentDraft.listingType.name,
                    category = currentDraft.category,
                    title = currentDraft.title,
                    description = currentDraft.description,
                    condition = currentDraft.condition?.name,
                    pricePaise = currentDraft.pricePaise,
                    priceUnit = currentDraft.priceUnit.name,
                    isNegotiable = currentDraft.isNegotiable,
                    meetupOrArea = currentDraft.meetupOrArea,
                    distanceMeters = currentDraft.distanceMeters,
                    attributes = currentDraft.attributes,
                    status = initialStatus.name,
                ),
            )
            if (insertResult.isFailure) {
                val err = insertResult.exceptionOrNull()
                if (err is CancellationException) throw err
                return handleTransientOrPermanentFailure(
                    localId = localId,
                    throwable = err,
                )
            }
            val inserted = insertResult.getOrThrow()
            remoteListingId = inserted.id
            currentDraft = currentDraft.copy(
                remoteListingId = remoteListingId,
                updatedAtEpochMillis = System.currentTimeMillis(),
            )
            draftDao.upsertDraft(currentDraft)
            inserted
        }

        val uploadedPaths = currentDraft.remoteImagePaths
        if (uploadedPaths.isNotEmpty() && createdListingDto?.listingImages.isNullOrEmpty()) {
            val imageRows = uploadedPaths.mapIndexed { idx, path ->
                ListingImageInsertDto(
                    listingId = remoteListingId,
                    storagePath = path,
                    sortOrder = idx,
                )
            }
            val imagesResult = listingRemoteDataSource.insertListingImages(imageRows)
            if (imagesResult.isFailure) {
                val err = imagesResult.exceptionOrNull()
                if (err is CancellationException) throw err
                return handleTransientOrPermanentFailure(
                    localId = localId,
                    throwable = err,
                )
            }
        }

        val refreshed = listingRemoteDataSource.fetchListingDetail(remoteListingId).getOrNull() ?: createdListingDto
        if (refreshed != null) {
            listingDao.upsert(refreshed.toCachedEntity(listingRemoteDataSource::resolveListingImageUrl))
        }
        draftDao.updateUploadState(localId, DraftUploadState.SYNCED, null)
        return Result.success(workDataOf(KEY_REMOTE_LISTING_ID to remoteListingId))
    }

    private suspend fun handleTransientOrPermanentFailure(
        localId: String,
        throwable: Throwable?,
    ): Result {
        if (throwable is CancellationException) throw throwable
        val message = throwable?.message ?: "Listing upload failed"
        val isPermanent = throwable is SupabaseNotConfiguredException ||
            throwable is IllegalArgumentException ||
            throwable is IllegalStateException ||
            throwable is SecurityException
        val shouldRetry = !isPermanent && (throwable is IOException || runAttemptCount < MAX_RETRY_ATTEMPTS)
        return if (shouldRetry && runAttemptCount < MAX_RETRY_ATTEMPTS) {
            draftDao.updateUploadState(localId, DraftUploadState.PENDING_UPLOAD, message)
            Result.retry()
        } else {
            draftDao.updateUploadState(localId, DraftUploadState.FAILED, message)
            Result.failure(workDataOf(KEY_ERROR_MESSAGE to message))
        }
    }

    companion object {
        const val KEY_DRAFT_LOCAL_ID = "draft_local_id"
        const val KEY_REMOTE_LISTING_ID = "remote_listing_id"
        const val KEY_ERROR_MESSAGE = "error_message"
        const val MAX_RETRY_ATTEMPTS = 3

        fun buildWorkRequest(localDraftId: String): OneTimeWorkRequest {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            return OneTimeWorkRequestBuilder<ListingUploadWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS,
                )
                .setInputData(workDataOf(KEY_DRAFT_LOCAL_ID to localDraftId))
                .build()
        }
    }
}
