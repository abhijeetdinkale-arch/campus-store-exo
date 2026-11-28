package com.campus.exo.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.model.VendorType

private val STUDY_YEAR_OPTIONS: List<Pair<Int, String>> = listOf(
    1 to "1st Yr",
    2 to "2nd Yr",
    3 to "3rd Yr",
    4 to "4th Yr",
    5 to "5th Yr",
    6 to "PG",
)

/**
 * Stateful navigation route for Student and Local Partner / Vendor onboarding.
 */
@Composable
fun OnboardingRoute(
    onOnboardingComplete: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnOnboardingComplete by rememberUpdatedState(onOnboardingComplete)

    LaunchedEffect(uiState.authState) {
        if (uiState.authState is AuthState.Authenticated) {
            currentOnOnboardingComplete()
        }
    }

    OnboardingScreen(
        uiState = uiState,
        onRoleSelected = viewModel::onRoleSelected,
        onFullNameChanged = viewModel::onFullNameChanged,
        onCampusSelected = viewModel::onCampusSelected,
        onDepartmentChanged = viewModel::onDepartmentChanged,
        onStudyYearSelected = viewModel::onStudyYearSelected,
        onHostelOrAreaChanged = viewModel::onHostelOrAreaChanged,
        onBusinessNameChanged = viewModel::onBusinessNameChanged,
        onVendorTypeSelected = viewModel::onVendorTypeSelected,
        onAreaLandmarkChanged = viewModel::onAreaLandmarkChanged,
        onSubmitClick = viewModel::submitOnboarding,
        onRetryCampusesClick = viewModel::loadCampuses,
        onSignOutClick = viewModel::signOut,
        modifier = modifier,
    )
}

