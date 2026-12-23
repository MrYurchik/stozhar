package ua.stozhar.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class StozharThemeTest {
    @Test
    fun `background and base surfaces are pure black`() {
        assertEquals(Color(0xFF000000), StozharOledPalette.Background)
        assertEquals(Color(0xFF000000), StozharOledPalette.Surface)
        assertEquals(Color(0xFF000000), StozharOledPalette.Scrim)
    }

    @Test
    fun `foreground text keeps WCAG AA contrast on its container`() {
        assertContrastAtLeast(7.0, StozharOledPalette.OnBackground, StozharOledPalette.Background)
        assertContrastAtLeast(7.0, StozharOledPalette.OnSurface, StozharOledPalette.Surface)
        assertContrastAtLeast(4.5, StozharOledPalette.OnSurfaceVariant, StozharOledPalette.SurfaceVariant)
        assertContrastAtLeast(4.5, StozharOledPalette.Primary, StozharOledPalette.Background)
        assertContrastAtLeast(4.5, StozharOledPalette.OnPrimary, StozharOledPalette.Primary)
        assertContrastAtLeast(4.5, StozharOledPalette.Secondary, StozharOledPalette.Background)
        assertContrastAtLeast(4.5, StozharOledPalette.OnSecondary, StozharOledPalette.Secondary)
        assertContrastAtLeast(4.5, StozharOledPalette.Error, StozharOledPalette.Background)
        assertContrastAtLeast(4.5, StozharOledPalette.OnError, StozharOledPalette.Error)
        assertContrastAtLeast(3.0, StozharOledPalette.Outline, StozharOledPalette.Background)
    }

    @Test
    fun `touch targets exceed the 48 dp accessibility minimum`() {
        assertTrue(StozharDimens.MinTouchTarget.value >= 48f)
        assertTrue(StozharDimens.BottomBarMinHeight.value >= 48f)
    }

    private fun assertContrastAtLeast(
        minimum: Double,
        foreground: Color,
        background: Color,
    ) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "Expected contrast >= $minimum but was $ratio",
            ratio >= minimum,
        )
    }

    private fun contrastRatio(
        first: Color,
        second: Color,
    ): Double {
        val firstLuminance = first.luminance().toDouble()
        val secondLuminance = second.luminance().toDouble()
        val lighter = max(firstLuminance, secondLuminance)
        val darker = min(firstLuminance, secondLuminance)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
