package com.example.quota.core.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quota.domain.model.Category
import com.example.quota.domain.model.INTERNAL_CATEGORY_GOAL
import com.example.quota.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryBottomSheet(
    onDismiss: () -> Unit,
    onCategorySelected: (Category, String) -> Unit,
    categories: List<Category>
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.categories),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(categories) { category ->
                    CategoryCard(
                        category = category,
                        onClick = { onCategorySelected(category, note) }
                    )
                }
            }

            TextField(
                value = note,
                onValueChange = { note = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 32.dp)
            )
        }
    }
}

@Composable
private fun CategoryCard(
    category: Category,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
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
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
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
        "Other" -> stringResource(R.string.category_other)
        else -> name
    }
}
