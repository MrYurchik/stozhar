package ua.stozhar.feature.map

import android.content.Context
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mapsforge.map.android.view.MapView
import ua.stozhar.core.ui.power.PowerSaveSettings
import ua.stozhar.core.ui.theme.StozharDimens

/** Share of the map viewport the expanded POI panel may occupy before it scrolls. */
private const val PANEL_MAX_HEIGHT_FRACTION = 0.7f

/** Share of the map viewport the expanded search panel may occupy below stacked pills. */
private const val SEARCH_PANEL_MAX_HEIGHT_FRACTION = 0.48f

/** Bottom padding keeping expanded top panels strictly above the OSM attribution badge. */
private val ATTRIBUTION_CLEARANCE = 56.dp

/**
 * Top-level Map tab screen hosting the offline Mapsforge engine behind
 * [MapEngine], platform-only GPS positioning (no Google Play Services), and
 * manual position pinning for GPS jamming scenarios.
 *
 * Battery saver mode (APP-504) lowers the GPS update cadence as soon as it is
 * toggled: the live listener is re-registered with the power-save interval
 * without stopping tracking.
 */
@Suppress("LongMethod")
@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    powerSaveSettings: PowerSaveSettings? = null,
) {
    val context = LocalContext.current
    val locator = remember(context) { MapPackLocator.from(context) }
    val engine = remember(context) { MapsforgeMapEngine(context) }
    val positionController = remember { PositionStateController() }
    val poiController = remember { PoiLayerController() }
    val poiRepository = remember(context) { PoiRepositoryProvider.get(context) }
    val shelterController = remember { ShelterLayerController() }
    val shelterRepository = remember(context) { ShelterRepositoryProvider.get(context) }
    val placeSearchController = remember { PlaceSearchController() }
    val placeSearchRepository = remember(context) { PlaceSearchRepositoryProvider.get(context) }
    val routePackLocator = remember(context) { RoutePackLocator.from(context) }
    val routingController = remember { RoutingController() }
    val bookmarkController = remember { BookmarkController() }
    val bookmarkRepository = remember(context) { BookmarkRepositoryProvider.get(context) }
    val coroutineScope = rememberCoroutineScope()
    val routeEngine =
        remember(routePackLocator) {
            BRouterEngine(
                segmentDirProvider = routePackLocator::segmentsDir,
                profilesDirProvider = routePackLocator::profilesDir,
                tileLocator = routePackLocator,
            )
        }
    val resolvedPowerSave = powerSaveSettings ?: remember(context) { PowerSaveSettings.create(context) }
    val powerSaveEnabled by resolvedPowerSave.enabled.collectAsStateWithLifecycle()
    val locationSource = rememberLocationSource(context, positionController, powerSaveEnabled)
    val state by engine.state.collectAsStateWithLifecycle()
    val positionState by positionController.state.collectAsStateWithLifecycle()
    val poiState by poiController.state.collectAsStateWithLifecycle()
    val shelterState by shelterController.state.collectAsStateWithLifecycle()
    val searchState by placeSearchController.state.collectAsStateWithLifecycle()
    val routingState by routingController.state.collectAsStateWithLifecycle()
    val bookmarkState by bookmarkController.state.collectAsStateWithLifecycle()
    var poiImportAttempt by remember { mutableIntStateOf(0) }
    var shelterRefreshAttempt by remember { mutableIntStateOf(0) }
    var settlementImportAttempt by remember { mutableIntStateOf(0) }
    val exportGpxLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument(BookmarkDefaults.GPX_MIME_TYPE),
        ) { uri ->
            if (uri != null) {
                coroutineScope.launch {
                    exportBookmarksToUri(
                        contentResolver = context.contentResolver,
                        uri = uri,
                        bookmarkRepository = bookmarkRepository,
                        bookmarkController = bookmarkController,
                    )
                }
            }
        }
    val importGpxLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                coroutineScope.launch {
                    importBookmarksFromUri(
                        contentResolver = context.contentResolver,
                        uri = uri,
                        bookmarkRepository = bookmarkRepository,
                        bookmarkController = bookmarkController,
                    )
                }
            }
        }
    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) { results ->
            if (results.values.any { it }) {
                positionController.setFollowGps(true)
                locationSource.start()
            } else {
                positionController.onPermissionDenied()
            }
        }

    LaunchedEffect(powerSaveEnabled, locationSource) {
        locationSource.refreshCadence()
    }
    MapScreenEffects(engine, locator, positionController, locationSource, positionState)
    PoiLayerEffects(
        engine = engine,
        poiRepository = poiRepository,
        poiController = poiController,
        state = state,
        positionState = positionState,
        poiState = poiState,
        poiImportAttempt = poiImportAttempt,
        shelterController = shelterController,
        bookmarkController = bookmarkController,
    )
    ShelterLayerEffects(
        engine = engine,
        shelterRepository = shelterRepository,
        shelterController = shelterController,
        state = state,
        positionState = positionState,
        shelterState = shelterState,
        shelterRefreshAttempt = shelterRefreshAttempt,
        poiController = poiController,
        bookmarkController = bookmarkController,
    )
    PlaceSearchEffects(
        placeSearchRepository = placeSearchRepository,
        placeSearchController = placeSearchController,
        searchState = searchState,
        importAttempt = settlementImportAttempt,
    )
    RouteLayerEffects(
        engine = engine,
        routePackLocator = routePackLocator,
        routeEngine = routeEngine,
        routingController = routingController,
        routingState = routingState,
        onPrepareAssets = {
            withContext(Dispatchers.IO) {
                RoutePackLocator.ensureBundledAssets(context, routePackLocator.profilesDir())
            }
        },
    )
    BookmarkLayerEffects(
        engine = engine,
        bookmarkRepository = bookmarkRepository,
        bookmarkController = bookmarkController,
        poiController = poiController,
        shelterController = shelterController,
        bookmarkState = bookmarkState,
    )

    val actions =
        remember(
            engine,
            locator,
            positionController,
            locationSource,
            permissionLauncher,
            poiController,
            shelterController,
            placeSearchController,
            routingController,
            bookmarkController,
            bookmarkRepository,
            coroutineScope,
            exportGpxLauncher,
            importGpxLauncher,
        ) {
            buildMapScreenActions(
                engine = engine,
                locator = locator,
                positionController = positionController,
                locationSource = locationSource,
                poiController = poiController,
                shelterController = shelterController,
                placeSearchController = placeSearchController,
                routingController = routingController,
                bookmarkController = bookmarkController,
                onRetryPoiImport = { poiImportAttempt += 1 },
                onRefreshShelters = { shelterRefreshAttempt += 1 },
                onRetrySettlementImport = { settlementImportAttempt += 1 },
                onSaveBookmark = { bookmark ->
                    coroutineScope.launch {
                        saveBookmarkWithFeedback(
                            bookmark = bookmark,
                            bookmarkRepository = bookmarkRepository,
                            bookmarkController = bookmarkController,
                        )
                    }
                },
                onDeleteBookmark = { bookmark ->
                    coroutineScope.launch {
                        deleteBookmarkWithFeedback(
                            bookmark = bookmark,
                            bookmarkRepository = bookmarkRepository,
                            bookmarkController = bookmarkController,
                        )
                    }
                },
                onExportBookmarksGpx = {
                    exportGpxLauncher.launch(BookmarkDefaults.GPX_FILE_NAME)
                },
                onImportBookmarksGpx = {
                    importGpxLauncher.launch(arrayOf("*/*"))
                },
                requestPermissions = { permissionLauncher.launch(AndroidGpsLocationSource.REQUIRED_PERMISSIONS) },
            )
        }

    MapScreenContent(
        state = state,
        actions = actions,
        positionState = positionState,
        poiState = poiState,
        shelterState = shelterState,
        searchState = searchState,
        routingState = routingState,
        bookmarkState = bookmarkState,
        modifier = modifier,
    )
}

