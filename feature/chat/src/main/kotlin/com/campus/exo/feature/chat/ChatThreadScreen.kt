package com.campus.exo.feature.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campus.exo.core.designsystem.components.SpecChip
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.ChatMessage
import com.campus.exo.core.domain.model.ConversationSummary
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.MsgType
import com.campus.exo.core.domain.model.Offer
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.ProfileSummary
import com.campus.exo.core.domain.model.TransactionKind
import com.campus.exo.core.domain.model.TransactionRecord
import com.campus.exo.core.domain.model.TransactionStatus
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.util.MoneyUtils

@Composable
fun ChatThreadRoute(
    conversationId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChatThreadViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(conversationId) {
        viewModel.load(conversationId)
    }

    ChatThreadScreen(
        uiState = uiState,
        onBack = onBack,
        onMessageInputChanged = viewModel::onMessageInputChanged,
        onSendMessage = viewModel::sendMessage,
        onAcceptOffer = viewModel::acceptOffer,
        onDeclineOffer = viewModel::declineOffer,
        onConfirmVendorInquiry = viewModel::confirmVendorInquiry,
        onOpenHandoffDialog = viewModel::openHandoffDialog,
        onDismissHandoffDialog = viewModel::dismissHandoffDialog,
        onSubmitHandoffCode = viewModel::submitHandoffCode,
        onOpenRatingDialog = viewModel::openRatingDialog,
        onDismissRatingDialog = viewModel::dismissRatingDialog,
        onSubmitReview = viewModel::submitReview,
        modifier = modifier,
    )
}

@Composable
fun ChatThreadScreen(
    uiState: ChatThreadUiState,
    onBack: () -> Unit,
    onMessageInputChanged: (String) -> Unit,
    onSendMessage: () -> Unit,
    onAcceptOffer: (String) -> Unit,
    onDeclineOffer: (String) -> Unit,
    onConfirmVendorInquiry: (String) -> Unit,
    onOpenHandoffDialog: () -> Unit,
    onDismissHandoffDialog: () -> Unit,
    onSubmitHandoffCode: (String) -> Unit,
    onOpenRatingDialog: () -> Unit,
    onDismissRatingDialog: () -> Unit,
    onSubmitReview: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CampusColors.canvasBackground,
        topBar = {
            Surface(
                color = CampusColors.cardSurface,
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = CampusColors.textPrimary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.conversation?.otherParticipant?.fullName ?: "Campus Chat",
                            style = CampusTypography.cardTitle,
                            color = CampusColors.textPrimary,
                        )
                        Text(
                            text = uiState.conversation?.listingTitle.orEmpty(),
                            style = CampusTypography.chipLabel,
                            color = CampusColors.textSecondary,
                        )
                    }
                    uiState.conversation?.otherParticipant?.badgeLabel?.let { badge ->
                        SpecChip(badge)
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = CampusColors.cardSurface,
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = uiState.messageInput,
                        onValueChange = onMessageInputChanged,
                        placeholder = { Text("Message safely in-app...") },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = CircleShape,
                        color = CampusColors.accentCta,
                    ) {
                        IconButton(
                            onClick = onSendMessage,
                            enabled = !uiState.isSending && uiState.messageInput.isNotBlank(),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = CampusColors.onAccentCta,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TransactionStatusBanner(
                uiState = uiState,
                onOpenHandoffDialog = onOpenHandoffDialog,
                onOpenRatingDialog = onOpenRatingDialog,
            )

            if (!uiState.errorMessage.isNullOrBlank()) {
                Text(
                    text = uiState.errorMessage,
                    style = CampusTypography.chipLabel,
                    color = CampusColors.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items = uiState.messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == uiState.currentUserId
                    when (msg.msgType) {
                        MsgType.OFFER -> {
                            OfferBubbleCard(
                                message = msg,
                                isCurrentUserSeller = uiState.isCurrentUserSeller,
                                isSubmitting = uiState.isSending,
                                onAccept = { msg.offerId?.let(onAcceptOffer) },
                                onDecline = { msg.offerId?.let(onDeclineOffer) },
                            )
                        }
                        MsgType.BOOKING_INQUIRY -> {
                            BookingInquiryCard(
                                message = msg,
                                isCurrentUserSeller = uiState.isCurrentUserSeller,
                                isSubmitting = uiState.isSending,
                                onConfirmVisit = { msg.offerId?.let(onConfirmVendorInquiry) },
                                onDecline = { msg.offerId?.let(onDeclineOffer) },
                            )
                        }
                        MsgType.TEXT, MsgType.SYSTEM -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isMine) CampusColors.primaryPill else CampusColors.cardSurface,
                                    border = if (isMine) null else BorderStroke(1.dp, CampusColors.cardBorder),
                                    modifier = Modifier.widthIn(max = 280.dp),
                                ) {
                                    Text(
                                        text = msg.body,
                                        style = CampusTypography.subtitle,
                                        color = if (isMine) CampusColors.onPrimaryPill else CampusColors.textPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showHandoffDialog) {
        HandoffCodeDialog(
            errorMessage = uiState.handoffError,
            isSubmitting = uiState.isSending,
            onDismiss = onDismissHandoffDialog,
            onConfirmCode = onSubmitHandoffCode,
        )
    }

    if (uiState.showRatingDialog) {
        RatingDialog(
            revieweeName = uiState.conversation?.otherParticipant?.fullName ?: "Campus User",
            isSubmitting = uiState.isSending,
            onDismiss = onDismissRatingDialog,
            onSubmit = onSubmitReview,
        )
    }
}

@Composable
private fun TransactionStatusBanner(
    uiState: ChatThreadUiState,
    onOpenHandoffDialog: () -> Unit,
    onOpenRatingDialog: () -> Unit,
) {
    val tx = uiState.transaction ?: return
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                tx.transactionKind == TransactionKind.P2P_DEAL && tx.status == TransactionStatus.RESERVED -> {
                    Text(
                        text = "Reserved for 24h · Meet on campus to inspect & handoff",
                        style = CampusTypography.pillLabel,
                        color = CampusColors.textPrimary,
                    )
                    if (!uiState.buyerHandoffCode.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CampusColors.accentCta,
                        ) {
                            Text(
                                text = "Your Handoff OTP: ${uiState.buyerHandoffCode} (Share at meetup)",
                                style = CampusTypography.pillLabel,
                                color = CampusColors.onAccentCta,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    } else if (uiState.canSellerConfirmHandoff) {
                        Button(
                            onClick = onOpenHandoffDialog,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CampusColors.accentCta,
                                contentColor = CampusColors.onAccentCta,
                            ),
                        ) {
                            Text("Enter Buyer 4-Digit Handoff Code", style = CampusTypography.pillLabel)
                        }
                    }
                }

                tx.status == TransactionStatus.COMPLETED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (tx.transactionKind == TransactionKind.VENDOR_INQUIRY) {
                                "Visit / booking confirmed"
                            } else {
                                "Handoff completed"
                            },
                            style = CampusTypography.pillLabel,
                            color = CampusColors.success,
                        )
                        if (uiState.canLeaveReview) {
                            Button(
                                onClick = onOpenRatingDialog,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CampusColors.accentCta,
                                    contentColor = CampusColors.onAccentCta,
                                ),
                            ) {
                                Text("Leave Rating", style = CampusTypography.chipLabel)
                            }
                        } else if (uiState.reviewSubmitted) {
                            SpecChip("Rated ★")
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun OfferBubbleCard(
    message: ChatMessage,
    isCurrentUserSeller: Boolean,
    isSubmitting: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    val offer = message.offer
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Offer · ${MoneyUtils.formatInr(offer?.amountPaise ?: 0L)}",
                    style = CampusTypography.cardTitle,
                    color = CampusColors.textPrimary,
                )
                SpecChip((offer?.status ?: OfferStatus.PENDING).name)
            }
            if (offer?.rentalDays != null) {
                Text("Duration: ${offer.rentalDays} days", style = CampusTypography.chipLabel, color = CampusColors.textSecondary)
            }
            if (isCurrentUserSeller && offer?.status == OfferStatus.PENDING) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDecline, enabled = !isSubmitting, modifier = Modifier.weight(1f)) {
                        Text("Decline")
                    }
                    Button(
                        onClick = onAccept,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CampusColors.accentCta,
                            contentColor = CampusColors.onAccentCta,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Accept")
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingInquiryCard(
    message: ChatMessage,
    isCurrentUserSeller: Boolean,
    isSubmitting: Boolean,
    onConfirmVisit: () -> Unit,
    onDecline: () -> Unit,
) {
    val offer = message.offer
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Visit / Booking Inquiry", style = CampusTypography.cardTitle, color = CampusColors.textPrimary)
                SpecChip((offer?.status ?: OfferStatus.PENDING).name)
            }
            offer?.preferredDate?.let {
                Text("Preferred date: $it", style = CampusTypography.subtitle, color = CampusColors.textSecondary)
            }
            offer?.durationNote?.let {
                Text("Note: $it", style = CampusTypography.chipLabel, color = CampusColors.textSecondary)
            }
            if (isCurrentUserSeller && offer?.status == OfferStatus.PENDING) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDecline, enabled = !isSubmitting, modifier = Modifier.weight(1f)) {
                        Text("Decline")
                    }
                    Button(
                        onClick = onConfirmVisit,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CampusColors.accentCta,
                            contentColor = CampusColors.onAccentCta,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Confirm Visit")
                    }
                }
            }
        }
    }
}

