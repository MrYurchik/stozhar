package ua.stozhar.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NavTransitionsTest {
    @Test
    fun `battery saver disables navigation animations`() {
        assertTrue(navAnimationsEnabled(powerSaveEnabled = false))
        assertFalse(navAnimationsEnabled(powerSaveEnabled = true))
    }

    @Test
    fun `disabled animations use no transitions`() {
        val animationsEnabled = navAnimationsEnabled(powerSaveEnabled = true)

        assertSame(EnterTransition.None, navEnterTransition(animationsEnabled))
        assertSame(ExitTransition.None, navExitTransition(animationsEnabled))
    }

    @Test
    fun `enabled animations use cross fades`() {
        val animationsEnabled = navAnimationsEnabled(powerSaveEnabled = false)

        assertNotSame(EnterTransition.None, navEnterTransition(animationsEnabled))
        assertNotSame(ExitTransition.None, navExitTransition(animationsEnabled))
    }
}
