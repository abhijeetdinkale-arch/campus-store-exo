package com.campus.exo.feature.feed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInFull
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.campus.exo.core.designsystem.components.GlassSurface
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.util.MoneyUtils
import kotlin.math.roundToInt

private val RoomWarmBlush = Color(0xFFF3E2D7)
private val RoomMapIceCanvas = Color(0xFFDBEAF0)

internal enum class RoomDisplayMode {
    LIST,
    MAPS,
}

/**
 * Dedicated Rent Rooms experience inspired by the editorial Property List & Property Maps layout:
 * - Segmented `Room List | Room Maps` pill switcher
 * - Full-bleed rounded photo card with floating Heart button, `View details ↗` pill,
 *   and warm blush bottom metadata tray (`title`, `address`, `price`, icon chips)
 * - Interactive campus street map with photo-pin markers and bottom preview card.
 */
@Composable
internal fun RoomsSection(
    rooms: List<ListingSummary>,
    onListingClick: (String) -> Unit,
    onBookmarkClick: (String) -> Unit,
    onWhatsAppRentClick: (ListingSummary) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var displayMode by remember { mutableStateOf(RoomDisplayMode.LIST) }
    var selectedMapRoomId by remember(rooms) { mutableStateOf(rooms.firstOrNull()?.id) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RoomModeSwitcher(
            selectedMode = displayMode,
            onSelectMode = { displayMode = it },
        )

        if (rooms.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CampusColors.cardSurface,
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No rooms available for the selected filters right now.",
                    style = CampusTypography.subtitle,
                    color = CampusColors.textSecondary,
                    modifier = Modifier.padding(24.dp),
                )
            }
            return@Column
        }

        when (displayMode) {
            RoomDisplayMode.LIST -> {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rooms.forEach { room ->
                        RoomShowcaseCard(
                            listing = room,
                            onDetailsClick = onListingClick,
                            onBookmarkClick = onBookmarkClick,
                            onWhatsAppRentClick = { onWhatsAppRentClick(room) },
                        )
                    }
                }
            }

            RoomDisplayMode.MAPS -> {
                val activeRoom = rooms.firstOrNull { it.id == selectedMapRoomId } ?: rooms.first()
                RoomCampusMapView(
                    rooms = rooms,
                    selectedRoom = activeRoom,
                    onSelectRoom = { selectedMapRoomId = it.id },
                    onDetailsClick = onListingClick,
                    onBookmarkClick = onBookmarkClick,
                    onWhatsAppRentClick = { onWhatsAppRentClick(activeRoom) },
                )
            }
        }
    }
}

