package com.campus.exo.feature.listing.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campus.exo.core.domain.model.AppConfig
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ListingRepository
import com.campus.exo.core.domain.repository.PaymentRepository
import com.campus.exo.core.domain.util.MoneyUtils
import com.campus.exo.core.domain.validation.ListingValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CreateListingUiState(
    val editingListingId: String? = null,
    val userRole: UserRole = UserRole.STUDENT,
    val campusId: String = "",
    val campuses: List<Campus> = emptyList(),
    val listingType: ListingType = ListingType.P2P_SELL,
    val category: String = "Calculators & Gear",
    val title: String = "",
    val description: String = "",
    val condition: ListingCondition = ListingCondition.LIKE_NEW,
    val priceText: String = "",
    val priceUnit: PriceUnit = PriceUnit.ITEM,
    val isNegotiable: Boolean = true,
    val meetupOrArea: String = "",
    val distanceText: String = "300",
    val attributes: Map<String, String> = emptyMap(),
    val localPhotoUris: List<String> = emptyList(),
    val remoteImagePaths: List<String> = emptyList(),
    val fieldErrors: Map<String, String> = emptyMap(),
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val showPaymentStep: Boolean = false,
    val activeDraftLocalId: String? = null,
    val syncedListingId: String? = null,
    val draftUploadState: DraftUploadState? = null,
    val appConfig: AppConfig = AppConfig(),
    val includesBoost7d: Boolean = false,
    val upiUtr: String = "",
    val proofLocalUri: String? = null,
) {
    val totalPaymentPaise: Long
        get() = appConfig.standard30dPaise + if (includesBoost7d) appConfig.boost7dPaise else 0L
}

sealed interface CreateListingEffect {
    data object ListingCreated : CreateListingEffect
}

