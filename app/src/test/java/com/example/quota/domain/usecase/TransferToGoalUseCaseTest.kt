package com.example.quota.domain.usecase

import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.Goal
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.GoalRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class TransferToGoalUseCaseTest {

    private val period = Period(
        id = 1, totalAmount = 1000, startDate = 0, endDate = Long.MAX_VALUE,
        isActive = true, rolloverMode = RolloverMode.BURN
    )
    private val periodFlow = MutableStateFlow<Period?>(period)
    private val transactionsFlow = MutableStateFlow<List<Transaction>>(emptyList())
    private val regularPaymentsFlow = MutableStateFlow(emptyList<com.example.quota.domain.model.RegularPayment>())
    private val goals = mutableMapOf<Long, Goal>()

    private val goalRepo = object : GoalRepository {
        override suspend fun createGoal(goal: Goal): Long = 0
        override suspend fun updateGoal(goal: Goal) {
            goals[goal.id] = goal
        }
        override suspend fun deleteGoal(id: Long) {}
        override fun getGoals(): Flow<List<Goal>> = MutableStateFlow(goals.values.toList())
        override suspend fun getGoalById(id: Long): Goal? = goals[id]
    }

    private val transactionRepo = object : TransactionRepository {
        val added = mutableListOf<Transaction>()
        override suspend fun addTransaction(transaction: Transaction): Long {
            added.add(transaction)
            return 1
        }
        override suspend fun updateTransaction(transaction: Transaction) {}
        override suspend fun deleteTransaction(id: Long) {}
        override fun getTransactionsByPeriod(periodId: Long): Flow<List<Transaction>> = transactionsFlow
        override suspend fun getSumByType(periodId: Long, type: TransactionType): com.example.quota.domain.model.Money = 0
    }

    private val periodRepo = object : PeriodRepository {
        override suspend fun createPeriod(period: Period): Long = 0
        override suspend fun updatePeriod(period: Period) {}
        override fun getActivePeriod(): Flow<Period?> = periodFlow
        override suspend fun getPeriodById(id: Long): Period? = null
        override suspend fun closePeriod(id: Long) {}
    }

    private val regularPaymentRepo = object : RegularPaymentRepository {
        override suspend fun create(payment: com.example.quota.domain.model.RegularPayment): Long = 0
        override suspend fun update(payment: com.example.quota.domain.model.RegularPayment) {}
        override suspend fun delete(id: Long) {}
        override fun getActive(): Flow<List<com.example.quota.domain.model.RegularPayment>> = regularPaymentsFlow
    }

    private val dailySettlementRepo = object : DailySettlementRepository {
        override suspend fun save(settlement: DailySettlement): Long = 0
        override suspend fun delete(settlement: DailySettlement) {}
        override fun getByPeriodId(periodId: Long): Flow<List<DailySettlement>> = flowOf(emptyList())
        override suspend fun getByPeriodAndDate(periodId: Long, dateEpochDay: Long): DailySettlement? = null
    }

    private val guard = BudgetMutationGuard()
    private val useCase = TransferToGoalUseCase(goalRepo, transactionRepo, periodRepo, regularPaymentRepo, dailySettlementRepo, guard)

    @Test(expected = IllegalStateException::class)
    fun `over target goal transfer throws`() = runBlocking {
        goals[1] = Goal(1, "Car", 500, 490, null, null)
        useCase(1, 20)
    }

    @Test(expected = IllegalStateException::class)
    fun `over budget goal transfer throws`() = runBlocking {
        goals[1] = Goal(1, "Car", 500, 0, null, null)
        transactionsFlow.value = listOf(
            Transaction(1, 1, 1000, "Food", null, 0, TransactionType.EXPENSE)
        )
        useCase(1, 1)
    }

    @Test
    fun `valid goal transfer accepted`() = runBlocking {
        goals[1] = Goal(1, "Car", 500, 0, null, null)
        useCase(1, 100)
        assertEquals(1, transactionRepo.added.size)
        assertEquals(100, goals[1]?.currentAmount ?: 0)
    }

    @Test
    fun `rollback removes transaction when goal update fails`() = runBlocking {
        goals[1] = Goal(1, "Car", 500, 0, null, null)
        val deletedIds = mutableListOf<Long>()
        val failingGoalRepo = object : GoalRepository {
            override suspend fun createGoal(goal: Goal): Long = 0
            override suspend fun updateGoal(goal: Goal) {
                throw RuntimeException("Simulated failure")
            }
            override suspend fun deleteGoal(id: Long) {}
            override fun getGoals(): Flow<List<Goal>> = MutableStateFlow(goals.values.toList())
            override suspend fun getGoalById(id: Long): Goal? = goals[id]
        }
        val trackingTransactionRepo = object : TransactionRepository {
            val added = mutableListOf<Transaction>()
            override suspend fun addTransaction(transaction: Transaction): Long {
                added.add(transaction)
                return 42
            }
            override suspend fun updateTransaction(transaction: Transaction) {}
            override suspend fun deleteTransaction(id: Long) { deletedIds.add(id) }
            override fun getTransactionsByPeriod(periodId: Long): Flow<List<Transaction>> = transactionsFlow
            override suspend fun getSumByType(periodId: Long, type: TransactionType): com.example.quota.domain.model.Money = 0
        }
        val useCase = TransferToGoalUseCase(failingGoalRepo, trackingTransactionRepo, periodRepo, regularPaymentRepo, dailySettlementRepo, guard)
        try {
            useCase(1, 100)
        } catch (_: Exception) {
            // expected
        }
        assertEquals(1, trackingTransactionRepo.added.size)
        assertEquals(listOf(42L), deletedIds)
    }

    @Test
    fun `rollback failure is suppressed and original update failure is rethrown`() = runBlocking {
        goals[1] = Goal(1, "Car", 500, 0, null, null)
        val originalFailure = RuntimeException("Goal update failed")
        val rollbackFailure = RuntimeException("Rollback failed")
        val failingGoalRepo = object : GoalRepository {
            override suspend fun createGoal(goal: Goal): Long = 0
            override suspend fun updateGoal(goal: Goal) {
                throw originalFailure
            }
            override suspend fun deleteGoal(id: Long) {}
            override fun getGoals(): Flow<List<Goal>> = MutableStateFlow(goals.values.toList())
            override suspend fun getGoalById(id: Long): Goal? = goals[id]
        }
        val failingRollbackTransactionRepo = object : TransactionRepository {
            override suspend fun addTransaction(transaction: Transaction): Long = 42
            override suspend fun updateTransaction(transaction: Transaction) {}
            override suspend fun deleteTransaction(id: Long) { throw rollbackFailure }
            override fun getTransactionsByPeriod(periodId: Long): Flow<List<Transaction>> = transactionsFlow
            override suspend fun getSumByType(periodId: Long, type: TransactionType): com.example.quota.domain.model.Money = 0
        }
        val useCase = TransferToGoalUseCase(
            failingGoalRepo,
            failingRollbackTransactionRepo,
            periodRepo,
            regularPaymentRepo,
            dailySettlementRepo,
            guard
        )

        try {
            useCase(1, 100)
        } catch (e: RuntimeException) {
            assertSame(originalFailure, e)
            assertEquals(listOf(rollbackFailure), e.suppressed.toList())
            return@runBlocking
        }

        throw AssertionError("Expected original update failure")
    }
}
