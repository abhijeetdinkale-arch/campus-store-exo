package com.campus.exo.feature.listing.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campus.exo.core.domain.model.FeedFilter
import com.campus.exo.core.domain.model.ListingDetail
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ReportReason
import com.campus.exo.core.domain.model.SettlementMode
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ChatRepository
import com.campus.exo.core.domain.repository.ListingRepository
import com.campus.exo.core.domain.util.MoneyUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ListingDetailUiState(
    val listing: ListingDetail? = null,
    val similarListings: List<ListingSummary> = emptyList(),
    val isLoading: Boolean = true,
    val isOwner: Boolean = false,
    val isSubmittingAction: Boolean = false,
    val showOfferOrInquirySheet: Boolean = false,
    val showReportDialog: Boolean = false,
    val errorMessage: String? = null,
    val statusBanner: String? = null,
)

sealed interface ListingDetailEffect {
    data class OpenChat(val conversationId: String) : ListingDetailEffect
}

@HiltViewModel
class ListingDetailViewModel @Inject constructor(
    private val listingRepository: ListingRepository,
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ListingDetailUiState())
    val uiState: StateFlow<ListingDetailUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<ListingDetailEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<ListingDetailEffect> = _effects.asSharedFlow()

    private var activeListingId: String = ""
    private var observeJob: Job? = null
    private var similarJob: Job? = null

    fun load(listingId: String) {
        if (listingId.isBlank() || (activeListingId == listingId && observeJob != null)) return
        activeListingId = listingId
        observeJob?.cancel()
        similarJob?.cancel()
        observeJob = viewModelScope.launch {
            val currentUserId = authRepository.currentUserId()
            listingRepository.observeListingDetail(listingId).collect { detail ->
                if (detail != null) {
                    _uiState.update {
                        it.copy(
                            listing = detail,
                            isLoading = false,
                            isOwner = currentUserId != null && detail.owner.id == currentUserId,
                        )
                    }
                    observeSimilar(detail)
                }
            }
        }
        refresh(listingId)
    }

    private fun observeSimilar(detail: ListingDetail) {
        similarJob?.cancel()
        similarJob = viewModelScope.launch {
            listingRepository.observeFeed(FeedFilter(campusId = detail.campus.id)).collect { feed ->
                val similar = feed.filter { it.id != detail.id }.take(6)
                _uiState.update { it.copy(similarListings = similar) }
            }
        }
    }

    fun retry() {
        if (activeListingId.isNotBlank()) refresh(activeListingId)
    }

    private fun refresh(listingId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.listing == null, errorMessage = null) }
            val currentUserId = authRepository.currentUserId()
            listingRepository.getListingDetail(listingId).fold(
                onSuccess = { detail ->
                    _uiState.update {
                        it.copy(
                            listing = detail,
                            isLoading = false,
                            isOwner = currentUserId != null && detail.owner.id == currentUserId,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = if (state.listing == null) (err.message ?: "Listing not found") else null,
                        )
                    }
                },
            )
        }
    }

    fun toggleBookmark() {
        val listing = _uiState.value.listing ?: return
        viewModelScope.launch {
            listingRepository.toggleBookmark(listing.id).onFailure { err ->
                _uiState.update { it.copy(statusBanner = err.message ?: "Could not update bookmark") }
            }
        }
    }

    fun openChat() {
        val listing = _uiState.value.listing ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true, statusBanner = null) }
            chatRepository.getOrCreateConversation(listing.id, listing.owner.id).fold(
                onSuccess = { conversationId ->
                    _uiState.update { it.copy(isSubmittingAction = false) }
                    _effects.tryEmit(ListingDetailEffect.OpenChat(conversationId))
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            statusBanner = err.message ?: "Unable to start chat",
                        )
                    }
                },
            )
        }
    }

    fun openOfferOrInquirySheet() {
        _uiState.update { it.copy(showOfferOrInquirySheet = true) }
    }

    fun dismissOfferOrInquirySheet() {
        _uiState.update { it.copy(showOfferOrInquirySheet = false) }
    }

    fun submitOffer(amountText: String, rentalDays: Int?, settlementMode: SettlementMode) {
        val listing = _uiState.value.listing ?: return
        val amountPaise = MoneyUtils.parseInrToPaise(amountText)
        if (amountPaise == null || amountPaise <= 0L) {
            _uiState.update { it.copy(statusBanner = "Enter a valid offer amount in ₹") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true, statusBanner = null) }
            val convId = chatRepository.getOrCreateConversation(listing.id, listing.owner.id)
                .getOrElse { err ->
                    _uiState.update { it.copy(isSubmittingAction = false, statusBanner = err.message) }
                    return@launch
                }
            chatRepository.sendOffer(
                conversationId = convId,
                listingId = listing.id,
                sellerId = listing.owner.id,
                amountPaise = amountPaise,
                rentalDays = rentalDays,
                paymentPreference = settlementMode,
            ).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isSubmittingAction = false, showOfferOrInquirySheet = false)
                    }
                    _effects.tryEmit(ListingDetailEffect.OpenChat(convId))
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            statusBanner = err.message ?: "Could not send offer",
                        )
                    }
                },
            )
        }
    }

    fun submitVisitInquiry(
        preferredDate: String,
        durationNote: String,
        guestsOrUnit: String,
        offeredAmountText: String,
    ) {
        val listing = _uiState.value.listing ?: return
        val amountPaise = MoneyUtils.parseInrToPaise(offeredAmountText) ?: listing.pricePaise
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true, statusBanner = null) }
            val convId = chatRepository.getOrCreateConversation(listing.id, listing.owner.id)
                .getOrElse { err ->
                    _uiState.update { it.copy(isSubmittingAction = false, statusBanner = err.message) }
                    return@launch
                }
            chatRepository.sendBookingInquiry(
                conversationId = convId,
                listingId = listing.id,
                sellerId = listing.owner.id,
                amountPaise = amountPaise,
                preferredDate = preferredDate.trim().takeIf { it.isNotBlank() },
                durationNote = durationNote.trim().takeIf { it.isNotBlank() },
                guestsOrUnit = guestsOrUnit.trim().takeIf { it.isNotBlank() },
            ).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isSubmittingAction = false, showOfferOrInquirySheet = false)
                    }
                    _effects.tryEmit(ListingDetailEffect.OpenChat(convId))
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            statusBanner = err.message ?: "Could not send booking inquiry",
                        )
                    }
                },
            )
        }
    }

    fun openReportDialog() {
        _uiState.update { it.copy(showReportDialog = true) }
    }

    fun dismissReportDialog() {
        _uiState.update { it.copy(showReportDialog = false) }
    }

    fun submitReport(reason: ReportReason, details: String) {
        val listing = _uiState.value.listing ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            listingRepository.reportListing(listing.id, reason, details.trim().takeIf { it.isNotBlank() }).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            showReportDialog = false,
                            statusBanner = "Report submitted for review",
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            statusBanner = err.message ?: "Failed to submit report",
                        )
                    }
                },
            )
        }
    }
}
