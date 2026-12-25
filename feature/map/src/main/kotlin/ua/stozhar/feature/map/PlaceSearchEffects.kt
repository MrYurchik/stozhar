package ua.stozhar.feature.map

import android.database.SQLException
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

/**
 * Side effects wiring offline place search into the map screen: one-time
 * GeoNames `UA.zip` import and debounced offline queries.
 */
@Composable
internal fun PlaceSearchEffects(
    placeSearchRepository: PlaceSearchRepository,
    placeSearchController: PlaceSearchController,
    searchState: PlaceSearchState,
    importAttempt: Int,
) {
    LaunchedEffect(placeSearchRepository, importAttempt) {
        placeSearchController.setSettlementStatus(SettlementImportStatus.Importing)
        val status = placeSearchRepository.importSettlementsIfNeeded()
        placeSearchController.setSettlementStatus(status)
    }

    LaunchedEffect(placeSearchRepository, placeSearchController, searchState.query) {
        val query = searchState.query
        if (query.isBlank()) {
            placeSearchController.setResults(emptyList())
            return@LaunchedEffect
        }
        placeSearchController.setSearching(true)
        delay(PlaceSearchDefaults.SEARCH_DEBOUNCE_MS)
        try {
            val results = placeSearchRepository.search(query)
            placeSearchController.setResults(results)
        } catch (error: SQLException) {
            placeSearchController.setError(error.message ?: error.javaClass.simpleName)
        } catch (error: IllegalArgumentException) {
            placeSearchController.setError(error.message ?: error.javaClass.simpleName)
        }
    }
}
