package com.campus.exo.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campus.exo.core.designsystem.R as DesignSystemR
import com.campus.exo.core.designsystem.components.SpecChip
import com.campus.exo.core.designsystem.theme.CampusColors
import com.campus.exo.core.designsystem.theme.CampusPalette
import com.campus.exo.core.designsystem.theme.CampusTheme
import com.campus.exo.core.designsystem.theme.CampusTypography
import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Campus

/**
 * Stateful navigation route for Email OTP & Google Sign-In authentication.
 */
@Composable
fun LoginRoute(
    onAuthComplete: (needsOnboarding: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onRequestGoogleIdToken: ((onToken: (String) -> Unit, onFailure: (String) -> Unit) -> Unit)? = null,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnAuthComplete by rememberUpdatedState(onAuthComplete)

    LaunchedEffect(uiState.authState) {
        when (uiState.authState) {
            is AuthState.NeedsOnboarding -> currentOnAuthComplete(true)
            is AuthState.Authenticated -> currentOnAuthComplete(false)
            else -> Unit
        }
    }

    LoginScreen(
        uiState = uiState,
        onEmailChanged = viewModel::onEmailChanged,
        onSendOtpClick = viewModel::submitEmail,
        onOtpChanged = viewModel::onOtpChanged,
        onVerifyOtpClick = viewModel::verifyOtp,
        onResendOtpClick = viewModel::resendOtp,
        onEditEmailClick = viewModel::onEditEmail,
        onGoogleSignInClick = {
            if (onRequestGoogleIdToken != null) {
                onRequestGoogleIdToken(
                    { token -> viewModel.signInWithGoogleIdToken(token) },
                    { error -> viewModel.onGoogleSignInError(error) },
                )
            } else {
                viewModel.onGoogleSignInError(
                    "Google Sign-In is not configured for this build. Continue with Email OTP below.",
                )
            }
        },
        onRetryAuthClick = viewModel::retryAuthSession,
        onSignOutClick = viewModel::signOut,
        onContinueAsGuestClick = viewModel::continueWithoutLogin,
        modifier = modifier,
    )
}

/**
 * Stateless Foodsy-inspired editorial login screen styled with the Campus Store logo palette
 * (warm cream hero stage, cobalt blue CTAs, crisp ink black & white rounded sheet).
 */
@Composable
fun LoginScreen(
    uiState: AuthUiState,
    onEmailChanged: (String) -> Unit,
    onSendOtpClick: () -> Unit,
    onOtpChanged: (String) -> Unit,
    onVerifyOtpClick: () -> Unit,
    onResendOtpClick: () -> Unit,
    onEditEmailClick: () -> Unit,
    onGoogleSignInClick: () -> Unit,
    onRetryAuthClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
    onContinueAsGuestClick: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CampusColors.canvasBackground)
            .statusBarsPadding()
            .imePadding(),
    ) {
        // Foodsy-style top hero stage on editorial slate canvas
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CampusPalette.LogoCreamBackground,
                border = BorderStroke(1.dp, CampusColors.cardBorder),
            ) {
                Image(
                    painter = painterResource(id = DesignSystemR.drawable.campus_store_logo),
                    contentDescription = "Campus Store logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(82.dp)
                        .fillMaxWidth(0.58f)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Text(
                text = "Campus essentials, rentals & nearby stays",
                style = CampusTypography.subtitle,
                color = CampusColors.textSecondary,
            )
        }

        // Elevated Foodsy-style rounded bottom sheet card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = CampusColors.cardSurface,
            border = BorderStroke(1.dp, CampusColors.cardBorder),
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = CampusTypography.greetingAnnotatedString(
                            prefix = "Welcome to ",
                            highlight = "Campus",
                            suffix = " Store",
                        ),
                        style = CampusTypography.displayGreeting,
                        color = CampusColors.textPrimary,
                    )
                }

                when (val state = uiState.authState) {
                    is AuthState.Loading -> {
                        AuthLoadingCard()
                    }
                    is AuthState.Error -> {
                        AuthErrorCard(
                            message = uiState.errorMessage ?: state.message,
                            isSubmitting = uiState.isSubmitting,
                            onRetryClick = onRetryAuthClick,
                            onSignOutClick = onSignOutClick,
                        )
                    }
                    else -> {
                        AuthMethodsCard(
                            uiState = uiState,
                            onEmailChanged = onEmailChanged,
                            onSendOtpClick = onSendOtpClick,
                            onOtpChanged = onOtpChanged,
                            onVerifyOtpClick = onVerifyOtpClick,
                            onResendOtpClick = onResendOtpClick,
                            onEditEmailClick = onEditEmailClick,
                            onGoogleSignInClick = onGoogleSignInClick,
                            onContinueAsGuestClick = onContinueAsGuestClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorialAuthHeader(
    badgeText: String,
    title: androidx.compose.ui.text.AnnotatedString,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CampusColors.cardBorder),
                    modifier = Modifier.size(width = 76.dp, height = 50.dp),
                ) {
                    Image(
                        painter = painterResource(id = DesignSystemR.drawable.campus_store_logo),
                        contentDescription = "Campus Store logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }
                SpecChip(text = badgeText)
            }
            trailingAction?.invoke()
        }
        Text(
            text = title,
            style = CampusTypography.displayGreeting,
            color = CampusColors.textPrimary,
        )
        Text(
            text = subtitle,
            style = CampusTypography.subtitle,
            color = CampusColors.textSecondary,
        )
    }
}

