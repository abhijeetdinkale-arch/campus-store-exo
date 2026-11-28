package com.campus.exo.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campus.exo.core.domain.model.ConversationSummary
import com.campus.exo.core.domain.repository.ChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface InboxUiState {
    data object Loading : InboxUiState
    data class Success(val conversations: List<ConversationSummary>) : InboxUiState
    data class Error(val message: String) : InboxUiState
}

@HiltViewModel
class InboxViewModel @Inject constructor(
    chatRepository: ChatRepository,
) : ViewModel() {

    val uiState: StateFlow<InboxUiState> = chatRepository.observeConversations()
        .map<List<ConversationSummary>, InboxUiState> { InboxUiState.Success(it) }
        .catch { emit(InboxUiState.Error(it.message ?: "Unable to load messages")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = InboxUiState.Loading,
        )
}
