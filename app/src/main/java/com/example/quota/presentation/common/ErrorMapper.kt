package com.example.quota.presentation.common

import android.content.Context
import com.example.quota.R

fun mapDomainErrorToMessage(context: Context, message: String?): String {
    return when {
        message?.contains("No active period") == true ->
            context.getString(R.string.error_no_active_period)
        message?.contains("expired") == true ->
            context.getString(R.string.error_period_expired)
        message?.contains("exceeds remaining budget") == true ->
            context.getString(R.string.error_insufficient_budget)
        message?.contains("exceeds remaining goal target") == true ->
            context.getString(R.string.error_goal_over_target)
        message?.contains("already fully funded") == true ->
            context.getString(R.string.error_goal_fully_funded)
        message?.contains("account not found", ignoreCase = true) == true ->
            context.getString(R.string.error_account_not_found)
        message?.contains("Source and destination accounts must differ") == true ->
            context.getString(R.string.error_same_account)
        message?.contains("finite and positive") == true || message?.contains("Amount must be positive") == true ->
            context.getString(R.string.error_invalid_amount)
        else -> context.getString(R.string.error_transaction_generic)
    }
}
