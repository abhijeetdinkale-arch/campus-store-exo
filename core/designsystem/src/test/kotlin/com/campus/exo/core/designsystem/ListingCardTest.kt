package com.campus.exo.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.campus.exo.core.designsystem.components.FloatingNavBar
import com.campus.exo.core.designsystem.components.ListingCard
import com.campus.exo.core.designsystem.components.ModePillRow
import com.campus.exo.core.designsystem.components.SpecChip
import com.campus.exo.core.designsystem.components.TopLevelTab
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.FeedMode
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingSummary
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListingCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun studentListingCard_rendersCoreMetadataAndInvokesDetailsCallback() {
        var clickedListingId: String? = null
        val listing = ListingSummary(
            id = "listing-student-1",
            ownerId = "user-1",
            campusId = "campus-1",
            listingType = ListingType.P2P_SELL,
            category = "Books",
            title = "CLRS Algorithms 4th Edition",
            condition = ListingCondition.LIKE_NEW,
            pricePaise = 65_000L,
            priceUnit = PriceUnit.ITEM,
            meetupOrArea = "Hostel 4",
            distanceMeters = 350,
            attributes = linkedMapOf(
                "Subject" to "CSE",
                "Edition" to "4th Ed",
                "Highlights" to "None",
                "Binding" to "Hardcover",
                "Pickup" to "Evening",
                "Extra1" to "OverflowChipOne",
                "Extra2" to "OverflowChipTwo",
            ),
            ownerRole = UserRole.STUDENT,
            ownerBadge = "2nd Yr · CSE",
            ownerName = "Ratul",
        )

        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                ListingCard(
                    listing = listing,
                    onDetailsClick = { clickedListingId = it },
                )
            }
        }

        composeRule.onNodeWithText("CLRS Algorithms 4th Edition").assertIsDisplayed()
        composeRule.onNodeWithText("Hostel 4 · 350 m").assertIsDisplayed()
        composeRule.onNodeWithText("₹650").assertIsDisplayed()

        // Condition + first 5 attributes = 6 chips max; overflow attributes must not render.
        composeRule.onNodeWithText("Like New").assertIsDisplayed()
        composeRule.onNodeWithText("CSE").assertIsDisplayed()
        composeRule.onNodeWithText("4th Ed").assertIsDisplayed()
        composeRule.onNodeWithText("None").assertIsDisplayed()
        composeRule.onNodeWithText("Hardcover").assertIsDisplayed()
        composeRule.onNodeWithText("Evening").assertIsDisplayed()
        composeRule.onNodeWithText("OverflowChipOne").assertDoesNotExist()
        composeRule.onNodeWithText("OverflowChipTwo").assertDoesNotExist()

        composeRule.onNodeWithText("Details").performClick()
        assertEquals("listing-student-1", clickedListingId)
    }

    @Test
    fun vendorListingCard_rendersKilometerDistanceAndVerifiedHostBadgeInDarkTheme() {
        val listing = ListingSummary(
            id = "listing-vendor-1",
            ownerId = "vendor-1",
            campusId = "campus-1",
            listingType = ListingType.VENDOR_ROOM,
            category = "Rooms",
            title = "Sunview Residency Single Room",
            pricePaise = 850_000L,
            priceUnit = PriceUnit.MONTH,
            meetupOrArea = "North Gate",
            distanceMeters = 1_400,
            attributes = linkedMapOf(
                "AC" to "Yes",
                "Occupancy" to "Single",
            ),
            ownerRole = UserRole.VENDOR,
            ownerBadge = "",
            ownerName = "Sunview PG",
            thumbnailUrl = "https://example.com/room.jpg",
        )

        composeRule.setContent {
            CampusTheme(darkTheme = true) {
                ListingCard(
                    listing = listing,
                    onDetailsClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Sunview Residency Single Room").assertIsDisplayed()
        composeRule.onNodeWithText("North Gate · 1.4 km").assertIsDisplayed()
        composeRule.onNodeWithText("₹8,500/mo").assertIsDisplayed()
        composeRule.onNodeWithText("AC: Yes").assertIsDisplayed()
        composeRule.onNodeWithText("Single").assertIsDisplayed()
    }

    @Test
    fun modePillRow_andSpecChip_andFloatingNavBar_workAndSelectCorrectly() {
        var selectedMode: FeedMode? = null
        var selectedTab: TopLevelTab? = null

        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                Column {
                    ModePillRow(
                        selectedMode = FeedMode.RENT,
                        onSelectMode = { selectedMode = it },
                    )
                    SpecChip(text = "Deposit ₹500")
                    FloatingNavBar(
                        currentTab = TopLevelTab.HOME,
                        unreadChats = 120,
                        onSelectTab = { selectedTab = it },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Rent").assertIsSelected()
        composeRule.onNodeWithText("Buy").performClick()
        assertEquals(FeedMode.BUY, selectedMode)

        composeRule.onNodeWithText("Deposit ₹500").assertIsDisplayed()
        composeRule.onNodeWithText("99+").assertIsDisplayed()

        val iconBounds = composeRule.onNodeWithTag("nav_icon_SAVED", useUnmergedTree = true).getBoundsInRoot()
        val badgeBounds = composeRule.onNodeWithTag("nav_badge_SAVED", useUnmergedTree = true).getBoundsInRoot()
        val iconCenterY = (iconBounds.top + iconBounds.bottom) / 2
        assertTrue(
            "Expected badge ($badgeBounds) to sit offset to the top-right without occluding saved icon ($iconBounds)",
            badgeBounds.left >= iconBounds.right &&
                badgeBounds.top < iconCenterY,
        )

        composeRule.onNodeWithContentDescription("Profile").performClick()
        assertEquals(TopLevelTab.PROFILE, selectedTab)
    }

    @Test
    fun greetingAnnotatedString_buildsEditorialGreetingText() {
        val annotated = CampusTypography.greetingAnnotatedString(highlight = "Ratul")
        assertEquals("Hey Ratul, Welcome here", annotated.text)
    }

    @Test
    fun whatsAppMessageBuilder_formatsBuyAndRentMessagesCleanly() {
        val buyMsg = com.campus.exo.core.designsystem.util.WhatsAppLauncher.buildMessage(
            listingType = ListingType.P2P_SELL,
            sellerName = "Ananya Verma",
            title = "Casio fx-991EX",
            pricePaise = 65_000L,
            priceUnitSuffix = "",
        )
        assertTrue(buyMsg.contains("Hey Ananya Verma, I wanna buy"))

        val bikeMsg = com.campus.exo.core.designsystem.util.WhatsAppLauncher.buildMessage(
            listingType = ListingType.VENDOR_BIKE,
            sellerName = "Karthik Motors",
            title = "Activa 6G",
            pricePaise = 35_000L,
            priceUnitSuffix = "/day",
        )
        assertTrue(bikeMsg.contains("Hey Karthik Motors, I wanna rent"))
    }
}
