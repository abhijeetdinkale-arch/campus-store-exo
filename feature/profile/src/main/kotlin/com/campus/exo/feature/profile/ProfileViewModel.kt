package com.campus.exo.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campus.exo.core.domain.model.AppConfig
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.PaymentReviewStatus
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.model.VendorAdPayment
import com.campus.exo.core.domain.repository.AdminRepository
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ListingRepository
import com.campus.exo.core.domain.repository.PaymentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val profile: Profile? = null,
    val myListings: List<ListingSummary> = emptyList(),
    val pendingPayments: List<VendorAdPayment> = emptyList(),
    val appConfig: AppConfig = AppConfig(),
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val boostTargetListingId: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val isAdmin: Boolean
        get() = profile?.role == UserRole.ADMIN
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val listingRepository: ListingRepository,
    private val paymentRepository: PaymentRepository,
    private val adminRepository: AdminRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var adminJob: Job? = null

    init {
        observeProfileAndConfig()
        observeMyListings()
    }

    private fun observeProfileAndConfig() {
        viewModelScope.launch {
            paymentRepository.getAppConfig().onSuccess { config ->
                _uiState.update { it.copy(appConfig = config) }
            }
            authRepository.observeAuthState().collect { auth ->
                if (auth is AuthState.Authenticated) {
                    val profile = auth.profile
                    _uiState.update { it.copy(profile = profile, isLoading = false) }
                    if (profile.role == UserRole.ADMIN) {
                        startAdminObserver()
                    } else {
                        adminJob?.cancel()
                        adminJob = null
                        _uiState.update { it.copy(pendingPayments = emptyList()) }
                    }
                }
            }
        }
    }

    private fun observeMyListings() {
        viewModelScope.launch {
            listingRepository.observeMyListings().collect { items ->
                _uiState.update { it.copy(myListings = items, isLoading = false) }
            }
        }
    }

    private fun startAdminObserver() {
        if (adminJob != null) return
        adminJob = viewModelScope.launch {
            launch { adminRepository.refreshPendingVendorPayments() }
            adminRepository.observePendingVendorPayments().collect { payments ->
                _uiState.update { it.copy(pendingPayments = payments) }
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            listingRepository.refreshMyListings()
            if (_uiState.value.isAdmin) {
                adminRepository.refreshPendingVendorPayments()
            }
        }
    }

    fun relistListing(listingId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            listingRepository.relistListing(listingId).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isSubmitting = false, statusMessage = "Listing relisted for 30 days")
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = err.message ?: "Relist failed")
                    }
                },
            )
        }
    }

    fun deleteListing(listingId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            listingRepository.deleteListing(listingId).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSubmitting = false, statusMessage = "Listing deleted") }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = err.message ?: "Delete failed")
                    }
                },
            )
        }
    }

    fun openBoostDialog(listingId: String) {
        _uiState.update { it.copy(boostTargetListingId = listingId, errorMessage = null) }
    }

    fun dismissBoostDialog() {
        _uiState.update { it.copy(boostTargetListingId = null) }
    }

    fun submitBoost(listingId: String, upiUtr: String) {
        val utr = upiUtr.trim()
        if (utr.length < 6) {
            _uiState.update { it.copy(errorMessage = "Enter a valid UPI UTR reference") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            paymentRepository.submitVendorAdPayment(
                listingId = listingId,
                includesBase30d = false,
                includesBoost7d = true,
                amountPaise = _uiState.value.appConfig.boost7dPaise,
                upiUtr = utr,
                proofLocalUri = null,
            ).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            boostTargetListingId = null,
                            statusMessage = "7-Day Boost UTR submitted for admin approval",
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = err.message ?: "Boost submission failed")
                    }
                },
            )
        }
    }

    fun approvePayment(paymentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            adminRepository.reviewVendorPayment(paymentId, PaymentReviewStatus.APPROVED, null).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSubmitting = false, statusMessage = "Payment approved") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = err.message) }
                },
            )
        }
    }

    fun rejectPayment(paymentId: String, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            adminRepository.reviewVendorPayment(
                paymentId = paymentId,
                decision = PaymentReviewStatus.REJECTED,
                reason = reason.trim().ifBlank { "Payment verification failed" },
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSubmitting = false, statusMessage = "Payment rejected") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = err.message) }
                },
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }
}
