package com.campus.exo.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campus.exo.core.domain.model.ChatMessage
import com.campus.exo.core.domain.model.ConversationSummary
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.TransactionKind
import com.campus.exo.core.domain.model.TransactionRecord
import com.campus.exo.core.domain.model.TransactionStatus
import com.campus.exo.core.domain.repository.AuthRepository
import com.campus.exo.core.domain.repository.ChatRepository
import com.campus.exo.core.domain.repository.PaymentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatThreadUiState(
    val conversation: ConversationSummary? = null,
    val currentUserId: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val transaction: TransactionRecord? = null,
    val buyerHandoffCode: String? = null,
    val messageInput: String = "",
    val isSending: Boolean = false,
    val showHandoffDialog: Boolean = false,
    val handoffError: String? = null,
    val showRatingDialog: Boolean = false,
    val reviewSubmitted: Boolean = false,
    val errorMessage: String? = null,
) {
    val isCurrentUserSeller: Boolean
        get() = conversation != null && currentUserId == conversation.sellerId

    val isCurrentUserBuyer: Boolean
        get() = conversation != null && currentUserId == conversation.buyerId

    val canSellerConfirmHandoff: Boolean
        get() = isCurrentUserSeller &&
            transaction?.transactionKind == TransactionKind.P2P_DEAL &&
            transaction.status == TransactionStatus.RESERVED

    val canLeaveReview: Boolean
        get() = !reviewSubmitted &&
            transaction?.status == TransactionStatus.COMPLETED &&
            (
                isCurrentUserBuyer ||
                    (isCurrentUserSeller && transaction.transactionKind == TransactionKind.P2P_DEAL)
                )
}

@HiltViewModel
class ChatThreadViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val paymentRepository: PaymentRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatThreadUiState())
    val uiState: StateFlow<ChatThreadUiState> = _uiState.asStateFlow()

    private var activeConversationId: String = ""
    private var conversationJob: Job? = null
    private var messagesJob: Job? = null

    fun load(conversationId: String) {
        if (conversationId.isBlank() || (activeConversationId == conversationId && messagesJob != null)) return
        activeConversationId = conversationId
        conversationJob?.cancel()
        messagesJob?.cancel()

        conversationJob = viewModelScope.launch {
            val uid = authRepository.currentUserId()
            _uiState.update { it.copy(currentUserId = uid) }
            chatRepository.observeConversations().collect { list ->
                val conv = list.firstOrNull { it.id == conversationId }
                if (conv != null) {
                    _uiState.update { it.copy(conversation = conv) }
                    refreshTransaction(conv.listingId, conv.buyerId)
                }
            }
        }

        messagesJob = viewModelScope.launch {
            chatRepository.observeMessages(conversationId).collect { msgs ->
                _uiState.update { it.copy(messages = msgs) }
            }
        }
    }

    private fun refreshTransaction(listingId: String, buyerId: String) {
        viewModelScope.launch {
            chatRepository.getTransactionForListing(listingId, buyerId).onSuccess { tx ->
                _uiState.update { it.copy(transaction = tx) }
                val conv = _uiState.value.conversation
                val uid = _uiState.value.currentUserId
                if (tx != null &&
                    conv != null &&
                    uid == conv.buyerId &&
                    tx.transactionKind == TransactionKind.P2P_DEAL &&
                    tx.status == TransactionStatus.RESERVED
                ) {
                    paymentRepository.getBuyerHandoffCode(tx.id).onSuccess { code ->
                        _uiState.update { it.copy(buyerHandoffCode = code) }
                    }
                } else {
                    _uiState.update { it.copy(buyerHandoffCode = null) }
                }
            }
        }
    }

    fun onMessageInputChanged(value: String) {
        _uiState.update { it.copy(messageInput = value) }
    }

    fun sendMessage() {
        val convId = activeConversationId
        val body = _uiState.value.messageInput.trim()
        if (convId.isBlank() || body.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, messageInput = "", errorMessage = null) }
            chatRepository.sendTextMessage(convId, body).fold(
                onSuccess = { _uiState.update { it.copy(isSending = false) } },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isSending = false, messageInput = body, errorMessage = err.message)
                    }
                },
            )
        }
    }

    fun acceptOffer(offerId: String) {
        val conv = _uiState.value.conversation ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, errorMessage = null) }
            chatRepository.acceptOffer(offerId).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSending = false) }
                    refreshTransaction(conv.listingId, conv.buyerId)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSending = false, errorMessage = err.message) }
                },
            )
        }
    }

    fun declineOffer(offerId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, errorMessage = null) }
            chatRepository.respondToOffer(offerId, OfferStatus.DECLINED).fold(
                onSuccess = { _uiState.update { it.copy(isSending = false) } },
                onFailure = { err ->
                    _uiState.update { it.copy(isSending = false, errorMessage = err.message) }
                },
            )
        }
    }

    fun confirmVendorInquiry(offerId: String) {
        val conv = _uiState.value.conversation ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, errorMessage = null) }
            chatRepository.confirmVendorInquiry(offerId).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSending = false) }
                    refreshTransaction(conv.listingId, conv.buyerId)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSending = false, errorMessage = err.message) }
                },
            )
        }
    }

    fun openHandoffDialog() {
        _uiState.update { it.copy(showHandoffDialog = true, handoffError = null) }
    }

    fun dismissHandoffDialog() {
        _uiState.update { it.copy(showHandoffDialog = false, handoffError = null) }
    }

    fun submitHandoffCode(code: String) {
        val tx = _uiState.value.transaction ?: return
        val normalized = code.trim()
        if (normalized.length != 4) {
            _uiState.update { it.copy(handoffError = "Enter the 4-digit handoff code") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, handoffError = null) }
            paymentRepository.confirmOfflineHandoff(tx.id, normalized).fold(
                onSuccess = {
                    val conv = _uiState.value.conversation
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            showHandoffDialog = false,
                            handoffError = null,
                            transaction = tx.copy(status = TransactionStatus.COMPLETED),
                            showRatingDialog = true,
                        )
                    }
                    if (conv != null) refreshTransaction(conv.listingId, conv.buyerId)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            handoffError = err.message ?: "Invalid or expired handoff code",
                        )
                    }
                },
            )
        }
    }

    fun openRatingDialog() {
        _uiState.update { it.copy(showRatingDialog = true) }
    }

    fun dismissRatingDialog() {
        _uiState.update { it.copy(showRatingDialog = false) }
    }

    fun submitReview(stars: Int, comment: String) {
        val tx = _uiState.value.transaction ?: return
        val conv = _uiState.value.conversation ?: return
        val revieweeId = conv.otherParticipant.id
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, errorMessage = null) }
            chatRepository.submitReview(tx.id, revieweeId, stars, comment.trim().takeIf { it.isNotBlank() }).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isSending = false, showRatingDialog = false, reviewSubmitted = true)
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSending = false, errorMessage = err.message) }
                },
            )
        }
    }
}
