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
import java.io.IOException
import java.util.UUID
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

        val draft = draftDao.getDraftById(localId)
            ?: return Result.failure(workDataOf(KEY_ERROR_MESSAGE to "Draft $localId not found"))

        val activeUserId = authRemoteDataSource.currentUserId()
        if (activeUserId == null || activeUserId != draft.ownerId) {
            val message = "Authentication required to upload listing draft"
            draftDao.updateUploadState(localId, DraftUploadState.FAILED, message)
            return Result.failure(workDataOf(KEY_ERROR_MESSAGE to message))
        }

        draftDao.updateUploadState(localId, DraftUploadState.UPLOADING, null)

        val uploadedPaths = mutableListOf<String>()
        uploadedPaths.addAll(draft.remoteImagePaths)

        val uploadBatchId = UUID.randomUUID().toString()
        for ((index, uriString) in draft.localPhotoUris.withIndex()) {
            val webpBytes = try {
                imageCompressor.compressToWebp(uriString, ImageCompressor.DEFAULT_MAX_DIMENSION_PX)
            } catch (e: Exception) {
                val message = e.message ?: "Failed to read or compress image"
                draftDao.updateUploadState(localId, DraftUploadState.FAILED, message)
                return Result.failure(workDataOf(KEY_ERROR_MESSAGE to message))
            }

            val storagePath = "${draft.ownerId}/$uploadBatchId/${index}_${UUID.randomUUID()}.webp"
            val uploadResult = listingRemoteDataSource.uploadListingImage(storagePath, webpBytes)
            if (uploadResult.isFailure) {
                return handleTransientOrPermanentFailure(
                    localId = localId,
                    throwable = uploadResult.exceptionOrNull(),
                )
            }
            uploadedPaths.add(uploadResult.getOrThrow())
        }

        val initialStatus = if (draft.listingType.isVendor) {
            ListingStatus.PENDING_REVIEW
        } else {
            ListingStatus.ACTIVE
        }

        val insertResult = listingRemoteDataSource.insertListing(
            ListingInsertDto(
                ownerId = draft.ownerId,
                campusId = draft.campusId,
                listingType = draft.listingType.name,
                category = draft.category,
                title = draft.title,
                description = draft.description,
                condition = draft.condition?.name,
                pricePaise = draft.pricePaise,
                priceUnit = draft.priceUnit.name,
                isNegotiable = draft.isNegotiable,
                meetupOrArea = draft.meetupOrArea,
                distanceMeters = draft.distanceMeters,
                attributes = draft.attributes,
                status = initialStatus.name,
            ),
        )

        val createdListing = if (insertResult.isFailure) {
            return handleTransientOrPermanentFailure(
                localId = localId,
                throwable = insertResult.exceptionOrNull(),
            )
        } else {
            insertResult.getOrThrow()
        }

        if (uploadedPaths.isNotEmpty()) {
            val imageRows = uploadedPaths.mapIndexed { idx, path ->
                ListingImageInsertDto(
                    listingId = createdListing.id,
                    storagePath = path,
                    sortOrder = idx,
                )
            }
            val imagesResult = listingRemoteDataSource.insertListingImages(imageRows)
            if (imagesResult.isFailure) {
                return handleTransientOrPermanentFailure(
                    localId = localId,
                    throwable = imagesResult.exceptionOrNull(),
                )
            }
        }

        val refreshed = listingRemoteDataSource.fetchListingDetail(createdListing.id).getOrNull() ?: createdListing
        listingDao.upsert(refreshed.toCachedEntity(listingRemoteDataSource::resolveListingImageUrl))
        draftDao.updateUploadState(localId, DraftUploadState.SYNCED, null)
        return Result.success(workDataOf(KEY_REMOTE_LISTING_ID to createdListing.id))
    }

    private suspend fun handleTransientOrPermanentFailure(
        localId: String,
        throwable: Throwable?,
    ): Result {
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
