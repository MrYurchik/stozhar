package ua.stozhar.feature.map

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.stozhar.core.model.GeoPoint

/**
 * Engine-independent state controller for GPS status, accuracy reporting,
 * and manual position pinning during GPS jamming.
 */
class PositionStateController {
    private val _state = MutableStateFlow(PositionState())
    val state: StateFlow<PositionState> = _state.asStateFlow()

    fun onPermissionDenied() {
        _state.update { current ->
            current.copy(
                gpsStatus = GpsStatus.PermissionDenied,
                followGps = false,
            )
        }
    }

    fun onSearching() {
        _state.update { current ->
            val nextStatus =
                if (current.gpsStatus is GpsStatus.Tracking) {
                    current.gpsStatus
                } else {
                    GpsStatus.Searching
                }
            current.copy(gpsStatus = nextStatus)
        }
    }

    fun onProviderDisabled() {
        _state.update { current ->
            current.copy(
                gpsStatus = GpsStatus.ProviderDisabled,
                followGps = false,
            )
        }
    }

    fun onProviderEnabled() {
        _state.update { current ->
            if (current.gpsStatus is GpsStatus.ProviderDisabled ||
                current.gpsStatus is GpsStatus.Idle
            ) {
                current.copy(gpsStatus = GpsStatus.Searching)
            } else {
                current
            }
        }
    }

    fun onUnavailable(reason: String) {
        _state.update { current ->
            current.copy(
                gpsStatus = GpsStatus.Unavailable(reason),
                followGps = false,
            )
        }
    }

    fun onLocationFix(fix: LocationFix) {
        val sanitized = fix.copy(accuracyMeters = normalizeAccuracyMeters(fix.accuracyMeters))
        _state.update { current ->
            current.copy(gpsStatus = GpsStatus.Tracking(sanitized))
        }
    }

    fun setFollowGps(follow: Boolean) {
        _state.update { current ->
            current.copy(followGps = follow && current.manualPosition == null)
        }
    }

    fun setManualPinMode(enabled: Boolean) {
        _state.update { current ->
            current.copy(isManualPinMode = enabled)
        }
    }

    /**
     * Sets a manual override position and disables GPS auto-follow so spoofed
     * or jammed coordinates cannot pull the camera away.
     */
    fun placeManualPosition(point: GeoPoint) {
        _state.update { current ->
            current.copy(
                manualPosition = point,
                isManualPinMode = false,
                followGps = false,
            )
        }
    }

    fun clearManualPosition() {
        _state.update { current ->
            current.copy(manualPosition = null)
        }
    }
}
