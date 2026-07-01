package com.example.quota.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class StartupDestinationResolverTest {

    @Test
    fun `flag false and no active period returns Onboarding`() {
        val result = StartupDestinationResolver.resolve(
            onboardingCompleted = false,
            hasActivePeriod = false
        )
        assertEquals(Screen.Onboarding.route, result.destination)
        assertEquals(false, result.shouldBackfillOnboardingFlag)
    }

    @Test
    fun `flag false and active period exists returns Main and backfill`() {
        val result = StartupDestinationResolver.resolve(
            onboardingCompleted = false,
            hasActivePeriod = true
        )
        assertEquals(Screen.Main.route, result.destination)
        assertEquals(true, result.shouldBackfillOnboardingFlag)
    }

    @Test
    fun `flag true and no active period returns Main`() {
        val result = StartupDestinationResolver.resolve(
            onboardingCompleted = true,
            hasActivePeriod = false
        )
        assertEquals(Screen.Main.route, result.destination)
        assertEquals(false, result.shouldBackfillOnboardingFlag)
    }

    @Test
    fun `flag true and active period exists returns Main`() {
        val result = StartupDestinationResolver.resolve(
            onboardingCompleted = true,
            hasActivePeriod = true
        )
        assertEquals(Screen.Main.route, result.destination)
        assertEquals(false, result.shouldBackfillOnboardingFlag)
    }
}
