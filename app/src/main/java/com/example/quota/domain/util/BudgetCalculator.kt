package com.example.quota.domain.util

import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.DaySettlementMode
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.PendingSettlement
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.model.isDistributedTopUp
import com.example.quota.domain.model.isTodayTopUp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object BudgetCalculator {

    fun calculateSnapshot(
        period: Period,
        transactions: List<Transaction>,
        regularPayments: List<RegularPayment>,
        settlements: List<DailySettlement> = emptyList(),
        currentDate: LocalDate = LocalDate.now(),
        defaultAccountId: Long? = null
    ): BudgetSnapshot {
        val scopedTransactions = if (defaultAccountId != null) {
            transactions.filter { it.accountId == null || it.accountId == defaultAccountId }
        } else {
            transactions
        }
        val scopedRegularPayments = if (defaultAccountId != null) {
            regularPayments.filter { it.accountId == null || it.accountId == defaultAccountId }
        } else {
            regularPayments
        }

        val expensesTotal = sumMoney(scopedTransactions.filter { it.type == TransactionType.EXPENSE }.map { it.amount })
        val incomesTotal = sumMoney(scopedTransactions.filter { it.type == TransactionType.INCOME }.map { it.amount })
        val goalTransfersTotal = sumMoney(scopedTransactions.filter { it.type == TransactionType.GOAL_TRANSFER }.map { it.amount })
        val regularPaymentDeduction = sumMoney(scopedRegularPayments.filter { it.isActive }.map { it.amount })
        val distributedIncomes = sumMoney(scopedTransactions.filter { isDistributedTopUp(it) }.map { it.amount })

        var pool = period.totalAmount.toLong() - regularPaymentDeduction + distributedIncomes
        var carryIn = 0L

        val periodStart = millisToLocalDate(period.startDate)
        val periodEnd = millisToLocalDate(period.endDate)

        // Apply flows that happened before the period start to the pool, matching current behavior
        scopedTransactions
            .filter { millisToLocalDate(it.timestamp).isBefore(periodStart) }
            .forEach { transaction ->
                when (transaction.type) {
                    TransactionType.EXPENSE -> pool -= transaction.amount
                    TransactionType.INCOME -> if (!isDistributedTopUp(transaction)) pool += transaction.amount
                    TransactionType.GOAL_TRANSFER -> pool -= transaction.amount
                }
            }

        val settlementMap = settlements.associateBy { it.dateEpochDay }
        val lastDay = if (currentDate.isAfter(periodEnd)) periodEnd else currentDate

        var dailyLimit = 0L
        var todayRemaining = 0L

        var date = periodStart
        while (!date.isAfter(lastDay)) {
            val remainingDaysInclusive = ChronoUnit.DAYS.between(date, periodEnd).toInt() + 1
            val baseLimit = if (remainingDaysInclusive <= 0) pool else pool / remainingDaysInclusive

            val dayTransactions = scopedTransactions.filter { millisToLocalDate(it.timestamp) == date }
            val todayTopUps = sumMoney(dayTransactions.filter { isTodayTopUp(it) }.map { it.amount })
            val dayExpenses = sumMoney(dayTransactions.filter { it.type == TransactionType.EXPENSE }.map { it.amount })
            val dayGoalTransfers = sumMoney(dayTransactions.filter { it.type == TransactionType.GOAL_TRANSFER }.map { it.amount })

            val envelope = baseLimit + carryIn + todayTopUps
            val leftover = envelope - dayExpenses - dayGoalTransfers

            if (date == currentDate) {
                dailyLimit = baseLimit
                todayRemaining = leftover
            } else {
                val settlement = settlementMap[date.toEpochDay()]
                if (settlement?.mode == DaySettlementMode.CARRY_TO_NEXT_DAY) {
                    pool = pool - baseLimit
                    carryIn = leftover
                } else {
                    // DISTRIBUTE_REMAINING_DAYS or no settlement -> preserve current behavior
                    pool = pool - baseLimit + leftover
                    carryIn = 0
                }
            }

            date = date.plusDays(1)
        }

        val remainingAmount: Long
        if (currentDate.isAfter(periodEnd)) {
            remainingAmount = pool + carryIn
            dailyLimit = remainingAmount
            todayRemaining = remainingAmount
        } else {
            remainingAmount = pool - dailyLimit + todayRemaining
        }

        val remainingDays = calculateRemainingDays(period.endDate, currentDate)
        val isExpired = isExpired(period.endDate, currentDate)

        return BudgetSnapshot(
            periodId = period.id,
            periodTotalAmount = period.totalAmount,
            expenses = expensesTotal.toInt(),
            incomes = incomesTotal.toInt(),
            goalTransfers = goalTransfersTotal.toInt(),
            regularPaymentDeduction = regularPaymentDeduction.toInt(),
            remainingAmount = remainingAmount.toInt(),
            remainingDays = remainingDays,
            dailyLimit = dailyLimit.toInt(),
            todayRemainingAmount = todayRemaining.toInt(),
            isExpired = isExpired
        )
    }

    fun calculateDailyLimit(remainingAmount: Money, remainingDays: Int): Money {
        return if (remainingDays <= 0) {
            remainingAmount
        } else {
            (remainingAmount.toLong() / remainingDays).toInt()
        }
    }

    fun calculateOverLimitCompensation(overLimit: Money, remainingDays: Int): Money {
        return if (remainingDays <= 0) {
            overLimit
        } else {
            (overLimit.toLong() / remainingDays).toInt()
        }
    }

    fun calculateRemainingDays(endDateMillis: Long, currentDate: LocalDate = LocalDate.now()): Int {
        val endDate = millisToLocalDate(endDateMillis)
        val days = ChronoUnit.DAYS.between(currentDate, endDate).toInt() + 1
        return days.coerceAtLeast(0)
    }

    fun isExpired(endDateMillis: Long, currentDate: LocalDate = LocalDate.now()): Boolean {
        return millisToLocalDate(endDateMillis).isBefore(currentDate)
    }

    fun millisToLocalDate(millis: Long): LocalDate {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    }

    fun findPendingSettlement(
        period: Period,
        transactions: List<Transaction>,
        regularPayments: List<RegularPayment>,
        settlements: List<DailySettlement>,
        currentDate: LocalDate = LocalDate.now(),
        defaultAccountId: Long? = null
    ): PendingSettlement? {
        val periodStart = millisToLocalDate(period.startDate)
        val periodEnd = millisToLocalDate(period.endDate)

        if (currentDate.isBefore(periodStart) || currentDate.isAfter(periodEnd)) {
            return null
        }

        val settlementMap = settlements.associateBy { it.dateEpochDay }

        var date = periodStart
        while (date.isBefore(currentDate)) {
            val snapshot = calculateSnapshot(
                period = period,
                transactions = transactions,
                regularPayments = regularPayments,
                settlements = settlements,
                currentDate = date,
                defaultAccountId = defaultAccountId
            )
            val leftover = snapshot.todayRemainingAmount.toLong()
            if (leftover > 0L && settlementMap[date.toEpochDay()] == null) {
                return PendingSettlement(
                    periodId = period.id,
                    dateEpochDay = date.toEpochDay(),
                    amount = leftover.toInt()
                )
            }
            date = date.plusDays(1)
        }

        return null
    }

    fun calculateLeftoverForDay(
        period: Period,
        transactions: List<Transaction>,
        regularPayments: List<RegularPayment>,
        settlements: List<DailySettlement>,
        dateEpochDay: Long,
        defaultAccountId: Long? = null
    ): Money {
        val date = LocalDate.ofEpochDay(dateEpochDay)
        val snapshot = calculateSnapshot(
            period = period,
            transactions = transactions,
            regularPayments = regularPayments,
            settlements = settlements,
            currentDate = date,
            defaultAccountId = defaultAccountId
        )
        return snapshot.todayRemainingAmount
    }

    private fun sumMoney(amounts: List<Money>): Long = amounts.sumOf { it.toLong() }
}
