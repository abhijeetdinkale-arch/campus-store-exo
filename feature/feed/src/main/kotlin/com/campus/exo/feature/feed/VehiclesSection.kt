package com.campus.exo.feature.feed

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.campus.exo.core.designsystem.components.GlassSurface
import com.campus.exo.core.designsystem.components.SpecChip
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.util.MoneyUtils

internal enum class VehicleFilterTab(val label: String) {
    ALL("All Rides"),
    BIKES("Bikes"),
    CARS("Cars"),
}

/**
 * Section 3: Dedicated Bike & Car Renting experience with direct WhatsApp booking.
 */
@Composable
internal fun VehiclesSection(
    vehicles: List<ListingSummary>,
    onListingClick: (String) -> Unit,
    onBookmarkClick: (String) -> Unit,
    onWhatsAppRentClick: (ListingSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf(VehicleFilterTab.ALL) }
    val filtered = remember(vehicles, selectedTab) {
        when (selectedTab) {
            VehicleFilterTab.ALL -> vehicles
            VehicleFilterTab.BIKES -> vehicles.filter { it.listingType == ListingType.VENDOR_BIKE }
            VehicleFilterTab.CARS -> vehicles.filter { it.listingType == ListingType.VENDOR_CAR }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VehicleFilterTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) CampusColors.primaryPill else CampusColors.tonalControlSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { selectedTab = tab },
                ) {
                    Text(
                        text = tab.label,
                        style = CampusTypography.pillLabel,
                        color = if (isSelected) CampusColors.onPrimaryPill else CampusColors.textPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CampusColors.cardSurface,
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No bikes or cars listed right now.",
                    style = CampusTypography.subtitle,
                    color = CampusColors.textSecondary,
                    modifier = Modifier.padding(24.dp),
                )
            }
            return@Column
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            filtered.forEach { vehicle ->
                VehicleRentalCard(
                    listing = vehicle,
                    onDetailsClick = { onListingClick(vehicle.id) },
                    onBookmarkClick = { onBookmarkClick(vehicle.id) },
                    onRentClick = { onWhatsAppRentClick(vehicle) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleRentalCard(
    listing: ListingSummary,
    onDetailsClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onRentClick: () -> Unit,
) {
    val isCar = listing.listingType == ListingType.VENDOR_CAR
    val imageUrl = listing.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: listing.imageUrls.firstOrNull { it.isNotBlank() }
    val specs = listing.attributes.entries
        .filterNot { it.key.equals("whatsapp", ignoreCase = true) || it.value.isBlank() }
        .take(3)

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onDetailsClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(CampusColors.mediaPlaceholder),
            ) {
                if (imageUrl != null) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = listing.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFE5EAF3)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isCar) Icons.Rounded.DirectionsCar else Icons.Rounded.TwoWheeler,
                            contentDescription = null,
                            tint = CampusColors.textSecondary,
                            modifier = Modifier.size(56.dp),
                        )
                    }
                }

                GlassSurface(
                    shape = RoundedCornerShape(50),
                    tintColor = CampusColors.cardSurface.copy(alpha = 0.86f),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = if (isCar) "Car Rental" else "Bike / Scooter",
                        style = CampusTypography.badgeLabel,
                        color = CampusColors.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                GlassSurface(
                    shape = CircleShape,
                    tintColor = CampusColors.cardSurface.copy(alpha = 0.86f),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBookmarkClick),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (listing.isBookmarked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Save vehicle",
                            tint = CampusColors.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = listing.title,
                        style = CampusTypography.cardTitle.copy(fontWeight = FontWeight.Bold),
                        color = CampusColors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listing.meetupOrArea,
                        style = CampusTypography.subtitle,
                        color = CampusColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = MoneyUtils.formatInr(listing.pricePaise, listing.priceUnit),
                    style = CampusTypography.cardPrice.copy(fontWeight = FontWeight.ExtraBold),
                    color = CampusColors.textPrimary,
                )
            }

            if (specs.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    specs.forEach { (_, value) ->
                        SpecChip(text = value)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = listing.ownerName.ifBlank { "Campus Rental" },
                    style = CampusTypography.chipLabel,
                    color = CampusColors.textSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.size(8.dp))
                Button(
                    onClick = onRentClick,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CampusColors.accentCta,
                        contentColor = CampusColors.onAccentCta,
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = 42.dp),
                ) {
                    Text(text = "Rent", style = CampusTypography.pillLabel)
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