@Preview(name = "ChatThread Light", showBackground = true)
@Composable
private fun ChatThreadLightPreview() {
    CampusTheme(darkTheme = false) {
        ChatThreadScreen(
            uiState = ChatThreadUiState(
                currentUserId = "b1",
                conversation = ConversationSummary(
                    id = "c1",
                    listingId = "l1",
                    listingTitle = "Casio fx-991EX",
                    listingType = ListingType.P2P_SELL,
                    listingStatus = ListingStatus.RESERVED,
                    listingPricePaise = 75_000L,
                    buyerId = "b1",
                    sellerId = "s1",
                    otherParticipant = ProfileSummary("s1", UserRole.STUDENT, "Ananya", department = "CSE", studyYear = 2),
                ),
                transaction = TransactionRecord(
                    id = "tx1",
                    listingId = "l1",
                    buyerId = "b1",
                    sellerId = "s1",
                    transactionKind = TransactionKind.P2P_DEAL,
                    amountPaise = 70_000L,
                    status = TransactionStatus.RESERVED,
                ),
                buyerHandoffCode = "4829",
                messages = listOf(
                    ChatMessage("m1", "c1", "b1", MsgType.OFFER, "Offered ₹700", offerId = "o1", offer = Offer("o1", "l1", "c1", "b1", "s1", 70_000L, status = OfferStatus.ACCEPTED)),
                ),
            ),
            onBack = {},
            onMessageInputChanged = {},
            onSendMessage = {},
            onAcceptOffer = {},
            onDeclineOffer = {},
            onConfirmVendorInquiry = {},
            onOpenHandoffDialog = {},
            onDismissHandoffDialog = {},
            onSubmitHandoffCode = {},
            onOpenRatingDialog = {},
            onDismissRatingDialog = {},
            onSubmitReview = { _, _ -> },
        )
    }
}
