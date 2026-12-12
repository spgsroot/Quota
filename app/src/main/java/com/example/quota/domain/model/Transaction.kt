package com.example.quota.domain.model

import com.example.quota.domain.util.divideMoneyEvenly
import kotlinx.serialization.Serializable

@Serializable
data class Transaction(
    val id: Long,
    val periodId: Long,
    val amount: Money,
    val category: String,
    val note: String?,
    val timestamp: Long,
    val type: TransactionType,
    val accountId: Long? = null,
    // Keep the first category in the original field so old records need no migration.
    val additionalCategories: List<String> = emptyList()
) {
    val categories: List<String> get() = listOf(category) + additionalCategories

    fun categoryShares(): Map<String, Money> {
        val names = categories
        return names.zip(divideMoneyEvenly(amount, names.size)).toMap()
    }
}

fun Iterable<Transaction>.categoryTotals(): Map<String, Long> {
    val totals = mutableMapOf<String, Long>()
    for (transaction in this) {
        for ((name, share) in transaction.categoryShares()) {
            totals[name] = (totals[name] ?: 0L) + share
        }
    }
    return totals
}
