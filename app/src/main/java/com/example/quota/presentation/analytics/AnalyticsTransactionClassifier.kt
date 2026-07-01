package com.example.quota.presentation.analytics

import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.model.isBalanceAdjustment
import com.example.quota.domain.model.isDistributedTopUp

enum class AnalyticsTransactionKind {
    BALANCE_CORRECTION,
    DISTRIBUTED_TOP_UP,
    TODAY_TOP_UP,
    GOAL_TRANSFER,
    EXPENSE,
    OTHER
}

fun classifyForAnalytics(transaction: Transaction): AnalyticsTransactionKind = when {
    isBalanceAdjustment(transaction) -> AnalyticsTransactionKind.BALANCE_CORRECTION
    isDistributedTopUp(transaction) -> AnalyticsTransactionKind.DISTRIBUTED_TOP_UP
    transaction.type == TransactionType.INCOME -> AnalyticsTransactionKind.TODAY_TOP_UP
    transaction.type == TransactionType.GOAL_TRANSFER -> AnalyticsTransactionKind.GOAL_TRANSFER
    transaction.type == TransactionType.EXPENSE -> AnalyticsTransactionKind.EXPENSE
    else -> AnalyticsTransactionKind.OTHER
}
