package ua.stozhar.feature.map

import btools.router.OsmNodeNamed
import btools.router.OsmTrack
import btools.router.RoutingContext
import btools.router.RoutingEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.stozhar.core.model.GeoPoint
import java.io.File
import kotlin.math.roundToInt

/** Engine-agnostic contract for offline point-to-point routing. */
interface RouteEngine {
    suspend fun calculateRoute(
        start: GeoPoint,
        end: GeoPoint,
        profile: RouteProfile,
    ): RouteStatus
}

/**
 * Offline BRouter implementation backed by the vendored `btools.router` core.
 *
 * Reads strictly from local `.rd5` segments and bundled `.brf` profiles; zero
 * network calls are performed. Missing segments are reported before invoking
 * BRouter and also parsed from BRouter's own missing-datafile errors when a
 * detour reaches an uninstalled neighbor tile.
 */
class BRouterEngine(
    private val segmentDirProvider: () -> File,
    private val profilesDirProvider: () -> File,
    private val tileLocator: RoutePackLocator? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val maxRunningTimeMs: Long = RoutingDefaults.MAX_RUNNING_TIME_MS,
) : RouteEngine {
    constructor(
        segmentDir: File,
        profilesDir: File,
        tileLocator: RoutePackLocator? = null,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        maxRunningTimeMs: Long = RoutingDefaults.MAX_RUNNING_TIME_MS,
    ) : this(
        segmentDirProvider = { segmentDir },
        profilesDirProvider = { profilesDir },
        tileLocator = tileLocator,
        ioDispatcher = ioDispatcher,
        maxRunningTimeMs = maxRunningTimeMs,
    )

    override suspend fun calculateRoute(
        start: GeoPoint,
        end: GeoPoint,
        profile: RouteProfile,
    ): RouteStatus =
        withContext(ioDispatcher) {
            val requiredTiles = BRouterTiles.requiredTileNames(start = start, end = end)
            val segmentDir = segmentDirProvider()
            val missingTiles = findMissingTiles(requiredTiles = requiredTiles, segmentDir = segmentDir)
            if (missingTiles.isNotEmpty()) {
                return@withContext RouteStatus.MissingSegment(
                    missingTileNames = missingTiles,
                    expectedPaths = missingTiles.map { expectedPath(it, segmentDir) },
                )
            }

            val profilesDir = profilesDirProvider()
            val profileFile = File(profilesDir, profile.assetFileName)
            val lookupsFile = File(profilesDir, RoutingDefaults.LOOKUPS_FILE_NAME)
            if (!profileFile.isFile || !lookupsFile.isFile) {
                return@withContext RouteStatus.Error(
                    "Missing routing profile assets in ${profilesDir.absolutePath}",
                )
            }

            runBRouter(
                EngineRunRequest(
                    start = start,
                    end = end,
                    profile = profile,
                    profileFile = profileFile,
                    segmentDir = segmentDir,
                    requiredTiles = requiredTiles,
                ),
            )
        }

    private fun findMissingTiles(
        requiredTiles: List<String>,
        segmentDir: File,
    ): List<String> =
        if (tileLocator != null) {
            tileLocator.missingTileNames(requiredTiles)
        } else {
            requiredTiles.filterNot { name ->
                val candidate = File(segmentDir, "$name.rd5")
                candidate.isFile && candidate.length() > 0L
            }
        }

    private fun expectedPath(
        tileName: String,
        segmentDir: File,
    ): String = tileLocator?.expectedPathFor(tileName) ?: File(segmentDir, "$tileName.rd5").absolutePath

    private data class EngineRunRequest(
        val start: GeoPoint,
        val end: GeoPoint,
        val profile: RouteProfile,
        val profileFile: File,
        val segmentDir: File,
        val requiredTiles: List<String>,
    )

    private fun runBRouter(request: EngineRunRequest): RouteStatus {
        val context =
            RoutingContext().apply {
                localFunction = request.profileFile.absolutePath
            }
        val waypoints =
            mutableListOf(
                request.start.toOsmNodeNamed("from"),
                request.end.toOsmNodeNamed("to"),
            )
        return try {
            val engine = RoutingEngine(null, null, request.segmentDir, waypoints, context)
            engine.quite = true
            engine.doRun(maxRunningTimeMs)
            val errorMessage = engine.errorMessage
            val track = engine.foundTrack
            when {
                !errorMessage.isNullOrBlank() -> {
                    mapEngineError(errorMessage = errorMessage, segmentDir = request.segmentDir)
                }

                track == null || track.nodes.isEmpty() -> {
                    RouteStatus.Error("No route found between the selected points")
                }

                else -> {
                    track.toRouteStatus(
                        profile = request.profile,
                        start = request.start,
                        end = request.end,
                        usedTiles = request.requiredTiles,
                    )
                }
            }
        } catch (error: IllegalArgumentException) {
            mapEngineError(
                errorMessage = error.message ?: error.javaClass.simpleName,
                segmentDir = request.segmentDir,
            )
        } catch (error: IllegalStateException) {
            RouteStatus.Error(error.message ?: error.javaClass.simpleName)
        }
    }

    private fun mapEngineError(
        errorMessage: String,
        segmentDir: File,
    ): RouteStatus {
        val missingMatch = MISSING_DATAFILE_REGEX.find(errorMessage)
        if (missingMatch != null) {
            val tileName = missingMatch.groupValues[1].uppercase()
            return RouteStatus.MissingSegment(
                missingTileNames = listOf(tileName),
                expectedPaths = listOf(expectedPath(tileName, segmentDir)),
            )
        }
        return RouteStatus.Error(errorMessage)
    }

    private fun GeoPoint.toOsmNodeNamed(label: String): OsmNodeNamed =
        OsmNodeNamed().apply {
            name = label
            ilon = ((longitude + LON_OFFSET_DEG) * MICRODEG_SCALE).roundToInt()
            ilat = ((latitude + LAT_OFFSET_DEG) * MICRODEG_SCALE).roundToInt()
        }

    private fun OsmTrack.toRouteStatus(
        profile: RouteProfile,
        start: GeoPoint,
        end: GeoPoint,
        usedTiles: List<String>,
    ): RouteStatus {
        val routePoints =
            nodes.mapNotNull { element ->
                val lon = element.iLon / MICRODEG_SCALE - LON_OFFSET_DEG
                val lat = element.iLat / MICRODEG_SCALE - LAT_OFFSET_DEG
                GeoPoint.ofOrNull(latitude = lat, longitude = lon)
            }
        if (routePoints.size < 2) {
            return RouteStatus.Error("Route track contains fewer than two points")
        }
        return RouteStatus.Ready(
            ComputedRoute(
                profile = profile,
                start = start,
                end = end,
                points = routePoints,
                distanceMeters = distance.toDouble(),
                durationSeconds = totalSeconds.toLong().coerceAtLeast(0L),
                ascentMeters = ascend.toDouble().coerceAtLeast(0.0),
                usedTiles = usedTiles,
            ),
        )
    }

    private companion object {
        const val LON_OFFSET_DEG = 180.0
        const val LAT_OFFSET_DEG = 90.0
        const val MICRODEG_SCALE = 1_000_000.0
        val MISSING_DATAFILE_REGEX =
            Regex("""datafile\s+([EW]\d+_[NS]\d+)\.rd5\s+not\s+found""", RegexOption.IGNORE_CASE)
    }
}
