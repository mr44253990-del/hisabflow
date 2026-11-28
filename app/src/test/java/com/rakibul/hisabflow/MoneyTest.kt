package com.rakibul.hisabflow

import com.rakibul.hisabflow.util.formatMoney
import com.rakibul.hisabflow.util.parseAmountToMinorUnits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `parse whole amount`() {
        assertEquals(5000_00L, parseAmountToMinorUnits("5000"))
    }

    @Test
    fun `parse two decimals`() {
        assertEquals(1234_56L, parseAmountToMinorUnits("1234.56"))
    }

    @Test
    fun `parse one decimal`() {
        assertEquals(99_50L, parseAmountToMinorUnits("99.5"))
    }

    @Test
    fun `parse trims whitespace`() {
        assertEquals(100_00L, parseAmountToMinorUnits("  100  "))
    }

    @Test
    fun `reject empty`() {
        assertNull(parseAmountToMinorUnits(""))
        assertNull(parseAmountToMinorUnits("   "))
    }

    @Test
    fun `reject zero`() {
        assertNull(parseAmountToMinorUnits("0"))
        assertNull(parseAmountToMinorUnits("0.00"))
    }

    @Test
    fun `reject negative`() {
        assertNull(parseAmountToMinorUnits("-50"))
        assertNull(parseAmountToMinorUnits("-1.25"))
    }

    @Test
    fun `reject non numeric`() {
        assertNull(parseAmountToMinorUnits("abc"))
        assertNull(parseAmountToMinorUnits("12a"))
        assertNull(parseAmountToMinorUnits("1,000"))
    }

    @Test
    fun `reject more than two decimals`() {
        assertNull(parseAmountToMinorUnits("10.123"))
    }

    @Test
    fun `format with thousands separators`() {
        assertEquals("৳1,234.56", formatMoney(123456L, "৳"))
        assertEquals("$0.50", formatMoney(50L, "$"))
        assertEquals("-৳10.00", formatMoney(-1000L, "৳"))
    }
}
