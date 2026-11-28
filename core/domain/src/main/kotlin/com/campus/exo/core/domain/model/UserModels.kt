package com.campus.exo.core.domain.model

import kotlinx.serialization.Serializable

/**
 * Account role controlling feed badges, listing creation permissions, and admin moderation access.
 */
@Serializable
enum class UserRole {
    STUDENT,
    VENDOR,
    ADMIN,
}

/**
 * Classification for local partner / vendor accounts.
 */
@Serializable
enum class VendorType(val label: String) {
    LANDLORD("Landlord / PG"),
    VEHICLE_RENTAL("Vehicle Rental"),
    SERVICE_PROVIDER("Student Service"),
}

/**
 * Verification tier for user accounts. Campus email domain matches promote students automatically.
 */
@Serializable
enum class IdVerificationStatus {
    UNVERIFIED_V1,
    DOMAIN_VERIFIED,
    ID_PENDING,
    ID_VERIFIED,
}

/**
 * Supported campus community boundary. Feed queries and listings scope to an active campus.
 */
@Serializable
data class Campus(
    val id: String,
    val name: String,
    val city: String,
    val state: String,
    val allowedDomains: List<String> = emptyList(),
    val isActive: Boolean = true,
) {
    /**
     * Returns true when [email] belongs to one of this campus's approved [allowedDomains].
     */
    fun matchesEmailDomain(email: String): Boolean {
        val domain = email.substringAfter('@', missingDelimiterValue = "").trim().lowercase()
        if (domain.isBlank()) return false
        return allowedDomains.any { allowed ->
            val norm = allowed.trim().trimStart('@').lowercase()
            norm.isNotBlank() && (domain == norm || domain.endsWith(".$norm"))
        }
    }
}

/**
 * Full authenticated user profile. Deliberately excludes any phone-number fields.
 */
@Serializable
data class Profile(
    val id: String,
    val campusId: String? = null,
    val role: UserRole = UserRole.STUDENT,
    val fullName: String,
    val avatarUrl: String? = null,
    val department: String? = null,
    val studyYear: Int? = null,
    val hostelOrArea: String? = null,
    val businessName: String? = null,
    val vendorType: VendorType? = null,
    val areaLandmark: String? = null,
    val idVerificationStatus: IdVerificationStatus = IdVerificationStatus.UNVERIFIED_V1,
    val idCardStoragePath: String? = null,
    val ratingAvg: Double = 0.0,
    val ratingCount: Int = 0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val isOnboarded: Boolean
        get() = fullName.isNotBlank() && !campusId.isNullOrBlank()

    fun toSummary(): ProfileSummary = ProfileSummary(
        id = id,
        role = role,
        fullName = fullName,
        avatarUrl = avatarUrl,
        department = department,
        studyYear = studyYear,
        businessName = businessName,
        vendorType = vendorType,
        idVerificationStatus = idVerificationStatus,
        ratingAvg = ratingAvg,
        ratingCount = ratingCount,
    )
}

/**
 * Public-safe seller, host, or chat participant summary. Contains zero phone-number fields.
 */
@Serializable
data class ProfileSummary(
    val id: String,
    val role: UserRole,
    val fullName: String,
    val avatarUrl: String? = null,
    val department: String? = null,
    val studyYear: Int? = null,
    val businessName: String? = null,
    val vendorType: VendorType? = null,
    val idVerificationStatus: IdVerificationStatus = IdVerificationStatus.UNVERIFIED_V1,
    val ratingAvg: Double = 0.0,
    val ratingCount: Int = 0,
) {
    val isVerified: Boolean
        get() = idVerificationStatus == IdVerificationStatus.DOMAIN_VERIFIED ||
            idVerificationStatus == IdVerificationStatus.ID_VERIFIED

    val badgeLabel: String
        get() = when (role) {
            UserRole.STUDENT -> {
                val yearLabel = studyYear?.let(::formatStudyYear)
                listOfNotNull(yearLabel, department?.takeIf { it.isNotBlank() })
                    .joinToString(" · ")
                    .ifBlank { "Student" }
            }
            UserRole.VENDOR -> if (isVerified) {
                "Verified Host"
            } else {
                businessName?.takeIf { it.isNotBlank() } ?: "Local Partner"
            }
            UserRole.ADMIN -> "Admin"
        }

    private fun formatStudyYear(year: Int): String = when (year) {
        1 -> "1st Yr"
        2 -> "2nd Yr"
        3 -> "3rd Yr"
        4 -> "4th Yr"
        5 -> "5th Yr"
        6 -> "PG"
        else -> "${year}th Yr"
    }
}

/**
 * Onboarding and profile-edit payload without phone numbers.
 */
@Serializable
data class OnboardingInput(
    val role: UserRole,
    val fullName: String,
    val campusId: String,
    val department: String? = null,
    val studyYear: Int? = null,
    val hostelOrArea: String? = null,
    val businessName: String? = null,
    val vendorType: VendorType? = null,
    val areaLandmark: String? = null,
    val avatarUrl: String? = null,
)

/**
 * Reactive authentication and onboarding gate state.
 */
sealed interface AuthState {
    data object Loading : AuthState
    data object Unauthenticated : AuthState
    data class NeedsOnboarding(val userId: String, val email: String? = null) : AuthState
    data class Authenticated(val profile: Profile) : AuthState
    data class Error(
        val message: String,
        val userId: String? = null,
        val email: String? = null,
    ) : AuthState
}
