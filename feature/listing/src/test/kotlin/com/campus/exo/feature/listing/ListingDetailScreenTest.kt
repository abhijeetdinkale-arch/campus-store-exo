package com.campus.exo.feature.listing

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.DraftUploadState
import com.campus.exo.core.domain.model.IdVerificationStatus
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingDetail
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.ProfileSummary
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.model.VendorType
import com.campus.exo.feature.listing.create.CreateListingUiState
import com.campus.exo.feature.listing.create.VendorPaymentScreen
import com.campus.exo.feature.listing.detail.ListingDetailScreen
import com.campus.exo.feature.listing.detail.ListingDetailUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListingDetailScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val campus = Campus("vit", "VIT Vellore", "Vellore", "Tamil Nadu")

    private val p2pListing = ListingDetail(
        id = "p2p-1",
        owner = ProfileSummary(
            id = "seller-1",
            role = UserRole.STUDENT,
            fullName = "Ananya Verma",
            department = "CSE",
            studyYear = 2,
            idVerificationStatus = IdVerificationStatus.DOMAIN_VERIFIED,
            ratingAvg = 4.9,
            ratingCount = 6,
        ),
        campus = campus,
        listingType = ListingType.P2P_SELL,
        category = "Calculators & Gear",
        title = "Casio fx-991EX Scientific Calculator",
        description = "Used for two semesters, clean display and solar cell.",
        condition = ListingCondition.LIKE_NEW,
        pricePaise = 75_000L,
        priceUnit = PriceUnit.ITEM,
        isNegotiable = true,
        meetupOrArea = "Hostel Gate B",
        distanceMeters = 250,
        attributes = mapOf("target_year" to "1st Yr"),
        status = ListingStatus.ACTIVE,
    )

    private val vendorListing = ListingDetail(
        id = "vendor-1",
        owner = ProfileSummary(
            id = "host-1",
            role = UserRole.VENDOR,
            fullName = "Arjun Rao",
            businessName = "Sunview Residency",
            vendorType = VendorType.LANDLORD,
            idVerificationStatus = IdVerificationStatus.ID_VERIFIED,
            ratingAvg = 4.7,
            ratingCount = 12,
        ),
        campus = campus,
        listingType = ListingType.VENDOR_ROOM,
        category = "Rooms / PG",
        title = "Sunview Single AC Room",
        description = "High-speed Wi-Fi, 3 meals included, 350m from Main Gate.",
        pricePaise = 850_000L,
        priceUnit = PriceUnit.MONTH,
        meetupOrArea = "North Gate",
        distanceMeters = 350,
        attributes = mapOf("gender" to "Boys", "occupancy" to "Single", "wifi" to "Yes"),
        status = ListingStatus.ACTIVE,
    )

    @Test
    fun p2pDetail_showsChatAndBookmarkNeverCall_andShowsMakeOffer() {
        var chatClicked = false
        var bookmarkClicked = false
        var makeOfferOpened = false

        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                ListingDetailScreen(
                    uiState = ListingDetailUiState(
                        listing = p2pListing,
                        isLoading = false,
                        isOwner = false,
                    ),
                    onBack = {},
                    onChatClick = { chatClicked = true },
                    onToggleBookmark = { bookmarkClicked = true },
                    onOpenOfferOrInquiry = { makeOfferOpened = true },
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

        composeRule.onNodeWithText("Casio fx-991EX Scientific Calculator").assertIsDisplayed()
        composeRule.onNodeWithText("Make Offer").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Chat with seller").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Bookmark listing").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Make Offer").performClick()

        // Privacy rule: Call button must NEVER exist
        assertEquals(0, composeRule.onAllNodesWithText("Call", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithContentDescription("Call", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
        assertTrue(chatClicked)
        assertTrue(bookmarkClicked)
        assertTrue(makeOfferOpened)
    }

    @Test
    fun vendorDetail_showsRequestVisitOrBookAndNeverCall() {
        var inquiryOpened = false

        composeRule.setContent {
            CampusTheme(darkTheme = true) {
                ListingDetailScreen(
                    uiState = ListingDetailUiState(
                        listing = vendorListing,
                        isLoading = false,
                        isOwner = false,
                    ),
                    onBack = {},
                    onChatClick = {},
                    onToggleBookmark = {},
                    onOpenOfferOrInquiry = { inquiryOpened = true },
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

        composeRule.onNodeWithText("Sunview Single AC Room").assertIsDisplayed()
        composeRule.onNodeWithText("Request Visit / Book").assertIsDisplayed().performClick()
        assertEquals(0, composeRule.onAllNodesWithText("Call", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithContentDescription("Call", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
        assertTrue(inquiryOpened)
    }

    @Test
    fun p2pReservedDetail_showsDisabledReservedButtonInsteadOfMakeOffer() {
        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                ListingDetailScreen(
                    uiState = ListingDetailUiState(
                        listing = p2pListing.copy(status = ListingStatus.RESERVED),
                        isLoading = false,
                        isOwner = false,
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

        composeRule.onNodeWithText("Reserved").assertIsDisplayed().assertIsNotEnabled()
        assertEquals(0, composeRule.onAllNodesWithText("Make Offer").fetchSemanticsNodes().size)
    }

    @Test
    fun vendorPaymentScreen_showsRetryUploadButtonWhenFailed() {
        var retried = false
        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                VendorPaymentScreen(
                    uiState = CreateListingUiState(
                        showPaymentStep = true,
                        draftUploadState = DraftUploadState.FAILED,
                        errorMessage = "Upload failed",
                    ),
                    onToggleBoost = {},
                    onUtrChanged = {},
                    onPickProof = {},
                    onSubmitPayment = {},
                    onBack = {},
                    onRetryUpload = { retried = true },
                )
            }
        }

        composeRule.onNodeWithText("Retry Upload").assertIsDisplayed().performClick()
        assertTrue(retried)
    }
}
