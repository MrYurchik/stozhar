package ua.stozhar.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

/**
 * Side effects wiring the POI layer into the map screen: one-time pack import,
 * debounced viewport/nearest queries, marker overlay updates and tap handling.
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
internal fun PoiLayerEffects(
    engine: MapsforgeMapEngine,
    poiRepository: PoiRepository,
    poiController: PoiLayerController,
    state: MapEngineState,
    positionState: PositionState,
    poiState: PoiLayerState,
    poiImportAttempt: Int,
    shelterController: ShelterLayerController,
    bookmarkController: BookmarkController,
) {
    LaunchedEffect(poiRepository, poiImportAttempt) {
        poiController.setStatus(PoiLayerStatus.Importing)
        val nextStatus =
            when (val outcome = poiRepository.importIfNeeded()) {
                is PoiImportOutcome.Ready -> PoiLayerStatus.Ready(outcome.count)
                PoiImportOutcome.PackMissing -> PoiLayerStatus.PackMissing
                is PoiImportOutcome.Failed -> PoiLayerStatus.Error(outcome.message)
            }
        poiController.setStatus(nextStatus)
    }
    LaunchedEffect(
        engine,
        poiRepository,
        poiController,
        state,
        poiState.status,
        poiState.enabledCategories,
        poiState.isLayerVisible,
        positionState.effectivePosition,
    ) {
        val ready = state as? MapEngineState.Ready
        if (ready == null || poiState.status !is PoiLayerStatus.Ready || !poiState.isLayerVisible) {
            poiController.clearClusters()
            poiController.setNearest(emptyList())
            return@LaunchedEffect
        }
        delay(PoiDefaults.VIEWPORT_DEBOUNCE_MS)
        val categories = poiState.enabledCategories
        if (categories.isEmpty()) {
            poiController.clearClusters()
            poiController.setNearest(emptyList())
            return@LaunchedEffect
        }
        val center = ready.position.center
        var bounds = engine.poiOverlay.visibleBounds()
        if (bounds == null) {
            delay(PoiDefaults.VIEWPORT_DEBOUNCE_MS)
            bounds = engine.poiOverlay.visibleBounds()
        }
        val viewport =
            if (bounds != null) {
                poiRepository.queryViewport(bounds, categories, center)
            } else {
                PoiViewportResult(emptyList(), truncated = false)
            }
        poiController.updateClusters(viewport.pois, ready.position.zoomLevel, viewport.truncated)
        val position = positionState.effectivePosition
        val nearest =
            if (position != null) {
                poiRepository.nearest(
                    center = position,
                    categories = categories,
                    radiusMeters = PoiDefaults.NEAREST_RADIUS_METERS,
                    limit = PoiDefaults.PANEL_NEAREST_LIMIT,
                )
            } else {
                emptyList()
            }
        poiController.setNearest(nearest)
    }
    LaunchedEffect(engine, poiController, shelterController, bookmarkController) {
        engine.poiOverlay.onPoiTapListener = { cluster ->
            val single = cluster.singlePoi
            if (single != null) {
                shelterController.selectShelter(null)
                bookmarkController.clearSelection()
                poiController.selectPoi(single)
            } else {
                engine.setCenter(cluster.center)
                val zoom =
                    (engine.state.value as? MapEngineState.Ready)?.position?.zoomLevel ?: MapDefaults.DEFAULT_ZOOM
                engine.setZoom(zoom + PoiDefaults.CLUSTER_ZOOM_STEP)
            }
        }
    }
    LaunchedEffect(engine, poiState.isLayerVisible, poiState.clusters, poiState.selectedPoi) {
        val clusters = if (poiState.isLayerVisible) poiState.clusters else emptyList()
        engine.poiOverlay.update(clusters, poiState.selectedPoi?.id)
    }
}