@Composable
private fun AuthLoadingCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = CampusColors.primaryPill,
                strokeWidth = 2.5.dp,
            )
            Text(
                text = "Checking your campus session...",
                style = CampusTypography.subtitle,
                color = CampusColors.textPrimary,
            )
        }
    }
}

@Composable
private fun AuthErrorCard(
    message: String,
    isSubmitting: Boolean,
    onRetryClick: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = CampusColors.cardSurface,
        border = BorderStroke(1.dp, CampusColors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = CampusColors.error,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = "Unable to verify session",
                    style = CampusTypography.cardTitle,
                    color = CampusColors.textPrimary,
                )
            }
            Text(
                text = message,
                style = CampusTypography.subtitle,
                color = CampusColors.error,
            )
            Button(
                onClick = onRetryClick,
                enabled = !isSubmitting,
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
                    text = if (isSubmitting) "Retrying..." else "Retry",
                    style = CampusTypography.pillLabel,
                )
            }
            TextButton(
                onClick = onSignOutClick,
                enabled = !isSubmitting,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    text = "Sign out and switch account",
                    style = CampusTypography.pillLabel,
                    color = CampusColors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun AuthMethodsCard(
    uiState: AuthUiState,
    onEmailChanged: (String) -> Unit,
    onSendOtpClick: () -> Unit,
    onOtpChanged: (String) -> Unit,
    onVerifyOtpClick: () -> Unit,
    onResendOtpClick: () -> Unit,
    onEditEmailClick: () -> Unit,
    onGoogleSignInClick: () -> Unit,
    onContinueAsGuestClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
            OutlinedButton(
                onClick = onGoogleSignInClick,
                enabled = !uiState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CampusColors.primaryPill,
                    contentColor = CampusColors.onPrimaryPill,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Continue with Google",
                    style = CampusTypography.pillLabel,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = CampusColors.cardBorder,
                )
                Text(
                    text = "or sign in with email",
                    style = CampusTypography.chipLabel,
                    color = CampusColors.textSecondary,
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = CampusColors.cardBorder,
                )
            }

            when (val step = uiState.otpStep) {
                EmailOtpStep.EnterEmail -> {
                    OutlinedTextField(
                        value = uiState.email,
                        onValueChange = onEmailChanged,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Email address") },
                        placeholder = { Text("you@vitstudent.ac.in") },
                        singleLine = true,
                        enabled = !uiState.isSubmitting,
                        isError = uiState.errorMessage != null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onSendOtpClick() },
                        ),
                        shape = RoundedCornerShape(16.dp),
                        colors = campusTextFieldColors(),
                    )

                    if (uiState.email.contains('@')) {
                        DomainVerificationPreviewBanner(
                            isVerified = uiState.domainVerifiedPreview,
                            campusName = uiState.matchedCampus?.name,
                            statusLabel = uiState.verificationPreviewStatus.name,
                        )
                    }

                    Button(
                        onClick = onSendOtpClick,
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
                            text = if (uiState.isSubmitting) "Sending code..." else "Send Email OTP",
                            style = CampusTypography.pillLabel,
                        )
                    }
                }

                is EmailOtpStep.OtpSent -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CampusColors.chipSurface,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MarkEmailRead,
                                    contentDescription = null,
                                    tint = CampusColors.textPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = step.email,
                                    style = CampusTypography.subtitle,
                                    color = CampusColors.textPrimary,
                                )
                            }
                            TextButton(
                                onClick = onEditEmailClick,
                                enabled = !uiState.isSubmitting,
                            ) {
                                Text(
                                    text = "Change",
                                    style = CampusTypography.pillLabel,
                                    color = CampusColors.textPrimary,
                                )
                            }
                        }
                    }

                    DomainVerificationPreviewBanner(
                        isVerified = uiState.domainVerifiedPreview,
                        campusName = uiState.matchedCampus?.name,
                        statusLabel = uiState.verificationPreviewStatus.name,
                    )

                    OutlinedTextField(
                        value = uiState.otp,
                        onValueChange = onOtpChanged,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Verification code") },
                        placeholder = { Text("Enter 6-digit OTP") },
                        singleLine = true,
                        enabled = !uiState.isSubmitting,
                        isError = uiState.errorMessage != null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onVerifyOtpClick() },
                        ),
                        shape = RoundedCornerShape(16.dp),
                        colors = campusTextFieldColors(),
                    )

                    Button(
                        onClick = onVerifyOtpClick,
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
                            text = if (uiState.isSubmitting) "Verifying..." else "Verify & Continue",
                            style = CampusTypography.pillLabel,
                        )
                    }

                    TextButton(
                        onClick = onResendOtpClick,
                        enabled = !uiState.isSubmitting,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            text = "Resend code",
                            style = CampusTypography.pillLabel,
                            color = CampusColors.textSecondary,
                        )
                    }
                }
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                Text(
                    text = uiState.errorMessage,
                    style = CampusTypography.subtitle,
                    color = CampusColors.error,
                )
            } else if (!uiState.infoMessage.isNullOrBlank()) {
                Text(
                    text = uiState.infoMessage,
                    style = CampusTypography.subtitle,
                    color = CampusColors.success,
                )
            }

            OutlinedButton(
                onClick = onContinueAsGuestClick,
                enabled = !uiState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 46.dp),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, CampusColors.cardBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CampusColors.chipSurface,
                    contentColor = CampusColors.textPrimary,
                ),
            ) {
                Text(
                    text = "Continue without login",
                    style = CampusTypography.pillLabel,
                    color = CampusColors.textPrimary,
                )
            }
    }
}

