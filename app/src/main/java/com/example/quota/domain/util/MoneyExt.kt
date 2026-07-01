package com.example.quota.domain.util

import com.example.quota.domain.model.Money
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Converts a [Double] to [Money] using the migration rounding rule: half-up rounding
 * to a whole currency unit.
 *
 * Handles positive, negative, zero, and already-whole values.
 */
fun Double.toMoney(): Money {
    return BigDecimal.valueOf(this)
        .setScale(0, RoundingMode.HALF_UP)
        .toInt()
}

/**
 * Formats a [Money] value as a locale-aware string with grouping but no decimal places.
 *
 * Negative values are prefixed with a minus sign.
 */
fun Money.formatMoney(): String {
    return String.format(Locale.getDefault(), "%,d", this)
}

/**
 * Parses a user-entered whole-money string into [Money].
 *
 * Returns `null` for empty input, decimal values, grouping separators, non-numeric
 * characters, or values that do not fit into an [Int].
 */
fun String.parseMoneyInput(): Money? {
    val trimmed = trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.contains('.') || trimmed.contains(',')) return null

    val withoutSign = trimmed.removePrefix("-")
    if (withoutSign.isEmpty()) return null
    if (withoutSign.any { !it.isDigit() }) return null

    return try {
        trimmed.toInt()
    } catch (_: NumberFormatException) {
        null
    }
}

/**
 * Divides [amount] evenly into [days] whole units.
 *
 * The remainder is distributed one unit at a time starting from the first element,
 * so the returned list always sums to [amount].
 *
 * @throws IllegalArgumentException if [days] is not positive.
 */
fun divideMoneyEvenly(amount: Money, days: Int): List<Money> {
    require(days > 0) { "days must be positive" }

    val base = amount / days
    val remainder = kotlin.math.abs(amount % days)
    val sign = if (amount < 0) -1 else 1

    return List(days) { index ->
        if (index < remainder) base + sign else base
    }
}
