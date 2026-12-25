package ua.stozhar.feature.map

import android.content.Context

/** Creates a platform-only [AndroidGpsLocationSource] wired to [positionController]. */
internal fun createLocationSource(
    context: Context,
    positionController: PositionStateController,
    powerSaveEnabled: () -> Boolean = { false },
): AndroidGpsLocationSource =
    AndroidGpsLocationSource(
        context = context,
        powerSaveEnabled = powerSaveEnabled,
        callbacks =
            object : GpsLocationCallbacks {
                override fun onPermissionDenied() = positionController.onPermissionDenied()

                override fun onSearching() = positionController.onSearching()

                override fun onProviderDisabled() = positionController.onProviderDisabled()

                override fun onProviderEnabled() = positionController.onProviderEnabled()

                override fun onUnavailable(reason: String) = positionController.onUnavailable(reason)

                override fun onLocationFix(fix: LocationFix) = positionController.onLocationFix(fix)
            },
    )

/** Starts or stops GPS tracking when the host screen resumes based on live permissions. */
internal fun handleLocationResume(
    locationSource: AndroidGpsLocationSource,
    positionController: PositionStateController,
) {
    val status = positionController.state.value.gpsStatus
    if (locationSource.hasLocationPermission()) {
        locationSource.start()
    } else if (status is GpsStatus.Tracking || status is GpsStatus.Searching) {
        locationSource.stop()
        positionController.onPermissionDenied()
    }
}

