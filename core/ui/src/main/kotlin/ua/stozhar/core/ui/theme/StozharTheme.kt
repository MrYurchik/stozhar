package ua.stozhar.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Stozhar Material 3 theme: pure-black OLED color scheme and large-type
 * typography. All screens are wrapped in this theme once, at the activity root.
 */
@Composable
fun StozharTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StozharOledColorScheme,
        typography = StozharTypography,
        content = content,
    )
}
