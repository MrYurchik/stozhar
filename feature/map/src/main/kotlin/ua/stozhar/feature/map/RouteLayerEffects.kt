package ua.stozhar.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.stozhar.core.model.GeoPoint

/**
 * Side effects wiring embedded BRouter offline routing into the map screen:
 * asset extraction, Ukraine segment discovery, tap-to-pick listener, route
 * overlay updates, and automatic offline calculation when both endpoints exist.
 */
@Suppress("LongParameterList")
@Composable
internal fun RouteLayerEffects(
    engine: MapsforgeMapEngine,
    routePackLocator: RoutePackLocator,
    routeEngine: RouteEngine,
    routingController: RoutingController,
    routingState: RoutingState,
    onPrepareAssets: suspend () -> Unit,
) {
    LaunchedEffect(engine, routingController) {
        engine.routeOverlay.onMapTapListener = routingController::handleMapTap
    }

    LaunchedEffect(routePackLocator, routingController) {
        onPrepareAssets()
        val installed =
            withContext(Dispatchers.IO) {
                routePackLocator.prepareSegmentDir()
                routePackLocator.installedTiles().map { it.name }.toSet()
            }
        routingController.setInstalledTiles(installed)
    }

    LaunchedEffect(engine, routingState) {
        engine.routeOverlay.update(routingState)
    }

    LaunchedEffect(
        routeEngine,
        routingController,
        routingState.start,
        routingState.end,
        routingState.profile,
    ) {
        val start = routingState.start
        val end = routingState.end
        if (start == null || end == null) {
            return@LaunchedEffect
        }
        calculateAndPublishRoute(
            routePackLocator = routePackLocator,
            routeEngine = routeEngine,
            routingController = routingController,
            request = RouteRequest(start = start, end = end, profile = routingState.profile),
        )
    }
}

private data class RouteRequest(
    val start: GeoPoint,
    val end: GeoPoint,
    val profile: RouteProfile,
)

private suspend fun calculateAndPublishRoute(
    routePackLocator: RoutePackLocator,
    routeEngine: RouteEngine,
    routingController: RoutingController,
    request: RouteRequest,
) {
    routingController.setCalculating()
    val installed =
        withContext(Dispatchers.IO) {
            routePackLocator.prepareSegmentDir()
            routePackLocator.installedTiles().map { it.name }.toSet()
        }
    routingController.setInstalledTiles(installed)
    val status =
        routeEngine.calculateRoute(
            start = request.start,
            end = request.end,
            profile = request.profile,
        )
    routingController.setStatus(status)
}
