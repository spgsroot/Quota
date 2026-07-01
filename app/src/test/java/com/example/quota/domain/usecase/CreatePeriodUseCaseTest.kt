package com.example.quota.domain.usecase

import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.repository.PeriodRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatePeriodUseCaseTest {

    private val periodFlow = MutableStateFlow<Period?>(null)
    private val created = mutableListOf<Period>()
    private val closed = mutableListOf<Long>()

    private val repo = object : PeriodRepository {
        override suspend fun createPeriod(period: Period): Long {
            created.add(period)
            return 1
        }
        override suspend fun updatePeriod(period: Period) {}
        override fun getActivePeriod(): Flow<Period?> = periodFlow
        override suspend fun getPeriodById(id: Long): Period? = null
        override suspend fun closePeriod(id: Long) { closed.add(id) }
    }

    private val guard = BudgetMutationGuard()
    private val useCase = CreatePeriodUseCase(repo, guard)

    private val now = System.currentTimeMillis()
    private val tomorrow = now + 86400000

    @Test(expected = IllegalArgumentException::class)
    fun `invalid amount throws`() = runBlocking {
        useCase(0, now, tomorrow)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `end before start throws`() = runBlocking {
        useCase(100, tomorrow, now)
    }

    @Test
    fun `valid period created with rollover mode`() = runBlocking {
        useCase(100, now, tomorrow, RolloverMode.ROLL_TO_NEXT_DAY)
        assertEquals(1, created.size)
        assertEquals(RolloverMode.ROLL_TO_NEXT_DAY, created[0].rolloverMode)
    }

    @Test
    fun `invalid input does not close existing active period`() = runBlocking {
        periodFlow.value = Period(
            id = 42, totalAmount = 500, startDate = 0, endDate = tomorrow,
            isActive = true, rolloverMode = RolloverMode.BURN
        )
        try {
            useCase(0, now, tomorrow)
        } catch (_: IllegalArgumentException) {
            // expected
        }
        assertTrue("Active period should not be closed on invalid input", closed.isEmpty())
        assertTrue("No period should be created on invalid input", created.isEmpty())
    }
}
