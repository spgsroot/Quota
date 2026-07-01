package com.example.quota.presentation.common

import org.junit.Assert.assertEquals
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Locale

class MoneyFormatterTest {

    private val originalLocale = Locale.getDefault()

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun `formatMoney formats as whole number`() {
        assertEquals("1,235", 1234.56.formatMoney())
    }

    @Test
    fun `formatWholeAmount formats without decimals`() {
        assertEquals("1,235", 1234.56.formatWholeAmount())
    }
}
