package ua.stozhar.feature.map

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import ua.stozhar.core.database.search.PoiDistance
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory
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

    @Test
    fun poiFilterPanelShowsAllCategoriesAndInvokesCallbacks() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        val toggledCategories = mutableListOf<PoiCategory>()
        var layerToggles = 0
        val pharmacy = poi("poi/pharmacy", "Аптека «Дніпро»", PoiCategory.PHARMACY, 50.4510, 30.5234)

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(),
                    poiState =
                        PoiLayerState(
                            status = PoiLayerStatus.Ready(importedCount = 7),
                            clusters =
                                listOf(
                                    PoiCluster(listOf(pharmacy), pharmacy.location, PoiCategory.PHARMACY),
                                ),
                        ),
                    actions =
                        MapScreenActions(
                            onTogglePoiLayer = { layerToggles += 1 },
                            onTogglePoiCategory = { category -> toggledCategories.add(category) },
                        ),
                )
            }
        }

        composeRule.onNodeWithTag("poi_panel_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("poi_filter_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("poi_panel_toggle").performClick()

        composeRule.onNodeWithTag("poi_filter_panel").assertIsDisplayed()
        composeRule.onNodeWithText("Лікарні").assertIsDisplayed()
        composeRule.onNodeWithText("Аптеки").assertIsDisplayed()
        composeRule.onNodeWithText("Питна вода").assertIsDisplayed()
        composeRule.onNodeWithText("АЗС").assertIsDisplayed()
        composeRule.onNodeWithText("Поліція").assertIsDisplayed()
        composeRule.onNodeWithText("ДСНС").assertIsDisplayed()
        composeRule.onNodeWithText("POI у видимій області: 1").assertIsDisplayed()

        composeRule.onNodeWithTag("poi_filter_PHARMACY").performClick()
        composeRule.onNodeWithTag("poi_filter_DSNS").performClick()
        composeRule.onNodeWithTag("poi_layer_toggle").performClick()

        assertEquals(listOf(PoiCategory.PHARMACY, PoiCategory.DSNS), toggledCategories)
        assertEquals(1, layerToggles)
    }

    @Test
    fun poiDetailCardShowsFieldsDistanceSourceAndActions() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        val hospital =
            Poi(
                id = "poi/hospital",
                name = "Лікарня швидкої допомоги",
                category = PoiCategory.HOSPITAL,
                location = GeoPoint(50.4510, 30.5234),
                sourceId = PoiDefaults.SOURCE_ID,
                address = "вул. Шевченка, 10, Київ",
                phone = "+380441112233",
                openingHours = "24/7",
            )
        var shownOnMap = 0
        var closed = 0

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(zoomLevel = 17),
                    positionState =
                        PositionState(
                            gpsStatus =
                                GpsStatus.Tracking(
                                    LocationFix(
                                        point = GeoPoint(50.4501, 30.5234),
                                        accuracyMeters = 12f,
                                        timestampMillis = 1_000L,
                                        provider = "gps",
                                    ),
                                ),
                        ),
                    poiState = PoiLayerState(status = PoiLayerStatus.Ready(7), selectedPoi = hospital),
                    actions =
                        MapScreenActions(
                            onShowPoiOnMap = { shownOnMap += 1 },
                            onClosePoiDetails = { closed += 1 },
                        ),
                )
            }
        }

        composeRule.onNodeWithTag("poi_detail_card").assertIsDisplayed()
        composeRule.onNodeWithText("Лікарня швидкої допомоги").assertIsDisplayed()
        composeRule.onNodeWithText("Лікарні").assertIsDisplayed()
        composeRule.onNodeWithText("Адреса: вул. Шевченка, 10, Київ").assertIsDisplayed()
        composeRule.onNodeWithText("Телефон: +380441112233").assertIsDisplayed()
        composeRule.onNodeWithText("Години роботи: 24/7").assertIsDisplayed()
        composeRule.onNodeWithText("Відстань: 100 м").assertIsDisplayed()
        composeRule.onNodeWithText("Джерело: OpenStreetMap · ODbL").assertIsDisplayed()

        composeRule.onNodeWithTag("poi_show_on_map").performClick()
        composeRule.onNodeWithTag("poi_close").performClick()

        assertEquals(1, shownOnMap)
        assertEquals(1, closed)
    }

    @Test
    fun poiPanelShowsPackMissingState() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(),
                    poiState = PoiLayerState(status = PoiLayerStatus.PackMissing),
                    actions = MapScreenActions(),
                )
            }
        }

        composeRule.onNodeWithTag("poi_panel_toggle").performClick()
        composeRule.onNodeWithText("Пакет POI ще не завантажено").assertIsDisplayed()
        composeRule.onNodeWithTag("poi_retry").assertDoesNotExist()
    }

    @Test
    fun poiPanelShowsErrorTextAndRetryInvokesCallback() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        var retries = 0

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(),
                    poiState = PoiLayerState(status = PoiLayerStatus.Error("database is locked")),
                    actions = MapScreenActions(onRetryPoiImport = { retries += 1 }),
                )
            }
        }

        composeRule.onNodeWithTag("poi_panel_toggle").performClick()
        composeRule.onNodeWithText("Не вдалося прочитати пакет POI: database is locked").assertIsDisplayed()
        composeRule.onNodeWithTag("poi_retry").performClick()

        assertEquals(1, retries)
    }

    @Test
    fun poiPanelShowsEmptyStateWhenNoVisiblePois() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(),
                    poiState =
                        PoiLayerState(
                            status = PoiLayerStatus.Ready(importedCount = 7),
                            isLayerVisible = true,
                        ),
                    actions = MapScreenActions(),
                )
            }
        }

        composeRule.onNodeWithTag("poi_panel_toggle").performClick()
        composeRule.onNodeWithText("Немає POI у видимій області для вибраних категорій").assertIsDisplayed()
    }

    @Test
    fun poiPanelHidesFiltersWhenLayerDisabled() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(),
                    poiState =
                        PoiLayerState(
                            status = PoiLayerStatus.Ready(importedCount = 7),
                            isLayerVisible = false,
                        ),
                    actions = MapScreenActions(),
                )
            }
        }

        composeRule.onNodeWithTag("poi_panel_toggle").performClick()
        composeRule.onNodeWithText("Шар POI вимкнено").assertIsDisplayed()
        composeRule.onNodeWithTag("poi_filter_PHARMACY").assertDoesNotExist()
    }

    @Test
    fun poiNearestListShowsDistancesAndSelectsPoi() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        val pharmacy = poi("poi/pharmacy", "Аптека «Дніпро»", PoiCategory.PHARMACY, 50.4510, 30.5234)
        val hospital = poi("poi/hospital", "Лікарня швидкої допомоги", PoiCategory.HOSPITAL, 50.4600, 30.5234)
        val selected = mutableListOf<Poi>()

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(),
                    poiState =
                        PoiLayerState(
                            status = PoiLayerStatus.Ready(importedCount = 7),
                            nearest =
                                listOf(
                                    PoiDistance(pharmacy, distanceMeters = 100.0),
                                    PoiDistance(hospital, distanceMeters = 1_100.0),
                                ),
                        ),
                    actions = MapScreenActions(onSelectPoi = { poi -> selected.add(poi) }),
                )
            }
        }

        composeRule.onNodeWithTag("poi_panel_toggle").performClick()
        composeRule.onNodeWithText("Найближчі POI").assertIsDisplayed()
        composeRule.onNodeWithText("Аптека «Дніпро»").assertIsDisplayed()
        composeRule.onNodeWithText("[Аптеки] 100 м").assertIsDisplayed()
        composeRule.onNodeWithText("[Лікарні] 1,1 км").assertIsDisplayed()

        composeRule.onAllNodesWithTag("poi_nearest_item")[0].performClick()

        assertEquals(listOf(pharmacy), selected)
    }

    @Test
    fun poiPanelExpandedHidesMapControlsAndNearestRowsAreFullyTappable() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        val nearestPois =
            (1..5).map { index ->
                poi(
                    id = "poi/nearest-$index",
                    name = "Департамент поліції охорони Національної поліції України №$index",
                    category = PoiCategory.POLICE,
                    latitude = 50.4501 + index * 0.001,
                    longitude = 30.5234,
                )
            }
        var poiState by
            mutableStateOf(
                PoiLayerState(
                    status = PoiLayerStatus.Ready(importedCount = 7),
                    clusters =
                        listOf(
                            PoiCluster(
                                pois = nearestPois,
                                center = nearestPois.first().location,
                                dominantCategory = PoiCategory.POLICE,
                            ),
                        ),
                    nearest =
                        nearestPois.mapIndexed { index, poi ->
                            PoiDistance(poi, distanceMeters = 25.0 + index * 30)
                        },
                ),
            )
        var zoomIns = 0
        var zoomOuts = 0
        var gpsRequests = 0
        var pinToggles = 0

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(zoomLevel = 15),
                    poiState = poiState,
                    actions =
                        MapScreenActions(
                            onZoomIn = { zoomIns += 1 },
                            onZoomOut = { zoomOuts += 1 },
                            onRequestGps = { gpsRequests += 1 },
                            onToggleManualPinMode = { pinToggles += 1 },
                            onSelectPoi = { poi -> poiState = poiState.copy(selectedPoi = poi) },
                            onClosePoiDetails = { poiState = poiState.copy(selectedPoi = null) },
                        ),
                )
            }
        }

        composeRule.onNodeWithTag("map_zoom_in").assertIsDisplayed()
        composeRule.onNodeWithTag("map_zoom_out").assertIsDisplayed()
        composeRule.onNodeWithTag("map_gps_button").assertIsDisplayed()
        composeRule.onNodeWithTag("map_manual_pin_button").assertIsDisplayed()

        nearestPois.forEachIndexed { index, expected ->
            composeRule.onNodeWithTag("poi_panel_toggle").performClick()
            composeRule.onNodeWithTag("poi_filter_panel").assertIsDisplayed()
            composeRule.onAllNodesWithTag("poi_nearest_item").assertCountEquals(5)
            // Map controls must not overlap the expanded panel or its rows.
            composeRule.onNodeWithTag("map_zoom_in").assertDoesNotExist()
            composeRule.onNodeWithTag("map_zoom_out").assertDoesNotExist()
            composeRule.onNodeWithTag("map_gps_button").assertDoesNotExist()
            composeRule.onNodeWithTag("map_manual_pin_button").assertDoesNotExist()

            // The right edge used to be covered by the "−" and position buttons.
            composeRule
                .onAllNodesWithTag("poi_nearest_item")[index]
                .performScrollTo()
                .performTouchInput { click(Offset(right - 4f, centerY)) }
            composeRule.waitForIdle()

            assertEquals(expected, poiState.selectedPoi)
            composeRule.onNodeWithTag("poi_detail_card").assertIsDisplayed()
            composeRule.onNodeWithTag("poi_filter_panel").assertDoesNotExist()
            composeRule.onNodeWithTag("poi_nearest_item").assertDoesNotExist()
            composeRule.onNodeWithTag("map_zoom_in").assertIsDisplayed()

            composeRule.onNodeWithTag("poi_close").performClick()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithTag("map_zoom_in").performClick()
        composeRule.onNodeWithTag("map_zoom_out").performClick()
        composeRule.onNodeWithTag("map_gps_button").performClick()
        composeRule.onNodeWithTag("map_manual_pin_button").performClick()

        assertEquals(1, zoomIns)
        assertEquals(1, zoomOuts)
        assertEquals(1, gpsRequests)
        assertEquals(1, pinToggles)
    }

    @Test
    fun poiNearestRowRetapOfSelectedPoiCollapsesPanelAndShowsDetailCard() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        val pharmacy = poi("poi/pharmacy", "Аптека «Дніпро»", PoiCategory.PHARMACY, 50.4510, 30.5234)
        var poiState by
            mutableStateOf(
                PoiLayerState(
                    status = PoiLayerStatus.Ready(importedCount = 7),
                    selectedPoi = pharmacy,
                    nearest = listOf(PoiDistance(pharmacy, distanceMeters = 100.0)),
                ),
            )

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(),
                    poiState = poiState,
                    actions =
                        MapScreenActions(
                            onSelectPoi = { poi -> poiState = poiState.copy(selectedPoi = poi) },
                            onClosePoiDetails = { poiState = poiState.copy(selectedPoi = null) },
                        ),
                )
            }
        }

        // POI A is already selected and its detail card is visible.
        composeRule.onNodeWithTag("poi_detail_card").assertIsDisplayed()

        // Expanding the panel hides the card without dropping the selection.
        composeRule.onNodeWithTag("poi_panel_toggle").performClick()
        composeRule.onNodeWithTag("poi_filter_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("poi_detail_card").assertDoesNotExist()

        // Tapping the already-selected POI's nearest row again must collapse
        // the panel and bring the card back, even though the selected id does
        // not change. (The map-marker re-tap path goes through
        // PoiLayerController.selectPoi and cannot be driven from
        // MapScreenContent tests; PoiLayerControllerTest covers its event.)
        composeRule.onAllNodesWithTag("poi_nearest_item")[0].performClick()
        composeRule.waitForIdle()

        assertEquals(pharmacy, poiState.selectedPoi)
        composeRule.onNodeWithTag("poi_filter_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("poi_detail_card").assertIsDisplayed()
    }

    @Test
    fun poiPanelExpandedHidesDetailCardUntilCategoryIsToggledOff() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        val pharmacy = poi("poi/pharmacy", "Аптека «Дніпро»", PoiCategory.PHARMACY, 50.4510, 30.5234)
        var poiState by
            mutableStateOf(
                PoiLayerState(
                    status = PoiLayerStatus.Ready(importedCount = 7),
                    selectedPoi = pharmacy,
                    nearest = listOf(PoiDistance(pharmacy, distanceMeters = 100.0)),
                ),
            )

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(),
                    poiState = poiState,
                    actions =
                        MapScreenActions(
                            onTogglePoiCategory = { category ->
                                val enabled =
                                    if (category in poiState.enabledCategories) {
                                        poiState.enabledCategories - category
                                    } else {
                                        poiState.enabledCategories + category
                                    }
                                val selected =
                                    poiState.selectedPoi?.takeUnless { poi ->
                                        !poiState.isLayerVisible || poi.category !in enabled
                                    }
                                poiState = poiState.copy(enabledCategories = enabled, selectedPoi = selected)
                            },
                            onClosePoiDetails = { poiState = poiState.copy(selectedPoi = null) },
                        ),
                )
            }
        }

        composeRule.onNodeWithTag("poi_detail_card").assertIsDisplayed()

        composeRule.onNodeWithTag("poi_panel_toggle").performClick()
        composeRule.onNodeWithTag("poi_filter_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("poi_detail_card").assertDoesNotExist()
        composeRule.onNodeWithTag("map_zoom_out").assertDoesNotExist()

        composeRule.onNodeWithTag("poi_filter_PHARMACY").performClick()
        composeRule.waitForIdle()
        assertNull(poiState.selectedPoi)

        composeRule.onNodeWithTag("poi_panel_toggle").performClick()
        composeRule.onNodeWithTag("poi_detail_card").assertDoesNotExist()
        composeRule.onNodeWithTag("map_zoom_in").assertIsDisplayed()
    }

    @Test
    fun poiPillAndStatusUseCappedCountWhenViewportQueryWasTruncated() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AndroidGraphicFactory.createInstance(app)
        val sample = poi("poi/capped", "Аптека", PoiCategory.PHARMACY, 50.4501, 30.5234)
        val capped =
            PoiCluster(
                pois = List(PoiDefaults.VIEWPORT_LIMIT) { index -> sample.copy(id = "poi/capped-$index") },
                center = sample.location,
                dominantCategory = PoiCategory.PHARMACY,
            )

        composeRule.setContent {
            StozharTheme {
                MapScreenContent(
                    state = readyState(),
                    poiState =
                        PoiLayerState(
                            status = PoiLayerStatus.Ready(importedCount = 33_722),
                            clusters = listOf(capped),
                            isViewportTruncated = true,
                        ),
                    actions = MapScreenActions(),
                )
            }
        }

        composeRule.onNodeWithText("POI · 3000+").assertIsDisplayed()

        composeRule.onNodeWithTag("poi_panel_toggle").performClick()
        composeRule.onNodeWithText("POI у видимій області: 3000+").assertIsDisplayed()
    }

    private fun readyState(zoomLevel: Int = 10): MapEngineState.Ready =
        MapEngineState.Ready(
            position = MapCameraPosition(MapDefaults.UkraineCenter, zoomLevel = zoomLevel),
            mapFilePath = "/data/files/packs/map-ukraine/ukraine.map",
            theme = MapTheme.DARK,
        )

    private fun poi(
        id: String,
        name: String,
        category: PoiCategory,
        latitude: Double,
        longitude: Double,
    ): Poi =
        Poi(
            id = id,
            name = name,
            category = category,
            location = GeoPoint(latitude, longitude),
            sourceId = PoiDefaults.SOURCE_ID,
        )
}