@Composable
private fun rememberLocationSource(
    context: Context,
    positionController: PositionStateController,
    powerSaveEnabled: Boolean,
): AndroidGpsLocationSource {
    // The location source outlives recompositions, so its cadence predicate
    // reads the latest mode through a State instead of a captured boolean.
    val latestPowerSave = rememberUpdatedState(powerSaveEnabled)
    return remember(context, positionController) {
        createLocationSource(context, positionController) { latestPowerSave.value }
    }
}

@Composable
private fun MapScreenEffects(
    engine: MapsforgeMapEngine,
    locator: MapPackLocator,
    positionController: PositionStateController,
    locationSource: AndroidGpsLocationSource,
    positionState: PositionState,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(engine, locator) {
        engine.loadMap(locator.ukraineMapFile())
    }
    LaunchedEffect(engine, positionController) {
        engine.positionOverlay.onMapTapListener = positionController::placeManualPosition
    }
    LaunchedEffect(engine, positionState) {
        engine.positionOverlay.update(positionState)
        val gpsFix = (positionState.gpsStatus as? GpsStatus.Tracking)?.fix
        if (positionState.followGps && positionState.manualPosition == null && gpsFix != null) {
            engine.setCenter(gpsFix.point)
            positionController.setFollowGps(false)
        }
    }
    DisposableEffect(lifecycleOwner, locationSource, positionController) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> handleLocationResume(locationSource, positionController)
                    Lifecycle.Event.ON_PAUSE -> locationSource.stop()
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            locationSource.stop()
        }
    }
    DisposableEffect(engine) {
        onDispose {
            engine.positionOverlay.onMapTapListener = null
            engine.routeOverlay.onMapTapListener = null
            engine.bookmarkOverlay.onBookmarkTapListener = null
            engine.bookmarkOverlay.onMapTapListener = null
            engine.poiOverlay.onPoiTapListener = null
            engine.shelterOverlay.onShelterTapListener = null
            engine.release()
        }
    }
}

