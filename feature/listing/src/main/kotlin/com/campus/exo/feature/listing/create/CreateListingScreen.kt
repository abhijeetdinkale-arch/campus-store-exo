package com.campus.exo.feature.listing.create

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.campus.exo.core.designsystem.components.SpecChip
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.UserRole

@Composable
fun CreateListingRoute(
    editingListingId: String? = null,
    onCreated: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreateListingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnCreated by rememberUpdatedState(onCreated)

    LaunchedEffect(editingListingId) {
        viewModel.loadForEdit(editingListingId)
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                CreateListingEffect.ListingCreated -> currentOnCreated()
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onPhotosAdded(uris.map { it.toString() })
        }
    }

    val proofPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        viewModel.onProofUriSelected(uri?.toString())
    }

    if (uiState.showPaymentStep) {
        VendorPaymentScreen(
            uiState = uiState,
            onToggleBoost = viewModel::onToggleBoost,
            onUtrChanged = viewModel::onUpiUtrChanged,
            onPickProof = {
                proofPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onSubmitPayment = viewModel::submitVendorPayment,
            onBack = onBack,
            onRetryUpload = viewModel::retryDraftUpload,
            modifier = modifier,
        )
    } else {
        CreateListingScreen(
            uiState = uiState,
            onListingTypeSelected = viewModel::onListingTypeSelected,
            onCategorySelected = viewModel::onCategorySelected,
            onTitleChanged = viewModel::onTitleChanged,
            onDescriptionChanged = viewModel::onDescriptionChanged,
            onConditionSelected = viewModel::onConditionSelected,
            onPriceChanged = viewModel::onPriceChanged,
            onPriceUnitSelected = viewModel::onPriceUnitSelected,
            onNegotiableToggled = viewModel::onNegotiableToggled,
            onMeetupOrAreaChanged = viewModel::onMeetupOrAreaChanged,
            onDistanceChanged = viewModel::onDistanceMetersChanged,
            onAttributeChanged = viewModel::onAttributeChanged,
            onPickPhotos = {
                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemovePhoto = viewModel::onRemoveLocalPhoto,
            onSubmit = viewModel::submitListing,
            onBack = onBack,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateListingScreen(
    uiState: CreateListingUiState,
    onListingTypeSelected: (ListingType) -> Unit,
    onCategorySelected: (String) -> Unit,
    onTitleChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onConditionSelected: (ListingCondition) -> Unit,
    onPriceChanged: (String) -> Unit,
    onPriceUnitSelected: (PriceUnit) -> Unit,
    onNegotiableToggled: (Boolean) -> Unit,
    onMeetupOrAreaChanged: (String) -> Unit,
    onDistanceChanged: (String) -> Unit,
    onAttributeChanged: (String, String) -> Unit,
    onPickPhotos: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val allowedTypes = when (uiState.userRole) {
        UserRole.STUDENT -> listOf(ListingType.P2P_SELL, ListingType.P2P_RENT)
        UserRole.VENDOR -> listOf(
            ListingType.VENDOR_ROOM,
            ListingType.VENDOR_BIKE,
            ListingType.VENDOR_CAR,
            ListingType.VENDOR_SERVICE,
        )
        UserRole.ADMIN -> ListingType.entries
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CampusColors.canvasBackground,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = CampusColors.textPrimary,
                    )
                }
                Text(
                    text = if (uiState.editingListingId != null) "Edit Listing" else "Post on Campus",
                    style = CampusTypography.displayGreeting,
                    color = CampusColors.textPrimary,
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CampusColors.cardSurface,
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = if (uiState.userRole == UserRole.STUDENT) {
                            "Student Listing Fee: ₹0 (Free)"
                        } else {
                            "Partner Listing · Admin Verified UPI"
                        },
                        style = CampusTypography.chipLabel,
                        color = CampusColors.textSecondary,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        allowedTypes.forEach { type ->
                            val selected = uiState.listingType == type
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) CampusColors.primaryPill else CampusColors.chipSurface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onListingTypeSelected(type) },
                            ) {
                                Text(
                                    text = listingTypeLabel(type),
                                    style = CampusTypography.pillLabel,
                                    color = if (selected) CampusColors.onPrimaryPill else CampusColors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = uiState.title,
                        onValueChange = onTitleChanged,
                        label = { Text("Title") },
                        isError = uiState.fieldErrors.containsKey("title"),
                        supportingText = uiState.fieldErrors["title"]?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (uiState.listingType.isP2p) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("Calculators & Gear", "Books", "Electronics", "Cycles & Sports", "Hostel Essentials").forEach { cat ->
                                ChoiceChip(
                                    label = cat,
                                    selected = uiState.category == cat,
                                    onClick = { onCategorySelected(cat) },
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ListingCondition.entries.forEach { cond ->
                                ChoiceChip(
                                    label = cond.label,
                                    selected = uiState.condition == cond,
                                    onClick = { onConditionSelected(cond) },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.priceText,
                            onValueChange = onPriceChanged,
                            label = { Text("Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = uiState.fieldErrors.containsKey("pricePaise"),
                            supportingText = uiState.fieldErrors["pricePaise"]?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        if (uiState.listingType != ListingType.P2P_SELL) {
                            val unitChoices = if (uiState.listingType == ListingType.P2P_RENT) {
                                listOf(PriceUnit.HOUR, PriceUnit.DAY, PriceUnit.WEEK)
                            } else {
                                listOf(PriceUnit.HOUR, PriceUnit.DAY, PriceUnit.WEEK, PriceUnit.MONTH)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                unitChoices.forEach { unit ->
                                    ChoiceChip(
                                        label = unit.name.lowercase(),
                                        selected = uiState.priceUnit == unit,
                                        onClick = { onPriceUnitSelected(unit) },
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Price negotiable", style = CampusTypography.subtitle, color = CampusColors.textPrimary)
                        Switch(checked = uiState.isNegotiable, onCheckedChange = onNegotiableToggled)
                    }

                    OutlinedTextField(
                        value = uiState.meetupOrArea,
                        onValueChange = onMeetupOrAreaChanged,
                        label = { Text(if (uiState.listingType.isP2p) "Campus meetup spot" else "Area landmark near gate") },
                        isError = uiState.fieldErrors.containsKey("meetupOrArea"),
                        supportingText = uiState.fieldErrors["meetupOrArea"]?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = uiState.attributes["whatsapp"].orEmpty(),
                        onValueChange = { onAttributeChanged("whatsapp", it) },
                        label = { Text("WhatsApp number") },
                        placeholder = { Text("10-digit WhatsApp number (e.g. 9876543210)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        isError = uiState.fieldErrors.containsKey("whatsapp"),
                        supportingText = uiState.fieldErrors["whatsapp"]?.let { msg -> { Text(msg) } }
                            ?: { Text("Buyers & renters message you directly on WhatsApp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = uiState.distanceText,
                        onValueChange = onDistanceChanged,
                        label = { Text("Distance from Main Gate (meters)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Category-specific required fields
                    when (uiState.listingType) {
                        ListingType.VENDOR_ROOM -> {
                            Text("Gender preference", style = CampusTypography.subtitle, color = CampusColors.textSecondary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Boys", "Girls", "Co-ed").forEach { g ->
                                    ChoiceChip(g, uiState.attributes["gender"] == g) { onAttributeChanged("gender", g) }
                                }
                            }
                            Text("Occupancy", style = CampusTypography.subtitle, color = CampusColors.textSecondary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Single", "Double", "Triple").forEach { o ->
                                    ChoiceChip(o, uiState.attributes["occupancy"] == o) { onAttributeChanged("occupancy", o) }
                                }
                            }
                        }
                        ListingType.VENDOR_BIKE, ListingType.VENDOR_CAR -> {
                            OutlinedTextField(
                                value = uiState.attributes["vehicle_model"].orEmpty(),
                                onValueChange = { onAttributeChanged("vehicle_model", it) },
                                label = { Text("Vehicle model") },
                                isError = uiState.fieldErrors.containsKey("vehicle_model"),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        ListingType.VENDOR_SERVICE -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Tiffin", "Laundry", "Tutoring", "Other").forEach { svc ->
                                    ChoiceChip(svc, uiState.attributes["service_type"] == svc) {
                                        onAttributeChanged("service_type", svc)
                                    }
                                }
                            }
                        }
                        ListingType.P2P_SELL, ListingType.P2P_RENT -> {
                            OutlinedTextField(
                                value = uiState.attributes["target_year"].orEmpty(),
                                onValueChange = { onAttributeChanged("target_year", it) },
                                label = { Text("Best for academic year (optional, e.g. 1st Yr)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.description,
                        onValueChange = onDescriptionChanged,
                        label = { Text("Description") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Photos (${uiState.localPhotoUris.size + uiState.remoteImagePaths.size})",
                            style = CampusTypography.pillLabel,
                            color = CampusColors.textPrimary,
                        )
                        OutlinedButton(onClick = onPickPhotos) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Add Photos")
                        }
                    }

                    if (uiState.fieldErrors["photos"] != null) {
                        Text(
                            text = uiState.fieldErrors["photos"].orEmpty(),
                            style = CampusTypography.chipLabel,
                            color = CampusColors.error,
                        )
                    }

                    if (uiState.localPhotoUris.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.localPhotoUris) { uri ->
                                Box(modifier = Modifier.size(72.dp)) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Selected photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(14.dp)),
                                    )
                                    IconButton(
                                        onClick = { onRemovePhoto(uri) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(22.dp)
                                            .background(CampusColors.primaryPill, RoundedCornerShape(50)),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove photo",
                                            tint = CampusColors.onPrimaryPill,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.errorMessage,
                            style = CampusTypography.subtitle,
                            color = CampusColors.error,
                        )
                    }

                    Button(
                        onClick = onSubmit,
                        enabled = !uiState.isSubmitting,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CampusColors.accentCta,
                            contentColor = CampusColors.onAccentCta,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        val cta = when {
                            uiState.editingListingId != null -> "Save Changes"
                            uiState.listingType.isVendor -> "Continue to Partner Payment"
                            else -> "Publish Free Listing"
                        }
                        Text(text = cta, style = CampusTypography.pillLabel)
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) CampusColors.primaryPill else CampusColors.chipSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = CampusTypography.chipLabel,
            color = if (selected) CampusColors.onPrimaryPill else CampusColors.textPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

private fun listingTypeLabel(type: ListingType): String = when (type) {
    ListingType.P2P_SELL -> "Sell Item"
    ListingType.P2P_RENT -> "Rent Out"
    ListingType.VENDOR_ROOM -> "Room / PG"
    ListingType.VENDOR_BIKE -> "Bike / Scooter"
    ListingType.VENDOR_CAR -> "Car Rental"
    ListingType.VENDOR_SERVICE -> "Service"
}

@Preview(name = "CreateListing Light", showBackground = true)
@Composable
private fun CreateListingLightPreview() {
    CampusTheme(darkTheme = false) {
        CreateListingScreen(
            uiState = CreateListingUiState(title = "Casio fx-991EX", priceText = "750"),
            onListingTypeSelected = {},
            onCategorySelected = {},
            onTitleChanged = {},
            onDescriptionChanged = {},
            onConditionSelected = {},
            onPriceChanged = {},
            onPriceUnitSelected = {},
            onNegotiableToggled = {},
            onMeetupOrAreaChanged = {},
            onDistanceChanged = {},
            onAttributeChanged = { _, _ -> },
            onPickPhotos = {},
            onRemovePhoto = {},
            onSubmit = {},
            onBack = {},
        )
    }
}
