package ua.stozhar.feature.map

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.stozhar.core.database.search.PoiDistance
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory

/**
 * Engine-independent state holder for the POI layer: import status, category
 * filters, viewport clusters, selected POI and the nearest POI list.
 */
class PoiLayerController {
    private val _state = MutableStateFlow(PoiLayerState())
    val state: StateFlow<PoiLayerState> = _state.asStateFlow()

    fun setStatus(status: PoiLayerStatus) {
        _state.update { current -> current.copy(status = status) }
    }

    fun setLayerVisible(visible: Boolean) {
        _state.update { current ->
            current.copy(
                isLayerVisible = visible,
                clusters = if (visible) current.clusters else emptyList(),
                isViewportTruncated = if (visible) current.isViewportTruncated else false,
            )
        }
    }

    /** Toggles a category filter; deselecting the selected POI's category closes its card. */
    fun toggleCategory(category: PoiCategory) {
        _state.update { current ->
            val enabled =
                if (category in current.enabledCategories) {
                    current.enabledCategories - category
                } else {
                    current.enabledCategories + category
                }
            val selected = current.selectedPoi?.takeUnless { !current.isLayerVisible || it.category !in enabled }
            current.copy(enabledCategories = enabled, selectedPoi = selected)
        }
    }

    fun setEnabledCategories(categories: Set<PoiCategory>) {
        _state.update { current ->
            val selected = current.selectedPoi?.takeIf { it.category in categories }
            current.copy(enabledCategories = categories, selectedPoi = selected)
        }
    }

    /**
     * Recomputes clusters for [pois] at [zoomLevel].
     *
     * [truncated] records that the viewport query was capped, so the visible
     * count is a lower bound and the UI must label it as capped.
     */
    fun updateClusters(
        pois: List<Poi>,
        zoomLevel: Int,
        truncated: Boolean = false,
    ) {
        val clusters = PoiClusterer.cluster(pois, zoomLevel)
        _state.update { current ->
            current.copy(clusters = clusters, isViewportTruncated = truncated)
        }
    }

    fun clearClusters() {
        _state.update { current ->
            current.copy(clusters = emptyList(), isViewportTruncated = false)
        }
    }

    /**
     * Selects [poi], or clears the selection with `null`.
     *
     * Every non-null selection bumps [PoiLayerState.selectionEvent] so
     * re-selecting the already-selected POI still emits new state and remains
     * observable by the UI.
     */
    fun selectPoi(poi: Poi?) {
        _state.update { current ->
            current.copy(
                selectedPoi = poi,
                selectionEvent = if (poi != null) current.selectionEvent + 1 else current.selectionEvent,
            )
        }
    }

    fun setNearest(nearest: List<PoiDistance>) {
        _state.update { current -> current.copy(nearest = nearest) }
    }
}
