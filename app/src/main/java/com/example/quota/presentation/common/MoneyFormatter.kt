package com.example.quota.presentation.common

import java.util.Locale

fun Double.formatMoney(): String {
    return String.format(Locale.getDefault(), "%,.0f", this)
}

fun Double.formatWholeAmount(): String {
    return String.format(Locale.getDefault(), "%,.0f", this)
}
