package ua.stozhar.core.sources

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import ua.stozhar.core.model.PackVersion
import java.io.IOException
import java.time.Instant

/**
 * Adapter for the Overpass API.
 *
 * Overpass returns query results rather than a file, so there is no size,
 * `ETag` or `Range`. The adapter POSTs the entry's small probe query to the
 * configured endpoints in order and reads `osm3s.timestamp_osm_base` from the
 * JSON answer: that timestamp identifies the OSM data snapshot and becomes the
 * version token (the `Osm3s` response also proves that the endpoint really
 * serves Ukraine-wide OSM data).
 *
 * Retry policy: each endpoint gets [maxAttemptsPerEndpoint] attempts for
 * retryable failures (I/O errors, HTTP 429 and 5xx, or a 200 answer that is
 * not a valid Overpass JSON document); the wait between attempts grows as
 * `initialBackoffMillis * 2^(attempt - 1)`. Permanent failures (other 4xx
 * statuses) skip straight to the next endpoint. Callers see a single
 * [SourceCheckException] when every endpoint failed.
 */
class OverpassAdapter(
    private val client: OkHttpClient,
    private val userAgent: String,
    private val maxAttemptsPerEndpoint: Int = DEFAULT_MAX_ATTEMPTS,
    private val initialBackoffMillis: Long = DEFAULT_INITIAL_BACKOFF_MILLIS,
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SourceAdapter<OverpassEntry> {
    init {
        require(maxAttemptsPerEndpoint >= 1) { "maxAttemptsPerEndpoint must be at least 1" }
        require(initialBackoffMillis >= 0) { "initialBackoffMillis must not be negative" }
    }

    override suspend fun check(
        entry: OverpassEntry,
        installed: PackVersion?,
    ): SourceVersion =
        withContext(ioDispatcher) {
            var result: SourceVersion? = null
            var lastError: Throwable? = null
            for (endpoint in entry.endpoints) {
                if (result == null) {
                    try {
                        result = queryEndpoint(endpoint, entry)
                    } catch (e: IOException) {
                        lastError = e
                    }
                }
            }
            result
                ?: throw SourceCheckException(
                    entry.id,
                    "No Overpass endpoint of source '${entry.id}' returned a data timestamp" +
                        (lastError?.message?.let { ": $it" } ?: ""),
                    lastError,
                )
        }

    private suspend fun queryEndpoint(
        endpoint: String,
        entry: OverpassEntry,
    ): SourceVersion {
        var lastError: EndpointFailure? = null
        for (attempt in 0 until maxAttemptsPerEndpoint) {
            if (attempt > 0) {
                val shift = (attempt - 1).coerceAtMost(MAX_BACKOFF_SHIFT)
                sleeper(initialBackoffMillis * (ONE_SHIFT shl shift))
            }
            try {
                return executeQuery(endpoint, entry)
            } catch (e: EndpointFailure) {
                lastError = e
                if (!e.retryable) break
            }
        }
        throw SourceCheckException(
            entry.id,
            lastError?.message ?: "Overpass endpoint $endpoint failed",
            lastError,
        )
    }

    private fun executeQuery(
        endpoint: String,
        entry: OverpassEntry,
    ): SourceVersion {
        val httpUrl =
            endpoint.toHttpUrlOrNull()
                ?: throw EndpointFailure("Invalid Overpass endpoint '$endpoint'", retryable = false)
        val request =
            Request
                .Builder()
                .url(httpUrl)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .post(FormBody.Builder().add("data", entry.probeQuery).build())
                .build()
        val payload =
            client.newCall(request).execute().use { response ->
                if (response.code == HTTP_OK) {
                    response.body.string()
                } else {
                    throw EndpointFailure(
                        "Overpass endpoint $endpoint returned HTTP ${response.code}",
                        retryable = response.code == HTTP_TOO_MANY_REQUESTS || response.code >= HTTP_SERVER_ERROR,
                    )
                }
            }
        return parseResponse(payload, endpoint)
    }

    private fun parseResponse(
        payload: String,
        endpoint: String,
    ): SourceVersion {
        val parsed =
            try {
                overpassJson.decodeFromString<OverpassResponseDto>(payload)
            } catch (e: IllegalArgumentException) {
                throw EndpointFailure("Overpass endpoint $endpoint returned malformed JSON", retryable = true, e)
            }
        val timestamp =
            parsed.osm3s
                ?.timestampOsmBase
                ?.trim()
                .orEmpty()
        val publishedAt = parseTimestamp(parsed, timestamp, endpoint)
        return SourceVersion(
            version = PackVersion(value = timestamp, publishedAt = publishedAt),
            url = endpoint,
        )
    }

    private fun parseTimestamp(
        parsed: OverpassResponseDto,
        timestamp: String,
        endpoint: String,
    ): Instant {
        if (timestamp.isEmpty()) {
            val remark = parsed.remark?.trim()?.takeIf { it.isNotEmpty() } ?: "missing osm3s.timestamp_osm_base"
            throw EndpointFailure(
                "Overpass endpoint $endpoint returned no data timestamp: $remark",
                retryable = true,
            )
        }
        return runCatching { Instant.parse(timestamp) }.getOrNull()
            ?: throw EndpointFailure(
                "Overpass endpoint $endpoint returned an invalid timestamp '$timestamp'",
                retryable = true,
            )
    }

    private class EndpointFailure(
        message: String,
        val retryable: Boolean,
        cause: Throwable? = null,
    ) : IOException(message, cause)

    @Serializable
    private data class OverpassResponseDto(
        val osm3s: Osm3sDto? = null,
        val remark: String? = null,
    )

    @Serializable
    private data class Osm3sDto(
        @SerialName("timestamp_osm_base")
        val timestampOsmBase: String? = null,
    )

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val HTTP_SERVER_ERROR = 500
        const val DEFAULT_MAX_ATTEMPTS = 2
        const val DEFAULT_INITIAL_BACKOFF_MILLIS = 1_000L
        const val ONE_SHIFT = 1L
        const val MAX_BACKOFF_SHIFT = 10
        val overpassJson =
            Json {
                ignoreUnknownKeys = true
                isLenient = false
            }
    }
}