@Composable
internal fun DomainVerificationPreviewBanner(
    isVerified: Boolean,
    campusName: String?,
    statusLabel: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CampusColors.chipSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isVerified) CampusColors.success else CampusColors.cardBorder,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = if (isVerified) CampusColors.success else CampusColors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isVerified) {
                        "Campus Domain Verified"
                    } else {
                        "Standard Email Verification"
                    },
                    style = CampusTypography.pillLabel,
                    color = if (isVerified) CampusColors.success else CampusColors.textPrimary,
                )
                Text(
                    text = if (isVerified) {
                        val campusPrefix = campusName?.let { "$it · " }.orEmpty()
                        "${campusPrefix}Status: $statusLabel"
                    } else {
                        "Use an approved campus email for instant verification · Status: $statusLabel"
                    },
                    style = CampusTypography.chipLabel,
                    color = CampusColors.textSecondary,
                )
            }
        }
    }
}

@Composable
internal fun campusTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CampusColors.primaryPill,
    unfocusedBorderColor = CampusColors.cardBorder,
    errorBorderColor = CampusColors.error,
    focusedLabelColor = CampusColors.textPrimary,
    unfocusedLabelColor = CampusColors.textSecondary,
    errorLabelColor = CampusColors.error,
    focusedTextColor = CampusColors.textPrimary,
    unfocusedTextColor = CampusColors.textPrimary,
    focusedPlaceholderColor = CampusColors.textSecondary,
    unfocusedPlaceholderColor = CampusColors.textSecondary,
    cursorColor = CampusColors.primaryPill,
    focusedContainerColor = CampusColors.cardSurface,
    unfocusedContainerColor = CampusColors.cardSurface,
)

@Preview(name = "Login Enter Email Light", showBackground = true)
@Composable
private fun LoginEnterEmailLightPreview() {
    CampusTheme(darkTheme = false) {
        LoginScreen(
            uiState = AuthUiState(
                authState = AuthState.Unauthenticated,
                email = "aarav@vitstudent.ac.in",
                domainVerifiedPreview = true,
                matchedCampus = Campus(
                    id = "campus-vit",
                    name = "VIT Vellore",
                    city = "Vellore",
                    state = "Tamil Nadu",
                    allowedDomains = listOf("vitstudent.ac.in"),
                ),
            ),
            onEmailChanged = {},
            onSendOtpClick = {},
            onOtpChanged = {},
            onVerifyOtpClick = {},
            onResendOtpClick = {},
            onEditEmailClick = {},
            onGoogleSignInClick = {},
            onRetryAuthClick = {},
            onSignOutClick = {},
        )
    }
}

@Preview(name = "Login OTP Sent Dark", showBackground = true)
@Composable
private fun LoginOtpSentDarkPreview() {
    CampusTheme(darkTheme = true) {
        LoginScreen(
            uiState = AuthUiState(
                authState = AuthState.Unauthenticated,
                email = "aarav@vitstudent.ac.in",
                otp = "482910",
                otpStep = EmailOtpStep.OtpSent("aarav@vitstudent.ac.in"),
                domainVerifiedPreview = true,
                matchedCampus = Campus(
                    id = "campus-vit",
                    name = "VIT Vellore",
                    city = "Vellore",
                    state = "Tamil Nadu",
                    allowedDomains = listOf("vitstudent.ac.in"),
                ),
            ),
            onEmailChanged = {},
            onSendOtpClick = {},
            onOtpChanged = {},
            onVerifyOtpClick = {},
            onResendOtpClick = {},
            onEditEmailClick = {},
            onGoogleSignInClick = {},
            onRetryAuthClick = {},
            onSignOutClick = {},
        )
    }
}
