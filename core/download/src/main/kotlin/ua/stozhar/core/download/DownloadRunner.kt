package ua.stozhar.core.download

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import ua.stozhar.core.model.PackState

/** Outcome of one [DownloadRunner.run] call. */
sealed interface DownloadRunOutcome {
    /** Verified and atomically installed. */
    data class Installed(
        val targetPath: String,
        val bytes: Long,
        val sha256: String?,
    ) : DownloadRunOutcome

    /** Stopped on pause or cancellation; the `.part` file is kept for resume. */
    data class Paused(
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : DownloadRunOutcome

    /** Failed with [failure]; an installed older version is untouched. */
    data class Failed(
        val failure: DownloadFailure,
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : DownloadRunOutcome
}

/** Receives updates from [DownloadRunner] so the worker can refresh notifications. */
interface DownloadRunListener {
    /** Called for throttled progress updates from the engine. */
    suspend fun onProgress(
        record: DownloadRecord,
        downloadedBytes: Long,
        totalBytes: Long?,
    ) {}

    /** Called whenever the persisted state changes. */
    suspend fun onState(
        state: PackState,
        record: DownloadRecord,
    ) {}

    companion object {
        /** Listener that ignores every event. */
        val NONE: DownloadRunListener = object : DownloadRunListener {}
    }
}

/**
 * Runs one persisted download record through [DownloadEngine] and keeps
 * [DownloadStore] in sync.
 *
 * Every store write runs in [NonCancellable], so a worker that is stopped or
 * cancelled still persists the accurate `PAUSED`/`FAILED` state and byte
 * counters. This is what makes resume work after process death: the next run
 * loads the record, the engine sees the `.part` file size and continues with
 * an HTTP `Range` request.
 */
class DownloadRunner(
    private val engine: DownloadEngine,
    private val store: DownloadStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    /**
     * Executes [record]. [wifiOnly] comes from the user-facing Wi-Fi-only
     * toggle; [control] lets the UI pause a running download.
     */
    suspend fun run(
        record: DownloadRecord,
        wifiOnly: Boolean,
        control: PauseControl = PauseControl(),
        listener: DownloadRunListener = DownloadRunListener.NONE,
    ): DownloadRunOutcome {
        val packId = record.packId
        var lastDownloaded = record.downloadedBytes
        var lastTotal = record.totalBytes
        persistState(packId, PackState.DOWNLOADING, errorCode = null, lastDownloaded, lastTotal)
        listener.onState(PackState.DOWNLOADING, record)

        val observer =
            object : DownloadObserver {
                override suspend fun onState(
                    state: PackState,
                    failure: DownloadFailure?,
                ) {
                    if (state != PackState.DOWNLOADING) {
                        persistState(packId, state, failure?.code, lastDownloaded, lastTotal)
                    }
                    listener.onState(state, record.copy(downloadedBytes = lastDownloaded, totalBytes = lastTotal))
                }

                override suspend fun onProgress(
                    downloadedBytes: Long,
                    totalBytes: Long?,
                ) {
                    lastDownloaded = downloadedBytes
                    lastTotal = totalBytes ?: lastTotal
                    persistProgress(packId, lastDownloaded, lastTotal)
                    listener.onProgress(record, lastDownloaded, lastTotal)
                }
            }

        val result =
            try {
                engine.execute(
                    spec = record.toSpec(),
                    policy = DownloadPolicy(wifiOnly = wifiOnly),
                    observer = observer,
                    control = control,
                )
            } catch (ignored: CancellationException) {
                DownloadResult.Paused(downloadedBytes = lastDownloaded, totalBytes = lastTotal)
            }
        return persistOutcome(record, result, listener)
    }

    private suspend fun persistOutcome(
        record: DownloadRecord,
        result: DownloadResult,
        listener: DownloadRunListener,
    ): DownloadRunOutcome {
        val packId = record.packId
        return when (result) {
            is DownloadResult.Completed -> {
                persistState(packId, PackState.INSTALLED, null, result.bytes, result.bytes)
                listener.onState(PackState.INSTALLED, record)
                DownloadRunOutcome.Installed(result.targetPath, result.bytes, result.sha256)
            }

            is DownloadResult.Paused -> {
                persistState(packId, PackState.PAUSED, null, result.downloadedBytes, result.totalBytes)
                listener.onState(PackState.PAUSED, record)
                DownloadRunOutcome.Paused(result.downloadedBytes, result.totalBytes)
            }

            is DownloadResult.Failed -> {
                persistState(packId, PackState.FAILED, result.failure.code, result.downloadedBytes, result.totalBytes)
                listener.onState(PackState.FAILED, record)
                DownloadRunOutcome.Failed(result.failure, result.downloadedBytes, result.totalBytes)
            }
        }
    }

    private suspend fun persistState(
        packId: String,
        state: PackState,
        errorCode: String?,
        downloadedBytes: Long,
        totalBytes: Long?,
    ) {
        withContext(NonCancellable) {
            val now = clock()
            store.updateProgress(packId, downloadedBytes, totalBytes, now)
            store.updateState(packId, state, errorCode, now)
        }
    }

    private suspend fun persistProgress(
        packId: String,
        downloadedBytes: Long,
        totalBytes: Long?,
    ) {
        withContext(NonCancellable) {
            store.updateProgress(packId, downloadedBytes, totalBytes, clock())
        }
    }
}
