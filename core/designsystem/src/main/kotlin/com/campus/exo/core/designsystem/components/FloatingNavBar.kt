package com.campus.exo.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography

/**
 * Top-level navigation destinations shared between `:app` and feature entry points.
 */
enum class TopLevelTab(val label: String) {
    HOME("Home"),
    SAVED("Saved"),
    SELL("Sell"),
    CHATS("Chats"),
    PROFILE("Profile"),
}

private fun TopLevelTab.icon(): ImageVector = when (this) {
    TopLevelTab.HOME -> Icons.Rounded.Home
    TopLevelTab.SAVED -> Icons.Rounded.BookmarkBorder
    TopLevelTab.SELL -> Icons.Rounded.AddCircleOutline
    TopLevelTab.CHATS -> Icons.Rounded.ChatBubbleOutline
    TopLevelTab.PROFILE -> Icons.Rounded.PersonOutline
}

/**
 * Floating editorial pill bottom bar with active pill highlight and optional unread chat counter.
 */
@Composable
fun FloatingNavBar(
    currentTab: TopLevelTab,
    unreadChats: Int,
    onSelectTab: (TopLevelTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val barShape = RoundedCornerShape(32.dp)
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = barShape,
        tintColor = CampusColors.cardSurface.copy(alpha = 0.80f),
        borderStartAlpha = 0.90f,
        borderEndAlpha = 0.34f,
        sheenAlpha = 0.16f,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopLevelTab.entries.forEach { tab ->
                val isSelected = tab == currentTab
                val itemShape = RoundedCornerShape(24.dp)
                val badgeCount = if (tab == TopLevelTab.CHATS && unreadChats > 0) unreadChats else 0

                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                        .clip(itemShape)
                        .background(
                            if (isSelected) CampusColors.chipSurface.copy(alpha = 0.92f)
                            else androidx.compose.ui.graphics.Color.Transparent,
                        )
                        .semantics {
                            selected = isSelected
                            contentDescription = tab.label
                        }
                        .clickable(role = Role.Tab) { onSelectTab(tab) }
                        .padding(horizontal = if (isSelected) 16.dp else 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BadgedBox(
                            modifier = Modifier.padding(
                                end = if (badgeCount > 0) 16.dp else 0.dp,
                            ),
                            badge = {
                                if (badgeCount > 0) {
                                    val badgeText = if (badgeCount > 99) "99+" else badgeCount.toString()
                                    Badge(
                                        modifier = Modifier
                                            .offset(x = 12.dp, y = (-4).dp)
                                            .testTag("nav_badge_${tab.name}"),
                                        containerColor = CampusColors.accentCta,
                                        contentColor = CampusColors.onAccentCta,
                                    ) {
                                        Text(
                                            text = badgeText,
                                            style = CampusTypography.badgeLabel,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = tab.icon(),
                                contentDescription = null,
                                tint = if (isSelected) CampusColors.textPrimary else CampusColors.textSecondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .testTag("nav_icon_${tab.name}"),
                            )
                        }
                        if (isSelected) {
                            Text(
                                text = tab.label,
                                style = CampusTypography.navLabel,
                                color = CampusColors.textPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "FloatingNavBar Light", showBackground = true)
@Composable
private fun FloatingNavBarLightPreview() {
    CampusTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(CampusColors.canvasBackground)
                .padding(16.dp),
        ) {
            FloatingNavBar(
                currentTab = TopLevelTab.HOME,
                unreadChats = 4,
                onSelectTab = {},
            )
        }
    }
}

@Preview(name = "FloatingNavBar Dark", showBackground = true)
@Composable
private fun FloatingNavBarDarkPreview() {
    CampusTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(CampusColors.canvasBackground)
                .padding(16.dp),
        ) {
            FloatingNavBar(
                currentTab = TopLevelTab.CHATS,
                unreadChats = 12,
                onSelectTab = {},
            )
        }
    }
}
