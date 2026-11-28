package com.campus.exo.core.data.repository

import com.campus.exo.core.common.ImageCompressor
import com.campus.exo.core.data.demo.DemoCampusStore
import com.campus.exo.core.domain.model.AppConfig
import com.campus.exo.core.domain.model.PaymentReviewStatus
import com.campus.exo.core.domain.model.SettlementMode
import com.campus.exo.core.domain.model.VendorAdPayment
import com.campus.exo.core.domain.repository.AdminRepository
import com.campus.exo.core.domain.repository.PaymentRepository
import com.campus.exo.core.network.datasource.AuthRemoteDataSource
import com.campus.exo.core.network.datasource.PaymentAndAdminRemoteDataSource
import com.campus.exo.core.network.dto.VendorAdPaymentInsertDto
import com.campus.exo.core.network.dto.toAppConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Escrow-ready settlement abstraction separating v1 [SettlementMode.OFFLINE_MEETUP]
 * from v1.5 [SettlementMode.IN_APP_ESCROW].
 */
interface PaymentGateway {
    val mode: SettlementMode
    suspend fun initiate(transactionId: String): Result<Unit>
    suspend fun confirmHandoff(transactionId: String, code: String): Result<Unit>
}

@Singleton
class OfflineMeetupPaymentGateway @Inject constructor(
    private val remoteDataSource: PaymentAndAdminRemoteDataSource,
) : PaymentGateway {
    override val mode: SettlementMode = SettlementMode.OFFLINE_MEETUP

    override suspend fun initiate(transactionId: String): Result<Unit> =
        Result.success(Unit)

    override suspend fun confirmHandoff(transactionId: String, code: String): Result<Unit> {
        val normalized = code.trim()
        if (!HANDOFF_CODE_REGEX.matches(normalized)) {
            return Result.failure(IllegalArgumentException("Handoff code must be exactly 4 digits"))
        }
        return remoteDataSource.confirmHandoff(transactionId, normalized)
    }

    private companion object {
        val HANDOFF_CODE_REGEX = Regex("^\\d{4}$")
    }
}

@Singleton
class InAppEscrowPaymentGateway @Inject constructor() : PaymentGateway {
    override val mode: SettlementMode = SettlementMode.IN_APP_ESCROW

    override suspend fun initiate(transactionId: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("In-app escrow coming in v1.5"))

    override suspend fun confirmHandoff(transactionId: String, code: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("In-app escrow coming in v1.5"))
}

@Singleton
class PaymentRepositoryImpl @Inject constructor(
    private val authRemoteDataSource: AuthRemoteDataSource,
    private val paymentRemoteDataSource: PaymentAndAdminRemoteDataSource,
    private val imageCompressor: ImageCompressor,
    gateways: Set<@JvmSuppressWildcards PaymentGateway>,
    private val demoStore: DemoCampusStore = DemoCampusStore.disabled(),
) : PaymentRepository {

    private val gatewayByMode: Map<SettlementMode, PaymentGateway> = gateways.associateBy { it.mode }

    override suspend fun getAppConfig(): Result<AppConfig> =
        if (demoStore.isDemoActive) {
            Result.success(AppConfig())
        } else {
            paymentRemoteDataSource.fetchAppConfig().map { rows -> rows.toAppConfig() }
        }

    override suspend fun getBuyerHandoffCode(transactionId: String): Result<String> {
        authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        return paymentRemoteDataSource.getBuyerHandoffCode(transactionId)
    }

    override suspend fun confirmOfflineHandoff(transactionId: String, code: String): Result<Unit> {
        authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        val gateway = gatewayByMode[SettlementMode.OFFLINE_MEETUP]
            ?: return Result.failure(IllegalStateException("Offline meetup gateway unavailable"))
        return gateway.confirmHandoff(transactionId, code)
    }

    override suspend fun initiateEscrow(transactionId: String): Result<Unit> {
        authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        val gateway = gatewayByMode[SettlementMode.IN_APP_ESCROW]
            ?: return Result.failure(UnsupportedOperationException("In-app escrow coming in v1.5"))
        return gateway.initiate(transactionId)
    }

    override suspend fun submitVendorAdPayment(
        listingId: String,
        includesBase30d: Boolean,
        includesBoost7d: Boolean,
        amountPaise: Long,
        upiUtr: String,
        proofLocalUri: String?,
    ): Result<VendorAdPayment> {
        val vendorId = authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (!includesBase30d && !includesBoost7d) {
            return Result.failure(IllegalArgumentException("Select at least one listing or boost package"))
        }
        if (amountPaise <= 0L) {
            return Result.failure(IllegalArgumentException("Payment amount must be positive"))
        }
        val cleanUtr = upiUtr.trim()
        if (cleanUtr.length < 6) {
            return Result.failure(IllegalArgumentException("Enter a valid UPI UTR (at least 6 characters)"))
        }

        val proofStoragePath = if (!proofLocalUri.isNullOrBlank()) {
            val bytes = runCatching {
                imageCompressor.compressToWebp(proofLocalUri)
            }.getOrElse { return Result.failure(it) }
            val path = "$vendorId/$listingId/utr_${UUID.randomUUID()}.webp"
            paymentRemoteDataSource.uploadPaymentProof(path, bytes)
                .getOrElse { return Result.failure(it) }
        } else {
            null
        }

        return paymentRemoteDataSource.insertVendorAdPayment(
            VendorAdPaymentInsertDto(
                listingId = listingId,
                vendorId = vendorId,
                includesBase30d = includesBase30d,
                includesBoost7d = includesBoost7d,
                amountPaise = amountPaise,
                upiUtr = cleanUtr,
                proofStoragePath = proofStoragePath,
                status = PaymentReviewStatus.PENDING.name,
            ),
        ).map { it.toDomain() }
    }

    override suspend fun getVendorPaymentsForListing(listingId: String): Result<List<VendorAdPayment>> {
        authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        return paymentRemoteDataSource.fetchVendorPaymentsForListing(listingId)
            .map { list -> list.map { it.toDomain() } }
    }
}

@Singleton
class AdminRepositoryImpl @Inject constructor(
    private val authRemoteDataSource: AuthRemoteDataSource,
    private val adminRemoteDataSource: PaymentAndAdminRemoteDataSource,
) : AdminRepository {

    private val pendingPayments = MutableStateFlow<List<VendorAdPayment>>(emptyList())

    override fun observePendingVendorPayments(): Flow<List<VendorAdPayment>> =
        pendingPayments.asStateFlow()

    override suspend fun refreshPendingVendorPayments(): Result<Unit> {
        authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        return adminRemoteDataSource.fetchPendingVendorPayments().map { dtos ->
            pendingPayments.value = dtos.map { it.toDomain() }
        }
    }

    override suspend fun reviewVendorPayment(
        paymentId: String,
        decision: PaymentReviewStatus,
        reason: String?,
    ): Result<Unit> {
        authRemoteDataSource.currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (decision != PaymentReviewStatus.APPROVED && decision != PaymentReviewStatus.REJECTED) {
            return Result.failure(IllegalArgumentException("Decision must be APPROVED or REJECTED"))
        }
        if (decision == PaymentReviewStatus.REJECTED && reason.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Rejection reason is required"))
        }
        return adminRemoteDataSource.reviewVendorPayment(paymentId, decision, reason).onSuccess {
            pendingPayments.update { list -> list.filterNot { it.id == paymentId } }
        }
    }
}
