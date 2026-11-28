package com.campus.exo.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography

/**
 * Shared alias to `:core:domain`'s [com.campus.exo.core.domain.model.FeedMode] so UI and domain layers
 * share a single enum instance without mapping.
 */
typealias FeedMode = com.campus.exo.core.domain.model.FeedMode

private fun FeedMode.displayLabel(): String = when (this) {
    FeedMode.RENT -> "Rent"
    FeedMode.BUY -> "Buy"
    FeedMode.SELL -> "Sell"
}

/**
 * Segmented editorial pill row (`Rent | Buy | Sell`) for switching top-level marketplace modes.
 */
@Composable
fun ModePillRow(
    selectedMode: FeedMode,
    onSelectMode: (FeedMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FeedMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            val shape = RoundedCornerShape(50)
            Surface(
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(shape)
                    .semantics { selected = isSelected }
                    .clickable(role = Role.Tab) { onSelectMode(mode) },
                shape = shape,
                color = if (isSelected) CampusColors.primaryPill else CampusColors.tonalControlSurface,
                border = null,
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = mode.displayLabel(),
                        style = CampusTypography.pillLabel,
                        color = if (isSelected) CampusColors.onPrimaryPill else CampusColors.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Soft-surface metadata chip used to summarize listing attributes on cards and detail headers.
 */
@Composable
fun SpecChip(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: androidx.compose.ui.graphics.Color = CampusColors.chipSurface,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
    ) {
        Text(
            text = text,
            style = CampusTypography.chipLabel,
            color = CampusColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Preview(name = "Pills Light", showBackground = true)
@Composable
private fun ModePillRowLightPreview() {
    CampusTheme(darkTheme = false) {
        Column(
            modifier = Modifier
                .background(CampusColors.canvasBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModePillRow(selectedMode = FeedMode.RENT, onSelectMode = {})
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpecChip(text = "Like New")
                SpecChip(text = "Deposit ₹500")
            }
        }
    }
}

@Preview(name = "Pills Dark", showBackground = true)
@Composable
private fun ModePillRowDarkPreview() {
    CampusTheme(darkTheme = true) {
        Column(
            modifier = Modifier
                .background(CampusColors.canvasBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModePillRow(selectedMode = FeedMode.BUY, onSelectMode = {})
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpecChip(text = "Like New")
                SpecChip(text = "Deposit ₹500")
            }
        }
    }
}
