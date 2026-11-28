package com.campus.exo.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.campus.exo.core.designsystem.components.FloatingNavBar
import com.campus.exo.core.designsystem.components.TopLevelTab
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ChatRepository
import com.campus.exo.feature.auth.LoginRoute
import com.campus.exo.feature.auth.OnboardingRoute
import com.campus.exo.feature.chat.ChatThreadRoute
import com.campus.exo.feature.chat.InboxRoute
import com.campus.exo.feature.feed.HomeFeedRoute
import com.campus.exo.feature.feed.SavedListingsRoute
import com.campus.exo.feature.listing.create.CreateListingRoute
import com.campus.exo.feature.listing.detail.ListingDetailRoute
import com.campus.exo.feature.profile.AdminQueueRoute
import com.campus.exo.feature.profile.ProfileRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
sealed interface CampusNavKey : NavKey

@Serializable data object LoginKey : CampusNavKey
@Serializable data object OnboardingKey : CampusNavKey
@Serializable data object HomeKey : CampusNavKey
@Serializable data object SavedKey : CampusNavKey
@Serializable data class CreateListingKey(val editingListingId: String? = null) : CampusNavKey
@Serializable data class ListingDetailKey(val listingId: String) : CampusNavKey
@Serializable data object InboxKey : CampusNavKey
@Serializable data class ChatThreadKey(val conversationId: String) : CampusNavKey
@Serializable data object ProfileKey : CampusNavKey
@Serializable data object AdminQueueKey : CampusNavKey

fun resolveInitialDestination(authState: AuthState): CampusNavKey = when (authState) {
    AuthState.Loading,
    AuthState.Unauthenticated,
    is AuthState.Error,
    -> LoginKey
    is AuthState.NeedsOnboarding -> OnboardingKey
    is AuthState.Authenticated -> HomeKey
}

fun shouldShowBottomBar(key: NavKey?): Boolean = when (key) {
    HomeKey, SavedKey, ProfileKey -> true
    else -> false
}

private fun NavKey?.toTopLevelTab(): TopLevelTab = when (this) {
    SavedKey -> TopLevelTab.SAVED
    ProfileKey -> TopLevelTab.PROFILE
    else -> TopLevelTab.HOME
}

data class AppShellUiState(
    val authState: AuthState = AuthState.Loading,
    val unreadChats: Int = 0,
)

@HiltViewModel
class AppEntryViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    chatRepository: ChatRepository,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<AppShellUiState> = retryTrigger
        .flatMapLatest {
            combine(
                authRepository.observeAuthState(),
                chatRepository.observeConversations(),
            ) { auth, conversations ->
                val unread = if (auth is AuthState.Authenticated) {
                    conversations.sumOf { it.unreadCount }
                } else {
                    0
                }
                AppShellUiState(authState = auth, unreadChats = unread)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AppShellUiState(),
        )

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    fun retry() {
        retryTrigger.value += 1
    }
}

@Composable
fun AppRoot(
    modifier: Modifier = Modifier,
    viewModel: AppEntryViewModel = hiltViewModel(),
) {
    AppRootHost(
        viewModel = viewModel,
        modifier = modifier,
    )
}

@Composable
internal fun AppRootHost(
    viewModel: AppEntryViewModel,
    modifier: Modifier = Modifier,
    customEntryProvider: ((NavBackStack<NavKey>) -> (NavKey) -> NavEntry<NavKey>)? = null,
) {
    val shellState by viewModel.uiState.collectAsStateWithLifecycle()

    when (val auth = shellState.authState) {
        AuthState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(CampusColors.canvasBackground),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = CampusColors.primaryPill)
            }
        }

        is AuthState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(CampusColors.canvasBackground)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = CampusColors.cardSurface,
                    border = BorderStroke(1.dp, CampusColors.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = auth.message,
                            style = CampusTypography.cardTitle,
                            color = CampusColors.textPrimary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = viewModel::signOut) {
                                Text("Sign out")
                            }
                            Button(
                                onClick = viewModel::retry,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CampusColors.accentCta,
                                    contentColor = CampusColors.onAccentCta,
                                ),
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        }

        else -> {
            val rootDest = resolveInitialDestination(auth)
            key(rootDest) {
                AppNavigation(
                    initialKey = rootDest,
                    unreadChats = shellState.unreadChats,
                    modifier = modifier,
                    customEntryProvider = customEntryProvider,
                )
            }
        }
    }
}

