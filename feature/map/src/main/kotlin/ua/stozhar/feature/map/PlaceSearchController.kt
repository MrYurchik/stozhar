package ua.stozhar.feature.map

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Engine-independent state holder for offline place search.
 */
class PlaceSearchController {
    private val mutableState = MutableStateFlow(PlaceSearchState())

    val state: StateFlow<PlaceSearchState> = mutableState.asStateFlow()

    fun onQueryChange(query: String) {
        mutableState.update { current ->
            current.copy(
                query = query,
                results = if (query.isBlank()) emptyList() else current.results,
                lastError = null,
            )
        }
    }

    fun clearQuery() {
        mutableState.update { current ->
            current.copy(
                query = "",
                results = emptyList(),
                isSearching = false,
                lastError = null,
            )
        }
    }

    fun setSettlementStatus(status: SettlementImportStatus) {
        mutableState.update { current -> current.copy(settlementStatus = status) }
    }

    fun setSearching(searching: Boolean) {
        mutableState.update { current -> current.copy(isSearching = searching, lastError = null) }
    }

    fun setResults(results: List<PlaceSearchResult>) {
        mutableState.update { current ->
            current.copy(
                results = results,
                isSearching = false,
                lastError = null,
            )
        }
    }

    fun setError(message: String) {
        mutableState.update { current ->
            current.copy(
                results = emptyList(),
                isSearching = false,
                lastError = message,
            )
        }
    }
}
