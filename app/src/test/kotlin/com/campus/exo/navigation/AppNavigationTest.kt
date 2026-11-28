package com.campus.exo.navigation

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavEntry
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.ChatMessage
import com.campus.exo.core.domain.model.ConversationSummary
import com.campus.exo.core.domain.model.Offer
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.OnboardingInput
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.Review
import com.campus.exo.core.domain.model.SettlementMode
import com.campus.exo.core.domain.model.TransactionRecord
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ChatRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class AppNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val mainDispatcherRule = AppNavMainDispatcherRule()

    @Test
    fun resolveInitialDestination_startsAtLoginWhenUnauthenticated_andHomeWhenAuthenticated() {
        assertEquals(LoginKey, resolveInitialDestination(AuthState.Unauthenticated))
        assertEquals(OnboardingKey, resolveInitialDestination(AuthState.NeedsOnboarding("u1", "a@b.com")))
        assertEquals(
            HomeKey,
            resolveInitialDestination(
                AuthState.Authenticated(
                    Profile(id = "u1", campusId = "vit", role = UserRole.STUDENT, fullName = "Ratul"),
                ),
            ),
        )
    }

    @Test
    fun topLevelNavBarVisibility_showsOnlyOnMainTabs() {
        assertTrue(shouldShowBottomBar(HomeKey))
        assertTrue(shouldShowBottomBar(SavedKey))
        assertTrue(shouldShowBottomBar(ProfileKey))

        assertFalse(shouldShowBottomBar(InboxKey))
        assertFalse(shouldShowBottomBar(LoginKey))
        assertFalse(shouldShowBottomBar(OnboardingKey))
        assertFalse(shouldShowBottomBar(CreateListingKey()))
        assertFalse(shouldShowBottomBar(ListingDetailKey("l1")))
        assertFalse(shouldShowBottomBar(ChatThreadKey("c1")))
        assertFalse(shouldShowBottomBar(AdminQueueKey))
    }

    @Test
    fun authStateTransitions_resetNavigationBackStackCleanly() {
        val profile = Profile(id = "u1", campusId = "vit", role = UserRole.STUDENT, fullName = "Ratul")
        val authRepo = FakeNavAuthRepository(initialState = AuthState.Authenticated(profile))
        val chatRepo = FakeNavChatRepository()
        val viewModel = AppEntryViewModel(authRepo, chatRepo)

        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                AppRootHost(
                    viewModel = viewModel,
                    customEntryProvider = { backStack ->
                        { key ->
                            when (key) {
                                HomeKey -> NavEntry(key) {
                                    Button(onClick = { backStack.add(ProfileKey) }) {
                                        Text("HomeScreen -> Go Profile")
                                    }
                                }
                                ProfileKey -> NavEntry(key) {
                                    Text("ProfileScreen")
                                }
                                LoginKey -> NavEntry(key) {
                                    Text("LoginScreen")
                                }
                                OnboardingKey -> NavEntry(key) {
                                    Text("OnboardingScreen")
                                }
                                else -> NavEntry(key) {
                                    Text("OtherScreen")
                                }
                            }
                        }
                    },
                )
            }
        }

        composeRule.waitForIdle()
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("HomeScreen -> Go Profile").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ProfileScreen").assertIsDisplayed()

        // Sign out -> Unauthenticated -> backstack resets to LoginKey
        authRepo.authStateFlow.value = AuthState.Unauthenticated
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("LoginScreen").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("ProfileScreen").fetchSemanticsNodes().size)

        // Unauthenticated -> NeedsOnboarding -> OnboardingKey
        authRepo.authStateFlow.value = AuthState.NeedsOnboarding("u1", "ratul@vitstudent.ac.in")
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("OnboardingScreen").assertIsDisplayed()

        // NeedsOnboarding -> Authenticated -> fresh HomeKey (not stale ProfileKey)
        authRepo.authStateFlow.value = AuthState.Authenticated(profile)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("HomeScreen -> Go Profile").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("ProfileScreen").fetchSemanticsNodes().size)
    }

    @Test
    fun appEntryViewModel_retryResubscribesObserveAuthStateAndRecoversFromError() = runTest {
        val profile = Profile(id = "u1", campusId = "vit", role = UserRole.STUDENT, fullName = "Ratul")
        var subscriptionCount = 0
        val authRepo = FakeNavAuthRepository(
            observeOverride = {
                flow {
                    subscriptionCount += 1
                    if (subscriptionCount == 1) {
                        emit(AuthState.Error("Temporary network error", userId = "u1"))
                    } else {
                        emit(AuthState.Authenticated(profile))
                    }
                }
            },
        )
        val chatRepo = FakeNavChatRepository()
        val viewModel = AppEntryViewModel(authRepo, chatRepo)

        val collectJob = backgroundScope.launch {
            viewModel.uiState.collect {}
        }
        advanceUntilIdle()

        assertEquals(1, subscriptionCount)
        assertTrue(viewModel.uiState.value.authState is AuthState.Error)

        viewModel.retry()
        advanceUntilIdle()

        assertEquals(2, subscriptionCount)
        assertEquals(AuthState.Authenticated(profile), viewModel.uiState.value.authState)
        collectJob.cancel()
    }

    private class FakeNavAuthRepository(
        initialState: AuthState = AuthState.Loading,
        private val observeOverride: (() -> Flow<AuthState>)? = null,
    ) : AuthRepository {
        val authStateFlow = MutableStateFlow(initialState)

        override fun observeAuthState(): Flow<AuthState> =
            observeOverride?.invoke() ?: authStateFlow

        override suspend fun currentUserId(): String? =
            (authStateFlow.value as? AuthState.Authenticated)?.profile?.id

        override suspend fun currentProfile(): Profile? =
            (authStateFlow.value as? AuthState.Authenticated)?.profile

        override suspend fun sendEmailOtp(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun verifyEmailOtp(email: String, otp: String): Result<Unit> = Result.success(Unit)
        override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = Result.success(Unit)
        override suspend fun getActiveCampuses(): Result<List<Campus>> = Result.success(emptyList())
        override suspend fun completeOnboarding(input: OnboardingInput): Result<Profile> =
            Result.failure(UnsupportedOperationException())
        override suspend fun updateProfile(input: OnboardingInput): Result<Profile> =
            Result.failure(UnsupportedOperationException())
        override suspend fun getProfile(userId: String): Result<Profile> =
            Result.failure(UnsupportedOperationException())
        override suspend fun signOut(): Result<Unit> {
            authStateFlow.value = AuthState.Unauthenticated
            return Result.success(Unit)
        }
    }

    private class FakeNavChatRepository : ChatRepository {
        override fun observeConversations(): Flow<List<ConversationSummary>> =
            MutableStateFlow(emptyList())
        override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
            MutableStateFlow(emptyList())
        override suspend fun getOrCreateConversation(listingId: String, sellerId: String): Result<String> =
            Result.success("c1")
        override suspend fun sendTextMessage(conversationId: String, body: String): Result<ChatMessage> =
            Result.failure(UnsupportedOperationException())
        override suspend fun sendOffer(
            conversationId: String,
            listingId: String,
            sellerId: String,
            amountPaise: Long,
            rentalDays: Int?,
            paymentPreference: SettlementMode,
        ): Result<Offer> = Result.failure(UnsupportedOperationException())
        override suspend fun sendBookingInquiry(
            conversationId: String,
            listingId: String,
            sellerId: String,
            amountPaise: Long,
            preferredDate: String?,
            durationNote: String?,
            guestsOrUnit: String?,
        ): Result<Offer> = Result.failure(UnsupportedOperationException())
        override suspend fun respondToOffer(offerId: String, status: OfferStatus): Result<Unit> =
            Result.success(Unit)
        override suspend fun acceptOffer(offerId: String): Result<String> =
            Result.failure(UnsupportedOperationException())
        override suspend fun confirmVendorInquiry(offerId: String): Result<String> =
            Result.failure(UnsupportedOperationException())
        override suspend fun getTransactionForListing(
            listingId: String,
            buyerId: String?,
        ): Result<TransactionRecord?> = Result.success(null)
        override suspend fun submitReview(
            transactionId: String,
            revieweeId: String,
            stars: Int,
            comment: String?,
        ): Result<Review> = Result.failure(UnsupportedOperationException())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppNavMainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
