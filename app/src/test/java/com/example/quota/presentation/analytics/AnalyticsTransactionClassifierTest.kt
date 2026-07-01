package com.example.quota.presentation.analytics

import com.example.quota.domain.model.INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
import com.example.quota.domain.model.INTERNAL_CATEGORY_GOAL
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_DISTRIBUTED
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_TODAY
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class AnalyticsTransactionClassifierTest {

    private fun makeTransaction(
        type: TransactionType,
        category: String = "Food"
    ) = Transaction(
        id = 1,
        periodId = 1,
        amount = 100,
        category = category,
        note = null,
        timestamp = 0,
        type = type
    )

    @Test
    fun `balance adjustment income is classified before top-up`() {
        val transaction = makeTransaction(
            type = TransactionType.INCOME,
            category = INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
        )
        assertEquals(AnalyticsTransactionKind.BALANCE_CORRECTION, classifyForAnalytics(transaction))
    }

    @Test
    fun `balance adjustment expense is classified before top-up`() {
        val transaction = makeTransaction(
            type = TransactionType.EXPENSE,
            category = INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
        )
        assertEquals(AnalyticsTransactionKind.BALANCE_CORRECTION, classifyForAnalytics(transaction))
    }

    @Test
    fun `distributed top-up is classified distinctly`() {
        val transaction = makeTransaction(
            type = TransactionType.INCOME,
            category = INTERNAL_CATEGORY_INCOME_DISTRIBUTED
        )
        assertEquals(AnalyticsTransactionKind.DISTRIBUTED_TOP_UP, classifyForAnalytics(transaction))
    }

    @Test
    fun `today top-up category is classified as today top-up`() {
        val transaction = makeTransaction(
            type = TransactionType.INCOME,
            category = INTERNAL_CATEGORY_INCOME_TODAY
        )
        assertEquals(AnalyticsTransactionKind.TODAY_TOP_UP, classifyForAnalytics(transaction))
    }

    @Test
    fun `legacy internal income is classified as today top-up`() {
        val transaction = makeTransaction(
            type = TransactionType.INCOME,
            category = INTERNAL_CATEGORY_INCOME
        )
        assertEquals(AnalyticsTransactionKind.TODAY_TOP_UP, classifyForAnalytics(transaction))
    }

    @Test
    fun `ordinary income is classified as today top-up`() {
        val transaction = makeTransaction(
            type = TransactionType.INCOME,
            category = "Salary"
        )
        assertEquals(AnalyticsTransactionKind.TODAY_TOP_UP, classifyForAnalytics(transaction))
    }

    @Test
    fun `expense is classified as expense`() {
        val transaction = makeTransaction(
            type = TransactionType.EXPENSE,
            category = "Food"
        )
        assertEquals(AnalyticsTransactionKind.EXPENSE, classifyForAnalytics(transaction))
    }

    @Test
    fun `goal transfer is classified as goal transfer`() {
        val transaction = makeTransaction(
            type = TransactionType.GOAL_TRANSFER,
            category = INTERNAL_CATEGORY_GOAL
        )
        assertEquals(AnalyticsTransactionKind.GOAL_TRANSFER, classifyForAnalytics(transaction))
    }
}