/**
 * Stateless map viewport and overlay UI, exposed for tests and previews.
 */
@Suppress("LongParameterList")
@Composable
internal fun MapScreenContent(
    state: MapEngineState,
    actions: MapScreenActions,
    modifier: Modifier = Modifier,
    positionState: PositionState = PositionState(),
    poiState: PoiLayerState = PoiLayerState(),
    shelterState: ShelterLayerState = ShelterLayerState(),
    searchState: PlaceSearchState = PlaceSearchState(),
    routingState: RoutingState = RoutingState(),
    bookmarkState: BookmarkLayerState = BookmarkLayerState(),
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        when (state) {
            MapEngineState.Idle,
            MapEngineState.Loading,
            -> {
                MapLoadingState()
            }

            is MapEngineState.MissingMap -> {
                MapMissingState(
                    expectedPath = state.expectedPath,
                    onRetry = actions.onRetry,
                )
            }

            is MapEngineState.Error -> {
                MapErrorState(
                    message = state.message,
                    onRetry = actions.onRetry,
                )
            }

            is MapEngineState.Ready -> {
                MapReadyViewport(
                    state = state,
                    positionState = positionState,
                    poiState = poiState,
                    shelterState = shelterState,
                    searchState = searchState,
                    routingState = routingState,
                    bookmarkState = bookmarkState,
                    actions = actions,
                )
            }
        }
    }
}

@Composable
private fun MapLoadingState() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(StozharDimens.ScreenPadding)
                .testTag("map_loading"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.map_loading),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MapMissingState(
    expectedPath: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(StozharDimens.ScreenPadding)
                .testTag("map_missing"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.map_missing_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.map_missing_body, MapDefaults.MAP_FILE_NAME),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.map_missing_path_label, expectedPath),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(StozharDimens.SectionSpacing))
        Button(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
        ) {
            Text(text = stringResource(R.string.map_retry))
        }
        Spacer(modifier = Modifier.height(StozharDimens.SectionSpacing))
        OsmAttributionBadge()
    }
}

