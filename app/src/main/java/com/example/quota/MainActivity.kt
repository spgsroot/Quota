package com.example.quota

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.quota.core.navigation.BottomNavBar
import com.example.quota.core.navigation.QuotaNavHost
import com.example.quota.core.navigation.Screen
import com.example.quota.core.navigation.StartupDestinationResolver
import com.example.quota.core.theme.QuotaTheme
import com.example.quota.di.AppContainer
import kotlinx.coroutines.flow.first

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AppContainer.init(applicationContext)
        setContent {
            val themeFlow = remember { AppContainer.userPreferencesDataStore.getTheme() }
            val theme by themeFlow.collectAsState(initial = "system")
            val darkTheme = when (theme) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }

            QuotaTheme(darkTheme = darkTheme) {
                val navController = rememberNavController()
                var startupResolved by remember { mutableStateOf(false) }
                var startDestination by remember { mutableStateOf(Screen.Main.route) }

                LaunchedEffect(Unit) {
                    val onboardingCompleted = AppContainer.userPreferencesDataStore.getOnboardingCompleted().first()
                    val activePeriod = AppContainer.getActivePeriodUseCase().first()
                    if (activePeriod != null) {
                        runCatching {
                            val snapshot = AppContainer.getBudgetSnapshotUseCase().first()
                            AppContainer.ensureDefaultAccountUseCase(
                                defaultName = getString(R.string.default_account_name),
                                initialBalance = snapshot?.remainingAmount ?: activePeriod.totalAmount
                            )
                        }
                    }
                    val resolution = StartupDestinationResolver.resolve(
                        onboardingCompleted = onboardingCompleted,
                        hasActivePeriod = activePeriod != null
                    )
                    startDestination = resolution.destination
                    startupResolved = true
                    if (resolution.shouldBackfillOnboardingFlag) {
                        runCatching {
                            AppContainer.userPreferencesDataStore.setOnboardingCompleted(true)
                        }
                    }
                }

                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                val effectiveRoute = currentRoute ?: startDestination
                val showBottomNav = startupResolved && effectiveRoute != Screen.Onboarding.route

                Scaffold(
                    bottomBar = { if (showBottomNav) BottomNavBar(navController) }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        if (startupResolved) {
                            QuotaNavHost(
                                navController = navController,
                                startDestination = startDestination
                            )
                        }
                    }
                }
            }
        }
    }
}
