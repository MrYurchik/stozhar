package ua.stozhar.core.ui.motion

import androidx.compose.runtime.compositionLocalOf

/**
 * Whether in-app animations should play.
 *
 * `:app` provides `false` while battery saver mode (APP-504) is on so
 * navigation and screens skip motion without every screen knowing about the
 * power mode. The default is `true` for previews and tests.
 */
val LocalAnimationsEnabled = compositionLocalOf { true }
