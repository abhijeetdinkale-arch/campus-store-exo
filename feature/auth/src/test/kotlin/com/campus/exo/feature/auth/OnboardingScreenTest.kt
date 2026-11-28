package com.campus.exo.feature.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.model.VendorType
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OnboardingScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleCampuses = listOf(
        Campus(
            id = "campus-vit",
            name = "VIT Vellore",
            city = "Vellore",
            state = "Tamil Nadu",
            allowedDomains = listOf("vitstudent.ac.in"),
        ),
        Campus(
            id = "campus-srm",
            name = "SRM KTR",
            city = "Chengalpattu",
            state = "Tamil Nadu",
            allowedDomains = listOf("srmist.edu.in"),
        ),
    )

    @Test
    fun switchingBetweenStudentAndLocalPartner_togglesRoleFieldsWithoutPhoneInput() {
        composeRule.setContent {
            var state by remember {
                mutableStateOf(
                    AuthUiState(
                        authState = AuthState.NeedsOnboarding("user-1", "aarav@vitstudent.ac.in"),
                        email = "aarav@vitstudent.ac.in",
                        campuses = sampleCampuses,
                        selectedCampusId = "campus-vit",
                        domainVerifiedPreview = true,
                        role = UserRole.STUDENT,
                    ),
                )
            }
            CampusTheme(darkTheme = false) {
                OnboardingScreen(
                    uiState = state,
                    onRoleSelected = { state = state.copy(role = it) },
                    onFullNameChanged = { state = state.copy(fullName = it) },
                    onCampusSelected = { state = state.copy(selectedCampusId = it) },
                    onDepartmentChanged = { state = state.copy(department = it) },
                    onStudyYearSelected = { state = state.copy(studyYear = it) },
                    onHostelOrAreaChanged = { state = state.copy(hostelOrArea = it) },
                    onBusinessNameChanged = { state = state.copy(businessName = it) },
                    onVendorTypeSelected = { state = state.copy(vendorType = it) },
                    onAreaLandmarkChanged = { state = state.copy(areaLandmark = it) },
                    onSubmitClick = {},
                    onRetryCampusesClick = {},
                    onSignOutClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Student").assertIsSelected()
        composeRule.onNodeWithText("Department").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("1st Yr").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hostel or area").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Business name").assertDoesNotExist()
        composeRule.onNodeWithText("Landlord / PG").assertDoesNotExist()
        composeRule.onNodeWithText("Phone number").assertDoesNotExist()
        composeRule.onNodeWithText("Phone").assertDoesNotExist()

        composeRule.onNodeWithText("Local Partner").performScrollTo().performClick()
        composeRule.onNodeWithText("Local Partner").assertIsSelected()
        composeRule.onNodeWithText("Business name").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Landlord / PG").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Vehicle Rental").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Student Service").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Area / Landmark").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Department").assertDoesNotExist()
        composeRule.onNodeWithText("Hostel or area").assertDoesNotExist()
        composeRule.onNodeWithText("Phone number").assertDoesNotExist()
        composeRule.onNodeWithText("Phone").assertDoesNotExist()
    }

    @Test
    fun localPartnerRole_rendersBusinessNameVendorTypeAndAreaWithoutPhoneInput() {
        composeRule.setContent {
            CampusTheme(darkTheme = true) {
                OnboardingScreen(
                    uiState = AuthUiState(
                        authState = AuthState.NeedsOnboarding("user-2", "partner@gmail.com"),
                        email = "partner@gmail.com",
                        campuses = sampleCampuses,
                        selectedCampusId = "campus-vit",
                        domainVerifiedPreview = false,
                        role = UserRole.VENDOR,
                        vendorType = VendorType.LANDLORD,
                    ),
                    onRoleSelected = {},
                    onFullNameChanged = {},
                    onCampusSelected = {},
                    onDepartmentChanged = {},
                    onStudyYearSelected = {},
                    onHostelOrAreaChanged = {},
                    onBusinessNameChanged = {},
                    onVendorTypeSelected = {},
                    onAreaLandmarkChanged = {},
                    onSubmitClick = {},
                    onRetryCampusesClick = {},
                    onSignOutClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Local Partner").assertIsSelected()
        composeRule.onNodeWithText("UNVERIFIED_V1", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Business name").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Landlord / PG").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Vehicle Rental").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Student Service").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Area / Landmark").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Department").assertDoesNotExist()
        composeRule.onNodeWithText("Hostel or area").assertDoesNotExist()
        composeRule.onNodeWithText("Phone number").assertDoesNotExist()
        composeRule.onNodeWithText("Phone").assertDoesNotExist()
    }

    @Test
    fun domainVerificationPreview_showsDomainVerifiedOrUnverifiedV1() {
        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                OnboardingScreen(
                    uiState = AuthUiState(
                        authState = AuthState.NeedsOnboarding("user-1", "aarav@vitstudent.ac.in"),
                        email = "aarav@vitstudent.ac.in",
                        campuses = sampleCampuses,
                        selectedCampusId = "campus-vit",
                        matchedCampus = sampleCampuses.first(),
                        domainVerifiedPreview = true,
                        role = UserRole.STUDENT,
                    ),
                    onRoleSelected = {},
                    onFullNameChanged = {},
                    onCampusSelected = {},
                    onDepartmentChanged = {},
                    onStudyYearSelected = {},
                    onHostelOrAreaChanged = {},
                    onBusinessNameChanged = {},
                    onVendorTypeSelected = {},
                    onAreaLandmarkChanged = {},
                    onSubmitClick = {},
                    onRetryCampusesClick = {},
                    onSignOutClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Campus Domain Verified").assertIsDisplayed()
        composeRule.onNodeWithText("DOMAIN_VERIFIED", substring = true).assertIsDisplayed()
    }

    @Test
    fun loginScreen_rendersEmailOtpGoogleAndErrorRetry() {
        var retried = false
        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                LoginScreen(
                    uiState = AuthUiState(
                        authState = AuthState.Error("Profile fetch failed"),
                        errorMessage = "Profile fetch failed",
                    ),
                    onEmailChanged = {},
                    onSendOtpClick = {},
                    onOtpChanged = {},
                    onVerifyOtpClick = {},
                    onResendOtpClick = {},
                    onEditEmailClick = {},
                    onGoogleSignInClick = {},
                    onRetryAuthClick = { retried = true },
                    onSignOutClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Profile fetch failed").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertTrue(retried)
    }

    @Test
    fun loginScreen_rendersEmailOtpAndGoogleSignInWithoutPhoneInputs() {
        var sendOtpClicked = false
        var googleClicked = false
        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                LoginScreen(
                    uiState = AuthUiState(
                        authState = AuthState.Unauthenticated,
                        email = "aarav@vitstudent.ac.in",
                        domainVerifiedPreview = true,
                        matchedCampus = sampleCampuses.first(),
                    ),
                    onEmailChanged = {},
                    onSendOtpClick = { sendOtpClicked = true },
                    onOtpChanged = {},
                    onVerifyOtpClick = {},
                    onResendOtpClick = {},
                    onEditEmailClick = {},
                    onGoogleSignInClick = { googleClicked = true },
                    onRetryAuthClick = {},
                    onSignOutClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Continue with Google").performClick()
        assertTrue(googleClicked)
        composeRule.onNodeWithText("Campus Domain Verified").assertIsDisplayed()
        composeRule.onNodeWithText("Send Email OTP").performScrollTo().performClick()
        assertTrue(sendOtpClicked)
        composeRule.onNodeWithText("Phone").assertDoesNotExist()
        composeRule.onNodeWithText("Phone number").assertDoesNotExist()
    }

    @Test
    fun loginScreen_continueWithoutLogin_invokesGuestCallback() {
        var guestClicked = false
        composeRule.setContent {
            CampusTheme(darkTheme = false) {
                LoginScreen(
                    uiState = AuthUiState(authState = AuthState.Unauthenticated),
                    onEmailChanged = {},
                    onSendOtpClick = {},
                    onOtpChanged = {},
                    onVerifyOtpClick = {},
                    onResendOtpClick = {},
                    onEditEmailClick = {},
                    onGoogleSignInClick = {},
                    onRetryAuthClick = {},
                    onSignOutClick = {},
                    onContinueAsGuestClick = { guestClicked = true },
                )
            }
        }

        composeRule.onNodeWithText("Continue with Email").assertIsDisplayed()
        composeRule.onNodeWithText("Continue without signing in →").performScrollTo().performClick()
        assertTrue(guestClicked)
    }
}
