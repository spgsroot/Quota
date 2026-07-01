package com.example.quota.presentation.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsAmountInputFormatterTest {

    @Test
    fun `formatAmountForInput whole number without grouping`() {
        assertEquals("1000", SettingsAmountInputFormatter.formatAmountForInput(1000.0))
    }

    @Test
    fun `formatAmountForInput zero becomes 0`() {
        assertEquals("0", SettingsAmountInputFormatter.formatAmountForInput(0.0))
    }

    @Test
    fun `formatAmountForInput large number without grouping`() {
        assertEquals("1234567", SettingsAmountInputFormatter.formatAmountForInput(1234567.0))
    }

    @Test
    fun `parseAmountInput parses formatted value back`() {
        val formatted = SettingsAmountInputFormatter.formatAmountForInput(1234.0)
        assertEquals(1234.0, SettingsAmountInputFormatter.parseAmountInput(formatted)!!, 0.001)
    }

    @Test
    fun `parseAmountInput rejects grouped comma`() {
        assertNull(SettingsAmountInputFormatter.parseAmountInput("1,000"))
    }

    @Test
    fun `parseAmountInput rejects decimal point`() {
        assertNull(SettingsAmountInputFormatter.parseAmountInput("1000.5"))
        assertNull(SettingsAmountInputFormatter.parseAmountInput("1000.0"))
    }

    @Test
    fun `parseAmountInput rejects decimal comma`() {
        assertNull(SettingsAmountInputFormatter.parseAmountInput("1000,5"))
    }

    @Test
    fun `parseAmountInput trims spaces`() {
        assertEquals(500.0, SettingsAmountInputFormatter.parseAmountInput("  500  ")!!, 0.001)
    }

    @Test
    fun `parseAmountInput empty returns null`() {
        assertNull(SettingsAmountInputFormatter.parseAmountInput(""))
    }

    @Test
    fun `parseAmountInput invalid returns null`() {
        assertNull(SettingsAmountInputFormatter.parseAmountInput("abc"))
    }

    @Test
    fun `parseAmountInput non finite returns null`() {
        assertNull(SettingsAmountInputFormatter.parseAmountInput("NaN"))
        assertNull(SettingsAmountInputFormatter.parseAmountInput("Infinity"))
        assertNull(SettingsAmountInputFormatter.parseAmountInput("-Infinity"))
    }

    @Test
    fun `roundtrip for thousand balance`() {
        val original = 5000.0
        val formatted = SettingsAmountInputFormatter.formatAmountForInput(original)
        val parsed = SettingsAmountInputFormatter.parseAmountInput(formatted)
        assertEquals(original, parsed!!, 0.001)
    }
}
