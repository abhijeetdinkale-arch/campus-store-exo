package com.campus.exo.feature.feed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.DistanceFilter
import com.campus.exo.core.domain.model.FeedFilter
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CampusPickerSheet(
    campuses: List<Campus>,
    selectedCampusId: String,
    selectedDistance: DistanceFilter,
    onDismiss: () -> Unit,
    onApply: (campusId: String, distance: DistanceFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingCampusId by remember(selectedCampusId, campuses) {
        mutableStateOf(selectedCampusId.ifBlank { campuses.firstOrNull()?.id.orEmpty() })
    }
    var pendingDistance by remember(selectedDistance) { mutableStateOf(selectedDistance) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CampusColors.cardSurface,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Campus & Radius",
                style = CampusTypography.cardTitle,
                color = CampusColors.textPrimary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select campus",
                    style = CampusTypography.subtitle,
                    color = CampusColors.textSecondary,
                )
                campuses.forEach { campus ->
                    val isSelected = campus.id == pendingCampusId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { pendingCampusId = campus.id },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) CampusColors.primaryPill else CampusColors.chipSurface,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                text = campus.name,
                                style = CampusTypography.pillLabel,
                                color = if (isSelected) CampusColors.onPrimaryPill else CampusColors.textPrimary,
                            )
                            Text(
                                text = "${campus.city}, ${campus.state}",
                                style = CampusTypography.chipLabel,
                                color = if (isSelected) CampusColors.onPrimaryPill.copy(alpha = 0.8f) else CampusColors.textSecondary,
                            )
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Max distance from campus gate",
                    style = CampusTypography.subtitle,
                    color = CampusColors.textSecondary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DistanceFilter.entries.forEach { option ->
                        FilterOptionPill(
                            label = option.label,
                            selected = pendingDistance == option,
                            onClick = { pendingDistance = option },
                        )
                    }
                }
            }
            Button(
                onClick = {
                    if (pendingCampusId.isNotBlank()) {
                        onApply(pendingCampusId, pendingDistance)
                    }
                },
                enabled = pendingCampusId.isNotBlank(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CampusColors.accentCta,
                    contentColor = CampusColors.onAccentCta,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(text = "Apply campus & radius", style = CampusTypography.pillLabel)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    currentFilter: FeedFilter,
    onDismiss: () -> Unit,
    onApply: (
        minPricePaise: Long?,
        maxPricePaise: Long?,
        condition: ListingCondition?,
        targetYear: Int?,
        genderPreference: String?,
        occupancy: String?,
        distance: DistanceFilter,
    ) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectSource: (com.campus.exo.core.domain.model.FeedSourceFilter) -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
) {
    var minPriceText by remember(currentFilter.minPricePaise) {
        mutableStateOf(currentFilter.minPricePaise?.div(100)?.toString().orEmpty())
    }
    var maxPriceText by remember(currentFilter.maxPricePaise) {
        mutableStateOf(currentFilter.maxPricePaise?.div(100)?.toString().orEmpty())
    }
    var selectedCondition by remember(currentFilter.condition) { mutableStateOf(currentFilter.condition) }
    var selectedYear by remember(currentFilter.targetYear) { mutableStateOf(currentFilter.targetYear) }
    var selectedGender by remember(currentFilter.genderPreference) { mutableStateOf(currentFilter.genderPreference) }
    var selectedOccupancy by remember(currentFilter.occupancy) { mutableStateOf(currentFilter.occupancy) }
    var selectedDistance by remember(currentFilter.distance) { mutableStateOf(currentFilter.distance) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CampusColors.cardSurface,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Filters",
                    style = CampusTypography.cardTitle,
                    color = CampusColors.textPrimary,
                )
                TextButton(onClick = {
                    onReset()
                    onDismiss()
                }) {
                    Text("Reset all", color = CampusColors.textSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = minPriceText,
                    onValueChange = { minPriceText = it },
                    label = { Text("Min price (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CampusColors.primaryPill,
                        unfocusedBorderColor = CampusColors.cardBorder,
                    ),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = maxPriceText,
                    onValueChange = { maxPriceText = it },
                    label = { Text("Max price (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CampusColors.primaryPill,
                        unfocusedBorderColor = CampusColors.cardBorder,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }

            FilterSection(title = "Posted by") {
                com.campus.exo.core.domain.model.FeedSourceFilter.entries.forEach { source ->
                    FilterOptionPill(
                        label = source.label,
                        selected = currentFilter.source == source,
                        onClick = { onSelectSource(source) },
                    )
                }
            }

            FilterSection(title = "Category") {
                FEED_CATEGORIES.forEach { cat ->
                    val isSelected = (currentFilter.category ?: "All") == cat
                    FilterOptionPill(
                        label = cat,
                        selected = isSelected,
                        onClick = { onSelectCategory(cat) },
                    )
                }
            }

            FilterSection(title = "Condition") {
                ListingCondition.entries.forEach { condition ->
                    FilterOptionPill(
                        label = condition.label,
                        selected = selectedCondition == condition,
                        onClick = {
                            selectedCondition = if (selectedCondition == condition) null else condition
                        },
                    )
                }
            }

            FilterSection(title = "Recommended Academic Year") {
                listOf(1 to "1st Yr", 2 to "2nd Yr", 3 to "3rd Yr", 4 to "4th Yr").forEach { (year, label) ->
                    FilterOptionPill(
                        label = label,
                        selected = selectedYear == year,
                        onClick = { selectedYear = if (selectedYear == year) null else year },
                    )
                }
            }

            FilterSection(title = "PG / Room Gender") {
                listOf("Boys", "Girls", "Co-ed").forEach { gender ->
                    FilterOptionPill(
                        label = gender,
                        selected = selectedGender == gender,
                        onClick = { selectedGender = if (selectedGender == gender) null else gender },
                    )
                }
            }

            FilterSection(title = "Room Occupancy") {
                listOf("Single", "Double", "Triple").forEach { occupancy ->
                    FilterOptionPill(
                        label = occupancy,
                        selected = selectedOccupancy == occupancy,
                        onClick = {
                            selectedOccupancy = if (selectedOccupancy == occupancy) null else occupancy
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, CampusColors.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel", color = CampusColors.textPrimary)
                }
                Button(
                    onClick = {
                        onApply(
                            MoneyUtils.parseInrToPaise(minPriceText),
                            MoneyUtils.parseInrToPaise(maxPriceText),
                            selectedCondition,
                            selectedYear,
                            selectedGender,
                            selectedOccupancy,
                            DistanceFilter.ALL,
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CampusColors.accentCta,
                        contentColor = CampusColors.onAccentCta,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Apply filters", style = CampusTypography.pillLabel)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = CampusTypography.subtitle,
            color = CampusColors.textSecondary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content()
        }
    }
}

@Composable
internal fun FilterOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    unselectedColor: androidx.compose.ui.graphics.Color = CampusColors.chipSurface,
) {
    val shape = RoundedCornerShape(50)
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (selected) CampusColors.primaryPill else unselectedColor,
    ) {
        Text(
            text = label,
            style = CampusTypography.chipLabel,
            color = if (selected) CampusColors.onPrimaryPill else CampusColors.textPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
