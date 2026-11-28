package com.campus.exo.core.domain.validation

import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.util.MoneyUtils

/**
 * Field-keyed validation outcome for listing creation and editing forms.
 */
data class ValidationResult(
    val errors: Map<String, String>,
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * Pure domain validation enforcing role permissions, price units, photo limits, and
 * category-specific attributes across all six marketplace verticals.
 */
object ListingValidator {

    private val P2P_RENT_UNITS = setOf(PriceUnit.HOUR, PriceUnit.DAY, PriceUnit.WEEK)

    fun validate(input: CreateListingInput, role: UserRole): ValidationResult {
        val errors = linkedMapOf<String, String>()

        validateRolePermission(input.listingType, role, errors)

        if (input.campusId.isBlank()) {
            errors["campusId"] = "Campus is required"
        }
        if (input.category.isBlank()) {
            errors["category"] = "Category is required"
        }
        if (input.title.trim().length < 3) {
            errors["title"] = "Title must be at least 3 characters"
        }
        if (input.meetupOrArea.isBlank()) {
            errors["meetupOrArea"] = "Meetup spot or area landmark is required"
        }
        if (input.pricePaise <= 0L) {
            errors["pricePaise"] = "Price must be greater than ₹0"
        } else if (input.pricePaise > MoneyUtils.MAX_PAISE) {
            errors["pricePaise"] = "Price exceeds maximum allowed limit"
        }
        if (input.distanceMeters < 0) {
            errors["distanceMeters"] = "Distance cannot be negative"
        }

        validatePriceUnit(input.listingType, input.priceUnit, errors)
        validateCategoryAttributes(input.listingType, input.attributes, errors)
        validatePhotoCount(input.listingType, input.photoCount, errors)

        return ValidationResult(errors)
    }

    private fun validateRolePermission(
        listingType: ListingType,
        role: UserRole,
        errors: MutableMap<String, String>,
    ) {
        when (role) {
            UserRole.STUDENT -> if (listingType.isVendor) {
                errors["listingType"] = "Students can only post P2P Sell or Rent listings"
            }
            UserRole.VENDOR -> if (listingType.isP2p) {
                errors["listingType"] = "Vendors can only post Rooms, Vehicles, or Services"
            }
            UserRole.ADMIN -> Unit
        }
    }

    private fun validatePriceUnit(
        listingType: ListingType,
        priceUnit: PriceUnit,
        errors: MutableMap<String, String>,
    ) {
        when (listingType) {
            ListingType.P2P_RENT -> if (priceUnit !in P2P_RENT_UNITS) {
                errors["priceUnit"] = "P2P rentals must be priced per Hour, Day, or Week"
            }
            ListingType.P2P_SELL -> if (priceUnit != PriceUnit.ITEM) {
                errors["priceUnit"] = "P2P sale items must use per-item pricing"
            }
            else -> Unit
        }
    }

    private fun validateCategoryAttributes(
        listingType: ListingType,
        attributes: Map<String, String>,
        errors: MutableMap<String, String>,
    ) {
        when (listingType) {
            ListingType.VENDOR_ROOM -> {
                if (attributes["gender"].isNullOrBlank()) {
                    errors["gender"] = "Room gender preference is required"
                }
                if (attributes["occupancy"].isNullOrBlank()) {
                    errors["occupancy"] = "Room occupancy is required"
                }
            }
            ListingType.VENDOR_BIKE,
            ListingType.VENDOR_CAR,
            -> {
                if (attributes["vehicle_model"].isNullOrBlank()) {
                    errors["vehicle_model"] = "Vehicle model is required"
                }
            }
            ListingType.VENDOR_SERVICE -> {
                if (attributes["service_type"].isNullOrBlank()) {
                    errors["service_type"] = "Service type is required"
                }
            }
            ListingType.P2P_SELL,
            ListingType.P2P_RENT,
            -> Unit
        }
    }

    private fun validatePhotoCount(
        listingType: ListingType,
        photoCount: Int,
        errors: MutableMap<String, String>,
    ) {
        val maxPhotos = if (listingType.isP2p) 5 else 8
        if (photoCount !in 1..maxPhotos) {
            errors["photos"] = "Add between 1 and $maxPhotos photos"
        }
    }
}
