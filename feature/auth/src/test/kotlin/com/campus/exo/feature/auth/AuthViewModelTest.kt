package com.campus.exo.feature.auth

import app.cash.turbine.test
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.IdVerificationStatus
import com.campus.exo.core.domain.model.OnboardingInput
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.model.VendorType
import com.campus.exo.core.domain.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeAuthRepository

    @Before
    fun setUp() {
        repository = FakeAuthRepository()
    }

    @Test
    fun submittingValidVitEmail_setsOtpSentStateAndDomainVerifiedPreviewTrue() = runTest {
        val viewModel = AuthViewModel(repository)
        advanceUntilIdle()

        viewModel.onEmailChanged("aarav@vitstudent.ac.in")
        viewModel.submitEmail()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(EmailOtpStep.OtpSent("aarav@vitstudent.ac.in"), state.otpStep)
        assertTrue(state.domainVerifiedPreview)
        assertEquals(IdVerificationStatus.DOMAIN_VERIFIED, state.verificationPreviewStatus)
        assertEquals("campus-vit", state.matchedCampus?.id)
        assertEquals(listOf("aarav@vitstudent.ac.in"), repository.sentOtpEmails)
        assertNull(state.errorMessage)
    }

    @Test
    fun submittingPersonalEmail_setsOtpSentStateAndDomainVerifiedPreviewFalse() = runTest {
        val viewModel = AuthViewModel(repository)
        advanceUntilIdle()

        viewModel.onEmailChanged("host.partner@gmail.com")
        viewModel.submitEmail()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(EmailOtpStep.OtpSent("host.partner@gmail.com"), state.otpStep)
        assertFalse(state.domainVerifiedPreview)
        assertEquals(IdVerificationStatus.UNVERIFIED_V1, state.verificationPreviewStatus)
        assertNull(state.matchedCampus)
    }

    @Test
    fun submittingInvalidEmail_setsValidationErrorWithoutCallingRepository() = runTest {
        val viewModel = AuthViewModel(repository)
        advanceUntilIdle()

        viewModel.onEmailChanged("invalid-email")
        viewModel.submitEmail()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(EmailOtpStep.EnterEmail, state.otpStep)
        assertNotNull(state.errorMessage)
        assertTrue(repository.sentOtpEmails.isEmpty())
    }

    @Test
    fun verifyingOtp_transitionsToNeedsOnboardingWithPreselectedMatchedCampus() = runTest {
        val viewModel = AuthViewModel(repository)
        advanceUntilIdle()

        viewModel.uiState.test {
            awaitItem() // initial settled state

            viewModel.onEmailChanged("aarav@vitstudent.ac.in")
            viewModel.submitEmail()
            advanceUntilIdle()

            viewModel.onOtpChanged("123456")
            viewModel.verifyOtp()
            advanceUntilIdle()

            val latest = viewModel.uiState.value
            assertTrue(latest.authState is AuthState.NeedsOnboarding)
            assertTrue(latest.domainVerifiedPreview)
            assertEquals("campus-vit", latest.selectedCampusId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun googleSignIn_delegatesIdTokenAndHandlesErrorCleanly() = runTest {
        val viewModel = AuthViewModel(repository)
        advanceUntilIdle()

        repository.googleSignInResult = Result.failure(IllegalStateException("Google token rejected"))
        viewModel.signInWithGoogleIdToken("bad-token")
        advanceUntilIdle()

        assertEquals("Google token rejected", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isSubmitting)

        repository.googleSignInResult = Result.success(Unit)
        repository.nextGoogleProfile = Profile(
            id = "user-google-1",
            campusId = "campus-vit",
            role = UserRole.STUDENT,
            fullName = "Meera Nair",
            idVerificationStatus = IdVerificationStatus.DOMAIN_VERIFIED,
        )
        viewModel.signInWithGoogleIdToken("valid-token")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.authState is AuthState.Authenticated)
        assertEquals("Meera Nair", (state.authState as AuthState.Authenticated).profile.fullName)
        assertNull(state.errorMessage)
    }

    @Test
    fun authStateError_recoversOnRetryAuthSessionWhenProfileBecomesAvailable() = runTest {
        repository.authStateFlow.value = AuthState.Error(
            message = "Temporary network error",
            userId = "user-1",
            email = "aarav@vitstudent.ac.in",
        )
        repository.getProfileResult = Result.failure(IOException("Still offline"))

        val viewModel = AuthViewModel(repository)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.authState is AuthState.Error)
        assertEquals("Temporary network error", viewModel.uiState.value.errorMessage)

        val recoveredProfile = Profile(
            id = "user-1",
            campusId = "campus-vit",
            role = UserRole.STUDENT,
            fullName = "Aarav Sharma",
            idVerificationStatus = IdVerificationStatus.DOMAIN_VERIFIED,
        )
        repository.getProfileResult = Result.success(recoveredProfile)

        viewModel.retryAuthSession()
        advanceUntilIdle()

        val recoveredState = viewModel.uiState.value
        assertEquals(AuthState.Authenticated(recoveredProfile), recoveredState.authState)
        assertNull(recoveredState.errorMessage)
    }

    @Test
    fun completingStudentAndVendorOnboarding_submitsExpectedInputs() = runTest {
        repository.authStateFlow.value = AuthState.NeedsOnboarding(
            userId = "user-1",
            email = "aarav@vitstudent.ac.in",
        )
        val viewModel = AuthViewModel(repository)
        advanceUntilIdle()

        viewModel.onRoleSelected(UserRole.STUDENT)
        viewModel.onFullNameChanged("Aarav Sharma")
        viewModel.onCampusSelected("campus-vit")
        viewModel.onDepartmentChanged("CSE")
        viewModel.onStudyYearSelected(2)
        viewModel.onHostelOrAreaChanged("Hostel 4")
        viewModel.submitOnboarding()
        advanceUntilIdle()

        assertEquals(
            OnboardingInput(
                role = UserRole.STUDENT,
                fullName = "Aarav Sharma",
                campusId = "campus-vit",
                department = "CSE",
                studyYear = 2,
                hostelOrArea = "Hostel 4",
                businessName = null,
                vendorType = null,
                areaLandmark = null,
            ),
            repository.lastOnboardingInput,
        )

        viewModel.onRoleSelected(UserRole.VENDOR)
        viewModel.onFullNameChanged("Ramesh Kumar")
        viewModel.onBusinessNameChanged("Sunview Residency")
        viewModel.onVendorTypeSelected(VendorType.LANDLORD)
        viewModel.onAreaLandmarkChanged("North Gate")
        viewModel.submitOnboarding()
        advanceUntilIdle()

        assertEquals(
            OnboardingInput(
                role = UserRole.VENDOR,
                fullName = "Ramesh Kumar",
                campusId = "campus-vit",
                department = null,
                studyYear = null,
                hostelOrArea = "North Gate",
                businessName = "Sunview Residency",
                vendorType = VendorType.LANDLORD,
                areaLandmark = "North Gate",
            ),
            repository.lastOnboardingInput,
        )
    }

    @Test
    fun continueWithoutLogin_entersGuestMode() = runTest {
        val repository = FakeAuthRepository()
        val viewModel = AuthViewModel(repository)
        advanceUntilIdle()

        viewModel.continueWithoutLogin()
        advanceUntilIdle()

        assertTrue(repository.enteredGuestMode)
        assertTrue(viewModel.uiState.value.authState is AuthState.Authenticated)
    }

    private class FakeAuthRepository : AuthRepository {
        var enteredGuestMode = false
        val campuses = listOf(
            Campus(
                id = "campus-vit",
                name = "VIT Vellore",
                city = "Vellore",
                state = "Tamil Nadu",
                allowedDomains = listOf("vitstudent.ac.in", "vit.ac.in"),
            ),
            Campus(
                id = "campus-srm",
                name = "SRM KTR",
                city = "Chengalpattu",
                state = "Tamil Nadu",
                allowedDomains = listOf("srmist.edu.in"),
            ),
        )

        val authStateFlow = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
        val sentOtpEmails = mutableListOf<String>()
        var googleSignInResult: Result<Unit> = Result.success(Unit)
        var nextGoogleProfile: Profile? = null
        var getProfileResult: Result<Profile> = Result.failure(NoSuchElementException("Not found"))
        var lastOnboardingInput: OnboardingInput? = null

        override fun observeAuthState(): Flow<AuthState> = authStateFlow

        override suspend fun currentUserId(): String? = when (val state = authStateFlow.value) {
            is AuthState.Authenticated -> state.profile.id
            is AuthState.NeedsOnboarding -> state.userId
            is AuthState.Error -> state.userId
            else -> null
        }

        override suspend fun currentProfile(): Profile? =
            (authStateFlow.value as? AuthState.Authenticated)?.profile

        override suspend fun sendEmailOtp(email: String): Result<Unit> {
            sentOtpEmails += email
            return Result.success(Unit)
        }

        override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> {
            authStateFlow.value = AuthState.NeedsOnboarding(userId = "user-1", email = email)
            return Result.success(Unit)
        }

        override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> {
            return googleSignInResult.onSuccess {
                val profile = nextGoogleProfile
                authStateFlow.value = if (profile != null) {
                    AuthState.Authenticated(profile)
                } else {
                    AuthState.NeedsOnboarding(userId = "user-google-1", email = "meera@vitstudent.ac.in")
                }
            }
        }

        override suspend fun getActiveCampuses(): Result<List<Campus>> = Result.success(campuses)

        override suspend fun completeOnboarding(input: OnboardingInput): Result<Profile> {
            lastOnboardingInput = input
            val profile = Profile(
                id = currentUserId() ?: "user-1",
                campusId = input.campusId,
                role = input.role,
                fullName = input.fullName,
                department = input.department,
                studyYear = input.studyYear,
                hostelOrArea = input.hostelOrArea,
                businessName = input.businessName,
                vendorType = input.vendorType,
                areaLandmark = input.areaLandmark,
                idVerificationStatus = IdVerificationStatus.DOMAIN_VERIFIED,
            )
            authStateFlow.value = AuthState.Authenticated(profile)
            return Result.success(profile)
        }

        override suspend fun updateProfile(input: OnboardingInput): Result<Profile> =
            completeOnboarding(input)

        override suspend fun getProfile(userId: String): Result<Profile> = getProfileResult

        override suspend fun signOut(): Result<Unit> {
            authStateFlow.value = AuthState.Unauthenticated
            return Result.success(Unit)
        }

        override suspend fun enterGuestMode(): Result<Unit> {
            enteredGuestMode = true
            authStateFlow.value = AuthState.Authenticated(
                Profile(
                    id = "guest-1",
                    campusId = "campus-vit",
                    role = UserRole.STUDENT,
                    fullName = "Campus Guest",
                    department = "CSE",
                    studyYear = 2,
                ),
            )
            return Result.success(Unit)
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
