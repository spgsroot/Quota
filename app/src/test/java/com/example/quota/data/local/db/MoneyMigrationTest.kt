package com.example.quota.data.local.db

import com.example.quota.data.local.db.legacy.LegacyGoal
import com.example.quota.data.local.db.legacy.LegacyPeriod
import com.example.quota.data.local.db.legacy.LegacyRegularPayment
import com.example.quota.data.local.db.legacy.LegacyTransaction
import com.example.quota.data.local.db.legacy.toDomain
import com.example.quota.domain.model.Frequency
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.util.toMoney
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyMigrationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    @Test
    fun `legacy period JSON decodes and converts to Money`() {
        val legacyJson = """[{"id":1,"totalAmount":1234.56,"startDate":0,"endDate":86400000,"isActive":true,"rolloverMode":"BURN"}]"""
        val legacy = json.decodeFromString(ListSerializer(LegacyPeriod.serializer()), legacyJson)
        assertEquals(1, legacy.size)
        val domain = legacy.first().toDomain()
        assertEquals(1235, domain.totalAmount)
        assertEquals(RolloverMode.BURN, domain.rolloverMode)
    }

    @Test
    fun `legacy transaction JSON decodes and converts to Money`() {
        val legacyJson = """[{"id":1,"periodId":1,"amount":99.49,"category":"Food","note":null,"timestamp":0,"type":"EXPENSE"}]"""
        val legacy = json.decodeFromString(ListSerializer(LegacyTransaction.serializer()), legacyJson)
        assertEquals(1, legacy.size)
        val domain = legacy.first().toDomain()
        assertEquals(99, domain.amount)
        assertEquals(TransactionType.EXPENSE, domain.type)
    }

    @Test
    fun `legacy regular payment JSON decodes and converts to Money`() {
        val legacyJson = """[{"id":1,"name":"Rent","amount":50.5,"category":"Bills","frequency":"MONTHLY","startDate":0,"isActive":true}]"""
        val legacy = json.decodeFromString(ListSerializer(LegacyRegularPayment.serializer()), legacyJson)
        assertEquals(1, legacy.size)
        val domain = legacy.first().toDomain()
        assertEquals(51, domain.amount)
        assertEquals(Frequency.MONTHLY, domain.frequency)
    }

    @Test
    fun `legacy goal JSON decodes and converts to Money`() {
        val legacyJson = """[{"id":1,"name":"Car","targetAmount":1000.4,"currentAmount":250.5,"deadline":null,"icon":null}]"""
        val legacy = json.decodeFromString(ListSerializer(LegacyGoal.serializer()), legacyJson)
        assertEquals(1, legacy.size)
        val domain = legacy.first().toDomain()
        assertEquals(1000, domain.targetAmount)
        assertEquals(251, domain.currentAmount)
    }

    @Test
    fun `fractional values round via toMoney`() {
        assertEquals(1, 0.5.toMoney())
        assertEquals(0, 0.49.toMoney())
        assertEquals(2, 1.5.toMoney())
    }

    @Test
    fun `already integer JSON decodes correctly`() {
        val legacyJson = """[{"id":1,"totalAmount":500,"startDate":0,"endDate":86400000,"isActive":true,"rolloverMode":"BURN"}]"""
        val legacy = json.decodeFromString(ListSerializer(LegacyPeriod.serializer()), legacyJson)
        assertEquals(500.0, legacy.first().totalAmount, 0.0)
        assertEquals(500, legacy.first().toDomain().totalAmount)
    }

    @Test
    fun `unknown fields in legacy JSON are ignored`() {
        val legacyJson = """[{"id":1,"totalAmount":100,"unknownField":"ignore","startDate":0,"endDate":86400000,"isActive":true,"rolloverMode":"BURN"}]"""
        val legacy = json.decodeFromString(ListSerializer(LegacyPeriod.serializer()), legacyJson)
        assertEquals(1, legacy.size)
        assertEquals(100, legacy.first().toDomain().totalAmount)
    }

    @Test
    fun `domain model encodes money fields as integers`() {
        val period = LegacyPeriod(
            id = 1,
            totalAmount = 1234.0,
            startDate = 0,
            endDate = 86400000,
            isActive = true,
            rolloverMode = RolloverMode.BURN
        ).toDomain()
        val encoded = json.encodeToString(ListSerializer(com.example.quota.domain.model.Period.serializer()), listOf(period))
        assertEquals("""[{"id":1,"totalAmount":1234,"startDate":0,"endDate":86400000,"isActive":true,"rolloverMode":"BURN"}]""", encoded)
    }
}
