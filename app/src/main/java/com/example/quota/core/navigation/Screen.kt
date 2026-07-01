package com.example.quota.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Flag
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String) {
    object Main : Screen("main")
    object Analytics : Screen("analytics")
    object Goals : Screen("goals")
    object Settings : Screen("settings")
    object Onboarding : Screen("onboarding")
}