@Composable
private fun MapErrorState(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(StozharDimens.ScreenPadding)
                .testTag("map_error"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.map_error_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.map_error_body, message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(StozharDimens.SectionSpacing))
        Button(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
        ) {
            Text(text = stringResource(R.string.map_retry))
        }
    }
}

@Suppress("LongMethod", "LongParameterList", "CyclomaticComplexMethod")
@Composable
private fun MapReadyViewport(
    state: MapEngineState.Ready,
    positionState: PositionState,
    poiState: PoiLayerState,
    shelterState: ShelterLayerState,
    searchState: PlaceSearchState,
    routingState: RoutingState,
    bookmarkState: BookmarkLayerState,
    actions: MapScreenActions,
) {
    var poiPanelExpanded by rememberSaveable { mutableStateOf(false) }
    var shelterPanelExpanded by rememberSaveable { mutableStateOf(false) }
    var searchPanelExpanded by rememberSaveable { mutableStateOf(false) }
    var routePanelExpanded by rememberSaveable { mutableStateOf(false) }
    var bookmarkPanelExpanded by rememberSaveable { mutableStateOf(false) }
    val anyPanelExpanded =
        poiPanelExpanded || shelterPanelExpanded || searchPanelExpanded || routePanelExpanded || bookmarkPanelExpanded
    LaunchedEffect(poiState.selectionEvent) {
        if (poiState.selectionEvent > 0L) {
            poiPanelExpanded = false
        }
    }
    LaunchedEffect(shelterState.selectionEvent) {
        if (shelterState.selectionEvent > 0L) {
            shelterPanelExpanded = false
        }
    }
    LaunchedEffect(routingState.pickTarget) {
        if (routingState.pickTarget != null) {
            routePanelExpanded = false
        }
    }
    LaunchedEffect(bookmarkState.isPickingLocation) {
        if (bookmarkState.isPickingLocation) {
            bookmarkPanelExpanded = false
        }
    }
    LaunchedEffect(bookmarkState.selectionEvent) {
        if (bookmarkState.selectionEvent > 0L) {
            bookmarkPanelExpanded = false
        }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        MapViewHost(
            attachMapView = actions.attachMapView,
            detachMapView = actions.detachMapView,
        )
        MapTopOverlays(
            state = state,
            positionState = positionState,
            poiState = poiState,
            shelterState = shelterState,
            searchState = searchState,
            routingState = routingState,
            bookmarkState = bookmarkState,
            actions = actions,
            poiPanelExpanded = poiPanelExpanded,
            onPoiPanelExpandedChange = { expanded ->
                poiPanelExpanded = expanded
                if (expanded) {
                    shelterPanelExpanded = false
                    searchPanelExpanded = false
                    routePanelExpanded = false
                    bookmarkPanelExpanded = false
                }
            },
            shelterPanelExpanded = shelterPanelExpanded,
            onShelterPanelExpandedChange = { expanded ->
                shelterPanelExpanded = expanded
                if (expanded) {
                    poiPanelExpanded = false
                    searchPanelExpanded = false
                    routePanelExpanded = false
                    bookmarkPanelExpanded = false
                }
            },
            searchPanelExpanded = searchPanelExpanded,
            onSearchPanelExpandedChange = { expanded ->
                searchPanelExpanded = expanded
                if (expanded) {
                    poiPanelExpanded = false
                    shelterPanelExpanded = false
                    routePanelExpanded = false
                    bookmarkPanelExpanded = false
                }
            },
            routePanelExpanded = routePanelExpanded,
            onRoutePanelExpandedChange = { expanded ->
                routePanelExpanded = expanded
                if (expanded) {
                    poiPanelExpanded = false
                    shelterPanelExpanded = false
                    searchPanelExpanded = false
                    bookmarkPanelExpanded = false
                }
            },
            bookmarkPanelExpanded = bookmarkPanelExpanded,
            onBookmarkPanelExpandedChange = { expanded ->
                bookmarkPanelExpanded = expanded
                if (expanded) {
                    poiPanelExpanded = false
                    shelterPanelExpanded = false
                    searchPanelExpanded = false
                    routePanelExpanded = false
                }
            },
            panelMaxHeight = maxHeight * PANEL_MAX_HEIGHT_FRACTION,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(bottom = ATTRIBUTION_CLEARANCE),
        )
        if (!anyPanelExpanded) {
            MapZoomControls(
                onZoomIn = actions.onZoomIn,
                onZoomOut = actions.onZoomOut,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
            MapPositionControls(
                isManualPinMode = positionState.isManualPinMode,
                onRequestGps = actions.onRequestGps,
                onToggleManualPinMode = actions.onToggleManualPinMode,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
        OsmAttributionBadge(
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
        )
        if (!anyPanelExpanded) {
            PoiDetailOverlay(
                poiState = poiState,
                positionState = positionState,
                actions = actions,
            )
            ShelterDetailOverlay(
                shelterState = shelterState,
                positionState = positionState,
                actions = actions,
            )
            bookmarkState.selectedBookmark?.let { selected ->
                BookmarkDetailCard(
                    bookmark = selected,
                    onShowOnMap = { actions.onShowBookmarkOnMap(selected) },
                    onEdit = { actions.onEditBookmark(selected) },
                    onDelete = { actions.onDeleteBookmark(selected) },
                    onClose = actions.onCloseBookmarkDetails,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = ATTRIBUTION_CLEARANCE),
                )
            }
        }
        if (bookmarkState.isEditorOpen) {
            BookmarkEditorDialog(
                editingBookmark = bookmarkState.editingBookmark,
                initialPoint = bookmarkState.editorInitialPoint ?: state.position.center,
                onSave = actions.onSaveBookmark,
                onDismiss = actions.onDismissBookmarkEditor,
            )
        }
    }
}

@Suppress("LongMethod", "LongParameterList")
@Composable
private fun MapTopOverlays(
    state: MapEngineState.Ready,
    positionState: PositionState,
    poiState: PoiLayerState,
    shelterState: ShelterLayerState,
    searchState: PlaceSearchState,
    routingState: RoutingState,
    bookmarkState: BookmarkLayerState,
    actions: MapScreenActions,
    poiPanelExpanded: Boolean,
    onPoiPanelExpandedChange: (Boolean) -> Unit,
    shelterPanelExpanded: Boolean,
    onShelterPanelExpandedChange: (Boolean) -> Unit,
    searchPanelExpanded: Boolean,
    onSearchPanelExpandedChange: (Boolean) -> Unit,
    routePanelExpanded: Boolean,
    onRoutePanelExpandedChange: (Boolean) -> Unit,
    bookmarkPanelExpanded: Boolean,
    onBookmarkPanelExpandedChange: (Boolean) -> Unit,
    panelMaxHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MapTopStatusBar(
            zoomLevel = state.position.zoomLevel,
            theme = state.theme,
            onToggleTheme = { actions.onToggleTheme(state.theme) },
        )
        MapPositionStatusBanner(
            positionState = positionState,
            onClearManualPin = actions.onClearManualPin,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        if (positionState.isManualPinMode) {
            ManualPinModeBar(
                onPinAtCenter = actions.onPinAtCenter,
                onCancel = actions.onCancelManualPinMode,
            )
        }
        routingState.pickTarget?.let { target ->
            RoutePickModeBar(
                target = target,
                onCancel = actions.onCancelRoutePick,
            )
        }
        if (bookmarkState.isPickingLocation) {
            BookmarkPickModeBar(
                onCancel = actions.onCancelBookmarkPick,
            )
        }
        PoiControls(
            poiState = poiState,
            expanded = poiPanelExpanded,
            onExpandedChange = onPoiPanelExpandedChange,
            onTogglePoiLayer = actions.onTogglePoiLayer,
            onToggleCategory = actions.onTogglePoiCategory,
            onSelectPoi = { poi ->
                onPoiPanelExpandedChange(false)
                actions.onSelectPoi(poi)
            },
            onRetryImport = actions.onRetryPoiImport,
            panelMaxHeight = panelMaxHeight,
            modifier = if (poiPanelExpanded) Modifier.weight(1f, fill = false) else Modifier,
        )
        ShelterPanelPill(
            shelterState = shelterState,
            expanded = shelterPanelExpanded,
            onToggle = { onShelterPanelExpandedChange(!shelterPanelExpanded) },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        if (shelterPanelExpanded) {
            ShelterFilterPanel(
                shelterState = shelterState,
                onToggleLayer = actions.onToggleShelterLayer,
                onToggleKind = actions.onToggleShelterKind,
                onSelectShelter = { shelter ->
                    onShelterPanelExpandedChange(false)
                    actions.onSelectShelter(shelter)
                },
                onRefresh = actions.onRefreshShelters,
                panelMaxHeight = panelMaxHeight,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        PlaceSearchPill(
            expanded = searchPanelExpanded,
            onToggle = { onSearchPanelExpandedChange(!searchPanelExpanded) },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        if (searchPanelExpanded) {
            PlaceSearchPanel(
                searchState = searchState,
                onQueryChange = actions.onSearchQueryChange,
                onClearQuery = actions.onClearSearchQuery,
                onSelectResult = { result ->
                    onSearchPanelExpandedChange(false)
                    actions.onSelectSearchResult(result)
                },
                onRetryImport = actions.onRetrySettlementImport,
                panelMaxHeight = panelMaxHeight * (SEARCH_PANEL_MAX_HEIGHT_FRACTION / PANEL_MAX_HEIGHT_FRACTION),
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        RoutePanelPill(
            routingState = routingState,
            expanded = routePanelExpanded,
            onToggle = { onRoutePanelExpandedChange(!routePanelExpanded) },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        if (routePanelExpanded) {
            RoutePanel(
                routingState = routingState,
                currentPosition = positionState.effectivePosition,
                onSelectProfile = actions.onSelectRouteProfile,
                onPickStartOnMap = actions.onPickRouteStart,
                onPickEndOnMap = actions.onPickRouteEnd,
                onUseCurrentPositionAsStart = actions.onUseCurrentPositionAsRouteStart,
                onSwapEndpoints = actions.onSwapRouteEndpoints,
                onClearRoute = actions.onClearRoute,
                panelMaxHeight = panelMaxHeight * (SEARCH_PANEL_MAX_HEIGHT_FRACTION / PANEL_MAX_HEIGHT_FRACTION),
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        BookmarkPanelPill(
            bookmarkState = bookmarkState,
            expanded = bookmarkPanelExpanded,
            onToggle = { onBookmarkPanelExpandedChange(!bookmarkPanelExpanded) },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        if (bookmarkPanelExpanded) {
            BookmarkPanel(
                bookmarkState = bookmarkState,
                onAddAtCenter = {
                    onBookmarkPanelExpandedChange(false)
                    actions.onAddBookmarkAtCenter()
                },
                onPickOnMap = actions.onPickBookmarkLocation,
                onExportGpx = actions.onExportBookmarksGpx,
                onImportGpx = actions.onImportBookmarksGpx,
                onSelectBookmark = { bookmark ->
                    onBookmarkPanelExpandedChange(false)
                    actions.onSelectBookmark(bookmark)
                },
                onEditBookmark = actions.onEditBookmark,
                onDeleteBookmark = actions.onDeleteBookmark,
                panelMaxHeight = panelMaxHeight * (SEARCH_PANEL_MAX_HEIGHT_FRACTION / PANEL_MAX_HEIGHT_FRACTION),
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

@Composable
private fun MapViewHost(
    attachMapView: (MapView) -> Unit,
    detachMapView: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    AndroidView(
        factory = { context ->
            MapView(context).apply {
                layoutParams =
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                attachMapView(this)
            }
        },
        modifier = Modifier.fillMaxSize().testTag("map_view"),
    )

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_DESTROY) {
                    detachMapView()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            detachMapView()
        }
    }
}
