package com.example.quota.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Category(
    val id: Int,
    val name: String,
    val icon: String
)

val PREDEFINED_CATEGORIES = listOf(
    Category(1, "Food", "ic_food"),
    Category(2, "Transport", "ic_transport"),
    Category(3, "Shopping", "ic_shopping"),
    Category(4, "Entertainment", "ic_entertainment"),
    Category(5, "Clothing", "ic_clothing"),
    Category(6, "Health", "ic_health"),
    Category(7, "Bills", "ic_bills"),
    Category(8, "Subscriptions", "ic_subscriptions"),
    Category(9, "Other", "ic_other"),
    Category(10, "Goal", "ic_goal")
)

const val INTERNAL_CATEGORY_GOAL = "Goal"
const val INTERNAL_CATEGORY_INCOME = "Income"
const val INTERNAL_CATEGORY_INCOME_TODAY = "IncomeToday"
const val INTERNAL_CATEGORY_INCOME_DISTRIBUTED = "IncomeDistributed"
const val INTERNAL_CATEGORY_BALANCE_ADJUSTMENT = "BalanceAdjustment"

val EXPENSE_CATEGORIES = PREDEFINED_CATEGORIES.filter { it.name != INTERNAL_CATEGORY_GOAL }

fun isDistributedTopUp(transaction: Transaction): Boolean =
    transaction.type == TransactionType.INCOME && transaction.category == INTERNAL_CATEGORY_INCOME_DISTRIBUTED

fun isTodayTopUp(transaction: Transaction): Boolean =
    transaction.type == TransactionType.INCOME && !isDistributedTopUp(transaction)

fun isBalanceAdjustment(transaction: Transaction): Boolean =
    transaction.category == INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
