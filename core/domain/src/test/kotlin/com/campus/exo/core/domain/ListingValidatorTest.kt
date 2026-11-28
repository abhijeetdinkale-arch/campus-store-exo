package com.campus.exo.core.domain

import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.validation.ListingValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListingValidatorTest {

    @Test
    fun `validate rejects student posting vendor room and missing category attributes`() {
        val studentRoom = validInput(type = ListingType.VENDOR_ROOM)
        assertFalse(ListingValidator.validate(studentRoom, UserRole.STUDENT).isValid)

        val p2pRentHourlyMissing = validInput(type = ListingType.P2P_RENT, priceUnit = PriceUnit.ITEM)
        assertFalse(ListingValidator.validate(p2pRentHourlyMissing, UserRole.STUDENT).isValid)

        val roomMissingGender = validInput(
            type = ListingType.VENDOR_ROOM,
            attributes = mapOf("occupancy" to "Single"),
        )
        assertFalse(ListingValidator.validate(roomMissingGender, UserRole.VENDOR).isValid)
    }

    @Test
    fun `validate accepts valid student P2P_SELL and P2P_RENT listings`() {
        val p2pSell = validInput(type = ListingType.P2P_SELL, priceUnit = PriceUnit.ITEM, photoCount = 5)
        assertTrue(ListingValidator.validate(p2pSell, UserRole.STUDENT).isValid)

        val p2pRent = validInput(type = ListingType.P2P_RENT, priceUnit = PriceUnit.DAY, photoCount = 1)
        assertTrue(ListingValidator.validate(p2pRent, UserRole.STUDENT).isValid)
    }

    @Test
    fun `validate rejects vendor posting P2P listing`() {
        val vendorP2p = validInput(type = ListingType.P2P_SELL, priceUnit = PriceUnit.ITEM)
        val result = ListingValidator.validate(vendorP2p, UserRole.VENDOR)
        assertFalse(result.isValid)
        assertTrue(result.errors.containsKey("listingType"))
    }

    @Test
    fun `validate enforces required category attributes for bike, car, service, and room`() {
        val validRoom = validInput(
            type = ListingType.VENDOR_ROOM,
            priceUnit = PriceUnit.MONTH,
            attributes = mapOf("gender" to "Boys", "occupancy" to "Double"),
            photoCount = 8,
        )
        assertTrue(ListingValidator.validate(validRoom, UserRole.VENDOR).isValid)

        val missingBikeModel = validInput(type = ListingType.VENDOR_BIKE, attributes = emptyMap())
        assertFalse(ListingValidator.validate(missingBikeModel, UserRole.VENDOR).isValid)

        val validCar = validInput(
            type = ListingType.VENDOR_CAR,
            priceUnit = PriceUnit.DAY,
            attributes = mapOf("vehicle_model" to "Swift Dzire"),
        )
        assertTrue(ListingValidator.validate(validCar, UserRole.VENDOR).isValid)

        val missingServiceType = validInput(type = ListingType.VENDOR_SERVICE, attributes = emptyMap())
        assertFalse(ListingValidator.validate(missingServiceType, UserRole.VENDOR).isValid)

        val validService = validInput(
            type = ListingType.VENDOR_SERVICE,
            priceUnit = PriceUnit.MONTH,
            attributes = mapOf("service_type" to "Tiffin"),
        )
        assertTrue(ListingValidator.validate(validService, UserRole.VENDOR).isValid)
    }

    @Test
    fun `validate enforces title length, meetup area, positive price, distance, and photo bounds`() {
        assertFalse(ListingValidator.validate(validInput(title = "ab"), UserRole.STUDENT).isValid)
        assertFalse(ListingValidator.validate(validInput(meetupOrArea = "  "), UserRole.STUDENT).isValid)
        assertFalse(ListingValidator.validate(validInput(pricePaise = 0L), UserRole.STUDENT).isValid)
        assertFalse(ListingValidator.validate(validInput(pricePaise = -100L), UserRole.STUDENT).isValid)
        assertFalse(ListingValidator.validate(validInput(distanceMeters = -1), UserRole.STUDENT).isValid)
        assertFalse(ListingValidator.validate(validInput(photoCount = 0), UserRole.STUDENT).isValid)
        assertFalse(ListingValidator.validate(validInput(photoCount = 6), UserRole.STUDENT).isValid)
        assertFalse(
            ListingValidator.validate(
                validInput(
                    type = ListingType.VENDOR_ROOM,
                    attributes = mapOf("gender" to "Girls", "occupancy" to "Single"),
                    photoCount = 9,
                ),
                UserRole.VENDOR,
            ).isValid,
        )
    }

    @Test
    fun `copying localPhotoUris or remoteImagePaths updates computed photoCount and validation`() {
        val noPhotos = validInput(photoCount = 0)
        assertEquals(0, noPhotos.photoCount)
        assertFalse(ListingValidator.validate(noPhotos, UserRole.STUDENT).isValid)

        val withAddedPhotos = noPhotos.copy(localPhotoUris = listOf("content://photo/1", "content://photo/2"))
        assertEquals(2, withAddedPhotos.photoCount)
        assertTrue(ListingValidator.validate(withAddedPhotos, UserRole.STUDENT).isValid)

        val tooManyAfterRemoteCopy = withAddedPhotos.copy(
            remoteImagePaths = listOf("r/1.webp", "r/2.webp", "r/3.webp", "r/4.webp"),
        )
        assertEquals(6, tooManyAfterRemoteCopy.photoCount)
        assertFalse(ListingValidator.validate(tooManyAfterRemoteCopy, UserRole.STUDENT).isValid)
    }

    private fun validInput(
        type: ListingType = ListingType.P2P_SELL,
        title: String = "Casio fx-991EX Calculator",
        meetupOrArea: String = "Main Gate",
        pricePaise: Long = 65000L,
        priceUnit: PriceUnit = if (type == ListingType.P2P_RENT) PriceUnit.DAY else PriceUnit.ITEM,
        distanceMeters: Int = 300,
        attributes: Map<String, String> = emptyMap(),
        photoCount: Int = 2,
    ): CreateListingInput = CreateListingInput(
        campusId = "11111111-1111-4111-8111-111111111101",
        listingType = type,
        category = "Calculators & Gear",
        title = title,
        description = "Clean working condition",
        condition = ListingCondition.LIKE_NEW,
        pricePaise = pricePaise,
        priceUnit = priceUnit,
        isNegotiable = true,
        meetupOrArea = meetupOrArea,
        distanceMeters = distanceMeters,
        attributes = attributes,
        localPhotoUris = List(photoCount) { index -> "content://campus/photo_$index.jpg" },
    )
}
