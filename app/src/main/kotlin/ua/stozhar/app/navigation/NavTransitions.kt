package ua.stozhar.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut

/** Cross-fade duration between screens when animations are enabled. */
private const val NAV_FADE_DURATION_MS = 700

/**
 * Whether navigation animates. Battery saver mode (APP-504) disables all
 * transitions so switching tabs and opening screens is instantaneous.
 */
internal fun navAnimationsEnabled(powerSaveEnabled: Boolean): Boolean = !powerSaveEnabled

/** Enter transition for forward and pop navigation: cross-fade, or none. */
internal fun navEnterTransition(animationsEnabled: Boolean): EnterTransition =
    if (animationsEnabled) {
        fadeIn(animationSpec = tween(NAV_FADE_DURATION_MS))
    } else {
        EnterTransition.None
    }

/** Exit transition for forward and pop navigation: cross-fade, or none. */
internal fun navExitTransition(animationsEnabled: Boolean): ExitTransition =
    if (animationsEnabled) {
        fadeOut(animationSpec = tween(NAV_FADE_DURATION_MS))
    } else {
        ExitTransition.None
    }
