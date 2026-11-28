package com.campus.exo.feature.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.campus.exo.core.designsystem.components.SpecChip
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.ConversationSummary
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.ProfileSummary
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.util.MoneyUtils

@Composable
fun InboxRoute(
    onOpenThread: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    InboxScreen(
        uiState = uiState,
        onOpenThread = onOpenThread,
        modifier = modifier,
    )
}

@Composable
fun InboxScreen(
    uiState: InboxUiState,
    onOpenThread: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CampusColors.canvasBackground),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Text(
                    text = "Messages",
                    style = CampusTypography.displayGreeting,
                    color = CampusColors.textPrimary,
                )
            }

            when (uiState) {
                InboxUiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = CampusColors.primaryPill)
                        }
                    }
                }

                is InboxUiState.Error -> {
                    item(key = "error") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = CampusColors.cardSurface,
                            border = BorderStroke(1.dp, CampusColors.error),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = uiState.message,
                                style = CampusTypography.subtitle,
                                color = CampusColors.error,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                }

                is InboxUiState.Success -> {
                    if (uiState.conversations.isEmpty()) {
                        item(key = "empty") {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = CampusColors.cardSurface,
                                border = BorderStroke(1.dp, CampusColors.cardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "No chats yet",
                                        style = CampusTypography.cardTitle,
                                        color = CampusColors.textPrimary,
                                    )
                                    Text(
                                        text = "Tap Chat or Make Offer on any campus listing to message safely inside the app.",
                                        style = CampusTypography.subtitle,
                                        color = CampusColors.textSecondary,
                                    )
                                }
                            }
                        }
                    } else {
                        items(items = uiState.conversations, key = { it.id }) { conversation ->
                            ConversationRowCard(
                                conversation = conversation,
                                onClick = { onOpenThread(conversation.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationRowCard(
    conversation: ConversationSummary,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CampusColors.mediaPlaceholder,
                modifier = Modifier.size(56.dp),
            ) {
                if (!conversation.listingThumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = conversation.listingThumbnailUrl,
                        contentDescription = conversation.listingTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = conversation.otherParticipant.fullName.take(1).uppercase(),
                            style = CampusTypography.cardTitle,
                            color = CampusColors.textPrimary,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = conversation.otherParticipant.fullName,
                        style = CampusTypography.cardTitle,
                        color = CampusColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (conversation.unreadCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = CampusColors.accentCta,
                        ) {
                            Text(
                                text = conversation.unreadCount.toString(),
                                style = CampusTypography.badgeLabel,
                                color = CampusColors.onAccentCta,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                Text(
                    text = "${conversation.listingTitle} · ${MoneyUtils.formatInr(conversation.listingPricePaise, conversation.listingPriceUnit)}",
                    style = CampusTypography.chipLabel,
                    color = CampusColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SpecChip(conversation.otherParticipant.badgeLabel)
                    Text(
                        text = conversation.lastMessageText.orEmpty(),
                        style = CampusTypography.subtitle,
                        color = CampusColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(name = "Inbox Light", showBackground = true)
@Composable
private fun InboxLightPreview() {
    CampusTheme(darkTheme = false) {
        InboxScreen(
            uiState = InboxUiState.Success(
                listOf(
                    ConversationSummary(
                        id = "c1",
                        listingId = "l1",
                        listingTitle = "Casio fx-991EX",
                        listingType = ListingType.P2P_SELL,
                        listingStatus = ListingStatus.ACTIVE,
                        listingPricePaise = 75_000L,
                        buyerId = "b1",
                        sellerId = "s1",
                        otherParticipant = ProfileSummary("s1", UserRole.STUDENT, "Ananya", department = "CSE", studyYear = 2),
                        lastMessageText = "Can we meet at Library steps?",
                        unreadCount = 2,
                    ),
                ),
            ),
            onOpenThread = {},
        )
    }
}