/**
 * Stateless onboarding screen supporting Student and Local Partner role setup without phone inputs.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    uiState: AuthUiState,
    onRoleSelected: (UserRole) -> Unit,
    onFullNameChanged: (String) -> Unit,
    onCampusSelected: (String) -> Unit,
    onDepartmentChanged: (String) -> Unit,
    onStudyYearSelected: (Int) -> Unit,
    onHostelOrAreaChanged: (String) -> Unit,
    onBusinessNameChanged: (String) -> Unit,
    onVendorTypeSelected: (VendorType) -> Unit,
    onAreaLandmarkChanged: (String) -> Unit,
    onSubmitClick: () -> Unit,
    onRetryCampusesClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedCampus = uiState.campuses.firstOrNull { it.id == uiState.selectedCampusId }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CampusColors.canvasBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            EditorialAuthHeader(
                badgeText = "CAMPUS PROFILE",
                title = CampusTypography.greetingAnnotatedString(
                    prefix = "Set up your ",
                    highlight = "Campus",
                    suffix = " profile",
                ),
                subtitle = "Select your role and campus to unlock verified local listings.",
                trailingAction = {
                    TextButton(
                        onClick = onSignOutClick,
                        enabled = !uiState.isSubmitting,
                    ) {
                        Text(
                            text = "Sign out",
                            style = CampusTypography.pillLabel,
                            color = CampusColors.textSecondary,
                        )
                    }
                },
            )

            DomainVerificationPreviewBanner(
                isVerified = uiState.domainVerifiedPreview,
                campusName = selectedCampus?.name ?: uiState.matchedCampus?.name,
                statusLabel = uiState.verificationPreviewStatus.name,
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = CampusColors.cardSurface,
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                shadowElevation = 1.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SectionLabel(text = "I am joining as")
                    RoleToggleRow(
                        selectedRole = uiState.role,
                        onRoleSelected = onRoleSelected,
                    )

                    OutlinedTextField(
                        value = uiState.fullName,
                        onValueChange = onFullNameChanged,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Full name") },
                        placeholder = { Text("Enter your full name") },
                        singleLine = true,
                        enabled = !uiState.isSubmitting,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        colors = campusTextFieldColors(),
                    )

                    SectionLabel(text = "Campus")
                    CampusSelectorSection(
                        campuses = uiState.campuses,
                        selectedCampusId = uiState.selectedCampusId,
                        isLoading = uiState.isLoadingCampuses,
                        loadError = uiState.campusLoadError,
                        onCampusSelected = onCampusSelected,
                        onRetryClick = onRetryCampusesClick,
                    )

                    if (uiState.role == UserRole.STUDENT) {
                        StudentFieldsSection(
                            department = uiState.department,
                            studyYear = uiState.studyYear,
                            hostelOrArea = uiState.hostelOrArea,
                            enabled = !uiState.isSubmitting,
                            onDepartmentChanged = onDepartmentChanged,
                            onStudyYearSelected = onStudyYearSelected,
                            onHostelOrAreaChanged = onHostelOrAreaChanged,
                        )
                    } else {
                        VendorFieldsSection(
                            businessName = uiState.businessName,
                            vendorType = uiState.vendorType,
                            areaLandmark = uiState.areaLandmark,
                            enabled = !uiState.isSubmitting,
                            onBusinessNameChanged = onBusinessNameChanged,
                            onVendorTypeSelected = onVendorTypeSelected,
                            onAreaLandmarkChanged = onAreaLandmarkChanged,
                        )
                    }

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.errorMessage,
                            style = CampusTypography.subtitle,
                            color = CampusColors.error,
                        )
                    }

                    Button(
                        onClick = onSubmitClick,
                        enabled = !uiState.isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CampusColors.accentCta,
                            contentColor = CampusColors.onAccentCta,
                        ),
                    ) {
                        Text(
                            text = if (uiState.isSubmitting) "Saving profile..." else "Complete Onboarding",
                            style = CampusTypography.pillLabel,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = CampusTypography.pillLabel,
        color = CampusColors.textPrimary,
    )
}

@Composable
private fun RoleToggleRow(
    selectedRole: UserRole,
    onRoleSelected: (UserRole) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SelectablePill(
            label = "Student",
            selected = selectedRole == UserRole.STUDENT,
            onClick = { onRoleSelected(UserRole.STUDENT) },
            modifier = Modifier.weight(1f),
            role = Role.Tab,
        )
        SelectablePill(
            label = "Local Partner",
            selected = selectedRole == UserRole.VENDOR,
            onClick = { onRoleSelected(UserRole.VENDOR) },
            modifier = Modifier.weight(1f),
            role = Role.Tab,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CampusSelectorSection(
    campuses: List<Campus>,
    selectedCampusId: String,
    isLoading: Boolean,
    loadError: String?,
    onCampusSelected: (String) -> Unit,
    onRetryClick: () -> Unit,
) {
    when {
        isLoading && campuses.isEmpty() -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = CampusColors.primaryPill,
                    strokeWidth = 2.dp,
                )
                Text(
                    text = "Loading active campuses...",
                    style = CampusTypography.subtitle,
                    color = CampusColors.textSecondary,
                )
            }
        }
        loadError != null && campuses.isEmpty() -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = loadError,
                    style = CampusTypography.subtitle,
                    color = CampusColors.error,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRetryClick) {
                    Text(
                        text = "Retry",
                        style = CampusTypography.pillLabel,
                        color = CampusColors.textPrimary,
                    )
                }
            }
        }
        else -> {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                campuses.forEach { campus ->
                    SelectablePill(
                        label = "${campus.name} · ${campus.city}",
                        selected = campus.id == selectedCampusId,
                        onClick = { onCampusSelected(campus.id) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentFieldsSection(
    department: String,
    studyYear: Int?,
    hostelOrArea: String,
    enabled: Boolean,
    onDepartmentChanged: (String) -> Unit,
    onStudyYearSelected: (Int) -> Unit,
    onHostelOrAreaChanged: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedTextField(
            value = department,
            onValueChange = onDepartmentChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Department") },
            placeholder = { Text("e.g. CSE, ECE, Design") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Next,
            ),
            shape = RoundedCornerShape(16.dp),
            colors = campusTextFieldColors(),
        )

        SectionLabel(text = "Study year")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            STUDY_YEAR_OPTIONS.forEach { (yearValue, yearLabel) ->
                SelectablePill(
                    label = yearLabel,
                    selected = studyYear == yearValue,
                    onClick = { onStudyYearSelected(yearValue) },
                )
            }
        }

        OutlinedTextField(
            value = hostelOrArea,
            onValueChange = onHostelOrAreaChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Hostel or area") },
            placeholder = { Text("e.g. Hostel 4, Men's Block K") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            shape = RoundedCornerShape(16.dp),
            colors = campusTextFieldColors(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VendorFieldsSection(
    businessName: String,
    vendorType: VendorType,
    areaLandmark: String,
    enabled: Boolean,
    onBusinessNameChanged: (String) -> Unit,
    onVendorTypeSelected: (VendorType) -> Unit,
    onAreaLandmarkChanged: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedTextField(
            value = businessName,
            onValueChange = onBusinessNameChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Business name") },
            placeholder = { Text("e.g. Sunview Residency PG") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
            shape = RoundedCornerShape(16.dp),
            colors = campusTextFieldColors(),
        )

        SectionLabel(text = "Vendor type")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VendorType.entries.forEach { type ->
                SelectablePill(
                    label = type.label,
                    selected = vendorType == type,
                    onClick = { onVendorTypeSelected(type) },
                )
            }
        }

        OutlinedTextField(
            value = areaLandmark,
            onValueChange = onAreaLandmarkChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Area / Landmark") },
            placeholder = { Text("e.g. North Gate, Katpadi Main Rd") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            shape = RoundedCornerShape(16.dp),
            colors = campusTextFieldColors(),
        )
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.RadioButton,
) {
    val shape = RoundedCornerShape(50)
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .semantics { this.selected = selected }
            .clickable(role = role, onClick = onClick),
        shape = shape,
        color = if (selected) CampusColors.primaryPill else CampusColors.chipSurface,
        border = if (selected) null else BorderStroke(1.dp, CampusColors.cardBorder),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = CampusTypography.pillLabel,
                color = if (selected) CampusColors.onPrimaryPill else CampusColors.textPrimary,
            )
        }
    }
}

private val PreviewCampuses = listOf(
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

@Preview(name = "Onboarding Student Light", showBackground = true)
@Composable
private fun OnboardingStudentLightPreview() {
    CampusTheme(darkTheme = false) {
        OnboardingScreen(
            uiState = AuthUiState(
                authState = AuthState.NeedsOnboarding("user-1", "aarav@vitstudent.ac.in"),
                email = "aarav@vitstudent.ac.in",
                campuses = PreviewCampuses,
                selectedCampusId = "campus-vit",
                matchedCampus = PreviewCampuses.first(),
                domainVerifiedPreview = true,
                role = UserRole.STUDENT,
                fullName = "Aarav Sharma",
                department = "CSE",
                studyYear = 2,
                hostelOrArea = "Hostel 4",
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

@Preview(name = "Onboarding Local Partner Dark", showBackground = true)
@Composable
private fun OnboardingVendorDarkPreview() {
    CampusTheme(darkTheme = true) {
        OnboardingScreen(
            uiState = AuthUiState(
                authState = AuthState.NeedsOnboarding("user-2", "host@gmail.com"),
                email = "host@gmail.com",
                campuses = PreviewCampuses,
                selectedCampusId = "campus-vit",
                domainVerifiedPreview = false,
                role = UserRole.VENDOR,
                fullName = "Ramesh Kumar",
                businessName = "Sunview Residency PG",
                vendorType = VendorType.LANDLORD,
                areaLandmark = "North Gate",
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