@Composable
fun AppNavigation(
    initialKey: CampusNavKey,
    unreadChats: Int,
    modifier: Modifier = Modifier,
    customEntryProvider: ((NavBackStack<NavKey>) -> (NavKey) -> NavEntry<NavKey>)? = null,
) {
    key(initialKey) {
        val backStack = rememberNavBackStack(initialKey)
        val currentKey = backStack.lastOrNull()
        val resolvedEntryProvider = customEntryProvider?.invoke(backStack) ?: entryProvider {
            entry<LoginKey> {
                LoginRoute(
                    onAuthComplete = { needsOnboarding ->
                        backStack.clear()
                        backStack.add(if (needsOnboarding) OnboardingKey else HomeKey)
                    },
                )
            }
            entry<OnboardingKey> {
                OnboardingRoute(
                    onOnboardingComplete = {
                        backStack.clear()
                        backStack.add(HomeKey)
                    },
                )
            }
            entry<HomeKey> {
                HomeFeedRoute(
                    onNavigateToDetail = { listingId -> backStack.add(ListingDetailKey(listingId)) },
                    onNavigateToSell = { backStack.add(CreateListingKey()) },
                    onMenuClick = { backStack.add(ProfileKey) },
                    onNotificationClick = { backStack.add(SavedKey) },
                    onNavigateToSaved = { backStack.add(SavedKey) },
                )
            }
            entry<SavedKey> {
                SavedListingsRoute(
                    onNavigateToDetail = { listingId -> backStack.add(ListingDetailKey(listingId)) },
                )
            }
            entry<CreateListingKey> { key ->
                CreateListingRoute(
                    editingListingId = key.editingListingId,
                    onCreated = { backStack.removeLastOrNull() },
                    onBack = { backStack.removeLastOrNull() },
                )
            }
            entry<ListingDetailKey> { key ->
                ListingDetailRoute(
                    listingId = key.listingId,
                    onBack = { backStack.removeLastOrNull() },
                    onOpenChat = { conversationId -> backStack.add(ChatThreadKey(conversationId)) },
                    onEditListing = { id -> backStack.add(CreateListingKey(editingListingId = id)) },
                    onNavigateToDetail = { id -> backStack.add(ListingDetailKey(id)) },
                )
            }
            entry<InboxKey> {
                InboxRoute(
                    onOpenThread = { conversationId -> backStack.add(ChatThreadKey(conversationId)) },
                )
            }
            entry<ChatThreadKey> { key ->
                ChatThreadRoute(
                    conversationId = key.conversationId,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
            entry<ProfileKey> {
                ProfileRoute(
                    onOpenListing = { listingId -> backStack.add(ListingDetailKey(listingId)) },
                    onEditListing = { listingId -> backStack.add(CreateListingKey(editingListingId = listingId)) },
                    onOpenAdminQueue = { backStack.add(AdminQueueKey) },
                )
            }
            entry<AdminQueueKey> {
                AdminQueueRoute(
                    onBack = { backStack.removeLastOrNull() },
                )
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(CampusColors.canvasBackground)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            NavDisplay(
                backStack = backStack,
                onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                entryProvider = resolvedEntryProvider,
                modifier = Modifier.fillMaxSize(),
            )

            if (shouldShowBottomBar(currentKey) && currentKey != HomeKey) {
                FloatingNavBar(
                    currentTab = currentKey.toTopLevelTab(),
                    unreadChats = unreadChats,
                    onSelectTab = { tab ->
                        when (tab) {
                            TopLevelTab.HOME -> switchTopLevelTab(backStack, HomeKey)
                            TopLevelTab.SAVED -> switchTopLevelTab(backStack, SavedKey)
                            TopLevelTab.SELL -> backStack.add(CreateListingKey())
                            TopLevelTab.PROFILE -> switchTopLevelTab(backStack, ProfileKey)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

private fun switchTopLevelTab(
    backStack: MutableList<NavKey>,
    target: CampusNavKey,
) {
    if (backStack.lastOrNull() == target) return
    backStack.clear()
    backStack.add(HomeKey)
    if (target != HomeKey) {
        backStack.add(target)
    }
}
