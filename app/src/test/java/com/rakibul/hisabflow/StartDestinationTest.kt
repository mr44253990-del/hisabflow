package com.rakibul.hisabflow

import com.rakibul.hisabflow.ui.navigation.Routes
import com.rakibul.hisabflow.ui.viewmodel.isSetupDone
import com.rakibul.hisabflow.ui.viewmodel.resolveStartDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for the onboarding loop bug (v1.3): the splash screen
 * used to read a cold DataStore flow whose initial value was false while
 * the persisted flag was still loading, so every launch went to Welcome
 * and asked for the name again. The decision is now a pure function over
 * the loaded values, so it is covered here without Compose:
 * (a) flag true -> Home, (b) flag false + no profile -> Welcome,
 * (c) flag false BUT profile exists -> Home (heals v1.2 installs whose
 * flag was never written).
 */
class StartDestinationTest {

    @Test
    fun `flag true without profile starts at Home`() {
        assertTrue(isSetupDone(setupFlag = true, hasProfile = false))
        assertEquals(Routes.HOME, resolveStartDestination(setupComplete = true))
    }

    @Test
    fun `flag false without profile starts at Welcome`() {
        assertFalse(isSetupDone(setupFlag = false, hasProfile = false))
        assertEquals(Routes.WELCOME, resolveStartDestination(setupComplete = false))
    }

    @Test
    fun `flag false with existing profile starts at Home`() {
        assertTrue(isSetupDone(setupFlag = false, hasProfile = true))
        assertEquals(Routes.HOME, resolveStartDestination(setupComplete = true))
    }

    @Test
    fun `PIN lock routes to Lock when setup is done`() {
        assertEquals(
            Routes.LOCK,
            resolveStartDestination(setupComplete = true, pinLocked = true)
        )
    }

    @Test
    fun `PIN lock does not override fresh-install Welcome`() {
        assertEquals(
            Routes.WELCOME,
            resolveStartDestination(setupComplete = false, pinLocked = true)
        )
    }
}
