package com.campus.exo.feature.listing.detail

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.designsystem.util.WhatsAppLauncher
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.IdVerificationStatus
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingDetail
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.ProfileSummary
import com.campus.exo.core.domain.model.ReportReason
import com.campus.exo.core.domain.model.SettlementMode
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.util.MoneyUtils
import kotlinx.coroutines.launch

private val DetailObsidianBackground = Color(0xFF16171B)
private val DetailLightCanvas = Color(0xFFECEEF2)

@Composable
fun ListingDetailRoute(
    listingId: String,
    onBack: () -> Unit,
    onOpenChat: (conversationId: String) -> Unit,
    modifier: Modifier = Modifier,
    onEditListing: ((String) -> Unit)? = null,
    onNavigateToDetail: ((String) -> Unit)? = null,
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

    val context = LocalContext.current
    ListingDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onChatClick = viewModel::openChat,
        onToggleBookmark = viewModel::toggleBookmark,
        onOpenOfferOrInquiry = {
            val detail = uiState.listing
            if (detail != null) {
                WhatsAppLauncher.openListingWhatsApp(
                    context = context,
                    rawWhatsappNumber = detail.attributes["whatsapp"],
                    listingType = detail.listingType,
                    sellerName = detail.owner.businessName?.takeIf { it.isNotBlank() } ?: detail.owner.fullName,
                    title = detail.title,
                    pricePaise = detail.pricePaise,
                    priceUnitSuffix = detail.priceUnit.suffix,
                )
            }
        },
        onDismissOfferSheet = viewModel::dismissOfferOrInquirySheet,
        onSubmitOffer = viewModel::submitOffer,
        onSubmitVisitInquiry = viewModel::submitVisitInquiry,
        onOpenReportDialog = viewModel::openReportDialog,
        onDismissReportDialog = viewModel::dismissReportDialog,
        onSubmitReport = viewModel::submitReport,
        onEditClick = { uiState.listing?.id?.let { onEditListing?.invoke(it) } },
        onRetry = viewModel::retry,
        onListingClick = onNavigateToDetail,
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
    onListingClick: ((String) -> Unit)? = null,
) {
    val listing = uiState.listing
    val context = LocalContext.current
    val isReservedP2p = listing != null &&
        !uiState.isOwner &&
        listing.listingType.isP2p &&
        listing.status == ListingStatus.RESERVED

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DetailLightCanvas,
        bottomBar = {
            if (listing != null) {
                DetailObsidianBottomBar(
                    listing = listing,
                    isOwner = uiState.isOwner,
                    isReservedP2p = isReservedP2p,
                    isSubmitting = uiState.isSubmittingAction,
                    onPrimaryAction = if (uiState.isOwner) onEditClick else onOpenOfferOrInquiry,
                    onToggleBookmark = onToggleBookmark,
                    onShareClick = { shareListing(context, listing) },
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
                    CircularProgressIndicator(color = DetailObsidianBackground)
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
                        color = Color.White,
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
                                        containerColor = DetailObsidianBackground,
                                        contentColor = Color.White,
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
                LuxuryDetailContent(
                    listing = listing,
                    similarListings = uiState.similarListings,
                    statusBanner = uiState.statusBanner,
                    onBack = onBack,
                    onShareClick = { shareListing(context, listing) },
                    onOpenReportDialog = onOpenReportDialog,
                    onListingClick = onListingClick,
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

/**
 * Pinned Obsidian Bottom Bar hosting:
 * - High-contrast Pure White Pill Button ("ADD TO CART" / "BUY ON WHATSAPP" / "RENT ON WHATSAPP")
 * - Action Row: "♡ Save" and "↑ Share"
 */
@Composable
private fun DetailObsidianBottomBar(
    listing: ListingDetail,
    isOwner: Boolean,
    isReservedP2p: Boolean,
    isSubmitting: Boolean,
    onPrimaryAction: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShareClick: () -> Unit,
) {
    Surface(
        color = DetailObsidianBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // High-Contrast Pure White CTA Button ("ADD TO CART" / "BUY ON WHATSAPP")
            Button(
                onClick = onPrimaryAction,
                enabled = !isSubmitting && !isReservedP2p,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = DetailObsidianBackground,
                    disabledContainerColor = Color.White.copy(alpha = 0.40f),
                    disabledContentColor = DetailObsidianBackground.copy(alpha = 0.60f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                val label = when {
                    isOwner -> "Edit Listing"
                    isReservedP2p -> "Reserved"
                    listing.listingType == ListingType.P2P_SELL -> "Buy on WhatsApp"
                    else -> "Rent on WhatsApp"
                }
                Text(
                    text = label,
                    style = CampusTypography.pillLabel.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                    ),
                )
            }

            // Row Below CTA: Save (Heart) & Share (matches "♡ Save" and "↑ Share")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onToggleBookmark)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .semantics { contentDescription = "Bookmark listing" },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (listing.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (listing.isBookmarked) "Saved" else "Save",
                        style = CampusTypography.subtitle.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onShareClick)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Share",
                        style = CampusTypography.subtitle.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                    )
                }
            }
        }
    }
}

