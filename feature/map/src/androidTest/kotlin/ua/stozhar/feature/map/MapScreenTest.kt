package ua.stozhar.feature.map

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import ua.stozhar.core.ui.theme.StozharTheme

class MapScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun missingMapStateShowsUkrainianMessageAndRetryAction() {
        var retries = 0
        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = MapEngineState.MissingMap("/data/files/packs/map-ukraine/ukraine.map"),
                    actions = MapScreenActions(onRetry = { retries += 1 }),
                )
            }
        }

        composeRule.onNodeWithTag("map_missing").assertIsDisplayed()
        composeRule.onNodeWithTag("map_osm_attribution").assertIsDisplayed()
        composeRule.onNodeWithText("Офлайн-карта ще не завантажена").assertIsDisplayed()
        composeRule.onNodeWithText("Повторити спробу").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun loadingStateShowsProgressAndLabel() {
        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = MapEngineState.Loading,
                    actions = MapScreenActions(),
                )
            }
        }

        composeRule.onNodeWithTag("map_loading").assertIsDisplayed()
        composeRule.onNodeWithText("Завантаження офлайн-карти…").assertIsDisplayed()
    }

    @Test
    fun errorStateShowsMessageAndRetryAction() {
        var retries = 0
        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = MapEngineState.Error("corrupt header"),
                    actions = MapScreenActions(onRetry = { retries += 1 }),
                )
            }
        }

        composeRule.onNodeWithTag("map_error").assertIsDisplayed()
        composeRule.onNodeWithText("Не вдалося відкрити карту").assertIsDisplayed()
        composeRule.onNodeWithText("Повторити спробу").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun readyStateShowsOverlayControlsAndAttribution() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        var zoomIns = 0
        var zoomOuts = 0
        val toggledThemes = mutableListOf<MapTheme>()

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state =
                        MapEngineState.Ready(
                            position = MapCameraPosition(MapDefaults.UkraineCenter, zoomLevel = 10),
                            mapFilePath = "/data/files/packs/map-ukraine/ukraine.map",
                            theme = MapTheme.DARK,
                        ),
                    actions =
                        MapScreenActions(
                            onZoomIn = { zoomIns += 1 },
                            onZoomOut = { zoomOuts += 1 },
                            onToggleTheme = { toggledThemes.add(it) },
                        ),
                )
            }
        }

        composeRule.onNodeWithTag("map_osm_attribution").assertIsDisplayed()
        composeRule.onNodeWithTag("map_zoom_in").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("map_zoom_out").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("map_theme_toggle").assertIsDisplayed().performClick()

        assertEquals(1, zoomIns)
        assertEquals(1, zoomOuts)
        assertEquals(listOf(MapTheme.DARK), toggledThemes)
    }

    @Test
    fun permissionDeniedStateRendersCleanlyAndAllowsManualPin() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        var gpsRequests = 0
        var pinToggles = 0

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state =
                        MapEngineState.Ready(
                            position = MapCameraPosition(MapDefaults.UkraineCenter, zoomLevel = 8),
                            mapFilePath = "/data/files/packs/map-ukraine/ukraine.map",
                            theme = MapTheme.DARK,
                        ),
                    positionState = PositionState(gpsStatus = GpsStatus.PermissionDenied),
                    actions =
                        MapScreenActions(
                            onRequestGps = { gpsRequests += 1 },
                            onToggleManualPinMode = { pinToggles += 1 },
                        ),
                )
            }
        }

        composeRule.onNodeWithTag("map_position_status").assertIsDisplayed()
        composeRule.onNodeWithText("Доступ до геолокації вимкнено — доступна ручна точка").assertIsDisplayed()
        composeRule.onNodeWithTag("map_gps_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("map_manual_pin_button").assertIsDisplayed().performClick()

        assertEquals(1, gpsRequests)
        assertEquals(1, pinToggles)
    }

    @Test
    fun trackingStateShowsAccuracyIndicator() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state =
                        MapEngineState.Ready(
                            position = MapCameraPosition(MapDefaults.UkraineCenter, zoomLevel = 14),
                            mapFilePath = "/data/files/packs/map-ukraine/ukraine.map",
                            theme = MapTheme.DARK,
                        ),
                    positionState =
                        PositionState(
                            gpsStatus =
                                GpsStatus.Tracking(
                                    LocationFix(
                                        point = MapDefaults.UkraineCenter,
                                        accuracyMeters = 12f,
                                        timestampMillis = 1_000L,
                                        provider = "gps",
                                    ),
                                ),
                        ),
                    actions = MapScreenActions(),
                )
            }
        }

        composeRule.onNodeWithTag("map_position_status").assertIsDisplayed()
        composeRule.onNodeWithText("GPS ±12 м · висока").assertIsDisplayed()
    }

    @Test
    fun manualPinModeAndClearActionsInvokeCallbacks() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        var pinnedAtCenter = 0
        var canceled = 0
        var cleared = 0

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state =
                        MapEngineState.Ready(
                            position = MapCameraPosition(MapDefaults.UkraineCenter, zoomLevel = 12),
                            mapFilePath = "/data/files/packs/map-ukraine/ukraine.map",
                            theme = MapTheme.DARK,
                        ),
                    positionState =
                        PositionState(
                            manualPosition = MapDefaults.UkraineCenter,
                            isManualPinMode = true,
                        ),
                    actions =
                        MapScreenActions(
                            onPinAtCenter = { pinnedAtCenter += 1 },
                            onCancelManualPinMode = { canceled += 1 },
                            onClearManualPin = { cleared += 1 },
                        ),
                )
            }
        }

        composeRule.onNodeWithTag("map_manual_pin_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("map_pin_at_center").performClick()
        composeRule.onNodeWithTag("map_pin_cancel").performClick()
        composeRule.onNodeWithTag("map_manual_pin_clear").performClick()

        assertEquals(1, pinnedAtCenter)
        assertEquals(1, canceled)
        assertEquals(1, cleared)
    }
}
