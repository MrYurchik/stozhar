package ua.stozhar.feature.map

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.stozhar.core.model.GeoPoint

/**
 * Engine-independent state holder for offline BRouter routing.
 */
class RoutingController {
    private val mutableState = MutableStateFlow(RoutingState())

    val state: StateFlow<RoutingState> = mutableState.asStateFlow()

    fun setProfile(profile: RouteProfile) {
        mutableState.update { current ->
            if (current.profile == profile) return@update current
            current.copy(
                profile = profile,
                status = if (current.start != null && current.end != null) RouteStatus.Idle else current.status,
            )
        }
    }

    fun setStart(point: GeoPoint?) {
        mutableState.update { current ->
            current.copy(
                start = point,
                pickTarget = if (current.pickTarget == RoutePointTarget.START) null else current.pickTarget,
                status = RouteStatus.Idle,
            )
        }
    }

    fun setEnd(point: GeoPoint?) {
        mutableState.update { current ->
            current.copy(
                end = point,
                pickTarget = if (current.pickTarget == RoutePointTarget.END) null else current.pickTarget,
                status = RouteStatus.Idle,
            )
        }
    }

    fun swapEndpoints() {
        mutableState.update { current ->
            current.copy(
                start = current.end,
                end = current.start,
                pickTarget = null,
                status = RouteStatus.Idle,
            )
        }
    }

    fun setPickTarget(target: RoutePointTarget?) {
        mutableState.update { current ->
            current.copy(pickTarget = if (current.pickTarget == target) null else target)
        }
    }

    /** Applies a map tap when a route point target is armed; returns true if consumed. */
    fun handleMapTap(point: GeoPoint): Boolean {
        val target = mutableState.value.pickTarget ?: return false
        when (target) {
            RoutePointTarget.START -> setStart(point)
            RoutePointTarget.END -> setEnd(point)
        }
        return true
    }

    fun clearRoute() {
        mutableState.update { current ->
            current.copy(
                start = null,
                end = null,
                pickTarget = null,
                status = RouteStatus.Idle,
            )
        }
    }

    fun setInstalledTiles(tileNames: Set<String>) {
        mutableState.update { current -> current.copy(installedTiles = tileNames) }
    }

    fun setCalculating() {
        mutableState.update { current -> current.copy(status = RouteStatus.Calculating) }
    }

    fun setStatus(status: RouteStatus) {
        mutableState.update { current -> current.copy(status = status) }
    }
}
