package com.campus.exo.core.domain

import com.campus.exo.core.domain.model.PriceUnit
import com.campus.exo.core.domain.util.MoneyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyUtilsTest {

    @Test
    fun `parseInrToPaise handles valid, comma, decimal, negative, and overflow inputs`() {
        assertEquals(65000L, MoneyUtils.parseInrToPaise("650"))
        assertEquals(120050L, MoneyUtils.parseInrToPaise("₹1,200.50"))
        assertNull(MoneyUtils.parseInrToPaise("-10"))
        assertNull(MoneyUtils.parseInrToPaise("0"))
        assertNull(MoneyUtils.parseInrToPaise("999999999999999999"))
        assertNull(MoneyUtils.parseInrToPaise("12.345"))
    }

    @Test
    fun `parseInrToPaise handles fractional, whitespace, currency prefix, and upper bound inputs`() {
        assertEquals(50L, MoneyUtils.parseInrToPaise("0.50"))
        assertEquals(1250L, MoneyUtils.parseInrToPaise("12.5"))
        assertEquals(1205L, MoneyUtils.parseInrToPaise("₹ 12.05"))
        assertEquals(10000000L, MoneyUtils.parseInrToPaise("1,00,000"))
        assertEquals(1_000_000_000L, MoneyUtils.parseInrToPaise("1,00,00,000"))
        assertNull(MoneyUtils.parseInrToPaise("1,00,00,000.01"))
        assertNull(MoneyUtils.parseInrToPaise("0.00"))
        assertNull(MoneyUtils.parseInrToPaise(""))
        assertNull(MoneyUtils.parseInrToPaise("   "))
        assertNull(MoneyUtils.parseInrToPaise("abc"))
        assertNull(MoneyUtils.parseInrToPaise("₹-50"))
        assertNull(MoneyUtils.parseInrToPaise("12."))
        assertNull(MoneyUtils.parseInrToPaise(".50"))
        assertNull(MoneyUtils.parseInrToPaise("12,,00"))
    }

    @Test
    fun `formatInr formats Indian grouping, paise, and unit suffixes`() {
        assertEquals("₹650", MoneyUtils.formatInr(65000L))
        assertEquals("₹650", MoneyUtils.formatInr(65000L, PriceUnit.ITEM))
        assertEquals("₹80/day", MoneyUtils.formatInr(8000L, PriceUnit.DAY))
        assertEquals("₹8,500/mo", MoneyUtils.formatInr(850000L, PriceUnit.MONTH))
        assertEquals("₹50/hr", MoneyUtils.formatInr(5000L, PriceUnit.HOUR))
        assertEquals("₹300/wk", MoneyUtils.formatInr(30000L, PriceUnit.WEEK))
        assertEquals("₹1,200.50", MoneyUtils.formatInr(120050L))
        assertEquals("₹1,200.05", MoneyUtils.formatInr(120005L))
        assertEquals("₹1,50,000", MoneyUtils.formatInr(15000000L))
        assertEquals("₹0", MoneyUtils.formatInr(0L))
    }
}
