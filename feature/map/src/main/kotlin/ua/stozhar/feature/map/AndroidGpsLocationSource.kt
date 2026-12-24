package ua.stozhar.feature.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import ua.stozhar.core.model.GeoPoint

/**
 * Callbacks invoked by [AndroidGpsLocationSource] on state transitions and
 * incoming validated GPS fixes.
 */
interface GpsLocationCallbacks {
    fun onPermissionDenied()

    fun onSearching()

    fun onProviderDisabled()

    fun onProviderEnabled()

    fun onUnavailable(reason: String)

    fun onLocationFix(fix: LocationFix)
}

/**
 * Platform-only GPS source backed directly by Android's [LocationManager]
 * with zero Google Play Services dependency, so positioning works fully
 * offline in airplane mode.
 *
 * The requested update cadence follows [powerSaveEnabled]: battery saver mode
 * (APP-504) asks the platform for rarer fixes. Toggling the mode while
 * listening re-registers the listener immediately (see [refreshCadence]).
 */
class AndroidGpsLocationSource(
    context: Context,
    private val callbacks: GpsLocationCallbacks,
    private val powerSaveEnabled: () -> Boolean = { false },
) {
    private val appContext: Context = context.applicationContext
    private val locationManager: LocationManager? =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private var isListening: Boolean = false
    private var registeredInterval: GpsUpdateInterval? = null

    private val locationListener =
        object : LocationListener {
            override fun onLocationChanged(location: Location) {
                dispatchLocation(location)
            }

            override fun onProviderEnabled(provider: String) {
                if (provider == LocationManager.GPS_PROVIDER) {
                    callbacks.onProviderEnabled()
                }
            }

            override fun onProviderDisabled(provider: String) {
                if (provider == LocationManager.GPS_PROVIDER) {
                    callbacks.onProviderDisabled()
                }
            }

            @Deprecated("Deprecated in Android API 29")
            override fun onStatusChanged(
                provider: String?,
                status: Int,
                extras: Bundle?,
            ) = Unit
        }

    /** Returns true when fine or coarse location permission is currently granted. */
    fun hasLocationPermission(): Boolean {
        val fine =
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        val coarse =
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * Starts listening for GPS updates if permission is granted and the device
     * exposes [LocationManager.GPS_PROVIDER]. Safe to call repeatedly.
     */
    @SuppressLint("MissingPermission")
    fun start() {
        when {
            !hasLocationPermission() -> {
                stop()
                callbacks.onPermissionDenied()
            }

            locationManager == null -> {
                callbacks.onUnavailable("LocationManager unavailable")
            }

            !locationManager.allProviders.contains(LocationManager.GPS_PROVIDER) -> {
                callbacks.onUnavailable("GPS provider unavailable")
            }

            else -> {
                startListening(locationManager)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startListening(manager: LocationManager) {
        if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            callbacks.onProviderDisabled()
        } else {
            callbacks.onSearching()
        }
        val interval = PositionDefaults.updateInterval(powerSaveEnabled())
        if (isListening && registeredInterval == interval) return
        val wasListening = isListening
        try {
            if (!wasListening) {
                manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let(::dispatchLocation)
            } else {
                // Re-registering with a new cadence requires dropping the old
                // request first; the callback keeps running without a gap.
                manager.removeUpdates(locationListener)
            }
            manager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                interval.minTimeMillis,
                interval.minDistanceMeters,
                locationListener,
                Looper.getMainLooper(),
            )
            isListening = true
            registeredInterval = interval
        } catch (_: SecurityException) {
            isListening = false
            registeredInterval = null
            callbacks.onPermissionDenied()
        } catch (error: IllegalArgumentException) {
            isListening = false
            registeredInterval = null
            callbacks.onUnavailable(error.message ?: "GPS provider error")
        }
    }

    /**
     * Applies a changed GPS cadence to the running listener immediately.
     *
     * Called when battery saver mode is toggled (APP-504): a battery saver
     * switch on lowers the fix rate to the power-save interval and switching
     * it off restores the normal interval without restarting location
     * tracking or losing the last known fix. Does nothing when tracking is not
     * active or the cadence already matches.
     */
    fun refreshCadence() {
        val manager = locationManager ?: return
        val interval = PositionDefaults.updateInterval(powerSaveEnabled())
        if (isListening && registeredInterval != interval && hasLocationPermission()) {
            startListening(manager)
        }
    }

    /** Stops listening for GPS updates and releases the listener registration. */
    fun stop() {
        if (!isListening) return
        isListening = false
        registeredInterval = null
        try {
            locationManager?.removeUpdates(locationListener)
        } catch (_: SecurityException) {
            // Permission may have been revoked while listening.
        }
    }

    private fun dispatchLocation(location: Location) {
        val point = GeoPoint.ofOrNull(location.latitude, location.longitude) ?: return
        val accuracy =
            if (location.hasAccuracy()) {
                normalizeAccuracyMeters(location.accuracy)
            } else {
                null
            }
        callbacks.onLocationFix(
            LocationFix(
                point = point,
                accuracyMeters = accuracy,
                timestampMillis = location.time,
                provider = location.provider ?: LocationManager.GPS_PROVIDER,
            ),
        )
    }

    companion object {
        /** Runtime permissions requested when the user enables GPS tracking. */
        val REQUIRED_PERMISSIONS: Array<String> =
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            )
    }
}
