@file:Suppress("MagicNumber")

package ua.stozhar.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Stozhar OLED palette.
 *
 * The app is designed for dark environments and OLED panels: every base
 * background and surface is pure black (`#000000`) so unused pixels stay off.
 * Foreground colors are chosen to keep a WCAG AA contrast ratio (at least 4.5:1
 * for text) against their container.
 */
object StozharOledPalette {
    val Background = Color(0xFF000000)
    val OnBackground = Color(0xFFFFFFFF)
    val Surface = Color(0xFF000000)
    val OnSurface = Color(0xFFFFFFFF)
    val SurfaceVariant = Color(0xFF141414)
    val OnSurfaceVariant = Color(0xFFD0D0D0)
    val Primary = Color(0xFFFFC857)
    val OnPrimary = Color(0xFF000000)
    val PrimaryContainer = Color(0xFF3A2E00)
    val OnPrimaryContainer = Color(0xFFFFE7B0)
    val Secondary = Color(0xFF8BD6C4)
    val OnSecondary = Color(0xFF00382E)
    val SecondaryContainer = Color(0xFF0E3B33)
    val OnSecondaryContainer = Color(0xFFB8F2E4)
    val Tertiary = Color(0xFFA8C7FA)
    val OnTertiary = Color(0xFF002F5F)
    val Error = Color(0xFFFFB4AB)
    val OnError = Color(0xFF690005)
    val ErrorContainer = Color(0xFF93000A)
    val OnErrorContainer = Color(0xFFFFDAD6)
    val Outline = Color(0xFF8A8A8A)
    val OutlineVariant = Color(0xFF404040)
    val Scrim = Color(0xFF000000)
}

internal val StozharOledColorScheme =
    darkColorScheme(
        primary = StozharOledPalette.Primary,
        onPrimary = StozharOledPalette.OnPrimary,
        primaryContainer = StozharOledPalette.PrimaryContainer,
        onPrimaryContainer = StozharOledPalette.OnPrimaryContainer,
        secondary = StozharOledPalette.Secondary,
        onSecondary = StozharOledPalette.OnSecondary,
        secondaryContainer = StozharOledPalette.SecondaryContainer,
        onSecondaryContainer = StozharOledPalette.OnSecondaryContainer,
        tertiary = StozharOledPalette.Tertiary,
        onTertiary = StozharOledPalette.OnTertiary,
        background = StozharOledPalette.Background,
        onBackground = StozharOledPalette.OnBackground,
        surface = StozharOledPalette.Surface,
        onSurface = StozharOledPalette.OnSurface,
        surfaceVariant = StozharOledPalette.SurfaceVariant,
        onSurfaceVariant = StozharOledPalette.OnSurfaceVariant,
        outline = StozharOledPalette.Outline,
        outlineVariant = StozharOledPalette.OutlineVariant,
        error = StozharOledPalette.Error,
        onError = StozharOledPalette.OnError,
        errorContainer = StozharOledPalette.ErrorContainer,
        onErrorContainer = StozharOledPalette.OnErrorContainer,
        scrim = StozharOledPalette.Scrim,
        surfaceDim = StozharOledPalette.Background,
        surfaceBright = StozharOledPalette.SurfaceVariant,
        surfaceContainerLowest = StozharOledPalette.Background,
        surfaceContainerLow = StozharOledPalette.Background,
        surfaceContainer = StozharOledPalette.Background,
        surfaceContainerHigh = StozharOledPalette.Background,
        surfaceContainerHighest = StozharOledPalette.SurfaceVariant,
        inverseSurface = StozharOledPalette.OnSurface,
        inverseOnSurface = StozharOledPalette.SurfaceVariant,
        inversePrimary = StozharOledPalette.PrimaryContainer,
    )
