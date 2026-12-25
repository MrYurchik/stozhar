package ua.stozhar.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

/**
 * Side effects wiring the CP-3 approved shelters layer into the map screen:
 * offline-first local load, explicit allowlist refresh, debounced viewport
 * and nearest queries, marker overlay updates and tap handling.
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
internal fun ShelterLayerEffects(
    engine: MapsforgeMapEngine,
    shelterRepository: ShelterRepository,
    shelterController: ShelterLayerController,
    state: MapEngineState,
    positionState: PositionState,
    shelterState: ShelterLayerState,
    shelterRefreshAttempt: Int,
    poiController: PoiLayerController,
    bookmarkController: BookmarkController,
) {
    LaunchedEffect(shelterRepository, shelterRefreshAttempt) {
        loadShelters(shelterRepository, shelterController, shelterRefreshAttempt)
    }
    LaunchedEffect(
        engine,
        shelterRepository,
        shelterController,
        state,
        shelterState.status,
        shelterState.enabledKinds,
        shelterState.isLayerVisible,
        positionState.effectivePosition,
    ) {
        refreshShelterViewport(engine, shelterRepository, shelterController, state, positionState, shelterState)
    }
    LaunchedEffect(engine, shelterController, poiController, bookmarkController) {
        engine.shelterOverlay.onShelterTapListener = { cluster ->
            val single = cluster.singleShelter
            if (single != null) {
                poiController.selectPoi(null)
                bookmarkController.clearSelection()
                shelterController.selectShelter(single)
            } else {
                engine.setCenter(cluster.center)
                val zoom =
                    (engine.state.value as? MapEngineState.Ready)?.position?.zoomLevel ?: MapDefaults.DEFAULT_ZOOM
                engine.setZoom(zoom + ShelterDefaults.CLUSTER_ZOOM_STEP)
            }
        }
    }
    LaunchedEffect(engine, shelterState.isLayerVisible, shelterState.clusters, shelterState.selectedShelter) {
        val clusters = if (shelterState.isLayerVisible) shelterState.clusters else emptyList()
        engine.shelterOverlay.update(clusters, shelterState.selectedShelter?.id)
    }
}

private suspend fun loadShelters(
    shelterRepository: ShelterRepository,
    shelterController: ShelterLayerController,
    shelterRefreshAttempt: Int,
) {
    shelterController.setStatus(ShelterLayerStatus.Updating)
    val outcome =
        if (shelterRefreshAttempt == 0) {
            shelterRepository.loadOrImportLocal()
        } else {
            shelterRepository.refreshFromAllowlist()
        }
    when (outcome) {
        is ShelterLoadOutcome.Ready -> {
            shelterController.setSources(outcome.sources)
            shelterController.setStatus(
                ShelterLayerStatus.Ready(
                    totalCount = outcome.totalCount,
                    mergedDuplicateCount = outcome.mergedDuplicateCount,
                    lastUpdateNote = outcome.note,
                ),
            )
        }

        ShelterLoadOutcome.Empty -> {
            shelterController.setStatus(ShelterLayerStatus.Empty)
        }

        is ShelterLoadOutcome.Failed -> {
            shelterController.setStatus(ShelterLayerStatus.Error(outcome.message))
        }
    }
}

@Suppress("LongParameterList")
private suspend fun refreshShelterViewport(
    engine: MapsforgeMapEngine,
    shelterRepository: ShelterRepository,
    shelterController: ShelterLayerController,
    state: MapEngineState,
    positionState: PositionState,
    shelterState: ShelterLayerState,
) {
    val ready = state as? MapEngineState.Ready
    val kinds = shelterState.enabledKinds
    if (ready == null || shelterState.status !is ShelterLayerStatus.Ready || !shelterState.isLayerVisible) {
        shelterController.clearClusters()
        shelterController.setNearest(emptyList())
        return
    }
    delay(ShelterDefaults.VIEWPORT_DEBOUNCE_MS)
    if (kinds.isEmpty()) {
        shelterController.clearClusters()
        shelterController.setNearest(emptyList())
        return
    }
    var bounds = engine.shelterOverlay.visibleBounds()
    if (bounds == null) {
        delay(ShelterDefaults.VIEWPORT_DEBOUNCE_MS)
        bounds = engine.shelterOverlay.visibleBounds()
    }
    val viewport =
        bounds?.let { shelterRepository.queryViewport(it, kinds, ready.position.center) }
            ?: ShelterViewportResult(emptyList(), truncated = false)
    shelterController.updateClusters(viewport.shelters, ready.position.zoomLevel, viewport.truncated)
    val nearest =
        positionState.effectivePosition
            ?.let { position ->
                shelterRepository.nearest(
                    center = position,
                    kinds = kinds,
                    radiusMeters = ShelterDefaults.NEAREST_RADIUS_METERS,
                    limit = ShelterDefaults.PANEL_NEAREST_LIMIT,
                )
            }.orEmpty()
    shelterController.setNearest(nearest)
}
