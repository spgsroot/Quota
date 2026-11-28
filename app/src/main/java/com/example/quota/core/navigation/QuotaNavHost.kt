package com.example.quota.core.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.quota.presentation.accounts.AccountsScreen
import com.example.quota.presentation.accounts.WalletTab
import com.example.quota.presentation.main.MainScreen
import com.example.quota.presentation.analytics.AnalyticsScreen
import com.example.quota.presentation.goals.GoalsScreen
import com.example.quota.presentation.settings.SettingsScreen
import com.example.quota.presentation.onboarding.OnboardingScreen

@Composable
fun QuotaNavHost(
    navController: NavHostController,
    startDestination: String = Screen.Main.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onComplete = {
                    navController.navigate(Screen.Main.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Screen.Main.route) {
            MainScreen(onNavigateToSettings = {
                navController.navigate(Screen.Settings.route)
            })
        }
        composable(Screen.Accounts.route) {
            AccountsScreen(initialTab = WalletTab.ACCOUNTS)
        }
        composable(Screen.Subscriptions.route) {
            AccountsScreen(initialTab = WalletTab.SUBSCRIPTIONS)
        }
        composable(Screen.Analytics.route) {
            AnalyticsScreen()
        }
        composable(Screen.Goals.route) {
            GoalsScreen()
        }
        composable(Screen.Settings.route) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToSubscriptions = {
                    navController.navigate(Screen.Subscriptions.route)
                }
            )
        }
    }
}
