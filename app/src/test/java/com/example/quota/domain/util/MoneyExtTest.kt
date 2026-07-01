package com.example.quota.domain.util

import com.example.quota.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class MoneyExtTest {

    @Test
    fun toMoney_roundsHalfUp() {
        assertEquals(0, 0.0.toMoney())
        assertEquals(1, 1.0.toMoney())
        assertEquals(1, 1.4.toMoney())
        assertEquals(2, 1.5.toMoney())
        assertEquals(2, 1.6.toMoney())
        assertEquals(-1, (-1.4).toMoney())
        assertEquals(-2, (-1.5).toMoney())
        assertEquals(1235, 1234.56.toMoney())
        assertEquals(1_000_000, 999_999.5.toMoney())
    }

    @Test
    fun formatMoney_localeAwareGroupingNoDecimals() {
        Locale.setDefault(Locale.US)

        assertEquals("0", 0.formatMoney())
        assertEquals("1,000", 1000.formatMoney())
        assertEquals("-1,000", (-1000).formatMoney())
        assertEquals("1,234,567", 1_234_567.formatMoney())
    }

    @Test
    fun parseMoneyInput_acceptsWholeNumbers() {
        assertEquals(1000, "1000".parseMoneyInput())
        assertEquals(-50, "-50".parseMoneyInput())
        assertEquals(0, "0".parseMoneyInput())
        assertEquals(42, "  42  ".parseMoneyInput())
    }

    @Test
    fun parseMoneyInput_rejectsInvalidInput() {
        assertNull("1000.5".parseMoneyInput())
        assertNull("1,000".parseMoneyInput())
        assertNull("abc".parseMoneyInput())
        assertNull("".parseMoneyInput())
        assertNull("   ".parseMoneyInput())
        assertNull("--50".parseMoneyInput())
        assertNull("50-".parseMoneyInput())
        assertNull("+50".parseMoneyInput())
    }

    @Test
    fun parseMoneyInput_returnsNullOnOverflow() {
        assertNull("${Int.MAX_VALUE}0".parseMoneyInput())
        assertNull("${Int.MIN_VALUE}0".parseMoneyInput())
    }

    @Test
    fun divideMoneyEvenly_positiveAmount() {
        val result = divideMoneyEvenly(100, 3)
        assertEquals(listOf(34, 33, 33), result)
        assertEquals(100, result.sum())
    }

    @Test
    fun divideMoneyEvenly_zeroAmount() {
        val result = divideMoneyEvenly(0, 5)
        assertEquals(List(5) { 0 }, result)
        assertEquals(0, result.sum())
    }

    @Test
    fun divideMoneyEvenly_negativeAmount() {
        val result = divideMoneyEvenly(-10, 3)
        assertEquals(listOf(-4, -3, -3), result)
        assertEquals(-10, result.sum())
    }

    @Test(expected = IllegalArgumentException::class)
    fun divideMoneyEvenly_requiresPositiveDays() {
        divideMoneyEvenly(100, 0)
    }
}
