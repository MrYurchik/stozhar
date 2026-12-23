package ua.stozhar.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// The OLED dark palette and typography land in APP-101; the skeleton pins a
// dark Material 3 scheme so the placeholder screen renders on a black window.
private val StozharDarkColorScheme = darkColorScheme()

@Composable
fun StozharTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StozharDarkColorScheme,
        content = content,
    )
}
