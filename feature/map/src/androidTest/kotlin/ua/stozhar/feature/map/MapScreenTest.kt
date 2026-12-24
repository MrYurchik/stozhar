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
}
