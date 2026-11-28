package com.campus.exo.core.data.repository

import com.campus.exo.core.data.demo.DemoCampusStore
import com.campus.exo.core.database.dao.BookmarkDao
import com.campus.exo.core.database.dao.ChatCacheDao
import com.campus.exo.core.database.dao.ListingDao
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.OnboardingInput
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.network.datasource.AuthRemoteDataSource
import com.campus.exo.core.network.datasource.RemoteSessionState
import com.campus.exo.core.network.dto.ProfileUpsertDto
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val authRemoteDataSource: AuthRemoteDataSource,
    private val listingDao: ListingDao,
    private val bookmarkDao: BookmarkDao,
    private val chatCacheDao: ChatCacheDao,
    private val demoStore: DemoCampusStore = DemoCampusStore.disabled(),
) : AuthRepository {

    private val cachedProfile = MutableStateFlow<Profile?>(null)
    private val profileRefreshTick = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeAuthState(): Flow<AuthState> {
        if (demoStore.isDemoActive) {
            return demoStore.guestSessionEnabled.flatMapLatest { enabled ->
                flow {
                    if (enabled) {
                        emit(AuthState.Authenticated(demoStore.guestProfile))
                    } else {
                        emit(AuthState.Unauthenticated)
                    }
                }
            }.distinctUntilChanged()
        }
        return combine(
            authRemoteDataSource.observeSessionState(),
            profileRefreshTick,
        ) { session, _ -> session }
            .flatMapLatest { session ->
                flow {
                    when (session) {
                        RemoteSessionState.Loading -> emit(AuthState.Loading)
                        RemoteSessionState.Unauthenticated -> {
                            cachedProfile.value = null
                            emit(AuthState.Unauthenticated)
                        }
                        is RemoteSessionState.Authenticated -> {
                            val currentCached = cachedProfile.value?.takeIf { it.id == session.userId }
                            if (currentCached != null) {
                                if (currentCached.isOnboarded) {
                                    emit(AuthState.Authenticated(currentCached))
                                } else {
                                    emit(AuthState.NeedsOnboarding(userId = session.userId, email = session.email))
                                }
                                return@flow
                            }

                            val profileResult = authRemoteDataSource.fetchProfile(session.userId)
                            profileResult.fold(
                                onSuccess = { dto ->
                                    if (dto == null) {
                                        emit(
                                            AuthState.NeedsOnboarding(
                                                userId = session.userId,
                                                email = session.email,
                                            ),
                                        )
                                    } else {
                                        val profile = dto.toDomain().also { cachedProfile.value = it }
                                        if (profile.isOnboarded) {
                                            emit(AuthState.Authenticated(profile))
                                        } else {
                                            emit(
                                                AuthState.NeedsOnboarding(
                                                    userId = session.userId,
                                                    email = session.email,
                                                ),
                                            )
                                        }
                                    }
                                },
                                onFailure = { error ->
                                    emit(
                                        AuthState.Error(
                                            message = error.message ?: "Unable to verify user profile",
                                            userId = session.userId,
                                            email = session.email,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }
            .distinctUntilChanged()
    }

    override suspend fun currentUserId(): String? {
        if (demoStore.isDemoActive) {
            return if (demoStore.guestSessionEnabled.value) demoStore.guestProfile.id else null
        }
        return authRemoteDataSource.currentUserId()
    }

    override suspend fun currentProfile(): Profile? {
        if (demoStore.isDemoActive) {
            return if (demoStore.guestSessionEnabled.value) demoStore.guestProfile else null
        }
        val userId = currentUserId() ?: return null
        cachedProfile.value?.takeIf { it.id == userId }?.let { return it }
        return authRemoteDataSource.fetchProfile(userId)
            .getOrNull()
            ?.toDomain()
            ?.also { cachedProfile.value = it }
    }

    override suspend fun sendEmailOtp(email: String): Result<Unit> {
        val trimmed = email.trim()
        if (trimmed.isBlank() || !trimmed.contains('@')) {
            return Result.failure(IllegalArgumentException("Enter a valid email address"))
        }
        return authRemoteDataSource.sendEmailOtp(trimmed)
    }

    override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> {
        val trimmedEmail = email.trim()
        val trimmedOtp = otp.trim()
        if (trimmedEmail.isBlank() || trimmedOtp.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid email and OTP"))
        }
        return authRemoteDataSource.verifyEmailOtp(trimmedEmail, trimmedOtp).onSuccess {
            cachedProfile.value = null
            profileRefreshTick.value += 1
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> {
        if (idToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Google ID token cannot be blank"))
        }
        return authRemoteDataSource.signInWithGoogleIdToken(idToken).onSuccess {
            cachedProfile.value = null
            profileRefreshTick.value += 1
        }
    }

    override suspend fun getActiveCampuses(): Result<List<Campus>> {
        if (demoStore.isDemoActive) {
            return Result.success(demoStore.campuses)
        }
        return authRemoteDataSource.getActiveCampuses().map { dtos ->
            dtos.map { it.toDomain() }
        }
    }

    override suspend fun completeOnboarding(input: OnboardingInput): Result<Profile> =
        saveProfile(input)

    override suspend fun updateProfile(input: OnboardingInput): Result<Profile> =
        saveProfile(input)

    override suspend fun getProfile(userId: String): Result<Profile> {
        if (userId.isBlank()) {
            return Result.failure(IllegalArgumentException("userId cannot be blank"))
        }
        return authRemoteDataSource.fetchProfile(userId).mapCatching { dto ->
            dto?.toDomain() ?: throw NoSuchElementException("Profile $userId not found")
        }
    }

    override suspend fun signOut(): Result<Unit> {
        if (demoStore.isDemoActive) {
            demoStore.guestSessionEnabled.value = false
            return Result.success(Unit)
        }
        return authRemoteDataSource.signOut().onSuccess {
            cachedProfile.value = null
            listingDao.clearAll()
            bookmarkDao.clearAll()
            chatCacheDao.clearAll()
            profileRefreshTick.value += 1
        }
    }

    override suspend fun enterGuestMode(): Result<Unit> {
        demoStore.guestSessionEnabled.value = true
        return Result.success(Unit)
    }

    private suspend fun saveProfile(input: OnboardingInput): Result<Profile> {
        val userId = currentUserId()
            ?: return Result.failure(IllegalStateException("Authentication required"))
        if (input.role == UserRole.ADMIN) {
            return Result.failure(IllegalArgumentException("Cannot self-assign ADMIN role"))
        }
        if (input.fullName.isBlank()) {
            return Result.failure(IllegalArgumentException("Full name is required"))
        }
        if (input.campusId.isBlank()) {
            return Result.failure(IllegalArgumentException("Campus selection is required"))
        }

        val dto = ProfileUpsertDto(
            id = userId,
            campusId = input.campusId,
            role = input.role.name,
            fullName = input.fullName.trim(),
            avatarUrl = input.avatarUrl,
            department = input.department?.trim()?.takeIf { it.isNotBlank() },
            studyYear = input.studyYear,
            hostelOrArea = input.hostelOrArea?.trim()?.takeIf { it.isNotBlank() },
            businessName = input.businessName?.trim()?.takeIf { it.isNotBlank() },
            vendorType = input.vendorType?.name,
            areaLandmark = input.areaLandmark?.trim()?.takeIf { it.isNotBlank() },
        )
        return authRemoteDataSource.upsertProfile(dto).map { saved ->
            saved.toDomain().also { profile ->
                cachedProfile.value = profile
                profileRefreshTick.value += 1
            }
        }
    }
}
