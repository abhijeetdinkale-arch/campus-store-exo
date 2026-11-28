package com.campus.exo.core.domain.util

import com.campus.exo.core.domain.model.PriceUnit

/**
 * Exact INR <-> paise parsing and Indian-grouped display formatting without floating-point drift.
 */
object MoneyUtils {

    /** Upper cap of ₹1,00,00,000 (1 crore INR = 1,000,000,000 paise) to prevent overflow/abuse. */
    const val MAX_PAISE: Long = 1_000_000_000L

    private val INTEGER_WITH_COMMAS_REGEX = Regex("""^\d+(,\d+)*$""")
    private val FRACTION_REGEX = Regex("""^\d{1,2}$""")

    /**
     * Parses a user-entered rupee string (e.g. `"650"`, `"₹1,200.50"`, `"0.50"`) into positive paise.
     * Returns `null` for negative, zero, >2 decimal places, non-numeric, or > [MAX_PAISE] values.
     */
    fun parseInrToPaise(input: String): Long? {
        val cleaned = input
            .trim()
            .removePrefix("₹")
            .let { if (it.startsWith("INR", ignoreCase = true)) it.drop(3) else it }
            .trim()

        if (cleaned.isEmpty()) return null
        if (cleaned.startsWith("-") || cleaned.startsWith("+")) return null

        val dotIndex = cleaned.indexOf('.')
        val wholeRaw: String
        val fracRaw: String?
        if (dotIndex == -1) {
            wholeRaw = cleaned
            fracRaw = null
        } else {
            // Reject multiple decimal points
            if (cleaned.indexOf('.', dotIndex + 1) != -1) return null
            wholeRaw = cleaned.substring(0, dotIndex)
            fracRaw = cleaned.substring(dotIndex + 1)
        }

        if (!INTEGER_WITH_COMMAS_REGEX.matches(wholeRaw)) return null
        if (fracRaw != null && !FRACTION_REGEX.matches(fracRaw)) return null

        val wholeDigits = wholeRaw.replace(",", "").trimStart('0').ifEmpty { "0" }
        // MAX_PAISE / 100 = 10_000_000 (8 digits); anything longer strictly exceeds MAX_PAISE.
        if (wholeDigits.length > 8) return null

        val rupees = wholeDigits.toLongOrNull() ?: return null
        val paisePart = when (fracRaw?.length) {
            null -> 0L
            1 -> fracRaw.toLong() * 10L
            else -> fracRaw.toLong()
        }

        val totalPaise = rupees * 100L + paisePart
        if (totalPaise <= 0L || totalPaise > MAX_PAISE) return null
        return totalPaise
    }

    /**
     * Formats [paise] using Indian numbering grouping (e.g. `₹650`, `₹1,200.50`, `₹1,50,000`)
     * and appends an optional [unit] suffix (`"/hr"`, `"/day"`, `"/wk"`, `"/mo"`).
     */
    fun formatInr(paise: Long, unit: PriceUnit? = null): String {
        val isNegative = paise < 0L
        val absPaise = if (paise == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(paise)
        val rupees = absPaise / 100L
        val remPaise = absPaise % 100L

        val groupedRupees = formatIndianGrouping(rupees)
        val decimalSuffix = if (remPaise == 0L) {
            ""
        } else {
            ".${remPaise.toString().padStart(2, '0')}"
        }
        val sign = if (isNegative) "-" else ""
        val unitSuffix = unit?.suffix.orEmpty()
        return "${sign}₹$groupedRupees$decimalSuffix$unitSuffix"
    }

    private fun formatIndianGrouping(amount: Long): String {
        val digits = amount.toString()
        if (digits.length <= 3) return digits

        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val groupedHead = buildString {
            var index = remaining.length
            while (index > 0) {
                val start = (index - 2).coerceAtLeast(0)
                if (isNotEmpty()) insert(0, ',')
                insert(0, remaining.substring(start, index))
                index = start
            }
        }
        return "$groupedHead,$lastThree"
    }
}
