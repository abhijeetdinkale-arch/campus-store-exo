package com.campus.exo.core.designsystem.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.campus.exo.core.domain.model.ListingType
import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.util.MoneyUtils

/**
 * Builds direct WhatsApp messages and opens `https://wa.me/...` intents
 * for P2P Buy/Sell items, Housing & Rooms, and Bike/Car rentals.
 */
object WhatsAppLauncher {

    fun buildMessage(
        listingType: ListingType,
        sellerName: String,
        title: String,
        pricePaise: Long,
        priceUnitSuffix: String = "",
    ): String {
        val cleanName = sellerName.trim().ifBlank { "there" }
        val unit = PriceUnit.entries.firstOrNull { it.suffix == priceUnitSuffix } ?: PriceUnit.ITEM
        val formattedPrice = MoneyUtils.formatInr(pricePaise, unit)
        return when (listingType) {
            ListingType.P2P_SELL ->
                "Hey $cleanName, I wanna buy \"$title\" ($formattedPrice) on Campus Store. Is it available?"
            ListingType.P2P_RENT,
            ListingType.VENDOR_ROOM,
            ListingType.VENDOR_BIKE,
            ListingType.VENDOR_CAR,
            ->
                "Hey $cleanName, I wanna rent \"$title\" ($formattedPrice) on Campus Store. Is it available?"
            ListingType.VENDOR_SERVICE ->
                "Hey $cleanName, I wanna book \"$title\" ($formattedPrice) on Campus Store. Is it available?"
        }
    }

    fun normalizeDigits(rawNumber: String?): String? {
        val digits = rawNumber.orEmpty().filter { it.isDigit() }
        if (digits.length < 10) return null
        return if (digits.length == 10) "91$digits" else digits
    }

    fun openListingWhatsApp(
        context: Context,
        rawWhatsappNumber: String?,
        listingType: ListingType,
        sellerName: String,
        title: String,
        pricePaise: Long,
        priceUnitSuffix: String = "",
    ) {
        val formattedNumber = normalizeDigits(rawWhatsappNumber)
        if (formattedNumber == null) {
            Toast.makeText(
                context,
                "Seller hasn't added a valid WhatsApp number yet.",
                Toast.LENGTH_SHORT,
            ).show()
            return
        }

        val message = buildMessage(
            listingType = listingType,
            sellerName = sellerName,
            title = title,
            pricePaise = pricePaise,
            priceUnitSuffix = priceUnitSuffix,
        )

        val uri = Uri.parse("https://wa.me/$formattedNumber?text=${Uri.encode(message)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(
                context,
                "WhatsApp is not installed on this device.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
}
