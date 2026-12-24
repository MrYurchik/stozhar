package ua.stozhar.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import ua.stozhar.app.R

/**
 * Routes of the navigation graph. Top-level destinations are shown in the
 * bottom tab bar; [ABOUT_ROUTE] and [PACKS_ROUTE] open as secondary screens
 * with a back action.
 */
const val ABOUT_ROUTE = "about"
const val PACKS_ROUTE = "packs"

enum class StozharTopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
) {
    HOME("home", R.string.tab_home, R.drawable.ic_tab_home),
    MAP("map", R.string.tab_map, R.drawable.ic_tab_map),
    LIBRARY("library", R.string.tab_library, R.drawable.ic_tab_library),
    ASSISTANT("assistant", R.string.tab_assistant, R.drawable.ic_tab_assistant),
    TOOLS("tools", R.string.tab_tools, R.drawable.ic_tab_tools),
}
