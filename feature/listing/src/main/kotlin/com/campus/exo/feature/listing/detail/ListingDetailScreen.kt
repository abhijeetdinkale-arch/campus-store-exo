package com.campus.exo.feature.listing.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.campus.exo.core.designsystem.components.GlassSurface
import com.campus.exo.core.designsystem.components.SpecChip
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.IdVerificationStatus
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingDetail
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.ProfileSummary
import com.campus.exo.core.domain.model.ReportReason
import com.campus.exo.core.domain.model.SettlementMode
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.util.MoneyUtils
import kotlinx.coroutines.launch

@Composable
fun ListingDetailRoute(
    listingId: String,
    onBack: () -> Unit,
    onOpenChat: (conversationId: String) -> Unit,
    modifier: Modifier = Modifier,
    onEditListing: ((String) -> Unit)? = null,
    viewModel: ListingDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOpenChat by rememberUpdatedState(onOpenChat)

    LaunchedEffect(listingId) {
        viewModel.load(listingId)
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ListingDetailEffect.OpenChat -> currentOpenChat(effect.conversationId)
            }
        }
    }

    ListingDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onChatClick = viewModel::openChat,
        onToggleBookmark = viewModel::toggleBookmark,
        onOpenOfferOrInquiry = viewModel::openOfferOrInquirySheet,
        onDismissOfferSheet = viewModel::dismissOfferOrInquirySheet,
        onSubmitOffer = viewModel::submitOffer,
        onSubmitVisitInquiry = viewModel::submitVisitInquiry,
        onOpenReportDialog = viewModel::openReportDialog,
        onDismissReportDialog = viewModel::dismissReportDialog,
        onSubmitReport = viewModel::submitReport,
        onEditClick = { uiState.listing?.id?.let { onEditListing?.invoke(it) } },
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListingDetailScreen(
    uiState: ListingDetailUiState,
    onBack: () -> Unit,
    onChatClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenOfferOrInquiry: () -> Unit,
    onDismissOfferSheet: () -> Unit,
    onSubmitOffer: (amountText: String, rentalDays: Int?, settlementMode: SettlementMode) -> Unit,
    onSubmitVisitInquiry: (preferredDate: String, durationNote: String, guestsOrUnit: String, offeredAmountText: String) -> Unit,
    onOpenReportDialog: () -> Unit,
    onDismissReportDialog: () -> Unit,
    onSubmitReport: (ReportReason, String) -> Unit,
    onEditClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listing = uiState.listing

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CampusColors.canvasBackground,
        bottomBar = {
            if (listing != null) {
                DetailBottomBar(
                    listing = listing,
                    isOwner = uiState.isOwner,
                    isSubmitting = uiState.isSubmittingAction,
                    onChatClick = onChatClick,
                    onPrimaryAction = if (uiState.isOwner) onEditClick else onOpenOfferOrInquiry,
                )
            }
        },
    ) { innerPadding ->
        when {
            uiState.isLoading && listing == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = CampusColors.primaryPill)
                }
            }

            listing == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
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
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = uiState.errorMessage ?: "Listing unavailable",
                                style = CampusTypography.cardTitle,
                                color = CampusColors.textPrimary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(onClick = onBack) { Text("Back") }
                                Button(
                                    onClick = onRetry,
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
                DetailContent(
                    listing = listing,
                    isOwner = uiState.isOwner,
                    statusBanner = uiState.statusBanner,
                    onBack = onBack,
                    onChatClick = onChatClick,
                    onToggleBookmark = onToggleBookmark,
                    onOpenReportDialog = onOpenReportDialog,
                    modifier = Modifier.padding(innerPadding),
                )
            }
        }
    }

    if (uiState.showOfferOrInquirySheet && listing != null) {
        if (listing.listingType.isP2p) {
            MakeOfferSheet(
                listing = listing,
                onDismiss = onDismissOfferSheet,
                onSubmit = onSubmitOffer,
            )
        } else {
            VisitInquirySheet(
                listing = listing,
                onDismiss = onDismissOfferSheet,
                onSubmit = onSubmitVisitInquiry,
            )
        }
    }

    if (uiState.showReportDialog) {
        ReportListingDialog(
            onDismiss = onDismissReportDialog,
            onSubmit = onSubmitReport,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailContent(
    listing: ListingDetail,
    isOwner: Boolean,
    statusBanner: String?,
    onBack: () -> Unit,
    onChatClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenReportDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val images = listing.imageUrls
    val pagerState = rememberPagerState(pageCount = { maxOf(1, images.size) })
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = CampusColors.primaryPill,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = CampusColors.onPrimaryPill,
                    )
                }
            }
            Text(
                text = "Listing Details",
                style = CampusTypography.pillLabel,
                color = CampusColors.textPrimary,
            )
            GlassSurface(
                shape = CircleShape,
                tintColor = CampusColors.glassSurface,
                shadowElevation = 1.dp,
            ) {
                IconButton(onClick = onOpenReportDialog, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "Report listing",
                        tint = CampusColors.textPrimary,
                    )
                }
            }
        }

        if (!statusBanner.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CampusColors.cardSurface,
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = statusBanner,
                    style = CampusTypography.chipLabel,
                    color = CampusColors.textPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(CampusColors.mediaPlaceholder),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val url = images.getOrNull(page)
                if (url.isNullOrBlank()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = listing.category,
                            style = CampusTypography.subtitle,
                            color = CampusColors.textSecondary,
                        )
                    }
                } else {
                    AsyncImage(
                        model = url,
                        contentDescription = "${listing.title} photo ${page + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            GlassSurface(
                shape = RoundedCornerShape(50),
                tintColor = CampusColors.cardSurface.copy(alpha = 0.80f),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
            ) {
                val dist = if (listing.distanceMeters >= 1000) {
                    "${"%.1f".format(listing.distanceMeters / 1000.0)} km"
                } else {
                    "${listing.distanceMeters}m"
                }
                Text(
                    text = "${listing.meetupOrArea} · $dist",
                    style = CampusTypography.chipLabel,
                    color = CampusColors.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }

            // Privacy rule: Chat + Bookmark butter-yellow circular actions ONLY (no Call button)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isOwner) {
                    Surface(
                        shape = CircleShape,
                        color = CampusColors.accentCta,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .semantics { contentDescription = "Chat with seller" }
                            .clickable(onClick = onChatClick),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Chat,
                                contentDescription = null,
                                tint = CampusColors.onAccentCta,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = CampusColors.accentCta,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = "Bookmark listing" }
                        .clickable(onClick = onToggleBookmark),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (listing.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = CampusColors.onAccentCta,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        if (images.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                itemsIndexed(images) { idx, url ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (pagerState.currentPage == idx) 2.dp else 1.dp,
                            color = if (pagerState.currentPage == idx) CampusColors.primaryPill else CampusColors.cardBorder,
                        ),
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } },
                    ) {
                        AsyncImage(
                            model = url,
                            contentDescription = "Thumbnail ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = listing.title,
                style = CampusTypography.displayGreeting,
                color = CampusColors.textPrimary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = MoneyUtils.formatInr(listing.pricePaise, listing.priceUnit),
                    style = CampusTypography.cardPrice,
                    color = CampusColors.textPrimary,
                )
                if (listing.isNegotiable) SpecChip("Negotiable", containerColor = CampusColors.tonalControlSurface)
                SpecChip(
                    text = if (listing.listingType.isP2p) "Offline Meetup · Escrow Soon" else "Campus Partner",
                    containerColor = CampusColors.tonalControlSurface,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpecChip(listing.category, containerColor = CampusColors.tonalControlSurface)
                listing.condition?.let { SpecChip(it.label, containerColor = CampusColors.tonalControlSurface) }
                listing.attributes.entries.forEach { (k, v) ->
                    if (v.isNotBlank()) SpecChip("${k.replace('_', ' ')}: $v", containerColor = CampusColors.tonalControlSurface)
                }
            }

            Text(
                text = "Description",
                style = CampusTypography.pillLabel,
                color = CampusColors.textPrimary,
            )
            Text(
                text = listing.description.ifBlank { "No additional description provided." },
                style = CampusTypography.subtitle,
                color = CampusColors.textSecondary,
            )
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CampusColors.cardSurface,
            border = BorderStroke(1.dp, CampusColors.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = listing.owner.businessName?.takeIf { it.isNotBlank() } ?: listing.owner.fullName,
                        style = CampusTypography.cardTitle,
                        color = CampusColors.textPrimary,
                    )
                    Text(
                        text = "${listing.owner.badgeLabel} · ${listing.campus.name}",
                        style = CampusTypography.subtitle,
                        color = CampusColors.textSecondary,
                    )
                }
                if (listing.owner.ratingCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CampusColors.chipSurface,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = CampusColors.textPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${"%.1f".format(listing.owner.ratingAvg)} (${listing.owner.ratingCount})",
                                style = CampusTypography.chipLabel,
                                color = CampusColors.textPrimary,
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun DetailBottomBar(
    listing: ListingDetail,
    isOwner: Boolean,
    isSubmitting: Boolean,
    onChatClick: () -> Unit,
    onPrimaryAction: () -> Unit,
) {
    GlassSurface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tintColor = CampusColors.cardSurface.copy(alpha = 0.82f),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = MoneyUtils.formatInr(listing.pricePaise, listing.priceUnit),
                    style = CampusTypography.cardPrice,
                    color = CampusColors.textPrimary,
                )
                Text(
                    text = if (listing.listingType.isP2p) "In-app chat only" else "No phone numbers exposed",
                    style = CampusTypography.chipLabel,
                    color = CampusColors.textSecondary,
                )
            }
            if (!isOwner) {
                OutlinedButton(
                    onClick = onChatClick,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, CampusColors.cardBorder),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Chat", color = CampusColors.textPrimary)
                }
            }
            val isReservedP2p = !isOwner &&
                listing.listingType.isP2p &&
                listing.status == ListingStatus.RESERVED
            Button(
                onClick = onPrimaryAction,
                enabled = !isSubmitting && !isReservedP2p,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CampusColors.accentCta,
                    contentColor = CampusColors.onAccentCta,
                ),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                val label = when {
                    isOwner -> "Edit Listing"
                    isReservedP2p -> "Reserved"
                    listing.listingType.isP2p -> "Make Offer"
                    else -> "Request Visit / Book"
                }
                Text(text = label, style = CampusTypography.pillLabel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MakeOfferSheet(
    listing: ListingDetail,
    onDismiss: () -> Unit,
    onSubmit: (amountText: String, rentalDays: Int?, settlementMode: SettlementMode) -> Unit,
) {
    var amountText by remember { mutableStateOf((listing.pricePaise / 100).toString()) }
    var rentalDaysText by remember { mutableStateOf(if (listing.listingType == ListingType.P2P_RENT) "3" else "") }
    var settlementMode by remember { mutableStateOf(SettlementMode.OFFLINE_MEETUP) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CampusColors.cardSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Make an Offer", style = CampusTypography.cardTitle, color = CampusColors.textPrimary)
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Offer amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (listing.listingType == ListingType.P2P_RENT) {
                OutlinedTextField(
                    value = rentalDaysText,
                    onValueChange = { rentalDaysText = it },
                    label = { Text("Rental duration (days)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpecChip("Offline Meetup (Active)")
                SpecChip("In-App Escrow (Coming v1.5)")
            }
            Button(
                onClick = { onSubmit(amountText, rentalDaysText.toIntOrNull(), settlementMode) },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CampusColors.accentCta,
                    contentColor = CampusColors.onAccentCta,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Send Offer in Chat", style = CampusTypography.pillLabel)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VisitInquirySheet(
    listing: ListingDetail,
    onDismiss: () -> Unit,
    onSubmit: (preferredDate: String, durationNote: String, guestsOrUnit: String, offeredAmountText: String) -> Unit,
) {
    var preferredDate by remember { mutableStateOf("Tomorrow 5 PM") }
    var durationNote by remember { mutableStateOf("") }
    var guestsOrUnit by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf((listing.pricePaise / 100).toString()) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CampusColors.cardSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Request Visit / Booking", style = CampusTypography.cardTitle, color = CampusColors.textPrimary)
            OutlinedTextField(
                value = preferredDate,
                onValueChange = { preferredDate = it },
                label = { Text("Preferred visit / start date") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = durationNote,
                onValueChange = { durationNote = it },
                label = { Text("Duration / semester note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = guestsOrUnit,
                onValueChange = { guestsOrUnit = it },
                label = { Text("Bed / unit / vehicle count (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onSubmit(preferredDate, durationNote, guestsOrUnit, amountText) },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CampusColors.accentCta,
                    contentColor = CampusColors.onAccentCta,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Send Request in Chat", style = CampusTypography.pillLabel)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ReportListingDialog(
    onDismiss: () -> Unit,
    onSubmit: (ReportReason, String) -> Unit,
) {
    var selectedReason by remember { mutableStateOf(ReportReason.SPAM_OR_SCAM) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report listing") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportReason.entries.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (reason == selectedReason) CampusColors.chipSurface else CampusColors.cardSurface,
                            )
                            .clickable { selectedReason = reason }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(reason.label, style = CampusTypography.subtitle, color = CampusColors.textPrimary)
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Additional details (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(selectedReason, details) }) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Preview(name = "ListingDetail Light", showBackground = true)
@Composable
private fun ListingDetailLightPreview() {
    CampusTheme(darkTheme = false) {
        ListingDetailScreen(
            uiState = ListingDetailUiState(
                listing = ListingDetail(
                    id = "1",
                    owner = ProfileSummary(
                        id = "o1",
                        role = UserRole.STUDENT,
                        fullName = "Ananya",
                        department = "CSE",
                        studyYear = 2,
                        idVerificationStatus = IdVerificationStatus.DOMAIN_VERIFIED,
                        ratingAvg = 4.9,
                        ratingCount = 4,
                    ),
                    campus = Campus("vit", "VIT Vellore", "Vellore", "TN"),
                    listingType = ListingType.P2P_SELL,
                    category = "Calculators & Gear",
                    title = "Casio fx-991EX",
                    description = "Clean calculator, used 1 semester.",
                    condition = ListingCondition.LIKE_NEW,
                    pricePaise = 75_000L,
                    meetupOrArea = "Hostel Gate B",
                    distanceMeters = 250,
                ),
                isLoading = false,
            ),
            onBack = {},
            onChatClick = {},
            onToggleBookmark = {},
            onOpenOfferOrInquiry = {},
            onDismissOfferSheet = {},
            onSubmitOffer = { _, _, _ -> },
            onSubmitVisitInquiry = { _, _, _, _ -> },
            onOpenReportDialog = {},
            onDismissReportDialog = {},
            onSubmitReport = { _, _ -> },
            onEditClick = {},
            onRetry = {},
        )
    }
}
