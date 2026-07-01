package com.example.quota.presentation.common

import com.example.quota.presentation.main.TransactionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionPreviewCalculatorTest {

    @Test
    fun `expense preview subtracts input from today remaining amount`() {
        val result = TransactionPreviewCalculator.calculate(
            todayRemainingAmount = 1000.0,
            remainingGlobal = 5000.0,
            remainingDays = 5,
            inputAmount = 200.0,
            mode = TransactionMode.EXPENSE
        )
        assertEquals(800.0, result.todayPreview, 0.001)
        assertFalse(result.isDailyOverLimit)
        assertNull(result.overLimitNextDailyBudget)
    }

    @Test
    fun `income preview adds input to today remaining amount`() {
        val result = TransactionPreviewCalculator.calculate(
            todayRemainingAmount = 1000.0,
            remainingGlobal = 5000.0,
            remainingDays = 5,
            inputAmount = 200.0,
            mode = TransactionMode.INCOME
        )
        assertEquals(1200.0, result.todayPreview, 0.001)
        assertFalse(result.isDailyOverLimit)
        assertNull(result.overLimitNextDailyBudget)
    }

    @Test
    fun `expense over limit when todayPreview negative`() {
        val result = TransactionPreviewCalculator.calculate(
            todayRemainingAmount = 1000.0,
            remainingGlobal = 5000.0,
            remainingDays = 5,
            inputAmount = 1500.0,
            mode = TransactionMode.EXPENSE
        )
        assertEquals(-500.0, result.todayPreview, 0.001)
        assertTrue(result.isDailyOverLimit)
        assertEquals(875.0, result.overLimitNextDailyBudget!!, 0.001) // (5000-1500)/(5-1)=875
    }

    @Test
    fun `over limit last day returns null next daily budget`() {
        val result = TransactionPreviewCalculator.calculate(
            todayRemainingAmount = 1000.0,
            remainingGlobal = 1000.0,
            remainingDays = 1,
            inputAmount = 1500.0,
            mode = TransactionMode.EXPENSE
        )
        assertEquals(-500.0, result.todayPreview, 0.001)
        assertTrue(result.isDailyOverLimit)
        assertNull(result.overLimitNextDailyBudget)
    }

    @Test
    fun `zero input returns today remaining amount`() {
        val result = TransactionPreviewCalculator.calculate(
            todayRemainingAmount = 1000.0,
            remainingGlobal = 5000.0,
            remainingDays = 5,
            inputAmount = 0.0,
            mode = TransactionMode.EXPENSE
        )
        assertEquals(1000.0, result.todayPreview, 0.001)
        assertFalse(result.isDailyOverLimit)
    }

    @Test
    fun `income never triggers over limit`() {
        val result = TransactionPreviewCalculator.calculate(
            todayRemainingAmount = -200.0,
            remainingGlobal = 0.0,
            remainingDays = 1,
            inputAmount = 100.0,
            mode = TransactionMode.INCOME
        )
        assertEquals(-100.0, result.todayPreview, 0.001)
        assertFalse(result.isDailyOverLimit)
        assertNull(result.overLimitNextDailyBudget)
    }
}
