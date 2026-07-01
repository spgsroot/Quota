package com.example.quota.data.local.dao

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.quota.data.local.db.QuotaDatabase
import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.DaySettlementMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailySettlementDaoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    private fun withDao(block: suspend (DailySettlementDao) -> Unit) = runTest {
        val database = QuotaDatabase(FakePreferencesDataStore(), json, this)
        database.awaitLoaded()
        block(database.dailySettlementDao)
    }

    @Test
    fun `insert returns generated id`() = withDao { dao ->
        val settlement = DailySettlement(
            id = 0,
            periodId = 1,
            dateEpochDay = 100,
            amount = 500,
            mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS,
            createdAt = 1L
        )
        val id = dao.insert(settlement)
        assertTrue("Generated id should be positive", id > 0)
        assertEquals(id, dao.getByPeriodAndDate(1, 100)?.id)
    }

    @Test
    fun `insert for same period and date overwrites existing`() = withDao { dao ->
        val first = DailySettlement(
            id = 0,
            periodId = 1,
            dateEpochDay = 100,
            amount = 100,
            mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS,
            createdAt = 1L
        )
        val firstId = dao.insert(first)
        val second = DailySettlement(
            id = 0,
            periodId = 1,
            dateEpochDay = 100,
            amount = 200,
            mode = DaySettlementMode.CARRY_TO_NEXT_DAY,
            createdAt = 2L
        )
        val secondId = dao.insert(second)

        val all = dao.getByPeriodId(1).first()
        assertEquals(1, all.size)
        assertEquals(secondId, all[0].id)
        assertEquals(200, all[0].amount)
        assertEquals(DaySettlementMode.CARRY_TO_NEXT_DAY, all[0].mode)
        assertNull(dao.getByPeriodAndDate(1, 100)?.takeIf { it.id == firstId })
    }

    @Test
    fun `update overwrites conflicting settlement for same period and date`() = withDao { dao ->
        val firstId = dao.insert(
            DailySettlement(
                id = 0,
                periodId = 1,
                dateEpochDay = 100,
                amount = 100,
                mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS,
                createdAt = 1L
            )
        )
        val secondId = dao.insert(
            DailySettlement(
                id = 0,
                periodId = 1,
                dateEpochDay = 200,
                amount = 200,
                mode = DaySettlementMode.CARRY_TO_NEXT_DAY,
                createdAt = 2L
            )
        )

        dao.update(
            DailySettlement(
                id = secondId,
                periodId = 1,
                dateEpochDay = 100,
                amount = 250,
                mode = DaySettlementMode.CARRY_TO_NEXT_DAY,
                createdAt = 3L
            )
        )

        val all = dao.getByPeriodId(1).first()
        assertEquals(1, all.size)
        assertEquals(secondId, all[0].id)
        assertEquals(100L, all[0].dateEpochDay)
        assertEquals(250, all[0].amount)
        assertNull(dao.getByPeriodAndDate(1, 200))
        assertEquals(secondId, dao.getByPeriodAndDate(1, 100)?.id)
    }

    @Test
    fun `getByPeriodAndDate returns correct settlement`() = withDao { dao ->
        val settlement = DailySettlement(
            id = 0,
            periodId = 2,
            dateEpochDay = 200,
            amount = 300,
            mode = DaySettlementMode.CARRY_TO_NEXT_DAY,
            createdAt = 3L
        )
        dao.insert(settlement)

        val found = dao.getByPeriodAndDate(2, 200)
        assertEquals(2L, found?.periodId)
        assertEquals(200L, found?.dateEpochDay)
        assertEquals(300, found?.amount)

        assertNull(dao.getByPeriodAndDate(2, 201))
        assertNull(dao.getByPeriodAndDate(3, 200))
    }

    @Test
    fun `getByPeriodId returns settlements sorted by date`() = withDao { dao ->
        dao.insert(DailySettlement(0, 1, 5, 10, DaySettlementMode.DISTRIBUTE_REMAINING_DAYS, 1L))
        dao.insert(DailySettlement(0, 1, 1, 20, DaySettlementMode.CARRY_TO_NEXT_DAY, 2L))
        dao.insert(DailySettlement(0, 1, 10, 30, DaySettlementMode.DISTRIBUTE_REMAINING_DAYS, 3L))

        val list = dao.getByPeriodId(1).first()
        assertEquals(listOf(1L, 5L, 10L), list.map { it.dateEpochDay })
    }

    @Test
    fun `delete removes settlement`() = withDao { dao ->
        val settlement = DailySettlement(
            id = 0,
            periodId = 1,
            dateEpochDay = 100,
            amount = 100,
            mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS,
            createdAt = 1L
        )
        val id = dao.insert(settlement)
        assertEquals(1, dao.getByPeriodId(1).first().size)

        dao.delete(settlement.copy(id = id))
        assertEquals(0, dao.getByPeriodId(1).first().size)
        assertNull(dao.getByPeriodAndDate(1, 100))
    }

    @Test
    fun `json roundtrip preserves fields and stores amount as integer`() {
        val settlement = DailySettlement(
            id = 1,
            periodId = 2,
            dateEpochDay = 100,
            amount = 123,
            mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS,
            createdAt = 456L
        )
        val encoded = json.encodeToString(
            ListSerializer(DailySettlement.serializer()),
            listOf(settlement)
        )
        assertTrue("amount should be encoded as integer", encoded.contains("\"amount\":123"))
        assertTrue("amount should not be encoded as decimal", !encoded.contains("\"amount\":123.0"))

        val decoded = json.decodeFromString(
            ListSerializer(DailySettlement.serializer()),
            encoded
        )
        assertEquals(settlement, decoded.first())
    }

    private class FakePreferencesDataStore : DataStore<Preferences> {
        private val preferences = MutableStateFlow<Preferences>(emptyPreferences())
        override val data: Flow<Preferences> = preferences
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val new = transform(preferences.value)
            preferences.value = new
            return new
        }
    }
}
