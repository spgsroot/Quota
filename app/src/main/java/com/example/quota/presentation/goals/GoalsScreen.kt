package com.example.quota.presentation.goals

import androidx.compose.material3.MaterialTheme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.quota.R
import com.example.quota.presentation.goals.components.AddGoalDialog
import com.example.quota.presentation.goals.components.GoalCard
import com.example.quota.presentation.goals.components.TransferBottomSheet

@Composable
fun GoalsScreen(
    viewModel: GoalsViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is GoalsEffect.ShowToast -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
                is GoalsEffect.NavigateToAddGoal -> {
                    // Handled via dialog in this implementation
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.handleEvent(GoalsEvent.AddGoalClicked) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onBackground
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.add_goal)
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                state.goals.isEmpty() -> {
                    EmptyGoalsState(
                        onCreateClick = { viewModel.handleEvent(GoalsEvent.AddGoalClicked) }
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.goals, key = { it.id }) { goal ->
                            GoalCard(
                                goal = goal,
                                onTransferClick = {
                                    viewModel.handleEvent(GoalsEvent.TransferToGoalClicked(goal.id))
                                },
                                onDeleteClick = {
                                    viewModel.handleEvent(GoalsEvent.DeleteGoal(goal.id))
                                }
                            )
                        }
                    }
                }
            }
        }

        if (state.showAddDialog) {
            AddGoalDialog(
                onDismiss = { viewModel.handleEvent(GoalsEvent.DismissAddDialog) },
                onConfirm = { name, targetAmount, icon ->
                    viewModel.handleEvent(
                        GoalsEvent.CreateGoal(
                            name = name,
                            targetAmount = targetAmount,
                            deadline = null,
                            icon = icon
                        )
                    )
                }
            )
        }

        if (state.showTransferSheet) {
            val selectedGoal = state.goals.find { it.id == state.selectedGoalId }
            selectedGoal?.let { goal ->
                TransferBottomSheet(
                    goal = goal,
                    availableAmount = state.availableAmount,
                    onDismiss = { viewModel.handleEvent(GoalsEvent.DismissTransferSheet) },
                    onConfirm = { amount, accountId ->
                        viewModel.handleEvent(GoalsEvent.ConfirmTransfer(amount, accountId))
                    },
                    accounts = state.accounts,
                    initialAccountId = state.selectedAccountId,
                    isSaving = state.isTransferSaving
                )
            }
        }
    }
}

@Composable
private fun EmptyGoalsState(onCreateClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "🎯",
            fontSize = 48.sp,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        Text(
            text = stringResource(R.string.empty_goals),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 16.sp,
            modifier = Modifier.padding(bottom = 24.dp)
        )
        Button(
            onClick = onCreateClick,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = stringResource(R.string.create_goal),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