/**
 * Editorial Luxury item details matching the clean watch/luxury showcase layout:
 * - Minimalist top bar: chevron back `<` + share `↑` / report
 * - Upper gallery: Clean centered product photo with dots pager `••••`
 * - Lower Obsidian Sheet:
 *   - Grab handle
 *   - Bold price ($205.99 / ₹4,200)
 *   - Clean title
 *   - Options row: "Choose your spec" + rounded tiles
 *   - Additional Information: key-value spec table & description
 *   - Similar items: white card photo carousel
 */
@Composable
private fun LuxuryDetailContent(
    listing: ListingDetail,
    similarListings: List<ListingSummary>,
    statusBanner: String?,
    onBack: () -> Unit,
    onShareClick: () -> Unit,
    onOpenReportDialog: () -> Unit,
    onListingClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val images = listing.imageUrls
    val pagerState = rememberPagerState(pageCount = { maxOf(1, images.size) })
    val quickSpecs = remember(listing) { buildQuickSpecs(listing) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // 1. Top Minimalist App Bar (Back chevron & right action icons)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = DetailObsidianBackground,
                    modifier = Modifier.size(22.dp),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onShareClick,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share",
                        tint = DetailObsidianBackground,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onOpenReportDialog,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "Report listing",
                        tint = DetailObsidianBackground.copy(alpha = 0.6f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        if (!statusBanner.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Text(
                    text = statusBanner,
                    style = CampusTypography.chipLabel,
                    color = DetailObsidianBackground,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        // 2. Centered Product Photo Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .padding(horizontal = 20.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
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
                            style = CampusTypography.cardTitle,
                            color = DetailObsidianBackground.copy(alpha = 0.5f),
                        )
                    }
                } else {
                    AsyncImage(
                        model = url,
                        contentDescription = "${listing.title} photo ${page + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // 3. Subtle Dots Pager Indicator (••••)
        if (images.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(images.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .size(
                                width = if (isSelected) 14.dp else 5.dp,
                                height = 5.dp,
                            )
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isSelected) DetailObsidianBackground else DetailObsidianBackground.copy(alpha = 0.25f),
                            ),
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
        }

        // 4. Luxury Dark Obsidian Bottom Sheet Container (#16171B)
        Surface(
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = DetailObsidianBackground,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Horizontal Grab Handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 44.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.32f)),
                )

                // Price (Large, Bold White)
                Text(
                    text = MoneyUtils.formatInr(listing.pricePaise, listing.priceUnit),
                    style = CampusTypography.displayGreeting.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                    ),
                    color = Color.White,
                )

                // Product Title
                Text(
                    text = listing.title,
                    style = CampusTypography.cardTitle.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 25.sp,
                    ),
                    color = Color.White.copy(alpha = 0.92f),
                )

                // Quick Specs / Options Header Row ("Choose your size" / "Size guide")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Choose your spec",
                        style = CampusTypography.chipLabel,
                        color = Color.White.copy(alpha = 0.60f),
                    )
                    Text(
                        text = listing.meetupOrArea.ifBlank { "Campus Pickup" },
                        style = CampusTypography.chipLabel,
                        color = Color.White.copy(alpha = 0.60f),
                    )
                }

                // Horizontal Row of Rounded Option Tiles ([ 28 mm ] [ 32 mm ] [ 36 mm ] [ 40 mm ])
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    quickSpecs.forEach { spec ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF24262E),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = spec,
                                    style = CampusTypography.chipLabel.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Section: Additional Information
                Text(
                    text = "Additional Information",
                    style = CampusTypography.cardTitle.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val distanceText = if (listing.distanceMeters >= 1000) {
                        "${"%.1f".format(listing.distanceMeters / 1000.0)} km from gate"
                    } else {
                        "${listing.distanceMeters}m from gate"
                    }
                    val infoRows = mutableListOf(
                        "Campus" to listing.campus.name,
                        "Meetup Location" to "${listing.meetupOrArea} · $distanceText",
                        "Seller" to (listing.owner.businessName ?: listing.owner.fullName),
                        "Category" to listing.category,
                    )
                    listing.condition?.let { infoRows.add("Condition" to it.label) }
                    listing.attributes.forEach { (k, v) ->
                        if (v.isNotBlank() && !k.equals("whatsapp", ignoreCase = true)) {
                            infoRows.add(k.replace('_', ' ').replaceFirstChar { it.uppercase() } to v)
                        }
                    }

                    infoRows.forEach { (label, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = label,
                                style = CampusTypography.subtitle,
                                color = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.weight(0.45f),
                            )
                            Text(
                                text = value,
                                style = CampusTypography.subtitle.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                                modifier = Modifier.weight(0.55f),
                                textAlign = TextAlign.End,
                            )
                        }
                    }

                    if (listing.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Description",
                            style = CampusTypography.subtitle,
                            color = Color.White.copy(alpha = 0.55f),
                        )
                        Text(
                            text = listing.description,
                            style = CampusTypography.subtitle.copy(lineHeight = 20.sp),
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }

                // Section: Similar Items
                if (similarListings.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Similar items",
                        style = CampusTypography.cardTitle.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        items(similarListings.size) { index ->
                            val item = similarListings[index]
                            Column(
                                modifier = Modifier
                                    .width(112.dp)
                                    .clickable { onListingClick?.invoke(item.id) },
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .size(width = 112.dp, height = 135.dp)
                                        .clip(RoundedCornerShape(18.dp)),
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.White,
                                ) {
                                    val itemImage = item.thumbnailUrl?.takeIf { it.isNotBlank() }
                                        ?: item.imageUrls.firstOrNull { it.isNotBlank() }
                                    if (itemImage != null) {
                                        AsyncImage(
                                            model = itemImage,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(8.dp),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = item.category.take(4),
                                                style = CampusTypography.chipLabel,
                                                color = DetailObsidianBackground.copy(alpha = 0.4f),
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = MoneyUtils.formatInr(item.pricePaise, item.priceUnit),
                                    style = CampusTypography.pillLabel.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                )
                                Text(
                                    text = item.title,
                                    style = CampusTypography.chipLabel.copy(fontSize = 11.sp),
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

private fun buildQuickSpecs(listing: ListingDetail): List<String> {
    val specs = mutableListOf<String>()
    listing.condition?.let { specs.add(it.label) }
    if (listing.isNegotiable) {
        specs.add("Negotiable")
    } else {
        specs.add("Fixed Price")
    }
    if (listing.listingType.isP2p) {
        specs.add("Student P2P")
    } else {
        specs.add("Campus Partner")
    }
    listing.attributes.entries
        .filterNot { it.key.equals("whatsapp", ignoreCase = true) }
        .take(2)
        .forEach { (_, v) ->
            if (v.isNotBlank()) specs.add(v)
        }
    if (specs.isEmpty()) {
        specs.addAll(listOf("Direct WhatsApp", "Instant Deal", "Campus Verified"))
    }
    return specs.take(4)
}

private fun shareListing(context: Context, listing: ListingDetail) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        putExtra(
            Intent.EXTRA_TEXT,
            "Check out \"${listing.title}\" (${MoneyUtils.formatInr(listing.pricePaise, listing.priceUnit)}) on Campus Store!",
        )
        type = "text/plain"
    }
    val shareIntent = Intent.createChooser(sendIntent, "Share listing")
    shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(shareIntent)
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
                label = { Text("Offer Amount (₹)") },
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
            Text("Settlement Preference", style = CampusTypography.subtitle, color = CampusColors.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    SettlementMode.OFFLINE_MEETUP to "Offline Meetup (₹0)",
                    SettlementMode.IN_APP_ESCROW to "In-App Escrow (Soon)",
                ).forEach { (mode, label) ->
                    val isSelected = settlementMode == mode
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) CampusColors.primaryPill else CampusColors.chipSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { settlementMode = mode },
                    ) {
                        Text(
                            text = label,
                            style = CampusTypography.chipLabel,
                            color = if (isSelected) CampusColors.onPrimaryPill else CampusColors.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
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
    var preferredDate by remember { mutableStateOf("") }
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
