package com.example.quota.core.navigation

data class StartupResolution(
    val destination: String,
    val shouldBackfillOnboardingFlag: Boolean
)

object StartupDestinationResolver {
    fun resolve(onboardingCompleted: Boolean, hasActivePeriod: Boolean): StartupResolution {
        return when {
            !onboardingCompleted && !hasActivePeriod ->
                StartupResolution(Screen.Onboarding.route, false)
            !onboardingCompleted && hasActivePeriod ->
                StartupResolution(Screen.Main.route, true)
            else ->
                StartupResolution(Screen.Main.route, false)
        }
    }
}
