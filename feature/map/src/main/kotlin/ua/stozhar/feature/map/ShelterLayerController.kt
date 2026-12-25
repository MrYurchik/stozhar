package ua.stozhar.feature.map

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind

/**
 * Engine-independent state holder for the shelters map layer: update status,
 * kind filters, viewport clusters, selected shelter, source summaries and
 * nearest shelters list.
 */
class ShelterLayerController {
    private val _state = MutableStateFlow(ShelterLayerState())
    val state: StateFlow<ShelterLayerState> = _state.asStateFlow()

    fun setStatus(status: ShelterLayerStatus) {
        _state.update { current -> current.copy(status = status) }
    }

    fun setSources(sources: List<ShelterSourceSummary>) {
        _state.update { current -> current.copy(sources = sources) }
    }

    fun setLayerVisible(visible: Boolean) {
        _state.update { current ->
            current.copy(
                isLayerVisible = visible,
                clusters = if (visible) current.clusters else emptyList(),
                selectedShelter = if (visible) current.selectedShelter else null,
                isViewportTruncated = if (visible) current.isViewportTruncated else false,
            )
        }
    }

    /** Toggles a shelter kind filter; hiding the selected shelter's kind closes its card. */
    fun toggleKind(kind: ShelterKind) {
        _state.update { current ->
            val enabled =
                if (kind in current.enabledKinds) {
                    current.enabledKinds - kind
                } else {
                    current.enabledKinds + kind
                }
            val selected = current.selectedShelter?.takeIf { current.isLayerVisible && it.kind in enabled }
            current.copy(enabledKinds = enabled, selectedShelter = selected)
        }
    }

    fun updateClusters(
        shelters: List<Shelter>,
        zoomLevel: Int,
        truncated: Boolean = false,
    ) {
        val clusters = ShelterClusterer.cluster(shelters, zoomLevel)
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
     * Selects [shelter], or clears selection with `null`. Bumps
     * [ShelterLayerState.selectionEvent] on every non-null selection.
     */
    fun selectShelter(shelter: Shelter?) {
        _state.update { current ->
            current.copy(
                selectedShelter = shelter,
                selectionEvent = if (shelter != null) current.selectionEvent + 1 else current.selectionEvent,
            )
        }
    }

    fun setNearest(nearest: List<ShelterDistance>) {
        _state.update { current -> current.copy(nearest = nearest) }
    }
}
