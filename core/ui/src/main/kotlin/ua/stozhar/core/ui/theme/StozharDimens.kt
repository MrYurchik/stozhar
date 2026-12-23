package ua.stozhar.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Layout constants shared by Stozhar screens.
 *
 * Touch targets exceed the 48 dp accessibility minimum: the app is used under
 * stress, in gloves and with wet hands, and at large font scales.
 */
object StozharDimens {
    /** Minimum height for any tappable control (buttons, links, list rows). */
    val MinTouchTarget = 56.dp

    /** Minimum height of a bottom navigation tab. */
    val BottomBarMinHeight = 72.dp

    /** Horizontal screen padding. */
    val ScreenPadding = 20.dp

    /** Vertical gap between content sections. */
    val SectionSpacing = 24.dp

    /** Corner radius for cards and grouped surfaces. */
    val CardCorner = 16.dp
}
