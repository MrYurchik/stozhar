package ua.stozhar.core.download

import okhttp3.Call
import ua.stozhar.core.model.PackState

/** Current connectivity as seen by the downloader. */
enum class NetworkStatus {
    /** Wi-Fi or another unmetered transport (for example Ethernet). */
    WIFI,

    /** Mobile data or another metered network. */
    CELLULAR,

    /** No active network. */
    NONE,
}

/** Why the network policy refused to start or continue a download. */
enum class NetworkBlockReason(
    val code: String,
) {
    NO_NETWORK("no_network"),
    WIFI_REQUIRED("wifi_required"),
}

/** Source of the current [NetworkStatus]; faked in tests and backed by `ConnectivityManager` in the app. */
fun interface NetworkMonitor {
    fun current(): NetworkStatus
}

/** Pure decision table for the Wi-Fi-only toggle. */
object NetworkGate {
    /**
     * Returns the reason to block the download, or `null` when the current
     * network is allowed. With [wifiOnly] enabled a metered network blocks the
     * transfer; with it disabled only a missing network blocks it.
     */
    fun blockReason(
        status: NetworkStatus,
        wifiOnly: Boolean,
    ): NetworkBlockReason? =
        when {
            status == NetworkStatus.NONE -> NetworkBlockReason.NO_NETWORK
            wifiOnly && status != NetworkStatus.WIFI -> NetworkBlockReason.WIFI_REQUIRED
            else -> null
        }
}

/**
 * Policy applied to one download run.
 *
 * [requiredHeadroomBytes] is the free space that must stay available on top
 * of the bytes still to download, so the device does not end up with a full
 * volume after an update.
 */
data class DownloadPolicy(
    val wifiOnly: Boolean = true,
    val requiredHeadroomBytes: Long = DEFAULT_HEADROOM_BYTES,
) {
    init {
        require(requiredHeadroomBytes >= 0) { "Required headroom must not be negative" }
    }

    companion object {
        /** 32 MiB keeps the system usable after a multi-hundred-megabyte pack. */
        const val DEFAULT_HEADROOM_BYTES: Long = 32L * 1024 * 1024
    }
}

/** Receives state and progress transitions during one engine run. */
interface DownloadObserver {
    /** Called before the state of the download changes. */
    suspend fun onState(
        state: PackState,
        failure: DownloadFailure? = null,
    ) {}

    /** Called with the bytes written to the `.part` file and the known total size. */
    suspend fun onProgress(
        downloadedBytes: Long,
        totalBytes: Long?,
    ) {}

    companion object {
        /** Observer that ignores every event. */
        val NONE: DownloadObserver = object : DownloadObserver {}
    }
}

/**
 * Pause handle shared between the UI/worker and the running engine.
 *
 * [requestPause] flips the flag and cancels the in-flight HTTP call so a
 * stalled read returns immediately; the engine finishes at the next chunk
 * boundary, keeps the `.part` file and reports [DownloadResult.Paused].
 */
class PauseControl {
    @Volatile
    private var pauseRequested: Boolean = false

    @Volatile
    private var activeCall: Call? = null

    /** True once [requestPause] was called. */
    val isPauseRequested: Boolean
        get() = pauseRequested

    /** Requests a graceful pause of the running download. */
    fun requestPause() {
        pauseRequested = true
        activeCall?.cancel()
    }

    /** Clears a previous pause request before starting a new run. */
    fun reset() {
        pauseRequested = false
    }

    internal fun attach(call: Call?) {
        activeCall = call
    }
}
