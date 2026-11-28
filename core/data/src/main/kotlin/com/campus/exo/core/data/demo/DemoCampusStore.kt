package com.campus.exo.core.data.demo

import com.campus.exo.core.database.entity.ListingEntity
import com.campus.exo.core.domain.model.Campus
import com.campus.exo.core.domain.model.ChatMessage
import com.campus.exo.core.domain.model.ConversationSummary
import com.campus.exo.core.domain.model.CreateListingInput
import com.campus.exo.core.domain.model.IdVerificationStatus
import com.campus.exo.core.domain.model.ListingCondition
import com.campus.exo.core.domain.model.ListingDetail
import com.campus.exo.core.domain.model.ListingStatus
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.MsgType
import com.campus.exo.core.domain.model.Offer
import com.campus.exo.core.domain.model.OfferStatus
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.ProfileSummary
import com.campus.exo.core.domain.model.SettlementMode
import com.campus.exo.core.domain.model.TransactionRecord
import com.campus.exo.core.domain.model.UserRole
import com.campus.exo.core.domain.model.VendorType
import com.campus.exo.core.network.SupabaseProvider
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local interactive preview store active ONLY when [SupabaseProvider.isConfigured] is false,
 * allowing users to browse, search, bookmark, post, and chat without login during local APK previews.
 * Disabled automatically in unit tests and whenever live Supabase credentials are configured.
 */