@Composable
private fun RoomModeSwitcher(
    selectedMode: RoomDisplayMode,
    onSelectMode: (RoomDisplayMode) -> Unit,
) {
    GlassSurface(
        shape = RoundedCornerShape(50),
        tintColor = CampusColors.cardSurface.copy(alpha = 0.88f),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                Triple(RoomDisplayMode.LIST, "Room List", Icons.Rounded.Home),
                Triple(RoomDisplayMode.MAPS, "Room Maps", Icons.Rounded.Map),
            ).forEach { (mode, label, icon) ->
                val isSelected = selectedMode == mode
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) RoomWarmBlush else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelectMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = CampusColors.textPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = label,
                        style = CampusTypography.pillLabel.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = CampusColors.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoomShowcaseCard(
    listing: ListingSummary,
    onDetailsClick: (String) -> Unit,
    onBookmarkClick: (String) -> Unit,
    onWhatsAppRentClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val imageUrl = listing.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: listing.imageUrls.firstOrNull { it.isNotBlank() }
    val distanceLabel = if (listing.distanceMeters >= 1000) {
        "${"%.1f".format(listing.distanceMeters / 1000.0)} km from campus"
    } else {
        "${listing.distanceMeters}m from campus"
    }
    val specItems = buildRoomSpecItems(listing)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable { onDetailsClick(listing.id) },
        shape = RoundedCornerShape(26.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Rounded hero image with top-right heart pill and bottom-right View details pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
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
                            .background(Color(0xFFE7E3DC)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apartment,
                                contentDescription = null,
                                tint = CampusColors.textSecondary,
                                modifier = Modifier.size(38.dp),
                            )
                            Text(
                                text = listing.ownerBadge,
                                style = CampusTypography.chipLabel,
                                color = CampusColors.textSecondary,
                            )
                        }
                    }
                }

                // Heart / Save circular button
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = "Save room ${listing.title}" }
                        .clickable { onBookmarkClick(listing.id) },
                    shape = CircleShape,
                    color = RoomWarmBlush.copy(alpha = 0.94f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (listing.isBookmarked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = CampusColors.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // View details ↗ pill CTA
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button) { onDetailsClick(listing.id) },
                    shape = RoundedCornerShape(50),
                    color = CampusColors.cardSurface.copy(alpha = 0.96f),
                    shadowElevation = 3.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "View details",
                            style = CampusTypography.chipLabel.copy(fontWeight = FontWeight.Medium),
                            color = CampusColors.textPrimary,
                        )
                        Surface(
                            shape = CircleShape,
                            color = RoomWarmBlush,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.CallMade,
                                    contentDescription = null,
                                    tint = CampusColors.textPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Warm blush-peach details tray at bottom of card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = RoomWarmBlush,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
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
                                style = CampusTypography.cardTitle,
                                color = CampusColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${listing.meetupOrArea} · $distanceLabel",
                                style = CampusTypography.subtitle,
                                color = CampusColors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = MoneyUtils.formatInr(listing.pricePaise, listing.priceUnit),
                            style = CampusTypography.cardPrice,
                            color = CampusColors.textPrimary,
                            maxLines = 1,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            specItems.forEach { (icon, text) ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CampusColors.cardSurface.copy(alpha = 0.92f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = CampusColors.textSecondary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = text,
                                            style = CampusTypography.chipLabel,
                                            color = CampusColors.textPrimary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(role = Role.Button, onClick = onWhatsAppRentClick),
                            shape = RoundedCornerShape(50),
                            color = CampusColors.primaryPill,
                        ) {
                            Text(
                                text = "Rent",
                                style = CampusTypography.pillLabel,
                                color = CampusColors.onPrimaryPill,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomCampusMapView(
    rooms: List<ListingSummary>,
    selectedRoom: ListingSummary,
    onSelectRoom: (ListingSummary) -> Unit,
    onDetailsClick: (String) -> Unit,
    onBookmarkClick: (String) -> Unit,
    onWhatsAppRentClick: () -> Unit,
) {
    val pinAnchors = listOf(
        Pair(0.16f, 0.28f) to -6f,
        Pair(0.62f, 0.14f) to 3f,
        Pair(0.66f, 0.56f) to 5f,
        Pair(0.24f, 0.62f) to -4f,
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(275.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(RoomMapIceCanvas),
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()

            // Crisp architectural street map overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val roadColor = Color.White.copy(alpha = 0.85f)
                val majorRoad = Stroke(width = 24f, cap = StrokeCap.Round)
                val minorRoad = Stroke(width = 12f, cap = StrokeCap.Round)

                val highway = Path().apply {
                    moveTo(size.width * 0.05f, size.height * 0.92f)
                    cubicTo(
                        size.width * 0.35f, size.height * 0.60f,
                        size.width * 0.48f, size.height * 0.18f,
                        size.width * 0.96f, size.height * 0.10f,
                    )
                }
                drawPath(highway, color = roadColor, style = majorRoad)

                val crossAvenue = Path().apply {
                    moveTo(size.width * 0.02f, size.height * 0.18f)
                    quadraticTo(size.width * 0.36f, size.height * 0.30f, size.width * 0.44f, size.height * 0.85f)
                }
                drawPath(crossAvenue, color = roadColor, style = majorRoad)

                listOf(
                    Offset(size.width * 0.44f, size.height * 0.35f) to Offset(size.width * 0.88f, size.height * 0.48f),
                    Offset(size.width * 0.40f, size.height * 0.52f) to Offset(size.width * 0.86f, size.height * 0.68f),
                    Offset(size.width * 0.62f, size.height * 0.24f) to Offset(size.width * 0.52f, size.height * 0.80f),
                    Offset(size.width * 0.76f, size.height * 0.20f) to Offset(size.width * 0.68f, size.height * 0.86f),
                ).forEach { (start, end) ->
                    drawLine(color = roadColor, start = start, end = end, strokeWidth = minorRoad.width, cap = StrokeCap.Round)
                }
            }

            rooms.take(pinAnchors.size).forEachIndexed { idx, room ->
                val (anchor, tilt) = pinAnchors[idx]
                val isSelected = room.id == selectedRoom.id
                val pinX = (widthPx * anchor.first).roundToInt()
                val pinY = (heightPx * anchor.second).roundToInt()

                Column(
                    modifier = Modifier
                        .offset { IntOffset(pinX, pinY) }
                        .rotate(if (isSelected) 0f else tilt)
                        .clickable { onSelectRoom(room) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CampusColors.cardSurface,
                        border = BorderStroke(
                            width = if (isSelected) 2.5.dp else 2.dp,
                            color = if (isSelected) CampusColors.primaryPill else CampusColors.cardSurface,
                        ),
                        shadowElevation = if (isSelected) 8.dp else 4.dp,
                        modifier = Modifier.size(52.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(if (isSelected) RoomWarmBlush else Color(0xFFE7ECF2)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val photo = room.thumbnailUrl ?: room.imageUrls.firstOrNull()
                            if (photo != null) {
                                AsyncImage(
                                    model = photo,
                                    contentDescription = room.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Apartment,
                                    contentDescription = null,
                                    tint = CampusColors.textPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) CampusColors.primaryPill else CampusColors.cardSurface,
                        shadowElevation = 3.dp,
                    ) {
                        Text(
                            text = room.title.substringBefore(" ·").take(18),
                            style = CampusTypography.badgeLabel,
                            color = if (isSelected) CampusColors.onPrimaryPill else CampusColors.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        RoomShowcaseCard(
            listing = selectedRoom,
            onDetailsClick = onDetailsClick,
            onBookmarkClick = onBookmarkClick,
            onWhatsAppRentClick = onWhatsAppRentClick,
        )
    }
}

private fun buildRoomSpecItems(listing: ListingSummary) = buildList {
    val floor = listing.attributes["Floor"] ?: listing.attributes["floor"] ?: listing.attributes["gender"]
    if (!floor.isNullOrBlank()) {
        add(Icons.Rounded.Layers to floor)
    }
    val occupancy = listing.attributes["occupancy"] ?: listing.attributes["Meals"]
    if (!occupancy.isNullOrBlank()) {
        add(Icons.Rounded.Bed to occupancy)
    }
    val area = listing.attributes["Area"] ?: listing.attributes["Wi-Fi"]?.let { "Wi-Fi: $it" }
    if (!area.isNullOrBlank()) {
        add(Icons.Rounded.OpenInFull to area)
    }
}.ifEmpty {
    listOf(
        Icons.Rounded.Apartment to listing.ownerBadge,
    )
}