@HiltViewModel
class CreateListingViewModel @Inject constructor(
    private val listingRepository: ListingRepository,
    private val authRepository: AuthRepository,
    private val paymentRepository: PaymentRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateListingUiState())
    val uiState: StateFlow<CreateListingUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<CreateListingEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<CreateListingEffect> = _effects.asSharedFlow()

    private var hasUserSelectedType = false
    private var hasUserSelectedCategory = false
    private var hasUserSelectedPriceUnit = false

    init {
        loadUserAndConfig()
        observeDraftSync()
    }

    fun loadForEdit(listingId: String?) {
        if (listingId.isNullOrBlank() || _uiState.value.editingListingId == listingId) return
        viewModelScope.launch {
            listingRepository.getListingDetail(listingId).onSuccess { detail ->
                _uiState.update {
                    it.copy(
                        editingListingId = detail.id,
                        campusId = detail.campus.id,
                        listingType = detail.listingType,
                        category = detail.category,
                        title = detail.title,
                        description = detail.description,
                        condition = detail.condition ?: ListingCondition.LIKE_NEW,
                        priceText = (detail.pricePaise / 100L).toString(),
                        priceUnit = detail.priceUnit,
                        isNegotiable = detail.isNegotiable,
                        meetupOrArea = detail.meetupOrArea,
                        distanceText = detail.distanceMeters.toString(),
                        attributes = detail.attributes,
                        remoteImagePaths = detail.imageUrls,
                    )
                }
            }
        }
    }

    private fun loadUserAndConfig() {
        viewModelScope.launch {
            val campuses = authRepository.getActiveCampuses().getOrDefault(emptyList())
            val config = paymentRepository.getAppConfig().getOrDefault(AppConfig())
            _uiState.update { state ->
                state.copy(
                    campuses = campuses,
                    campusId = state.campusId.ifBlank { campuses.firstOrNull()?.id.orEmpty() },
                    appConfig = config,
                )
            }
            authRepository.observeAuthState().collect { auth ->
                if (auth is AuthState.Authenticated) {
                    val profile = auth.profile
                    _uiState.update { state ->
                        if (state.editingListingId != null) {
                            return@update state.copy(
                                userRole = profile.role,
                                campusId = state.campusId.ifBlank { profile.campusId ?: campuses.firstOrNull()?.id.orEmpty() },
                            )
                        }
                        val nextType = when {
                            hasUserSelectedType -> state.listingType
                            profile.role == UserRole.VENDOR && state.listingType.isP2p -> ListingType.VENDOR_ROOM
                            profile.role == UserRole.STUDENT && state.listingType.isVendor -> ListingType.P2P_SELL
                            else -> state.listingType
                        }
                        val typeChangedByRole = nextType != state.listingType
                        state.copy(
                            userRole = profile.role,
                            campusId = state.campusId.ifBlank { profile.campusId ?: campuses.firstOrNull()?.id.orEmpty() },
                            listingType = nextType,
                            category = if (hasUserSelectedCategory || hasUserSelectedType) {
                                state.category
                            } else if (typeChangedByRole) {
                                defaultCategoryFor(nextType)
                            } else {
                                state.category
                            },
                            priceUnit = if (hasUserSelectedPriceUnit || hasUserSelectedType) {
                                state.priceUnit
                            } else if (typeChangedByRole) {
                                defaultPriceUnitFor(nextType)
                            } else {
                                state.priceUnit
                            },
                        )
                    }
                }
            }
        }
    }

    private fun observeDraftSync() {
        viewModelScope.launch {
            listingRepository.observeDrafts().collect { drafts ->
                val activeId = _uiState.value.activeDraftLocalId ?: return@collect
                val match = drafts.firstOrNull { it.localId == activeId } ?: return@collect
                _uiState.update { state ->
                    state.copy(
                        draftUploadState = match.uploadState,
                        syncedListingId = match.input.id ?: state.syncedListingId,
                        errorMessage = if (match.uploadState == DraftUploadState.FAILED) match.errorMessage else state.errorMessage,
                    )
                }
            }
        }
    }

    fun onListingTypeSelected(type: ListingType) {
        hasUserSelectedType = true
        hasUserSelectedCategory = false
        hasUserSelectedPriceUnit = false
        _uiState.update {
            it.copy(
                listingType = type,
                category = defaultCategoryFor(type),
                priceUnit = defaultPriceUnitFor(type),
                fieldErrors = emptyMap(),
            )
        }
    }

    fun onCategorySelected(category: String) {
        hasUserSelectedCategory = true
        _uiState.update { it.copy(category = category, fieldErrors = it.fieldErrors - "category") }
    }

    fun onTitleChanged(value: String) {
        _uiState.update { it.copy(title = value, fieldErrors = it.fieldErrors - "title") }
    }

    fun onDescriptionChanged(value: String) {
        _uiState.update { it.copy(description = value) }
    }

    fun onConditionSelected(condition: ListingCondition) {
        _uiState.update { it.copy(condition = condition) }
    }

    fun onPriceChanged(value: String) {
        _uiState.update { it.copy(priceText = value, fieldErrors = it.fieldErrors - "pricePaise") }
    }

    fun onPriceUnitSelected(unit: PriceUnit) {
        hasUserSelectedPriceUnit = true
        _uiState.update { it.copy(priceUnit = unit, fieldErrors = it.fieldErrors - "priceUnit") }
    }

    fun onNegotiableToggled(negotiable: Boolean) {
        _uiState.update { it.copy(isNegotiable = negotiable) }
    }

    fun onMeetupOrAreaChanged(value: String) {
        _uiState.update { it.copy(meetupOrArea = value, fieldErrors = it.fieldErrors - "meetupOrArea") }
    }

    fun onDistanceMetersChanged(value: String) {
        _uiState.update { it.copy(distanceText = value, fieldErrors = it.fieldErrors - "distanceMeters") }
    }

    fun onAttributeChanged(key: String, value: String) {
        _uiState.update { state ->
            val next = state.attributes.toMutableMap()
            if (value.isBlank()) next.remove(key) else next[key] = value
            state.copy(attributes = next, fieldErrors = state.fieldErrors - key)
        }
    }

    fun onPhotosAdded(uris: List<String>) {
        _uiState.update { state ->
            val max = if (state.listingType.isP2p) 5 else 8
            val combined = (state.localPhotoUris + uris).distinct().take(max)
            state.copy(localPhotoUris = combined, fieldErrors = state.fieldErrors - "photos")
        }
    }

    fun onRemoveLocalPhoto(uri: String) {
        _uiState.update { state ->
            state.copy(localPhotoUris = state.localPhotoUris.filterNot { it == uri })
        }
    }

    fun onToggleBoost(enabled: Boolean) {
        _uiState.update { it.copy(includesBoost7d = enabled) }
    }

    fun onUpiUtrChanged(utr: String) {
        _uiState.update { it.copy(upiUtr = utr, errorMessage = null) }
    }

    fun onProofUriSelected(uri: String?) {
        _uiState.update { it.copy(proofLocalUri = uri) }
    }

    fun submitListing() {
        val state = _uiState.value
        val pricePaise = MoneyUtils.parseInrToPaise(state.priceText) ?: 0L
        val distanceMeters = state.distanceText.trim().toIntOrNull() ?: 0
        val input = CreateListingInput(
            id = state.editingListingId,
            campusId = state.campusId,
            listingType = state.listingType,
            category = state.category,
            title = state.title.trim(),
            description = state.description.trim(),
            condition = if (state.listingType.isP2p) state.condition else null,
            pricePaise = pricePaise,
            priceUnit = state.priceUnit,
            isNegotiable = state.isNegotiable,
            meetupOrArea = state.meetupOrArea.trim(),
            distanceMeters = distanceMeters,
            attributes = state.attributes,
            localPhotoUris = state.localPhotoUris,
            remoteImagePaths = state.remoteImagePaths,
        )

        val validation = ListingValidator.validate(input, state.userRole)
        val mergedErrors = validation.errors.toMutableMap()
        val whatsappDigits = state.attributes["whatsapp"].orEmpty().filter { it.isDigit() }
        if (whatsappDigits.length < 10) {
            mergedErrors["whatsapp"] = "Enter a valid 10-digit WhatsApp number"
        }
        if (mergedErrors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = mergedErrors, errorMessage = "Fix highlighted fields") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, fieldErrors = emptyMap()) }
            val editId = state.editingListingId
            if (editId != null) {
                listingRepository.updateListing(editId, input).fold(
                    onSuccess = {
                        _uiState.update { it.copy(isSubmitting = false) }
                        _effects.tryEmit(CreateListingEffect.ListingCreated)
                    },
                    onFailure = { err ->
                        _uiState.update { it.copy(isSubmitting = false, errorMessage = err.message ?: "Update failed") }
                    },
                )
                return@launch
            }

            listingRepository.saveDraftAndEnqueueUpload(input).fold(
                onSuccess = { localId ->
                    if (state.listingType.isVendor) {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showPaymentStep = true,
                                activeDraftLocalId = localId,
                                draftUploadState = DraftUploadState.PENDING_UPLOAD,
                            )
                        }
                    } else {
                        _uiState.update { it.copy(isSubmitting = false) }
                        _effects.tryEmit(CreateListingEffect.ListingCreated)
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = err.message ?: "Failed to save listing") }
                },
            )
        }
    }

    fun retryDraftUpload() {
        val localId = _uiState.value.activeDraftLocalId ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    errorMessage = null,
                    draftUploadState = DraftUploadState.PENDING_UPLOAD,
                )
            }
            listingRepository.retryDraftUpload(localId).onFailure { err ->
                _uiState.update {
                    it.copy(
                        draftUploadState = DraftUploadState.FAILED,
                        errorMessage = err.message ?: "Retry failed",
                    )
                }
            }
        }
    }

    fun submitVendorPayment() {
        val state = _uiState.value
        val listingId = state.syncedListingId
        if (listingId.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "Waiting for listing upload to finish before submitting UTR") }
            return
        }
        val utr = state.upiUtr.trim()
        if (utr.length < 6) {
            _uiState.update { it.copy(errorMessage = "Enter a valid UPI UTR / reference number") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            paymentRepository.submitVendorAdPayment(
                listingId = listingId,
                includesBase30d = true,
                includesBoost7d = state.includesBoost7d,
                amountPaise = state.totalPaymentPaise,
                upiUtr = utr,
                proofLocalUri = state.proofLocalUri,
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSubmitting = false) }
                    _effects.tryEmit(CreateListingEffect.ListingCreated)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = err.message ?: "Payment submission failed") }
                },
            )
        }
    }

    private fun defaultCategoryFor(type: ListingType): String = when (type) {
        ListingType.P2P_SELL, ListingType.P2P_RENT -> "Calculators & Gear"
        ListingType.VENDOR_ROOM -> "Rooms / PG"
        ListingType.VENDOR_BIKE -> "Bikes"
        ListingType.VENDOR_CAR -> "Cars"
        ListingType.VENDOR_SERVICE -> "Services"
    }

    private fun defaultPriceUnitFor(type: ListingType): PriceUnit = when (type) {
        ListingType.P2P_SELL -> PriceUnit.ITEM
        ListingType.P2P_RENT -> PriceUnit.DAY
        ListingType.VENDOR_ROOM -> PriceUnit.MONTH
        ListingType.VENDOR_BIKE, ListingType.VENDOR_CAR -> PriceUnit.DAY
        ListingType.VENDOR_SERVICE -> PriceUnit.MONTH
    }
}