/** Builds stateless UI callbacks connecting [MapScreenContent] to map and GPS engines. */
@Suppress("LongMethod", "LongParameterList")
internal fun buildMapScreenActions(
    engine: MapsforgeMapEngine,
    locator: MapPackLocator,
    positionController: PositionStateController,
    locationSource: AndroidGpsLocationSource,
    requestPermissions: () -> Unit,
    poiController: PoiLayerController,
    shelterController: ShelterLayerController,
    placeSearchController: PlaceSearchController,
    routingController: RoutingController,
    bookmarkController: BookmarkController,
    onRetryPoiImport: () -> Unit,
    onRefreshShelters: () -> Unit,
    onRetrySettlementImport: () -> Unit,
    onSaveBookmark: (MapBookmark) -> Unit,
    onDeleteBookmark: (MapBookmark) -> Unit,
    onExportBookmarksGpx: () -> Unit,
    onImportBookmarksGpx: () -> Unit,
): MapScreenActions =
    MapScreenActions(
        onRetry = { engine.loadMap(locator.ukraineMapFile()) },
        onZoomIn = engine::zoomIn,
        onZoomOut = engine::zoomOut,
        onToggleTheme = { currentTheme ->
            val next = if (currentTheme == MapTheme.DARK) MapTheme.LIGHT else MapTheme.DARK
            engine.setTheme(next)
        },
        onRequestGps = {
            handleRequestGps(engine, positionController, locationSource, requestPermissions)
        },
        onToggleManualPinMode = {
            val enabled = !positionController.state.value.isManualPinMode
            if (enabled) {
                routingController.setPickTarget(null)
                bookmarkController.cancelPickingLocation()
            }
            positionController.setManualPinMode(enabled)
        },
        onPinAtCenter = {
            val center =
                (engine.state.value as? MapEngineState.Ready)?.position?.center
                    ?: MapDefaults.UkraineCenter
            positionController.placeManualPosition(center)
        },
        onCancelManualPinMode = { positionController.setManualPinMode(false) },
        onClearManualPin = { positionController.clearManualPosition() },
        onTogglePoiLayer = {
            poiController.setLayerVisible(!poiController.state.value.isLayerVisible)
        },
        onTogglePoiCategory = poiController::toggleCategory,
        onSelectPoi = { poi ->
            shelterController.selectShelter(null)
            bookmarkController.clearSelection()
            poiController.selectPoi(poi)
        },
        onShowPoiOnMap = { poi ->
            engine.setCenter(poi.location)
            val zoom =
                (engine.state.value as? MapEngineState.Ready)?.position?.zoomLevel ?: MapDefaults.DEFAULT_ZOOM
            if (zoom < PoiDefaults.POI_FOCUS_ZOOM) {
                engine.setZoom(PoiDefaults.POI_FOCUS_ZOOM)
            }
        },
        onClosePoiDetails = { poiController.selectPoi(null) },
        onRetryPoiImport = onRetryPoiImport,
        onToggleShelterLayer = {
            shelterController.setLayerVisible(!shelterController.state.value.isLayerVisible)
        },
        onToggleShelterKind = shelterController::toggleKind,
        onSelectShelter = { shelter ->
            poiController.selectPoi(null)
            bookmarkController.clearSelection()
            shelterController.selectShelter(shelter)
        },
        onShowShelterOnMap = { shelter ->
            engine.setCenter(shelter.location)
            val zoom =
                (engine.state.value as? MapEngineState.Ready)?.position?.zoomLevel ?: MapDefaults.DEFAULT_ZOOM
            if (zoom < ShelterDefaults.SHELTER_FOCUS_ZOOM) {
                engine.setZoom(ShelterDefaults.SHELTER_FOCUS_ZOOM)
            }
        },
        onCloseShelterDetails = { shelterController.selectShelter(null) },
        onRefreshShelters = onRefreshShelters,
        onSearchQueryChange = placeSearchController::onQueryChange,
        onClearSearchQuery = placeSearchController::clearQuery,
        onSelectSearchResult = { result ->
            engine.setCenter(result.location)
            engine.setZoom(result.targetZoom)
            if (result is PlaceSearchResult.PoiItem) {
                shelterController.selectShelter(null)
                poiController.selectPoi(result.poi)
            }
        },
        onRetrySettlementImport = onRetrySettlementImport,
        onSelectRouteProfile = routingController::setProfile,
        onPickRouteStart = {
            positionController.setManualPinMode(false)
            bookmarkController.cancelPickingLocation()
            routingController.setPickTarget(RoutePointTarget.START)
        },
        onPickRouteEnd = {
            positionController.setManualPinMode(false)
            bookmarkController.cancelPickingLocation()
            routingController.setPickTarget(RoutePointTarget.END)
        },
        onCancelRoutePick = { routingController.setPickTarget(null) },
        onUseCurrentPositionAsRouteStart = {
            positionController.state.value.effectivePosition?.let { point ->
                routingController.setStart(point)
            }
        },
        onSwapRouteEndpoints = routingController::swapEndpoints,
        onClearRoute = routingController::clearRoute,
        onAddBookmarkAtCenter = {
            val center =
                (engine.state.value as? MapEngineState.Ready)?.position?.center
                    ?: MapDefaults.UkraineCenter
            bookmarkController.openCreateEditor(center)
        },
        onPickBookmarkLocation = {
            positionController.setManualPinMode(false)
            routingController.setPickTarget(null)
            bookmarkController.startPickingLocation()
        },
        onCancelBookmarkPick = bookmarkController::cancelPickingLocation,
        onSelectBookmark = { bookmark ->
            poiController.selectPoi(null)
            shelterController.selectShelter(null)
            bookmarkController.selectBookmark(bookmark)
            engine.setCenter(bookmark.point)
        },
        onShowBookmarkOnMap = { bookmark ->
            engine.setCenter(bookmark.point)
            val zoom =
                (engine.state.value as? MapEngineState.Ready)?.position?.zoomLevel ?: MapDefaults.DEFAULT_ZOOM
            if (zoom < PoiDefaults.POI_FOCUS_ZOOM) {
                engine.setZoom(PoiDefaults.POI_FOCUS_ZOOM)
            }
        },
        onEditBookmark = bookmarkController::openEditEditor,
        onDeleteBookmark = onDeleteBookmark,
        onSaveBookmark = onSaveBookmark,
        onDismissBookmarkEditor = bookmarkController::dismissEditor,
        onCloseBookmarkDetails = bookmarkController::clearSelection,
        onExportBookmarksGpx = onExportBookmarksGpx,
        onImportBookmarksGpx = onImportBookmarksGpx,
        attachMapView = engine::attachMapView,
        detachMapView = engine::detachMapView,
    )

private fun handleRequestGps(
    engine: MapsforgeMapEngine,
    positionController: PositionStateController,
    locationSource: AndroidGpsLocationSource,
    requestPermissions: () -> Unit,
) {
    if (!locationSource.hasLocationPermission()) {
        requestPermissions()
        return
    }
    positionController.clearManualPosition()
    positionController.setFollowGps(true)
    locationSource.start()
    val currentFix = (positionController.state.value.gpsStatus as? GpsStatus.Tracking)?.fix ?: return
    engine.setCenter(currentFix.point)
    val currentZoom = (engine.state.value as? MapEngineState.Ready)?.position?.zoomLevel
    if (currentZoom != null && currentZoom < PositionDefaults.FOCUS_ZOOM_LEVEL) {
        engine.setZoom(PositionDefaults.FOCUS_ZOOM_LEVEL)
    }
    positionController.setFollowGps(false)
}
