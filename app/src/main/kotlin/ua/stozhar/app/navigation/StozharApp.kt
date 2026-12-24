package ua.stozhar.app.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ua.stozhar.app.R
import ua.stozhar.app.links.openExternalLink
import ua.stozhar.app.ui.AboutScreen
import ua.stozhar.app.ui.HomeScreen
import ua.stozhar.app.ui.LocalAiDisabledScreen
import ua.stozhar.app.ui.SectionPlaceholderScreen
import ua.stozhar.core.ui.motion.LocalAnimationsEnabled
import ua.stozhar.core.ui.power.PowerSaveSettings
import ua.stozhar.feature.guides.data.GuideAssetRepository
import ua.stozhar.feature.guides.ui.GuideDetailScreen
import ua.stozhar.feature.guides.ui.GuidesScreen
import ua.stozhar.feature.guides.ui.GuidesViewModel
import ua.stozhar.feature.library.ui.LibraryScreen
import ua.stozhar.feature.library.ui.LibraryViewModel
import ua.stozhar.feature.map.MapScreen
import ua.stozhar.feature.packs.OnboardingScreen
import ua.stozhar.feature.packs.PacksScreen
import ua.stozhar.feature.tools.ToolsScreen

/**
 * Root composable: bottom navigation between the five top-level tabs plus the
 * About screen opened from Home.
 *
 * Battery saver mode (APP-504) is observed here too: while it is on, the
 * navigation graph skips transition animations and [LocalAnimationsEnabled]
 * is provided as `false` to every screen.
 */
@Composable
fun StozharApp(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val powerSaveSettings = remember(context) { PowerSaveSettings.create(context) }
    val powerSaveEnabled by powerSaveSettings.enabled.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val topLevelRoutes = StozharTopLevelDestination.entries.map { it.route }
    val showBottomBar = currentRoute == null || currentRoute in topLevelRoutes

    CompositionLocalProvider(LocalAnimationsEnabled provides navAnimationsEnabled(powerSaveEnabled)) {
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
                powerSaveEnabled = powerSaveEnabled,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
            )
        }
    }
}

@Composable
private fun StozharNavHost(
    navController: NavHostController,
    powerSaveEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val guidesRepository = remember(context) { GuidesRepositoryProvider.get(context) }
    val radioRepository = remember(context) { RadioRepositoryProvider.get(context) }
    val onOnboardingClick = { navController.navigate(ONBOARDING_ROUTE) }
    // Read through a State so transition lambdas created on an earlier
    // composition still see a battery saver toggle made afterwards.
    val animationsEnabled by rememberUpdatedState(navAnimationsEnabled(powerSaveEnabled))

    NavHost(
        navController = navController,
        startDestination = StozharTopLevelDestination.HOME.route,
        modifier = modifier,
        enterTransition = { navEnterTransition(animationsEnabled) },
        exitTransition = { navExitTransition(animationsEnabled) },
        popEnterTransition = { navEnterTransition(animationsEnabled) },
        popExitTransition = { navExitTransition(animationsEnabled) },
    ) {
        composable(StozharTopLevelDestination.HOME.route) {
            HomeScreen(
                onGuidesClick = { navController.navigate(GUIDES_ROUTE) },
                onPacksClick = { navController.navigate(PACKS_ROUTE) },
                onOnboardingClick = onOnboardingClick,
                onAboutClick = { navController.navigate(ABOUT_ROUTE) },
                modifier = Modifier.testTag("screen_home"),
            )
        }
        composable(StozharTopLevelDestination.MAP.route) {
            MapScreen(modifier = Modifier.testTag("screen_map"))
        }
        addGuidesDestinations(navController = navController, guidesRepository = guidesRepository)
        addLibraryDestination()
        addPlaceholderDestinations(powerSaveEnabled = powerSaveEnabled)
        composable(StozharTopLevelDestination.TOOLS.route) {
            ToolsScreen(
                radioRepository = radioRepository,
                modifier = Modifier.testTag("screen_tools"),
            )
        }
        composable(PACKS_ROUTE) {
            PacksScreen(
                onBack = { popIfCurrent(navController, PACKS_ROUTE) },
                onOpenOnboarding = onOnboardingClick,
                modifier = Modifier.testTag("screen_packs"),
            )
        }
        addOnboardingDestination(navController = navController)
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

private fun NavGraphBuilder.addGuidesDestinations(
    navController: NavHostController,
    guidesRepository: GuideAssetRepository,
) {
    composable(GUIDES_ROUTE) {
        val guidesViewModel: GuidesViewModel =
            viewModel(factory = remember(guidesRepository) { GuidesViewModel.Factory(guidesRepository) })
        GuidesScreen(
            viewModel = guidesViewModel,
            onGuideClick = { guideId -> navController.navigate(guideDetailRoute(guideId)) },
            onBack = { popIfCurrent(navController, GUIDES_ROUTE) },
        )
    }
    composable(
        route = GUIDE_DETAIL_ROUTE,
        arguments = listOf(navArgument(GUIDE_DETAIL_ARG) { type = NavType.StringType }),
    ) { entry ->
        val guideId = entry.arguments?.getString(GUIDE_DETAIL_ARG).orEmpty()
        GuideDetailScreen(
            guideId = guideId,
            repository = guidesRepository,
            onBack = { popIfCurrent(navController, GUIDE_DETAIL_ROUTE) },
        )
    }
}

private fun NavGraphBuilder.addLibraryDestination() {
    composable(StozharTopLevelDestination.LIBRARY.route) {
        val context = LocalContext.current
        val dataSource = remember(context) { LibraryDataSourceProvider.getDataSource(context) }
        val preferencesStore = remember(context) { LibraryDataSourceProvider.getPreferencesStore(context) }
        val libraryViewModel: LibraryViewModel =
            viewModel(
                factory =
                    remember(dataSource, preferencesStore) {
                        LibraryViewModel.Factory(dataSource, preferencesStore)
                    },
            )
        LibraryScreen(
            viewModel = libraryViewModel,
            onOpenExternalLink = { url -> openExternalLink(context, url) },
            modifier = Modifier.testTag("screen_library"),
        )
    }
}

private fun NavGraphBuilder.addOnboardingDestination(navController: NavHostController) {
    composable(ONBOARDING_ROUTE) {
        OnboardingScreen(
            onBack = { popIfCurrent(navController, ONBOARDING_ROUTE) },
            onComplete = { openPacks ->
                if (openPacks) {
                    navController.navigate(PACKS_ROUTE) {
                        popUpTo(ONBOARDING_ROUTE) { inclusive = true }
                        launchSingleTop = true
                    }
                } else {
                    popIfCurrent(navController, ONBOARDING_ROUTE)
                }
            },
            modifier = Modifier.testTag("screen_onboarding"),
        )
    }
}

private fun NavGraphBuilder.addPlaceholderDestinations(powerSaveEnabled: Boolean) {
    composable(StozharTopLevelDestination.ASSISTANT.route) {
        if (powerSaveEnabled) {
            LocalAiDisabledScreen(modifier = Modifier.testTag("screen_assistant"))
        } else {
            SectionPlaceholderScreen(
                titleRes = R.string.tab_assistant,
                bodyRes = R.string.assistant_placeholder,
                modifier = Modifier.testTag("screen_assistant"),
            )
        }
    }
}
