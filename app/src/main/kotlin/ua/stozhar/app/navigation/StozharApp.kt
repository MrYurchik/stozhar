package ua.stozhar.app.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ua.stozhar.app.R
import ua.stozhar.app.ui.AboutScreen
import ua.stozhar.app.ui.HomeScreen
import ua.stozhar.app.ui.SectionPlaceholderScreen
import ua.stozhar.feature.packs.PacksScreen

/**
 * Root composable: bottom navigation between the five top-level tabs plus the
 * About screen opened from Home.
 */
@Composable
fun StozharApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val topLevelRoutes = StozharTopLevelDestination.entries.map { it.route }
    val showBottomBar = currentRoute == null || currentRoute in topLevelRoutes

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        bottomBar = {
            if (showBottomBar) {
                StozharBottomBar(
                    destinations = StozharTopLevelDestination.entries,
                    currentRoute = currentRoute,
                    onSelect = { destination ->
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        StozharNavHost(
            navController = navController,
            onPacksClick = { navController.navigate(PACKS_ROUTE) },
            onAboutClick = { navController.navigate(ABOUT_ROUTE) },
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        )
    }
}

@Composable
private fun StozharNavHost(
    navController: NavHostController,
    onPacksClick: () -> Unit,
    onAboutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = StozharTopLevelDestination.HOME.route,
        modifier = modifier,
    ) {
        composable(StozharTopLevelDestination.HOME.route) {
            HomeScreen(
                onPacksClick = onPacksClick,
                onAboutClick = onAboutClick,
                modifier = Modifier.testTag("screen_home"),
            )
        }
        composable(StozharTopLevelDestination.MAP.route) {
            SectionPlaceholderScreen(
                titleRes = R.string.tab_map,
                bodyRes = R.string.map_placeholder,
                modifier = Modifier.testTag("screen_map"),
            )
        }
        composable(StozharTopLevelDestination.LIBRARY.route) {
            SectionPlaceholderScreen(
                titleRes = R.string.tab_library,
                bodyRes = R.string.library_placeholder,
                modifier = Modifier.testTag("screen_library"),
            )
        }
        composable(StozharTopLevelDestination.ASSISTANT.route) {
            SectionPlaceholderScreen(
                titleRes = R.string.tab_assistant,
                bodyRes = R.string.assistant_placeholder,
                modifier = Modifier.testTag("screen_assistant"),
            )
        }
        composable(StozharTopLevelDestination.TOOLS.route) {
            SectionPlaceholderScreen(
                titleRes = R.string.tab_tools,
                bodyRes = R.string.tools_placeholder,
                modifier = Modifier.testTag("screen_tools"),
            )
        }
        composable(PACKS_ROUTE) {
            PacksScreen(
                onBack = { popIfCurrent(navController, PACKS_ROUTE) },
                modifier = Modifier.testTag("screen_packs"),
            )
        }
        composable(ABOUT_ROUTE) {
            AboutScreen(
                onBack = { popIfCurrent(navController, ABOUT_ROUTE) },
                modifier = Modifier.testTag("screen_about"),
            )
        }
    }
}

private fun popIfCurrent(
    navController: NavHostController,
    route: String,
) {
    // Ignore repeat taps after the first pop already left the screen.
    if (navController.currentDestination?.route == route) {
        navController.popBackStack()
    }
}
