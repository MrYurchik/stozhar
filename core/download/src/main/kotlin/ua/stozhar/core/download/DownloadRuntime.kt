package ua.stozhar.core.download

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import okhttp3.OkHttpClient
import ua.stozhar.core.database.StozharDatabase
import ua.stozhar.core.sources.SourceAdapters
import ua.stozhar.core.sources.SourceRegistry
import java.io.File
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Shared download dependencies used by the WorkManager worker and the
 * coordinator.
 *
 * The runtime is a process-wide singleton created lazily from
 * [createDefault], which wires production components: the Room-backed
 * [DownloadStore], `ConnectivityManager` network monitor, OkHttp client with
 * an identifying `User-Agent`, files under `filesDir/packs`, and
 * notifications. The app may call [configure] once at startup to inject its
 * own instance (for example a shared OkHttp client).
 *
 * Running [PauseControl]s are tracked per pack so [DownloadCoordinator.pause]
 * can stop an in-flight transfer immediately instead of waiting for the
 * WorkManager cancellation to be delivered.
 */
@Suppress("LongParameterList")
class DownloadRuntime(
    val storage: DownloadStorage,
    val store: DownloadStore,
    val engine: DownloadEngine,
    val notifications: DownloadNotifications,
    val settings: DownloadSettings,
    val updateStore: UpdateCheckStore,
    val updateChecker: PackUpdateChecker,
) {
    private val controls = ConcurrentHashMap<String, PauseControl>()
    private val generations = ConcurrentHashMap<String, AtomicLong>()

    internal fun registerControl(
        packId: String,
        control: PauseControl,
    ) {
        controls[packId] = control
    }

    internal fun unregisterControl(
        packId: String,
        control: PauseControl,
    ) {
        controls.remove(packId, control)
    }

    /**
     * Advances and returns the run generation for [packId]. Any earlier
     * worker or coordinator call holding a smaller generation is superseded
     * and must skip its state/progress writes.
     */
    internal fun beginRun(packId: String): Long =
        generations.computeIfAbsent(packId) { AtomicLong(0L) }.incrementAndGet()

    /** Invalidates any active run of [packId] before queuing, pausing or cancelling. */
    internal fun invalidateRun(packId: String): Long = beginRun(packId)

    /** True while [generation] is still the latest run generation for [packId]. */
    internal fun isCurrentRun(
        packId: String,
        generation: Long,
    ): Boolean = generations[packId]?.get() == generation

    /** Returns the pause handle of the running download of [packId], if any. */
    fun pauseControl(packId: String): PauseControl? = controls[packId]

    companion object {
        private const val PACKS_DIRECTORY = "packs"
        private const val CONNECT_TIMEOUT_SECONDS = 30L
        private const val READ_TIMEOUT_SECONDS = 60L
        private const val FALLBACK_APP_VERSION = "0.0.0"

        @Volatile
        private var instance: DownloadRuntime? = null

        /** Replaces the process-wide runtime; used by the app and tests. */
        fun configure(runtime: DownloadRuntime?) {
            instance = runtime
        }

        /** Returns the process-wide runtime, creating the default one on first use. */
        fun from(context: Context): DownloadRuntime {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: createDefault(context.applicationContext).also { runtime -> instance = runtime }
            }
        }

        /** Builds the production runtime for [context]. */
        fun createDefault(context: Context): DownloadRuntime {
            val applicationContext = context.applicationContext
            val storage = DownloadStorage(File(applicationContext.filesDir, PACKS_DIRECTORY))
            val database = StozharDatabase.create(applicationContext)
            val store = RoomDownloadStore(database.downloadDao())
            val client =
                OkHttpClient
                    .Builder()
                    .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
                    .readTimeout(Duration.ofSeconds(READ_TIMEOUT_SECONDS))
                    .build()
            val networkMonitor = AndroidNetworkMonitor(applicationContext)
            val appVersion = versionName(applicationContext)
            val resolvedUserAgent = "Stozhar/$appVersion (Android)"
            val engine =
                DownloadEngine(
                    client = client,
                    storage = storage,
                    networkMonitor = networkMonitor,
                    userAgent = resolvedUserAgent,
                    freeSpaceChecker = FileFreeSpaceChecker(),
                    verifier = DefaultFileVerifier(),
                    retryPolicy = RetryPolicy(),
                )
            val registry = SourceRegistry.load(applicationContext.assets)
            val adapters =
                SourceAdapters.create(
                    client = client,
                    userAgent = resolvedUserAgent,
                    appVersionProvider = { appVersion },
                )
            val updateStore = SharedPreferencesUpdateCheckStore.create(applicationContext)
            val updateChecker =
                PackUpdateChecker(
                    registry = registry,
                    adapters = adapters,
                    downloadStore = store,
                    updateStore = updateStore,
                    networkMonitor = networkMonitor,
                )
            return DownloadRuntime(
                storage = storage,
                store = store,
                engine = engine,
                notifications = DownloadNotifications(applicationContext),
                settings = DownloadSettings.create(applicationContext),
                updateStore = updateStore,
                updateChecker = updateChecker,
            )
        }

        private fun versionName(context: Context): String =
            try {
                packageVersionName(context)?.takeIf { it.isNotBlank() } ?: FALLBACK_APP_VERSION
            } catch (ignored: PackageManager.NameNotFoundException) {
                FALLBACK_APP_VERSION
            }

        @Suppress("DEPRECATION")
        private fun packageVersionName(context: Context): String? {
            val manager = context.packageManager
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0)).versionName
            } else {
                manager.getPackageInfo(context.packageName, 0).versionName
            }
        }
    }
}
