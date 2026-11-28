package com.campus.exo.feature.auth

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.IdVerificationStatus
import com.campus.exo.core.domain.model.OnboardingInput
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.model.VendorType
import com.campus.exo.core.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Step within the Email OTP authentication flow.
 */
sealed interface EmailOtpStep {
    data object EnterEmail : EmailOtpStep
    data class OtpSent(val email: String) : EmailOtpStep
}

/**
 * Combined reactive UI state for authentication (Email OTP / Google Sign-In) and onboarding.
 */
@Immutable
data class AuthUiState(
    val authState: AuthState = AuthState.Loading,
    val email: String = "",
    val otp: String = "",
    val otpStep: EmailOtpStep = EmailOtpStep.EnterEmail,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val campuses: List<Campus> = emptyList(),
    val isLoadingCampuses: Boolean = false,
    val campusLoadError: String? = null,
    val matchedCampus: Campus? = null,
    val domainVerifiedPreview: Boolean = false,
    val role: UserRole = UserRole.STUDENT,
    val fullName: String = "",
    val selectedCampusId: String = "",
    val department: String = "",
    val studyYear: Int? = null,
    val hostelOrArea: String = "",
    val businessName: String = "",
    val vendorType: VendorType = VendorType.LANDLORD,
    val areaLandmark: String = "",
) {
    val verificationPreviewStatus: IdVerificationStatus
        get() = if (domainVerifiedPreview) {
            IdVerificationStatus.DOMAIN_VERIFIED
        } else {
            IdVerificationStatus.UNVERIFIED_V1
        }
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        observeAuthSession()
        loadCampuses()
    }

    private fun observeAuthSession() {
        viewModelScope.launch {
            authRepository.observeAuthState().collect { state ->
                _uiState.update { current ->
                    val nextEmail = when (state) {
                        is AuthState.NeedsOnboarding -> state.email?.takeIf { it.isNotBlank() } ?: current.email
                        is AuthState.Error -> state.email?.takeIf { it.isNotBlank() } ?: current.email
                        else -> current.email
                    }
                    val nextError = when (state) {
                        is AuthState.Error -> state.message
                        is AuthState.Authenticated,
                        is AuthState.NeedsOnboarding,
                        -> null
                        else -> current.errorMessage
                    }
                    val matched = current.campuses.firstOrNull { it.matchesEmailDomain(nextEmail) }
                    val autoSelectedCampusId = if (
                        state is AuthState.NeedsOnboarding &&
                        current.selectedCampusId.isBlank() &&
                        matched != null
                    ) {
                        matched.id
                    } else {
                        current.selectedCampusId
                    }
                    recalculateDomainPreview(
                        current.copy(
                            authState = state,
                            email = nextEmail,
                            selectedCampusId = autoSelectedCampusId,
                            errorMessage = nextError,
                            isSubmitting = false,
                        ),
                    )
                }
            }
        }
    }

    fun loadCampuses() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCampuses = true, campusLoadError = null) }
            authRepository.getActiveCampuses().fold(
                onSuccess = { campuses ->
                    _uiState.update { current ->
                        val matched = campuses.firstOrNull { it.matchesEmailDomain(current.effectiveEmail()) }
                        val selectedId = when {
                            current.selectedCampusId.isNotBlank() &&
                                campuses.any { it.id == current.selectedCampusId } -> current.selectedCampusId
                            matched != null -> matched.id
                            campuses.size == 1 -> campuses.first().id
                            else -> ""
                        }
                        recalculateDomainPreview(
                            current.copy(
                                campuses = campuses,
                                isLoadingCampuses = false,
                                campusLoadError = null,
                                selectedCampusId = selectedId,
                            ),
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingCampuses = false,
                            campusLoadError = error.message ?: "Unable to load campuses",
                        )
                    }
                },
            )
        }
    }

    fun onEmailChanged(email: String) {
        _uiState.update { current ->
            recalculateDomainPreview(
                current.copy(
                    email = email,
                    errorMessage = null,
                    infoMessage = null,
                ),
            )
        }
    }

    fun onEditEmail() {
        _uiState.update {
            it.copy(
                otpStep = EmailOtpStep.EnterEmail,
                otp = "",
                errorMessage = null,
                infoMessage = null,
            )
        }
    }

    fun submitEmail() {
        val trimmedEmail = _uiState.value.email.trim()
        if (!isValidEmailFormat(trimmedEmail)) {
            _uiState.update { it.copy(errorMessage = "Enter a valid email address") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            ensureCampusesLoadedIfEmpty()
            authRepository.sendEmailOtp(trimmedEmail).fold(
                onSuccess = {
                    _uiState.update { current ->
                        recalculateDomainPreview(
                            current.copy(
                                email = trimmedEmail,
                                otpStep = EmailOtpStep.OtpSent(trimmedEmail),
                                isSubmitting = false,
                                errorMessage = null,
                                infoMessage = "Verification code sent to $trimmedEmail",
                            ),
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Failed to send verification code",
                        )
                    }
                },
            )
        }
    }

    fun resendOtp() {
        val targetEmail = (_uiState.value.otpStep as? EmailOtpStep.OtpSent)?.email
            ?: _uiState.value.email.trim()
        if (!isValidEmailFormat(targetEmail)) {
            _uiState.update { it.copy(errorMessage = "Enter a valid email address") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            authRepository.sendEmailOtp(targetEmail).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            infoMessage = "A new verification code was sent to $targetEmail",
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Failed to resend verification code",
                        )
                    }
                },
            )
        }
    }

    fun onOtpChanged(otp: String) {
        val sanitized = otp.filter { !it.isWhitespace() }.take(8)
        _uiState.update { it.copy(otp = sanitized, errorMessage = null) }
    }

    fun verifyOtp() {
        val current = _uiState.value
        val targetEmail = (current.otpStep as? EmailOtpStep.OtpSent)?.email ?: current.email.trim()
        val trimmedOtp = current.otp.trim()
        if (trimmedOtp.length < 4) {
            _uiState.update { it.copy(errorMessage = "Enter the verification code sent to your email") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            authRepository.verifyEmailOtp(targetEmail, trimmedOtp).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSubmitting = false, infoMessage = null) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Invalid or expired verification code",
                        )
                    }
                },
            )
        }
    }

    fun signInWithGoogleIdToken(idToken: String) {
        if (idToken.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Google sign-in token was empty. Please try again.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            authRepository.signInWithGoogleIdToken(idToken).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSubmitting = false) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Google sign-in failed. Please try again.",
                        )
                    }
                },
            )
        }
    }

    fun onGoogleSignInError(message: String) {
        _uiState.update {
            it.copy(
                isSubmitting = false,
                errorMessage = message.ifBlank { "Google sign-in could not be completed." },
            )
        }
    }

    fun retryAuthSession() {
        val errorState = _uiState.value.authState as? AuthState.Error ?: run {
            loadCampuses()
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            ensureCampusesLoadedIfEmpty()

            val userId = errorState.userId ?: authRepository.currentUserId()
            if (userId == null) {
                val profile = authRepository.currentProfile()
                _uiState.update { current ->
                    val nextAuthState = when {
                        profile != null && profile.isOnboarded -> AuthState.Authenticated(profile)
                        profile != null -> AuthState.NeedsOnboarding(profile.id, errorState.email)
                        else -> AuthState.Unauthenticated
                    }
                    recalculateDomainPreview(
                        current.copy(
                            authState = nextAuthState,
                            isSubmitting = false,
                            errorMessage = null,
                        ),
                    )
                }
                return@launch
            }

            authRepository.getProfile(userId).fold(
                onSuccess = { profile ->
                    _uiState.update { current ->
                        val nextAuthState = if (profile.isOnboarded) {
                            AuthState.Authenticated(profile)
                        } else {
                            AuthState.NeedsOnboarding(userId = profile.id, email = errorState.email)
                        }
                        recalculateDomainPreview(
                            current.copy(
                                authState = nextAuthState,
                                isSubmitting = false,
                                errorMessage = null,
                            ),
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { current ->
                        if (error is NoSuchElementException) {
                            recalculateDomainPreview(
                                current.copy(
                                    authState = AuthState.NeedsOnboarding(userId = userId, email = errorState.email),
                                    isSubmitting = false,
                                    errorMessage = null,
                                ),
                            )
                        } else {
                            current.copy(
                                isSubmitting = false,
                                errorMessage = error.message ?: errorState.message,
                            )
                        }
                    }
                },
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            authRepository.signOut().fold(
                onSuccess = {
                    _uiState.update { current ->
                        AuthUiState(
                            authState = AuthState.Unauthenticated,
                            campuses = current.campuses,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Failed to sign out",
                        )
                    }
                },
            )
        }
    }

    fun onRoleSelected(role: UserRole) {
        if (role == UserRole.ADMIN) return
        _uiState.update { it.copy(role = role, errorMessage = null) }
    }

    fun onFullNameChanged(fullName: String) {
        _uiState.update { it.copy(fullName = fullName, errorMessage = null) }
    }

    fun onCampusSelected(campusId: String) {
        _uiState.update { current ->
            recalculateDomainPreview(
                current.copy(selectedCampusId = campusId, errorMessage = null),
            )
        }
    }

    fun onDepartmentChanged(department: String) {
        _uiState.update { it.copy(department = department, errorMessage = null) }
    }

    fun onStudyYearSelected(year: Int) {
        _uiState.update { it.copy(studyYear = year, errorMessage = null) }
    }

    fun onHostelOrAreaChanged(hostelOrArea: String) {
        _uiState.update { it.copy(hostelOrArea = hostelOrArea, errorMessage = null) }
    }

    fun onBusinessNameChanged(businessName: String) {
        _uiState.update { it.copy(businessName = businessName, errorMessage = null) }
    }

    fun onVendorTypeSelected(vendorType: VendorType) {
        _uiState.update { it.copy(vendorType = vendorType, errorMessage = null) }
    }

    fun onAreaLandmarkChanged(areaLandmark: String) {
        _uiState.update { it.copy(areaLandmark = areaLandmark, errorMessage = null) }
    }

    fun submitOnboarding() {
        val current = _uiState.value
        val trimmedName = current.fullName.trim()
        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your full name") }
            return
        }
        if (current.selectedCampusId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Select your campus") }
            return
        }
        if (current.role == UserRole.VENDOR && current.businessName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your business or property name") }
            return
        }

        val input = when (current.role) {
            UserRole.STUDENT -> OnboardingInput(
                role = UserRole.STUDENT,
                fullName = trimmedName,
                campusId = current.selectedCampusId,
                department = current.department.trim().takeIf { it.isNotBlank() },
                studyYear = current.studyYear,
                hostelOrArea = current.hostelOrArea.trim().takeIf { it.isNotBlank() },
                businessName = null,
                vendorType = null,
                areaLandmark = null,
            )
            UserRole.VENDOR -> {
                val trimmedArea = current.areaLandmark.trim().takeIf { it.isNotBlank() }
                OnboardingInput(
                    role = UserRole.VENDOR,
                    fullName = trimmedName,
                    campusId = current.selectedCampusId,
                    department = null,
                    studyYear = null,
                    hostelOrArea = trimmedArea,
                    businessName = current.businessName.trim().takeIf { it.isNotBlank() },
                    vendorType = current.vendorType,
                    areaLandmark = trimmedArea,
                )
            }
            UserRole.ADMIN -> return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            authRepository.completeOnboarding(input).fold(
                onSuccess = { profile ->
                    _uiState.update {
                        it.copy(
                            authState = AuthState.Authenticated(profile),
                            isSubmitting = false,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Failed to complete onboarding",
                        )
                    }
                },
            )
        }
    }

    fun continueWithoutLogin() {
        viewModelScope.launch {
            authRepository.enterGuestMode()
        }
    }

    private suspend fun ensureCampusesLoadedIfEmpty() {
        if (_uiState.value.campuses.isNotEmpty()) return
        authRepository.getActiveCampuses().onSuccess { campuses ->
            _uiState.update { current ->
                recalculateDomainPreview(current.copy(campuses = campuses))
            }
        }
    }

    private fun recalculateDomainPreview(state: AuthUiState): AuthUiState {
        val email = state.effectiveEmail()
        val matched = state.campuses.firstOrNull { it.matchesEmailDomain(email) }
        val selectedCampus = state.campuses.firstOrNull { it.id == state.selectedCampusId }
        val verified = if (selectedCampus != null) {
            selectedCampus.matchesEmailDomain(email)
        } else {
            matched != null
        }
        return state.copy(
            matchedCampus = matched,
            domainVerifiedPreview = verified,
        )
    }

    private fun AuthUiState.effectiveEmail(): String =
        (authState as? AuthState.NeedsOnboarding)?.email?.takeIf { it.isNotBlank() }
            ?: (authState as? AuthState.Error)?.email?.takeIf { it.isNotBlank() }
            ?: email

    private fun isValidEmailFormat(email: String): Boolean {
        val atIndex = email.indexOf('@')
        if (atIndex <= 0) return false
        val domain = email.substring(atIndex + 1)
        return domain.isNotBlank() && domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.')
    }
}
