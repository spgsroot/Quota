package com.example.quota.domain.util

import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.DaySettlementMode
import com.example.quota.domain.model.Frequency
import com.example.quota.domain.model.INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_DISTRIBUTED
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_TODAY
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class BudgetCalculatorTest {

    private val today = LocalDate.of(2024, 6, 15)
    private val todayMillis = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val tomorrowMillis = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val yesterdayMillis = today.minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun `same day period has 1 remaining day and is not expired`() {
        val period = makePeriod(endDate = todayMillis)
        val snapshot = BudgetCalculator.calculateSnapshot(period, emptyList(), emptyList(), emptyList(), today)
        assertEquals(1, snapshot.remainingDays)
        assertFalse(snapshot.isExpired)
    }

    @Test
    fun `expired period has 0 remaining days and is expired`() {
        val period = makePeriod(endDate = yesterdayMillis)
        val snapshot = BudgetCalculator.calculateSnapshot(period, emptyList(), emptyList(), emptyList(), today)
        assertEquals(0, snapshot.remainingDays)
        assertTrue(snapshot.isExpired)
    }

    @Test
    fun `expenses reduce remaining amount`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 200, type = TransactionType.EXPENSE)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(800, snapshot.remainingAmount)
        assertEquals(200, snapshot.expenses)
    }

    @Test
    fun `incomes increase remaining amount`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 100, type = TransactionType.INCOME)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(1100, snapshot.remainingAmount)
        assertEquals(100, snapshot.incomes)
    }

    @Test
    fun `goal transfers reduce remaining amount`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 150, type = TransactionType.GOAL_TRANSFER)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(850, snapshot.remainingAmount)
        assertEquals(150, snapshot.goalTransfers)
    }

    @Test
    fun `regular payments deducted once`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val regularPayments = listOf(
            makeRegularPayment(amount = 50)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, emptyList(), regularPayments, emptyList(), today)
        assertEquals(50, snapshot.regularPaymentDeduction)
        assertEquals(950, snapshot.remainingAmount)
    }

    @Test
    fun `over budget negative remaining`() {
        val period = makePeriod(totalAmount = 100, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 200, type = TransactionType.EXPENSE)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(-100, snapshot.remainingAmount)
    }

    @Test
    fun `zero remaining days daily limit returns remaining amount`() {
        val limit = BudgetCalculator.calculateDailyLimit(50, 0)
        assertEquals(50, limit)
    }

    @Test
    fun `daily limit divided correctly`() {
        val limit = BudgetCalculator.calculateDailyLimit(100, 5)
        assertEquals(20, limit)
    }

    @Test
    fun `today expense reduces remaining and todayRemaining but not dailyLimit`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 200, type = TransactionType.EXPENSE, timestamp = todayMillis)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(800, snapshot.remainingAmount)
        assertEquals(500, snapshot.dailyLimit)
        assertEquals(300, snapshot.todayRemainingAmount)
    }

    @Test
    fun `today income increases remaining and todayRemaining but not dailyLimit`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 100, type = TransactionType.INCOME, timestamp = todayMillis)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(1100, snapshot.remainingAmount)
        assertEquals(500, snapshot.dailyLimit)
        assertEquals(600, snapshot.todayRemainingAmount)
    }

    @Test
    fun `today goal transfer reduces remaining and todayRemaining but not dailyLimit`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 150, type = TransactionType.GOAL_TRANSFER, timestamp = todayMillis)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(850, snapshot.remainingAmount)
        assertEquals(500, snapshot.dailyLimit)
        assertEquals(350, snapshot.todayRemainingAmount)
    }

    @Test
    fun `prior day expense affects current dailyLimit`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 200, type = TransactionType.EXPENSE, timestamp = yesterdayMillis)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(800, snapshot.remainingAmount)
        assertEquals(400, snapshot.dailyLimit)
        assertEquals(400, snapshot.todayRemainingAmount)
    }

    @Test
    fun `prior day income affects current dailyLimit`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 100, type = TransactionType.INCOME, timestamp = yesterdayMillis)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(1100, snapshot.remainingAmount)
        assertEquals(550, snapshot.dailyLimit)
        assertEquals(550, snapshot.todayRemainingAmount)
    }

    @Test
    fun `regular payments remain deducted and shape dailyLimit baseline`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val regularPayments = listOf(makeRegularPayment(amount = 50))
        val snapshot = BudgetCalculator.calculateSnapshot(period, emptyList(), regularPayments, emptyList(), today)
        assertEquals(950, snapshot.remainingAmount)
        assertEquals(475, snapshot.dailyLimit)
        assertEquals(475, snapshot.todayRemainingAmount)
    }

    @Test
    fun `today top-up category increases todayRemaining only, not dailyLimit`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(
                amount = 200,
                type = TransactionType.INCOME,
                timestamp = todayMillis,
                category = INTERNAL_CATEGORY_INCOME_TODAY
            )
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(1200, snapshot.remainingAmount)
        assertEquals(500, snapshot.dailyLimit)
        assertEquals(700, snapshot.todayRemainingAmount)
        assertEquals(200, snapshot.incomes)
    }

    @Test
    fun `distributed top-up category increases dailyLimit by share and does not double-add to today`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(
                amount = 200,
                type = TransactionType.INCOME,
                timestamp = todayMillis,
                category = INTERNAL_CATEGORY_INCOME_DISTRIBUTED
            )
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(1200, snapshot.remainingAmount)
        assertEquals(600, snapshot.dailyLimit)
        assertEquals(600, snapshot.todayRemainingAmount)
        assertEquals(200, snapshot.incomes)
    }

    @Test
    fun `legacy internal income category remains today-style`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(
                amount = 200,
                type = TransactionType.INCOME,
                timestamp = todayMillis,
                category = INTERNAL_CATEGORY_INCOME
            )
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(1200, snapshot.remainingAmount)
        assertEquals(500, snapshot.dailyLimit)
        assertEquals(700, snapshot.todayRemainingAmount)
    }

    @Test
    fun `today expense keeps dailyLimit static and reduces todayRemaining`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 200, type = TransactionType.EXPENSE, timestamp = todayMillis)
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(800, snapshot.remainingAmount)
        assertEquals(500, snapshot.dailyLimit)
        assertEquals(300, snapshot.todayRemainingAmount)
    }

    @Test
    fun `today balance correction expense keeps dailyLimit static and reduces todayRemaining`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(
                amount = 200,
                type = TransactionType.EXPENSE,
                timestamp = todayMillis,
                category = INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
            )
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(800, snapshot.remainingAmount)
        assertEquals(500, snapshot.dailyLimit)
        assertEquals(300, snapshot.todayRemainingAmount)
    }

    @Test
    fun `today balance correction income behaves as today-style top-up`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(
                amount = 200,
                type = TransactionType.INCOME,
                timestamp = todayMillis,
                category = INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
            )
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(1200, snapshot.remainingAmount)
        assertEquals(500, snapshot.dailyLimit)
        assertEquals(700, snapshot.todayRemainingAmount)
    }

    @Test
    fun `prior day balance correction income affects dailyLimit baseline`() {
        val period = makePeriod(totalAmount = 1000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(
                amount = 200,
                type = TransactionType.INCOME,
                timestamp = yesterdayMillis,
                category = INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
            )
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), emptyList(), today)
        assertEquals(1200, snapshot.remainingAmount)
        assertEquals(600, snapshot.dailyLimit)
        assertEquals(600, snapshot.todayRemainingAmount)
    }

    @Test
    fun `DISTRIBUTE_REMAINING_DAYS settlement matches default no settlement behavior`() {
        val period = makeFiveDayPeriod()
        val settlements = listOf(
            makeDailySettlement(
                dateEpochDay = date(0).toEpochDay(),
                amount = 200,
                mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS
            )
        )
        val withSettlement = BudgetCalculator.calculateSnapshot(period, emptyList(), emptyList(), settlements, date(1))
        val withoutSettlement = BudgetCalculator.calculateSnapshot(period, emptyList(), emptyList(), emptyList(), date(1))
        assertEquals(withoutSettlement.dailyLimit, withSettlement.dailyLimit)
        assertEquals(withoutSettlement.todayRemainingAmount, withSettlement.todayRemainingAmount)
        assertEquals(withoutSettlement.remainingAmount, withSettlement.remainingAmount)
    }

    @Test
    fun `CARRY_TO_NEXT_DAY increases only next day todayRemainingAmount`() {
        val period = makeFiveDayPeriod()
        val carrySettlements = listOf(
            makeDailySettlement(
                dateEpochDay = date(0).toEpochDay(),
                amount = 200,
                mode = DaySettlementMode.CARRY_TO_NEXT_DAY
            )
        )
        val carrySnapshot = BudgetCalculator.calculateSnapshot(period, emptyList(), emptyList(), carrySettlements, date(1))
        val noSettlementSnapshot = BudgetCalculator.calculateSnapshot(period, emptyList(), emptyList(), emptyList(), date(1))

        assertEquals(200, carrySnapshot.dailyLimit)
        assertEquals(400, carrySnapshot.todayRemainingAmount)
        assertTrue(carrySnapshot.todayRemainingAmount > noSettlementSnapshot.todayRemainingAmount)
    }

    @Test
    fun `chain two CARRY_TO_NEXT_DAY settlements`() {
        val period = makeFiveDayPeriod()
        val settlements = listOf(
            makeDailySettlement(
                dateEpochDay = date(0).toEpochDay(),
                amount = 200,
                mode = DaySettlementMode.CARRY_TO_NEXT_DAY
            ),
            makeDailySettlement(
                dateEpochDay = date(1).toEpochDay(),
                amount = 400,
                mode = DaySettlementMode.CARRY_TO_NEXT_DAY
            )
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, emptyList(), emptyList(), settlements, date(2))
        assertEquals(200, snapshot.dailyLimit)
        assertEquals(600, snapshot.todayRemainingAmount)
    }

    @Test
    fun `DISTRIBUTE_REMAINING_DAYS with closed day top-up spreads leftover`() {
        val period = makeFiveDayPeriod()
        val transactions = listOf(
            makeTransaction(
                amount = 100,
                type = TransactionType.INCOME,
                timestamp = dateMillis(1),
                category = INTERNAL_CATEGORY_INCOME_TODAY
            )
        )
        val settlements = listOf(
            makeDailySettlement(
                dateEpochDay = date(1).toEpochDay(),
                amount = 350,
                mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS
            )
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), settlements, date(2))
        assertEquals(366, snapshot.dailyLimit)
        assertEquals(366, snapshot.todayRemainingAmount)
    }

    @Test
    fun `negative leftover on closed day does not break future days`() {
        val period = makeFiveDayPeriod()
        val transactions = listOf(
            makeTransaction(
                amount = 500,
                type = TransactionType.EXPENSE,
                timestamp = dateMillis(0)
            )
        )
        val settlements = listOf(
            makeDailySettlement(
                dateEpochDay = date(0).toEpochDay(),
                amount = -300,
                mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS
            )
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, emptyList(), settlements, date(2))
        assertEquals(166, snapshot.dailyLimit)
        assertEquals(166, snapshot.todayRemainingAmount)
        assertTrue(snapshot.dailyLimit > 0)
    }

    @Test
    fun `settlement for today is ignored`() {
        val period = makeFiveDayPeriod()
        val settlements = listOf(
            makeDailySettlement(
                dateEpochDay = date(0).toEpochDay(),
                amount = 200,
                mode = DaySettlementMode.CARRY_TO_NEXT_DAY
            )
        )
        val snapshot = BudgetCalculator.calculateSnapshot(period, emptyList(), emptyList(), settlements, date(0))
        val noSettlementSnapshot = BudgetCalculator.calculateSnapshot(period, emptyList(), emptyList(), emptyList(), date(0))
        assertEquals(noSettlementSnapshot.dailyLimit, snapshot.dailyLimit)
        assertEquals(noSettlementSnapshot.todayRemainingAmount, snapshot.todayRemainingAmount)
    }

    @Test
    fun `savings account transactions and subscriptions do not affect main budget snapshot`() {
        val period = makePeriod(totalAmount = 10_000, endDate = tomorrowMillis)
        val transactions = listOf(
            makeTransaction(amount = 1_000, type = TransactionType.EXPENSE, timestamp = todayMillis).copy(accountId = 1L),
            makeTransaction(amount = 4_500, type = TransactionType.EXPENSE, timestamp = todayMillis).copy(accountId = 2L),
            makeTransaction(amount = 3_000, type = TransactionType.INCOME, timestamp = todayMillis, category = INTERNAL_CATEGORY_INCOME_TODAY).copy(accountId = 2L),
            makeTransaction(amount = 2_000, type = TransactionType.GOAL_TRANSFER, timestamp = todayMillis).copy(accountId = 2L)
        )
        val regularPayments = listOf(
            makeRegularPayment(amount = 500).copy(id = 1L, accountId = 1L),
            makeRegularPayment(amount = 1_500).copy(id = 2L, accountId = 2L)
        )

        val snapshot = BudgetCalculator.calculateSnapshot(
            period = period,
            transactions = transactions,
            regularPayments = regularPayments,
            settlements = emptyList(),
            currentDate = today,
            defaultAccountId = 1L
        )

        // Only default account (id=1L) expense (1000) and subscription (500) count against 10_000 main budget
        assertEquals(1_000, snapshot.expenses)
        assertEquals(0, snapshot.incomes)
        assertEquals(0, snapshot.goalTransfers)
        assertEquals(500, snapshot.regularPaymentDeduction)
        assertEquals(8_500, snapshot.remainingAmount)
    }

    private fun makePeriod(
        totalAmount: Money = 0,
        startDate: Long = todayMillis,
        endDate: Long = todayMillis
    ) = Period(
        id = 1,
        totalAmount = totalAmount,
        startDate = startDate,
        endDate = endDate,
        isActive = true,
        rolloverMode = RolloverMode.BURN
    )

    private fun makeFiveDayPeriod(totalAmount: Money = 1000) =
        makePeriod(totalAmount = totalAmount, startDate = dateMillis(0), endDate = dateMillis(4))

    private fun makeTransaction(
        amount: Money,
        type: TransactionType,
        timestamp: Long = todayMillis,
        category: String = "Test"
    ) = Transaction(
        id = 1,
        periodId = 1,
        amount = amount,
        category = category,
        note = null,
        timestamp = timestamp,
        type = type
    )

    private fun makeRegularPayment(amount: Money) = RegularPayment(
        id = 1,
        name = "Test",
        amount = amount,
        category = "Test",
        frequency = Frequency.MONTHLY,
        startDate = System.currentTimeMillis(),
        isActive = true
    )

    private fun makeDailySettlement(
        dateEpochDay: Long,
        amount: Money,
        mode: DaySettlementMode
    ) = DailySettlement(
        id = 1,
        periodId = 1,
        dateEpochDay = dateEpochDay,
        amount = amount,
        mode = mode,
        createdAt = System.currentTimeMillis()
    )

    private fun date(offset: Int) = today.plusDays(offset.toLong())

    private fun dateMillis(offset: Int) = date(offset).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
