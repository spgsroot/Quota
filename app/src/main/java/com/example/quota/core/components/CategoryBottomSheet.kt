package com.example.quota.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quota.R
import com.example.quota.domain.model.Account
import com.example.quota.domain.model.Category
import com.example.quota.domain.model.INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
import com.example.quota.domain.model.INTERNAL_CATEGORY_GOAL
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_DISTRIBUTED
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_TODAY
import com.example.quota.domain.util.parseMoneyInput
import com.example.quota.presentation.common.formatWholeAmount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryBottomSheet(
    onDismiss: () -> Unit,
    onCategorySelected: (category: Category, note: String, accountId: Long?, amount: Int) -> Unit,
    categories: List<Category>,
    initialAmount: Int = 0,
    accounts: List<Account> = emptyList(),
    initialAccountId: Long? = null,
    isSaving: Boolean = false
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember(initialAmount) {
        mutableStateOf(if (initialAmount > 0) initialAmount.toString() else "")
    }
    var selectedAccountId by remember(initialAccountId, accounts) {
        mutableStateOf(
            initialAccountId?.takeIf { id -> accounts.any { it.id == id } }
                ?: accounts.firstOrNull { it.isDefault }?.id
                ?: accounts.firstOrNull()?.id
        )
    }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var note by remember { mutableStateOf("") }

    val parsedAmount = amountText.parseMoneyInput() ?: 0
    val isAccountValid = accounts.isEmpty() || selectedAccountId != null
    val canSubmit = !isSaving && parsedAmount > 0 && selectedCategory != null && isAccountValid

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // 1. Cost (Стоимость)
            Text(
                text = stringResource(R.string.expense_cost),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextField(
                value = amountText,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() }.take(9)
                    amountText = filtered
                },
                enabled = !isSaving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                ),
                prefix = {
                    Text(
                        text = "-",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            )

            // 2. Source Account (Откуда списание)
            if (accounts.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.expense_from_account),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    items(accounts, key = { it.id }) { account ->
                        val isSelected = account.id == selectedAccountId
                        AccountChip(
                            account = account,
                            selected = isSelected,
                            onClick = { if (!isSaving) selectedAccountId = account.id }
                        )
                    }
                }
            }

            // 3. Category (Категория) - non-lazy 3-column grid avoids nested vertical scrolling & clipping
            Text(
                text = stringResource(R.string.select_category),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                categories.chunked(3).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { category ->
                            CategoryCard(
                                category = category,
                                selected = selectedCategory?.id == category.id,
                                onClick = { if (!isSaving) selectedCategory = category },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Box(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            TextField(
                value = note,
                onValueChange = { note = it },
                enabled = !isSaving,
                placeholder = {
                    Text(
                        text = stringResource(R.string.note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 16.dp)
            )

            Button(
                onClick = {
                    val category = selectedCategory ?: return@Button
                    if (parsedAmount > 0 && !isSaving) {
                        onCategorySelected(category, note, selectedAccountId, parsedAmount)
                    }
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    disabledContainerColor = MaterialTheme.colorScheme.outline
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (parsedAmount > 0) {
                        stringResource(R.string.confirm_expense, parsedAmount.toDouble().formatWholeAmount())
                    } else {
                        stringResource(R.string.save)
                    },
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun AccountChip(
    account: Account,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.background
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = account.icon, fontSize = 18.sp)
            Column {
                Text(
                    text = account.name,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = account.balance.toDouble().formatWholeAmount(),
                    color = if (account.balance < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: Category,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    } else {
        Color.Transparent
    }
    val borderModifier = if (selected) {
        Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .then(borderModifier)
            .clickable { onClick() }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = categoryNameToEmoji(category.name),
            fontSize = 28.sp,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = categoryNameToStringResource(category.name),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun categoryNameToEmoji(name: String): String {
    return when (name) {
        "Food" -> "🍔"
        "Transport" -> "🚌"
        "Shopping" -> "🛍"
        "Entertainment" -> "🎬"
        "Clothing" -> "👕"
        "Health" -> "🏥"
        "Bills" -> "📚"
        "Subscriptions" -> "📰"
        INTERNAL_CATEGORY_GOAL -> "🎯"
        INTERNAL_CATEGORY_BALANCE_ADJUSTMENT -> "⚖️"
        INTERNAL_CATEGORY_INCOME,
        INTERNAL_CATEGORY_INCOME_TODAY -> "💰"
        INTERNAL_CATEGORY_INCOME_DISTRIBUTED -> "📅"
        "Other" -> "🔧"
        else -> "📁"
    }
}

@Composable
fun categoryNameToStringResource(name: String): String {
    return when (name) {
        "Food" -> stringResource(R.string.category_food)
        "Transport" -> stringResource(R.string.category_transport)
        "Shopping" -> stringResource(R.string.category_shopping)
        "Entertainment" -> stringResource(R.string.category_entertainment)
        "Clothing" -> stringResource(R.string.category_clothing)
        "Health" -> stringResource(R.string.category_health)
        "Bills" -> stringResource(R.string.category_bills)
        "Subscriptions" -> stringResource(R.string.category_subscriptions)
        INTERNAL_CATEGORY_GOAL -> stringResource(R.string.goal)
        INTERNAL_CATEGORY_BALANCE_ADJUSTMENT -> stringResource(R.string.balance_adjustment)
        INTERNAL_CATEGORY_INCOME,
        INTERNAL_CATEGORY_INCOME_TODAY -> stringResource(R.string.top_up_today)
        INTERNAL_CATEGORY_INCOME_DISTRIBUTED -> stringResource(R.string.top_up_distributed)
        "Other" -> stringResource(R.string.category_other)
        else -> name
    }
}
