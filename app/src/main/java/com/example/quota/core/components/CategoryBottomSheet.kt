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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.example.quota.domain.util.divideMoneyEvenly
import com.example.quota.domain.util.parseMoneyInput
import com.example.quota.presentation.common.formatWholeAmount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryBottomSheet(
    onDismiss: () -> Unit,
    onCategoriesSelected: (categories: List<Category>, note: String, accountId: Long?, amount: Int) -> Unit,
    categories: List<Category>,
    initialAmount: Int = 0,
    accounts: List<Account> = emptyList(),
    initialAccountId: Long? = null,
    saveError: String? = null,
    isSaving: Boolean = false
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by rememberSaveable(initialAmount) {
        mutableStateOf(if (initialAmount > 0) initialAmount.toString() else "")
    }
    var accountChoice by rememberSaveable { mutableStateOf(initialAccountId) }
    val selectedAccountId = accountChoice?.takeIf { id -> accounts.any { it.id == id } }
        ?: accounts.firstOrNull { it.isDefault }?.id ?: accounts.firstOrNull()?.id
    var selectedIds by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    val selected = selectedIds.mapNotNull { id -> categories.find { it.id == id } }
    var note by rememberSaveable { mutableStateOf("") }

    val parsedAmount = amountText.parseMoneyInput() ?: 0
    val isAccountValid = accounts.isEmpty() || selectedAccountId != null
    val tooSmall = parsedAmount > 0 && parsedAmount < selected.size
    val canSubmit = !isSaving && selected.isNotEmpty() && parsedAmount >= selected.size && isAccountValid
    val shares = if (selected.isNotEmpty() && parsedAmount >= selected.size) {
        selected.zip(divideMoneyEvenly(parsedAmount, selected.size)).toMap()
    } else emptyMap()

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
                    if (input.length <= 9 && input.all { it.isDigit() }) amountText = input
                },
                enabled = !isSaving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineLarge.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                ),
                prefix = {
                    Text(
                        text = "−",
                        color = MaterialTheme.colorScheme.primary,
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
                            onClick = { if (!isSaving) accountChoice = account.id }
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

            Text(
                text = stringResource(if (tooSmall) R.string.split_too_small else R.string.split_hint),
                style = MaterialTheme.typography.bodySmall,
                color = if (tooSmall) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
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
                                selected = category.id in selectedIds,
                                share = shares[category],
                                enabled = !isSaving,
                                onToggle = { checked ->
                                    selectedIds = if (checked) selectedIds + category.id else selectedIds - category.id
                                },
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

            if (saveError != null) {
                Text(
                    text = saveError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
            Button(
                onClick = { onCategoriesSelected(selected, note, selectedAccountId, parsedAmount) },
                enabled = canSubmit,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (parsedAmount > 0) {
                        stringResource(R.string.confirm_expense, parsedAmount.toDouble().formatWholeAmount())
                    } else {
                        stringResource(R.string.save)
                    },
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
    share: Int?,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.primaryContainer else colors.surfaceContainerHigh)
            .border(1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = onToggle)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Outlined.CheckCircle else categoryIcon(category.name),
            contentDescription = null,
            tint = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = categoryNameToStringResource(category.name),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onPrimaryContainer else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        // Reserve the share line so the sheet stays still between consecutive taps.
        Text(
            text = share?.toDouble()?.formatWholeAmount().orEmpty(),
            style = if ((share ?: 0) >= 1_000_000) MaterialTheme.typography.labelSmall
                else MaterialTheme.typography.labelLarge,
            maxLines = 1,
            color = colors.primary
        )
    }
}

fun categoryIcon(name: String): ImageVector = when (name) {
    "Food" -> Icons.Outlined.Restaurant
    "Transport" -> Icons.Outlined.DirectionsBus
    "Shopping" -> Icons.Outlined.ShoppingBag
    "Entertainment" -> Icons.Outlined.Movie
    "Clothing" -> Icons.Outlined.Checkroom
    "Health" -> Icons.Outlined.MedicalServices
    "Bills" -> Icons.AutoMirrored.Outlined.ReceiptLong
    "Subscriptions" -> Icons.Outlined.Subscriptions
    INTERNAL_CATEGORY_GOAL -> Icons.Outlined.Flag
    else -> Icons.Outlined.MoreHoriz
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
