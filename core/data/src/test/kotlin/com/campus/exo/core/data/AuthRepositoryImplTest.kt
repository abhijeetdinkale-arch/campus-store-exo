package com.campus.exo.core.data

import app.cash.turbine.test
import com.campus.exo.core.data.repository.AuthRepositoryImpl
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.OnboardingInput
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.network.datasource.AuthRemoteDataSource
import com.campus.exo.core.network.datasource.RemoteSessionState
import com.campus.exo.core.network.dto.CampusDto
import com.campus.exo.core.network.dto.ProfileDto
import com.campus.exo.core.network.dto.ProfileUpsertDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class AuthRepositoryImplTest {

    private lateinit var authRemote: FakeAuthRemote
    private lateinit var repository: AuthRepositoryImpl

    @Before
    fun setUp() {
        authRemote = FakeAuthRemote()
        repository = AuthRepositoryImpl(authRemote)
    }

    @Test
    fun observeAuthState_distinguishesFetchProfileFailureFromNeedsOnboarding() = runTest {
        authRemote.fetchProfileResult = Result.failure(IOException("Network unavailable"))
        authRemote.sessionState.value = RemoteSessionState.Authenticated(
            userId = "user-1",
            email = "aarav@vitstudent.ac.in",
        )

        repository.observeAuthState().test {
            val state = awaitItem()
            assertFalse(
                "fetchProfile failure must NOT route onboarded user to NeedsOnboarding",
                state is AuthState.NeedsOnboarding,
            )
            assertTrue("Expected AuthState.Error, got $state", state is AuthState.Error)
            assertEquals("Network unavailable", (state as AuthState.Error).message)

            // When profile row genuinely does not exist (Result.success(null)), emit NeedsOnboarding.
            authRemote.fetchProfileResult = Result.success(null)
            authRemote.sessionState.value = RemoteSessionState.Unauthenticated
            assertEquals(AuthState.Unauthenticated, awaitItem())

            authRemote.sessionState.value = RemoteSessionState.Authenticated(
                userId = "user-1",
                email = "aarav@vitstudent.ac.in",
            )
            assertEquals(
                AuthState.NeedsOnboarding(userId = "user-1", email = "aarav@vitstudent.ac.in"),
                awaitItem(),
            )

            // Completing onboarding transitions immediately to Authenticated.
            val saved = repository.completeOnboarding(
                OnboardingInput(
                    role = UserRole.STUDENT,
                    fullName = "Aarav Sharma",
                    campusId = "campus-1",
                ),
            )
            assertTrue(saved.isSuccess)
            val authed = awaitItem()
            assertTrue(authed is AuthState.Authenticated)
            assertEquals("Aarav Sharma", (authed as AuthState.Authenticated).profile.fullName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeAuthRemote : AuthRemoteDataSource {
        val sessionState = MutableStateFlow<RemoteSessionState>(RemoteSessionState.Loading)
        var fetchProfileResult: Result<ProfileDto?> = Result.success(null)

        override fun observeSessionState(): Flow<RemoteSessionState> = sessionState

        override fun currentUserId(): String? =
            (sessionState.value as? RemoteSessionState.Authenticated)?.userId

        override fun currentUserEmail(): String? =
            (sessionState.value as? RemoteSessionState.Authenticated)?.email

        override suspend fun sendEmailOtp(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> = Result.success(Unit)
        override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = Result.success(Unit)
        override suspend fun getActiveCampuses(): Result<List<CampusDto>> = Result.success(emptyList())
        override suspend fun fetchProfile(userId: String): Result<ProfileDto?> = fetchProfileResult

        override suspend fun upsertProfile(dto: ProfileUpsertDto): Result<ProfileDto> =
            Result.success(
                ProfileDto(
                    id = dto.id,
                    campusId = dto.campusId,
                    role = dto.role,
                    fullName = dto.fullName,
                ),
            )

        override suspend fun signOut(): Result<Unit> = Result.success(Unit)
    }
}
