package com.campus.exo.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.PedalBike
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.util.MoneyUtils
import java.util.Locale

private const val MAX_SPEC_CHIPS = 6
private val BOOLEAN_AFFIRMATIVE_VALUES = setOf("yes", "no", "true", "false", "included", "available")

/**
 * Editorial listing feed card featuring header metadata, up to 6 spec chips, rounded media preview,
 * seller trust badge overlay, and a butter-yellow `Details >` action pill.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListingCard(
    listing: ListingSummary,
    onDetailsClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(24.dp)
    val categoryIcon = resolveCategoryIcon(listing.listingType, listing.category)
    val locationSubtitle = formatLocationSubtitle(listing.meetupOrArea, listing.distanceMeters)
    val formattedPrice = MoneyUtils.formatInr(listing.pricePaise, listing.priceUnit)
    val specChips = buildSpecChips(listing)
    val trustBadge = resolveTrustBadge(listing)
    val imageUrl = listing.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: listing.imageUrls.firstOrNull { it.isNotBlank() }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = CampusColors.chipSurface,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryIcon,
                            contentDescription = null,
                            tint = CampusColors.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = listing.title,
                        style = CampusTypography.cardTitle,
                        color = CampusColors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = locationSubtitle,
                        style = CampusTypography.subtitle,
                        color = CampusColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = formattedPrice,
                        style = CampusTypography.cardPrice,
                        color = CampusColors.textPrimary,
                        maxLines = 1,
                    )
                    if (listing.isNegotiable) {
                        Text(
                            text = "Negotiable",
                            style = CampusTypography.badgeLabel,
                            color = CampusColors.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (specChips.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    specChips.forEach { chip ->
                        SpecChip(text = chip)
                    }
                }
            }

            val mediaShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(mediaShape)
                    .background(CampusColors.mediaPlaceholder),
            ) {
                var showPlaceholder by remember(imageUrl) { mutableStateOf(true) }
                if (imageUrl == null || showPlaceholder) {
                    MediaPlaceholderBox(categoryIcon)
                }
                if (imageUrl != null) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = listing.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onState = { state ->
                            showPlaceholder = state !is AsyncImagePainter.State.Success
                        },
                    )
                }

                GlassSurface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    shape = RoundedCornerShape(50),
                    tintColor = CampusColors.overlayBadgeBackground.copy(alpha = 0.68f),
                    borderStartAlpha = 0.42f,
                    borderEndAlpha = 0.14f,
                    sheenAlpha = 0.10f,
                    shadowElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = CampusColors.overlayBadgeContent,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = trustBadge,
                            style = CampusTypography.badgeLabel,
                            color = CampusColors.overlayBadgeContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                val ctaShape = RoundedCornerShape(50)
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(ctaShape)
                        .clickable(role = Role.Button) { onDetailsClick(listing.id) },
                    shape = ctaShape,
                    color = CampusColors.accentCta,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Details",
                            style = CampusTypography.pillLabel,
                            color = CampusColors.onAccentCta,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = CampusColors.onAccentCta,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaPlaceholderBox(icon: ImageVector) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CampusColors.mediaPlaceholder),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CampusColors.textSecondary,
            modifier = Modifier.size(40.dp),
        )
    }
}

private fun resolveCategoryIcon(listingType: ListingType, category: String): ImageVector =
    when (listingType) {
        ListingType.VENDOR_ROOM -> Icons.Rounded.Apartment
        ListingType.VENDOR_BIKE -> Icons.Rounded.TwoWheeler
        ListingType.VENDOR_CAR -> Icons.Rounded.DirectionsCar
        ListingType.VENDOR_SERVICE -> Icons.Rounded.Build
        ListingType.P2P_SELL, ListingType.P2P_RENT -> {
            val normalized = category.trim().lowercase(Locale.US)
            when {
                "book" in normalized || "note" in normalized -> Icons.AutoMirrored.Rounded.MenuBook
                "laptop" in normalized || "electronic" in normalized || "calc" in normalized -> Icons.Rounded.LaptopMac
                "cycle" in normalized || "bike" in normalized -> Icons.Rounded.PedalBike
                listingType == ListingType.P2P_RENT -> Icons.Rounded.Storefront
                else -> Icons.Rounded.ShoppingBag
            }
        }
    }

private fun formatLocationSubtitle(meetupOrArea: String, distanceMeters: Int): String {
    val cleanArea = meetupOrArea.trim().ifEmpty { "On campus" }
    if (distanceMeters <= 0) return cleanArea
    val formattedDistance = if (distanceMeters < 1000) {
        "$distanceMeters m"
    } else if (distanceMeters % 1000 == 0) {
        "${distanceMeters / 1000} km"
    } else {
        String.format(Locale.US, "%.1f km", distanceMeters / 1000.0)
    }
    return "$cleanArea · $formattedDistance"
}

private fun buildSpecChips(listing: ListingSummary): List<String> {
    val chips = ArrayList<String>(MAX_SPEC_CHIPS)
    listing.condition?.label?.takeIf { it.isNotBlank() }?.let { chips.add(it) }

    for ((rawKey, rawValue) in listing.attributes) {
        if (chips.size >= MAX_SPEC_CHIPS) break
        val key = rawKey.trim()
        val value = rawValue.trim()
        if (value.isBlank()) continue

        val formatted = if (value.lowercase(Locale.US) in BOOLEAN_AFFIRMATIVE_VALUES && key.isNotBlank()) {
            "$key: $value"
        } else {
            value
        }
        if (formatted !in chips) {
            chips.add(formatted)
        }
    }
    return chips.take(MAX_SPEC_CHIPS)
}

private fun resolveTrustBadge(listing: ListingSummary): String {
    val explicit = listing.ownerBadge.trim()
    if (explicit.isNotBlank()) return explicit
    return when (listing.ownerRole) {
        UserRole.VENDOR -> "Verified Host"
        UserRole.ADMIN -> "Admin"
        UserRole.STUDENT -> "Student"
    }
}

private val PreviewListing = ListingSummary(
    id = "preview-1",
    ownerId = "user-1",
    campusId = "campus-1",
    listingType = ListingType.P2P_SELL,
    category = "Books",
    title = "CLRS Introduction to Algorithms (4th Ed)",
    condition = ListingCondition.LIKE_NEW,
    pricePaise = 65_000L,
    priceUnit = PriceUnit.ITEM,
    isNegotiable = true,
    meetupOrArea = "Hostel 4",
    distanceMeters = 350,
    attributes = linkedMapOf(
        "Subject" to "CSE",
        "Binding" to "Hardcover",
        "Notes" to "Clean",
    ),
    ownerRole = UserRole.STUDENT,
    ownerBadge = "2nd Yr · CSE",
    ownerName = "Ratul",
)

@Preview(name = "ListingCard Light", showBackground = true)
@Composable
private fun ListingCardLightPreview() {
    CampusTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(CampusColors.canvasBackground)
                .padding(16.dp),
        ) {
            ListingCard(
                listing = PreviewListing,
                onDetailsClick = {},
            )
        }
    }
}

@Preview(name = "ListingCard Dark", showBackground = true)
@Composable
private fun ListingCardDarkPreview() {
    CampusTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(CampusColors.canvasBackground)
                .padding(16.dp),
        ) {
            ListingCard(
                listing = PreviewListing.copy(
                    listingType = ListingType.VENDOR_ROOM,
                    category = "Rooms",
                    title = "Sunview Residency Single Room",
                    condition = null,
                    pricePaise = 850_000L,
                    priceUnit = PriceUnit.MONTH,
                    isNegotiable = false,
                    meetupOrArea = "North Gate",
                    distanceMeters = 1_400,
                    attributes = linkedMapOf("AC" to "Yes", "Occupancy" to "Single", "Wi-Fi" to "Included"),
                    ownerRole = UserRole.VENDOR,
                    ownerBadge = "Verified Host",
                ),
                onDetailsClick = {},
            )
        }
    }
}