@Singleton
class DemoCampusStore private constructor(
    val isDemoActive: Boolean,
) {
    @Inject
    constructor(supabaseProvider: SupabaseProvider) : this(isDemoActive = !supabaseProvider.isConfigured)

    val guestSessionEnabled = MutableStateFlow(true)

    val campuses: List<Campus> = listOf(
        Campus(
            id = "campus-vit",
            name = "VIT Vellore",
            city = "Vellore",
            state = "Tamil Nadu",
            allowedDomains = listOf("vitstudent.ac.in", "vit.ac.in"),
        ),
        Campus(
            id = "campus-srm",
            name = "SRM KTR",
            city = "Chengalpattu",
            state = "Tamil Nadu",
            allowedDomains = listOf("srmist.edu.in"),
        ),
    )

    val guestProfile = Profile(
        id = "guest-student-1",
        campusId = "campus-vit",
        role = UserRole.STUDENT,
        fullName = "Ratul Sen",
        department = "CSE",
        studyYear = 2,
        hostelOrArea = "Hostel 4",
        idVerificationStatus = IdVerificationStatus.DOMAIN_VERIFIED,
        ratingAvg = 4.9,
        ratingCount = 4,
    )

    private val initialDetails: List<ListingDetail> = listOf(
        ListingDetail(
            id = "demo-calc-1",
            owner = ProfileSummary(
                id = "student-ananya",
                role = UserRole.STUDENT,
                fullName = "Ananya Verma",
                department = "CSE",
                studyYear = 2,
                idVerificationStatus = IdVerificationStatus.DOMAIN_VERIFIED,
                ratingAvg = 4.9,
                ratingCount = 7,
            ),
            campus = campuses.first(),
            listingType = ListingType.P2P_SELL,
            category = "Calculators & Gear",
            title = "Casio fx-991EX Scientific Calculator",
            description = "Mint condition 2nd-year engineering scientific calculator with slide cover. Meet near Central Library.",
            condition = ListingCondition.LIKE_NEW,
            pricePaise = 65_000L,
            priceUnit = PriceUnit.ITEM,
            isNegotiable = true,
            meetupOrArea = "Central Library Steps",
            distanceMeters = 250,
            attributes = linkedMapOf("target_year" to "1st Yr", "Model" to "fx-991EX", "whatsapp" to "+919876543210"),
            status = ListingStatus.ACTIVE,
        ),
        ListingDetail(
            id = "demo-room-1",
            owner = ProfileSummary(
                id = "vendor-sunview",
                role = UserRole.VENDOR,
                fullName = "Arjun Rao",
                businessName = "Sunview Residency",
                vendorType = VendorType.LANDLORD,
                idVerificationStatus = IdVerificationStatus.ID_VERIFIED,
                ratingAvg = 4.7,
                ratingCount = 14,
            ),
            campus = campuses.first(),
            listingType = ListingType.VENDOR_ROOM,
            category = "Rooms / PG",
            title = "Sunview Residency Single AC Room",
            description = "Attached washroom, high-speed Wi-Fi, 3 homestyle meals included, biometric gate 350m from North Gate.",
            pricePaise = 850_000L,
            priceUnit = PriceUnit.MONTH,
            meetupOrArea = "North Gate",
            distanceMeters = 350,
            attributes = linkedMapOf(
                "gender" to "Boys",
                "occupancy" to "Single",
                "Wi-Fi" to "Yes",
                "Meals" to "Included",
                "whatsapp" to "+919845011223",
            ),
            status = ListingStatus.ACTIVE,
            isBoosted = true,
        ),
        ListingDetail(
            id = "demo-room-2",
            owner = ProfileSummary(
                id = "vendor-emerald",
                role = UserRole.VENDOR,
                fullName = "Kavitha Nair",
                businessName = "Emerald Girls Residency",
                vendorType = VendorType.LANDLORD,
                idVerificationStatus = IdVerificationStatus.ID_VERIFIED,
                ratingAvg = 4.9,
                ratingCount = 19,
            ),
            campus = campuses.first(),
            listingType = ListingType.VENDOR_ROOM,
            category = "Rooms / PG",
            title = "Emerald Girls PG · 2nd Floor",
            description = "Bright twin-sharing suite with balcony, study desks, laundry service, and 24/7 security near East Gate.",
            pricePaise = 720_000L,
            priceUnit = PriceUnit.MONTH,
            meetupOrArea = "35 East Gate Avenue, Katpadi",
            distanceMeters = 420,
            attributes = linkedMapOf(
                "gender" to "Girls",
                "occupancy" to "Double",
                "Floor" to "2nd Floor",
                "Area" to "280 sq ft",
                "whatsapp" to "+919845022334",
            ),
            status = ListingStatus.ACTIVE,
        ),
        ListingDetail(
            id = "demo-room-3",
            owner = ProfileSummary(
                id = "vendor-scholars",
                role = UserRole.VENDOR,
                fullName = "Vikram Deshmukh",
                businessName = "Scholars Studio Flats",
                vendorType = VendorType.LANDLORD,
                idVerificationStatus = IdVerificationStatus.ID_VERIFIED,
                ratingAvg = 4.6,
                ratingCount = 11,
            ),
            campus = campuses.first(),
            listingType = ListingType.VENDOR_ROOM,
            category = "Rooms / PG",
            title = "Scholars Studio 1BHK Flat",
            description = "Furnished independent studio flat with kitchenette, high-speed fiber, and covered two-wheeler parking.",
            pricePaise = 1_150_000L,
            priceUnit = PriceUnit.MONTH,
            meetupOrArea = "12 College Link Rd, West Gate",
            distanceMeters = 650,
            attributes = linkedMapOf(
                "gender" to "Co-ed",
                "occupancy" to "Single",
                "Floor" to "3rd Floor",
                "Area" to "420 sq ft",
                "whatsapp" to "+919845033445",
            ),
            status = ListingStatus.ACTIVE,
        ),
        ListingDetail(
            id = "demo-bike-1",
            owner = ProfileSummary(
                id = "vendor-wheels",
                role = UserRole.VENDOR,
                fullName = "Karthik Motors",
                businessName = "Campus Wheels Rental",
                vendorType = VendorType.VEHICLE_RENTAL,
                idVerificationStatus = IdVerificationStatus.ID_VERIFIED,
                ratingAvg = 4.8,
                ratingCount = 21,
            ),
            campus = campuses.first(),
            listingType = ListingType.VENDOR_BIKE,
            category = "Bikes",
            title = "Honda Activa 6G Scooter Rental",
            description = "Clean 2024 Activa 6G with 2 ISI helmets included. Valid driving licence required at pickup.",
            pricePaise = 35_000L,
            priceUnit = PriceUnit.DAY,
            meetupOrArea = "Main Gate Opposite",
            distanceMeters = 450,
            attributes = linkedMapOf("vehicle_model" to "Activa 6G", "Fuel" to "Petrol", "Helmets" to "2", "whatsapp" to "+919790122334"),
            status = ListingStatus.ACTIVE,
        ),
        ListingDetail(
            id = "demo-bike-2",
            owner = ProfileSummary(
                id = "vendor-wheels",
                role = UserRole.VENDOR,
                fullName = "Karthik Motors",
                businessName = "Campus Wheels Rental",
                vendorType = VendorType.VEHICLE_RENTAL,
                idVerificationStatus = IdVerificationStatus.ID_VERIFIED,
                ratingAvg = 4.8,
                ratingCount = 21,
            ),
            campus = campuses.first(),
            listingType = ListingType.VENDOR_BIKE,
            category = "Bikes",
            title = "Royal Enfield Hunter 350",
            description = "Weekend & daily cruiser rental. Smooth 350cc engine, helmet & mobile mount included.",
            pricePaise = 75_000L,
            priceUnit = PriceUnit.DAY,
            meetupOrArea = "Main Gate Opposite",
            distanceMeters = 450,
            attributes = linkedMapOf("vehicle_model" to "Hunter 350", "Fuel" to "Petrol", "Gear" to "5-Speed", "whatsapp" to "+919790122334"),
            status = ListingStatus.ACTIVE,
        ),
        ListingDetail(
            id = "demo-cam-1",
            owner = ProfileSummary(
                id = "student-rohan",
                role = UserRole.STUDENT,
                fullName = "Rohan Kulkarni",
                department = "ECE",
                studyYear = 3,
                idVerificationStatus = IdVerificationStatus.DOMAIN_VERIFIED,
                ratingAvg = 4.8,
                ratingCount = 5,
            ),
            campus = campuses.first(),
            listingType = ListingType.P2P_RENT,
            category = "Electronics",
            title = "Sony Alpha a6400 Kit (Fest / Events)",
            description = "Available for campus fest, club shoots, or weekend trips. Includes 16-50mm lens and 64GB SD card.",
            condition = ListingCondition.LIKE_NEW,
            pricePaise = 40_000L,
            priceUnit = PriceUnit.DAY,
            meetupOrArea = "Hostel Block 2",
            distanceMeters = 300,
            attributes = linkedMapOf("Lens" to "16-50mm", "Deposit" to "Student ID", "whatsapp" to "+919876511223"),
            status = ListingStatus.ACTIVE,
        ),
        ListingDetail(
            id = "demo-car-1",
            owner = ProfileSummary(
                id = "vendor-wheels",
                role = UserRole.VENDOR,
                fullName = "Karthik Motors",
                businessName = "Campus Wheels Rental",
                vendorType = VendorType.VEHICLE_RENTAL,
                idVerificationStatus = IdVerificationStatus.ID_VERIFIED,
                ratingAvg = 4.8,
                ratingCount = 21,
            ),
            campus = campuses.first(),
            listingType = ListingType.VENDOR_CAR,
            category = "Cars",
            title = "Maruti Swift VXI Weekend Car",
            description = "5-seater AC hatchback for group weekend trips. Unlimited 250 km/day limit.",
            pricePaise = 140_000L,
            priceUnit = PriceUnit.DAY,
            meetupOrArea = "Main Gate Opposite",
            distanceMeters = 600,
            attributes = linkedMapOf("vehicle_model" to "Swift VXI", "Seats" to "5", "Transmission" to "Manual", "whatsapp" to "+919790122334"),
            status = ListingStatus.ACTIVE,
        ),
        ListingDetail(
            id = "demo-tiffin-1",
            owner = ProfileSummary(
                id = "vendor-annapurna",
                role = UserRole.VENDOR,
                fullName = "Meenakshi Kitchen",
                businessName = "Annapurna Student Tiffin",
                vendorType = VendorType.SERVICE_PROVIDER,
                idVerificationStatus = IdVerificationStatus.ID_VERIFIED,
                ratingAvg = 4.9,
                ratingCount = 32,
            ),
            campus = campuses.first(),
            listingType = ListingType.VENDOR_SERVICE,
            category = "Services",
            title = "Annapurna Homestyle Tiffin Plan",
            description = "Lunch + dinner delivered to Hostel Gate 1–4. North & South Indian menu rotation.",
            pricePaise = 280_000L,
            priceUnit = PriceUnit.MONTH,
            meetupOrArea = "Hostel Gate 1",
            distanceMeters = 500,
            attributes = linkedMapOf("service_type" to "Tiffin", "Meals" to "2/Day", "whatsapp" to "+919840099887"),
            status = ListingStatus.ACTIVE,
        ),
        ListingDetail(
            id = "demo-kb-1",
            owner = ProfileSummary(
                id = "student-kabir",
                role = UserRole.STUDENT,
                fullName = "Kabir Mehta",
                department = "CSE",
                studyYear = 3,
                idVerificationStatus = IdVerificationStatus.DOMAIN_VERIFIED,
                ratingAvg = 4.9,
                ratingCount = 9,
            ),
            campus = campuses.first(),
            listingType = ListingType.P2P_SELL,
            category = "Electronics",
            title = "Keychron K2 Mechanical Keyboard",
            description = "Hot-swappable Gateron Brown switches, white backlight, boxed with USB-C cable & keycap puller.",
            condition = ListingCondition.LIKE_NEW,
            pricePaise = 420_000L,
            priceUnit = PriceUnit.ITEM,
            isNegotiable = true,
            meetupOrArea = "SJT Food Court",
            distanceMeters = 320,
            attributes = linkedMapOf("Switch" to "Brown", "Wireless" to "Bluetooth", "whatsapp" to "+919876544556"),
            status = ListingStatus.ACTIVE,
        ),
        ListingDetail(
            id = "demo-books-1",
            owner = ProfileSummary(
                id = "student-diya",
                role = UserRole.STUDENT,
                fullName = "Diya Nair",
                department = "IT",
                studyYear = 4,
                idVerificationStatus = IdVerificationStatus.DOMAIN_VERIFIED,
                ratingAvg = 5.0,
                ratingCount = 11,
            ),
            campus = campuses.first(),
            listingType = ListingType.P2P_SELL,
            category = "Books",
            title = "CLRS Algorithms + OS Bundle",
            description = "Zero torn pages, neat pencil margin notes, ready for placements & semester exams.",
            condition = ListingCondition.GOOD,
            pricePaise = 85_000L,
            priceUnit = PriceUnit.ITEM,
            isNegotiable = true,
            meetupOrArea = "Hostel Gate 2",
            distanceMeters = 410,
            attributes = linkedMapOf("target_year" to "2nd Yr", "Edition" to "3rd / 10th", "whatsapp" to "+919876577889"),
            status = ListingStatus.ACTIVE,
        ),
    )

    val detailsMap = MutableStateFlow(initialDetails.associateBy { it.id })

    val conversations = MutableStateFlow(
        listOf(
            ConversationSummary(
                id = "demo-conv-1",
                listingId = "demo-calc-1",
                listingTitle = "Casio fx-991EX Scientific Calculator",
                listingType = ListingType.P2P_SELL,
                listingStatus = ListingStatus.ACTIVE,
                listingPricePaise = 65_000L,
                buyerId = guestProfile.id,
                sellerId = "student-ananya",
                otherParticipant = initialDetails.first().owner,
                lastMessageText = "Hi! Is the calculator available near Library?",
                lastMessageType = MsgType.TEXT,
                lastMessageAt = System.currentTimeMillis() - 300_000L,
                unreadCount = 1,
            ),
        ),
    )

    val messagesByConversation = MutableStateFlow(
        mapOf(
            "demo-conv-1" to listOf(
                ChatMessage(
                    id = "demo-m1",
                    conversationId = "demo-conv-1",
                    senderId = guestProfile.id,
                    msgType = MsgType.TEXT,
                    body = "Hi! Is the Casio fx-991EX available near Library?",
                    createdAt = System.currentTimeMillis() - 600_000L,
                ),
                ChatMessage(
                    id = "demo-m2",
                    conversationId = "demo-conv-1",
                    senderId = "student-ananya",
                    msgType = MsgType.TEXT,
                    body = "Yes! I have a class till 4 PM, we can meet at Central Library steps.",
                    createdAt = System.currentTimeMillis() - 300_000L,
                ),
            ),
        ),
    )

    fun seedEntitiesForCampus(campusId: String): List<ListingEntity> {
        val targetCampus = campuses.firstOrNull { it.id == campusId } ?: campuses.first()
        return detailsMap.value.values
            .filter { it.campus.id == campusId || campusId == campuses.first().id }
            .map { detail ->
                ListingEntity(
                    id = detail.id,
                    ownerId = detail.owner.id,
                    campusId = targetCampus.id,
                    listingType = detail.listingType,
                    category = detail.category,
                    title = detail.title,
                    description = detail.description,
                    condition = detail.condition,
                    pricePaise = detail.pricePaise,
                    priceUnit = detail.priceUnit,
                    isNegotiable = detail.isNegotiable,
                    meetupOrArea = detail.meetupOrArea,
                    distanceMeters = detail.distanceMeters,
                    attributes = detail.attributes,
                    status = detail.status,
                    isBoosted = detail.isBoosted,
                    thumbnailUrl = detail.imageUrls.firstOrNull(),
                    imageUrls = detail.imageUrls,
                    ownerRole = detail.owner.role,
                    ownerBadge = detail.owner.badgeLabel,
                    ownerName = detail.owner.fullName,
                    ownerRatingAvg = detail.owner.ratingAvg,
                    ownerRatingCount = detail.owner.ratingCount,
                    createdAtEpochMillis = System.currentTimeMillis(),
                )
            }
    }

    fun addLocalListing(input: CreateListingInput): ListingDetail {
        val id = "demo-${UUID.randomUUID().toString().take(8)}"
        val campus = campuses.firstOrNull { it.id == input.campusId } ?: campuses.first()
        val detail = ListingDetail(
            id = id,
            owner = guestProfile.toSummary(),
            campus = campus,
            listingType = input.listingType,
            category = input.category,
            title = input.title.trim(),
            description = input.description.trim(),
            condition = input.condition,
            pricePaise = input.pricePaise,
            priceUnit = input.priceUnit,
            isNegotiable = input.isNegotiable,
            meetupOrArea = input.meetupOrArea.trim(),
            distanceMeters = input.distanceMeters,
            attributes = input.attributes,
            status = ListingStatus.ACTIVE,
            imageUrls = input.localPhotoUris + input.remoteImagePaths,
        )
        detailsMap.value = detailsMap.value + (id to detail)
        return detail
    }

    fun getOrCreateConversation(listingId: String, sellerId: String): String {
        val existing = conversations.value.firstOrNull { it.listingId == listingId && it.buyerId == guestProfile.id }
        if (existing != null) return existing.id
        val detail = detailsMap.value[listingId]
        val newId = "demo-conv-${UUID.randomUUID().toString().take(6)}"
        val conv = ConversationSummary(
            id = newId,
            listingId = listingId,
            listingTitle = detail?.title ?: "Campus Listing",
            listingType = detail?.listingType ?: ListingType.P2P_SELL,
            listingStatus = detail?.status ?: ListingStatus.ACTIVE,
            listingPricePaise = detail?.pricePaise ?: 0L,
            listingPriceUnit = detail?.priceUnit ?: PriceUnit.ITEM,
            buyerId = guestProfile.id,
            sellerId = sellerId,
            otherParticipant = detail?.owner ?: ProfileSummary(sellerId, UserRole.STUDENT, "Campus Seller"),
            lastMessageText = "Started chat",
            lastMessageType = MsgType.TEXT,
            lastMessageAt = System.currentTimeMillis(),
        )
        conversations.value = listOf(conv) + conversations.value
        return newId
    }

    fun appendMessage(conversationId: String, msg: ChatMessage) {
        val list = messagesByConversation.value[conversationId].orEmpty() + msg
        messagesByConversation.value = messagesByConversation.value + (conversationId to list)
        conversations.value = conversations.value.map { c ->
            if (c.id == conversationId) {
                c.copy(lastMessageText = msg.body, lastMessageType = msg.msgType, lastMessageAt = msg.createdAt)
            } else c
        }
    }

    fun addOfferMessage(
        conversationId: String,
        listingId: String,
        sellerId: String,
        amountPaise: Long,
        msgType: MsgType,
        rentalDays: Int? = null,
        preferredDate: String? = null,
        durationNote: String? = null,
        guestsOrUnit: String? = null,
        paymentPreference: SettlementMode = SettlementMode.OFFLINE_MEETUP,
    ): Offer {
        val offerId = "demo-offer-${UUID.randomUUID().toString().take(6)}"
        val offer = Offer(
            id = offerId,
            listingId = listingId,
            conversationId = conversationId,
            buyerId = guestProfile.id,
            sellerId = sellerId,
            amountPaise = amountPaise,
            rentalDays = rentalDays,
            preferredDate = preferredDate,
            durationNote = durationNote,
            guestsOrUnit = guestsOrUnit,
            paymentPreference = paymentPreference,
            status = OfferStatus.PENDING,
            createdAt = System.currentTimeMillis(),
        )
        appendMessage(
            conversationId,
            ChatMessage(
                id = "demo-msg-${UUID.randomUUID().toString().take(6)}",
                conversationId = conversationId,
                senderId = guestProfile.id,
                msgType = msgType,
                body = if (msgType == MsgType.OFFER) "Sent an offer" else "Sent a booking inquiry",
                offerId = offerId,
                offer = offer,
                createdAt = System.currentTimeMillis(),
            ),
        )
        return offer
    }

    companion object {
        fun disabled(): DemoCampusStore = DemoCampusStore(isDemoActive = false)
    }
}
