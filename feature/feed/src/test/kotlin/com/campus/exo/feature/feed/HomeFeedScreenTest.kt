package com.campus.exo.feature.feed

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.DistanceFilter
import com.campus.exo.core.domain.model.FeedFilter
import com.campus.exo.core.domain.model.FeedMode
import com.campus.exo.core.domain.model.FeedSourceFilter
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
class HomeFeedScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleCampuses = listOf(
        Campus(
            id = "campus-vit",
            name = "VIT Vellore",
            city = "Vellore",
            state = "Tamil Nadu",
        ),
        Campus(
            id = "campus-srm",
            name = "SRM KTR",
            city = "Chengalpattu",
            state = "Tamil Nadu",
        ),
    )

    private val sampleListing = ListingSummary(
        id = "listing-1",
        ownerId = "user-1",
        campusId = "campus-vit",
        listingType = ListingType.P2P_RENT,
        category = "Calculators & Gear",
        title = "Casio fx-991EX Scientific Calculator",
        condition = ListingCondition.LIKE_NEW,
        pricePaise = 5_000L,
        priceUnit = PriceUnit.DAY,
        meetupOrArea = "Hostel 4",
        distanceMeters = 350,
        ownerRole = UserRole.STUDENT,
        ownerBadge = "2nd Yr · CSE",
    )

    @Test
    fun homeFeedScreen_rendersGreetingCampusPillModePillsAndListingCards() {
        var clickedListingId: String? = null
        var profileClicked = false
        var notificationsClicked = false
        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                HomeFeedScreen(
                    uiState = FeedUiState(
                        firstName = "Ratul",
                        campuses = sampleCampuses,
                        activeCampus = sampleCampuses.first(),
                        filter = FeedFilter(
                            campusId = "campus-vit",
                            mode = FeedMode.RENT,
                            distance = DistanceFilter.WITHIN_2KM,
                        ),
                        listings = listOf(sampleListing),
                        isLoading = false,
                    ),
                    onModeSelected = {},
                    onSourceSelected = {},
                    onCategorySelected = {},
                    onSearchQueryChanged = {},
                    onRefresh = {},
                    onOpenCampusPicker = {},
                    onDismissCampusPicker = {},
                    onApplyCampusAndDistance = { _, _ -> },
                    onOpenFilterSheet = {},
                    onDismissFilterSheet = {},
                    onApplyAdvancedFilters = { _, _, _, _, _, _, _ -> },
                    onResetAdvancedFilters = {},
                    onListingClick = { clickedListingId = it },
                    onMenuClick = { profileClicked = true },
                    onNotificationClick = { notificationsClicked = true },
                )
            }
        }

        composeRule.onNodeWithText("Campus Store").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Notifications").performClick()
        assertTrue(notificationsClicked)
        composeRule.onNodeWithContentDescription("Profile").performClick()
        assertTrue(profileClicked)
        composeRule.onNodeWithText("VIT Vellore · 2 km", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Hey Ratul, Welcome here").assertIsDisplayed()
        composeRule.onNodeWithText("Rent").assertIsSelected()
        composeRule.onNodeWithText("Buy").assertIsDisplayed()
        composeRule.onNodeWithText("Sell").assertIsDisplayed()
        composeRule.onNodeWithText("Casio fx-991EX Scientific Calculator").assertIsDisplayed()

        composeRule.onNodeWithText("Details").performScrollTo().performClick()
        assertEquals("listing-1", clickedListingId)
    }

    @Test
    fun homeFeedScreen_rendersEmptyAndErrorStatesAndInvokesRetry() {
        var retried = false
        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                HomeFeedScreen(
                    uiState = FeedUiState(
                        firstName = "Ratul",
                        activeCampus = sampleCampuses.first(),
                        filter = FeedFilter(campusId = "campus-vit"),
                        listings = emptyList(),
                        isLoading = false,
                        errorMessage = "Network unavailable",
                    ),
                    onModeSelected = {},
                    onSourceSelected = {},
                    onCategorySelected = {},
                    onSearchQueryChanged = {},
                    onRefresh = { retried = true },
                    onOpenCampusPicker = {},
                    onDismissCampusPicker = {},
                    onApplyCampusAndDistance = { _, _ -> },
                    onOpenFilterSheet = {},
                    onDismissFilterSheet = {},
                    onApplyAdvancedFilters = { _, _, _, _, _, _, _ -> },
                    onResetAdvancedFilters = {},
                    onListingClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Network unavailable").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertTrue(retried)
    }

    @Test
    fun homeFeedScreen_rendersEmptyStateWhenNoListingsMatch() {
        var resetClicked = false
        composeRule.setContent {
            CampusTheme(darkTheme = true) {
                HomeFeedScreen(
                    uiState = FeedUiState(
                        firstName = "Meera",
                        activeCampus = sampleCampuses.first(),
                        filter = FeedFilter(
                            campusId = "campus-vit",
                            searchQuery = "Drone",
                        ),
                        listings = emptyList(),
                        isLoading = false,
                    ),
                    onModeSelected = {},
                    onSourceSelected = {},
                    onCategorySelected = {},
                    onSearchQueryChanged = {},
                    onRefresh = {},
                    onOpenCampusPicker = {},
                    onDismissCampusPicker = {},
                    onApplyCampusAndDistance = { _, _ -> },
                    onOpenFilterSheet = {},
                    onDismissFilterSheet = {},
                    onApplyAdvancedFilters = { _, _, _, _, _, _, _ -> },
                    onResetAdvancedFilters = { resetClicked = true },
                    onListingClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Hey Meera, Welcome here").assertIsDisplayed()
        composeRule.onNodeWithText("No listings match your filters").assertIsDisplayed()
        composeRule.onNodeWithText("Reset filters").performClick()
        assertTrue(resetClicked)
    }

    @Test
    fun homeFeedScreen_showsOfflineBannerWhenDisplayingCachedListings() {
        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                HomeFeedScreen(
                    uiState = FeedUiState(
                        firstName = "Ratul",
                        activeCampus = sampleCampuses.first(),
                        filter = FeedFilter(campusId = "campus-vit"),
                        listings = listOf(sampleListing),
                        isLoading = false,
                        isShowingCachedData = true,
                        offlineBannerMessage = "Showing cached listings · Offline",
                    ),
                    onModeSelected = {},
                    onSourceSelected = {},
                    onCategorySelected = {},
                    onSearchQueryChanged = {},
                    onRefresh = {},
                    onOpenCampusPicker = {},
                    onDismissCampusPicker = {},
                    onApplyCampusAndDistance = { _, _ -> },
                    onOpenFilterSheet = {},
                    onDismissFilterSheet = {},
                    onApplyAdvancedFilters = { _, _, _, _, _, _, _ -> },
                    onResetAdvancedFilters = {},
                    onListingClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Showing cached listings · Offline").assertIsDisplayed()
        composeRule.onNodeWithText("Casio fx-991EX Scientific Calculator").assertIsDisplayed()
    }

    @Test
    fun homeFeedScreen_modeSourceCategoryAndSearchTriggerCallbacks() {
        var selectedMode: FeedMode? = null
        var selectedSource: FeedSourceFilter? = null
        var selectedCategory: String? = null
        var lastQuery = ""

        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                HomeFeedScreen(
                    uiState = FeedUiState(
                        firstName = "Ratul",
                        activeCampus = sampleCampuses.first(),
                        filter = FeedFilter(campusId = "campus-vit", mode = FeedMode.RENT),
                        listings = listOf(sampleListing),
                        isLoading = false,
                    ),
                    onModeSelected = { selectedMode = it },
                    onSourceSelected = { selectedSource = it },
                    onCategorySelected = { selectedCategory = it },
                    onSearchQueryChanged = { lastQuery = it },
                    onRefresh = {},
                    onOpenCampusPicker = {},
                    onDismissCampusPicker = {},
                    onApplyCampusAndDistance = { _, _ -> },
                    onOpenFilterSheet = {},
                    onDismissFilterSheet = {},
                    onApplyAdvancedFilters = { _, _, _, _, _, _, _ -> },
                    onResetAdvancedFilters = {},
                    onListingClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Buy").performClick()
        assertEquals(FeedMode.BUY, selectedMode)

        composeRule.onNodeWithText("Sell").performClick()
        assertEquals(FeedMode.SELL, selectedMode)

        composeRule.onNodeWithText("Students").performClick()
        assertEquals(FeedSourceFilter.STUDENTS, selectedSource)

        composeRule.onNodeWithText("Local Partners").performClick()
        assertEquals(FeedSourceFilter.LOCAL_PARTNERS, selectedSource)

        composeRule.onNodeWithContentDescription("Search listings").performTextInput("Casio")
        assertEquals("Casio", lastQuery)

        composeRule.onNodeWithContentDescription("Category filter").performClick()
        composeRule.onNodeWithText("Books").performClick()
        assertEquals("Books", selectedCategory)
    }

    @Test
    fun savedListingsScreen_rendersEmptyAndSavedCardsWithUnbookmark() {
        var removedId: String? = null
        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                SavedListingsScreen(
                    savedListings = listOf(sampleListing.copy(isBookmarked = true)),
                    errorMessage = null,
                    onListingClick = {},
                    onRemoveBookmark = { removedId = it },
                    onDismissError = {},
                )
            }
        }

        composeRule.onNodeWithText("Saved").assertIsDisplayed()
        composeRule.onNodeWithText("Casio fx-991EX Scientific Calculator").assertIsDisplayed()
        composeRule.onNodeWithText("Remove").performClick()
        assertEquals("listing-1", removedId)
    }

    @Test
    fun homeFeedScreen_swipeDeckPassSaveUndoAndToggleWork() {
        var passedId: String? = null
        var savedListing: ListingSummary? = null
        var undoClicked = false
        var toggled = false
        val secondListing = ListingSummary(
            id = "listing-2",
            ownerId = "user-2",
            campusId = "campus-vit",
            listingType = ListingType.P2P_SELL,
            category = "Books",
            title = "CLRS Algorithms Book",
            pricePaise = 45_000L,
            priceUnit = PriceUnit.ITEM,
            meetupOrArea = "Library",
            distanceMeters = 200,
            ownerRole = UserRole.STUDENT,
            ownerBadge = "3rd Yr · CSE",
        )

        composeRule.setContent {
            var currentPassed by remember { mutableStateOf<String?>(null) }
            CampusTheme(darkTheme = false) {
                val deck = if (currentPassed == null) listOf(sampleListing, secondListing) else listOf(secondListing)
                HomeFeedScreen(
                    uiState = FeedUiState(
                        firstName = "Ratul",
                        activeCampus = sampleCampuses.first(),
                        filter = FeedFilter(campusId = "campus-vit"),
                        listings = deck,
                        swipedListingIds = listOf("old-1"),
                        isLoading = false,
                        isSwipeDeckMode = true,
                    ),
                    onModeSelected = {},
                    onSourceSelected = {},
                    onCategorySelected = {},
                    onSearchQueryChanged = {},
                    onRefresh = {},
                    onOpenCampusPicker = {},
                    onDismissCampusPicker = {},
                    onApplyCampusAndDistance = { _, _ -> },
                    onOpenFilterSheet = {},
                    onDismissFilterSheet = {},
                    onApplyAdvancedFilters = { _, _, _, _, _, _, _ -> },
                    onResetAdvancedFilters = {},
                    onListingClick = {},
                    onToggleViewMode = { toggled = true },
                    onSwipePass = {
                        passedId = it
                        currentPassed = it
                    },
                    onSwipeSave = { savedListing = it },
                    onUndoSwipe = { undoClicked = true },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Switch to list view").performClick()
        assertTrue(toggled)

        composeRule.onNodeWithContentDescription("Undo swipe").performScrollTo().performClick()
        assertTrue(undoClicked)

        composeRule.onNodeWithContentDescription("Pass listing").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        assertEquals("listing-1", passedId)

        composeRule.onNodeWithContentDescription("Save listing").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()
        assertEquals(secondListing, savedListing)
    }
}
