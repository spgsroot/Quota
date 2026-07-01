package com.example.quota.data.local.db.legacy

import com.example.quota.domain.model.Frequency
import com.example.quota.domain.model.Goal
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.util.toMoney
import kotlinx.serialization.Serializable

@Serializable
data class LegacyPeriod(
    val id: Long,
    val totalAmount: Double,
    val startDate: Long,
    val endDate: Long,
    val isActive: Boolean,
    val rolloverMode: RolloverMode
)

@Serializable
data class LegacyTransaction(
    val id: Long,
    val periodId: Long,
    val amount: Double,
    val category: String,
    val note: String?,
    val timestamp: Long,
    val type: TransactionType
)

@Serializable
data class LegacyRegularPayment(
    val id: Long,
    val name: String,
    val amount: Double,
    val category: String,
    val frequency: Frequency,
    val startDate: Long,
    val isActive: Boolean
)

@Serializable
data class LegacyGoal(
    val id: Long,
    val name: String,
    val targetAmount: Double,
    val currentAmount: Double,
    val deadline: Long?,
    val icon: String?
)

fun LegacyPeriod.toDomain(): Period = Period(
    id = id,
    totalAmount = totalAmount.toMoney(),
    startDate = startDate,
    endDate = endDate,
    isActive = isActive,
    rolloverMode = rolloverMode
)

fun LegacyTransaction.toDomain(): Transaction = Transaction(
    id = id,
    periodId = periodId,
    amount = amount.toMoney(),
    category = category,
    note = note,
    timestamp = timestamp,
    type = type
)

fun LegacyRegularPayment.toDomain(): RegularPayment = RegularPayment(
    id = id,
    name = name,
    amount = amount.toMoney(),
    category = category,
    frequency = frequency,
    startDate = startDate,
    isActive = isActive
)

fun LegacyGoal.toDomain(): Goal = Goal(
    id = id,
    name = name,
    targetAmount = targetAmount.toMoney(),
    currentAmount = currentAmount.toMoney(),
    deadline = deadline,
    icon = icon
)
