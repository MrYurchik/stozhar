package ua.stozhar.core.sources

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import ua.stozhar.core.model.PackVersion
import ua.stozhar.core.model.UpdateSignal
import java.io.IOException
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Adapter for single-file HTTP sources (Mapsforge map and POI, GeoNames,
 * BRouter segments).
 *
 * The version token is the validator declared by the entry's update signal:
 * the normalized `ETag` for [UpdateSignal.HTTP_ETAG] or the `Last-Modified`
 * header for [UpdateSignal.HTTP_LAST_MODIFIED]. When the preferred validator
 * is absent the other one is used. The size comes from `Content-Length` (or
 * from `Content-Range` when the server rejects `HEAD` and only answers a
 * one-byte range request).
 *
 * When [installed] is supplied, conditional headers are sent and an HTTP 304
 * response returns the installed version unchanged. Mirrors are tried in order
 * when a URL fails with an I/O error or a non-success status.
 */
class HttpFileSourceAdapter(
    private val client: OkHttpClient,
    private val userAgent: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SourceAdapter<HttpFileEntry> {
    override suspend fun check(
        entry: HttpFileEntry,
        installed: PackVersion?,
    ): SourceVersion =
        withContext(ioDispatcher) {
            val primaryUrl =
                entry.dataSource.url
                    ?: throw SourceCheckException(entry.id, "Source '${entry.id}' has no URL")
            val candidates = listOf(primaryUrl) + entry.mirrors
            var result: SourceVersion? = null
            var lastError: Throwable? = null
            for (candidate in candidates) {
                if (result == null) {
                    try {
                        result = fetch(candidate, entry, installed)
                    } catch (e: IOException) {
                        lastError = e
                    }
                }
            }
            result
                ?: throw SourceCheckException(
                    entry.id,
                    "No URL of source '${entry.id}' could be checked" +
                        (lastError?.message?.let { ": $it" } ?: ""),
                    lastError,
                )
        }

    private fun fetch(
        url: String,
        entry: HttpFileEntry,
        installed: PackVersion?,
    ): SourceVersion {
        val httpUrl =
            url.toHttpUrlOrNull()
                ?: throw SourceCheckException(entry.id, "Invalid URL '$url' in source '${entry.id}'")
        val conditional = conditionalHeaders(entry.dataSource.updateSignal, installed)
        val headRequest =
            Request
                .Builder()
                .url(httpUrl)
                .head()
                .header("User-Agent", userAgent)
                .apply { conditional.forEach { (name, value) -> header(name, value) } }
                .build()
        return client.newCall(headRequest).execute().use { response ->
            when (response.code) {
                HTTP_NOT_MODIFIED -> {
                    notModified(entry, installed, url, response)
                }

                HTTP_METHOD_NOT_ALLOWED, HTTP_NOT_IMPLEMENTED -> {
                    fetchRange(httpUrl, url, entry, installed, conditional)
                }

                HTTP_OK -> {
                    versionFrom(entry, url, response)
                }

                else -> {
                    throw SourceCheckException(entry.id, "HTTP ${response.code} from $url")
                }
            }
        }
    }

    private fun fetchRange(
        httpUrl: HttpUrl,
        url: String,
        entry: HttpFileEntry,
        installed: PackVersion?,
        conditional: List<Pair<String, String>>,
    ): SourceVersion {
        val request =
            Request
                .Builder()
                .url(httpUrl)
                .get()
                .header("Range", RANGE_PROBE)
                .header("User-Agent", userAgent)
                .apply { conditional.forEach { (name, value) -> header(name, value) } }
                .build()
        return client.newCall(request).execute().use { response ->
            when (response.code) {
                HTTP_NOT_MODIFIED -> {
                    notModified(entry, installed, url, response)
                }

                HTTP_PARTIAL_CONTENT -> {
                    versionFrom(entry, url, response, contentRangeTotal(response.header("Content-Range")))
                }

                HTTP_OK -> {
                    versionFrom(entry, url, response)
                }

                else -> {
                    throw SourceCheckException(entry.id, "HTTP ${response.code} from $url")
                }
            }
        }
    }

    private fun notModified(
        entry: HttpFileEntry,
        installed: PackVersion?,
        url: String,
        response: Response,
    ): SourceVersion {
        val current =
            installed
                ?: throw SourceCheckException(
                    entry.id,
                    "HTTP 304 from $url but no installed version was supplied",
                )
        val value =
            when (entry.dataSource.updateSignal) {
                UpdateSignal.HTTP_ETAG -> {
                    response.header("ETag")?.let(::normalizeEtag) ?: current.value
                }

                UpdateSignal.HTTP_LAST_MODIFIED -> {
                    response.header("Last-Modified")?.trim()?.takeIf { it.isNotEmpty() } ?: current.value
                }

                else -> {
                    current.value
                }
            }
        return SourceVersion(
            version = current.copy(value = value),
            url = url,
            fileName = entry.fileName,
            mirrors = entry.mirrors,
        )
    }

    private fun versionFrom(
        entry: HttpFileEntry,
        url: String,
        response: Response,
        sizeOverride: Long? = null,
    ): SourceVersion {
        val etag = response.header("ETag")?.let(::normalizeEtag)
        val lastModifiedRaw = response.header("Last-Modified")?.trim()?.takeIf { it.isNotEmpty() }
        val lastModifiedInstant = lastModifiedRaw?.let(::parseHttpDate)
        val sizeBytes =
            (sizeOverride ?: response.header("Content-Length")?.toLongOrNull())
                ?.takeIf { it >= 0 }
        val value =
            when (entry.dataSource.updateSignal) {
                UpdateSignal.HTTP_ETAG -> etag ?: lastModifiedRaw
                UpdateSignal.HTTP_LAST_MODIFIED -> lastModifiedRaw ?: etag
                else -> null
            }
        if (value.isNullOrBlank()) {
            throw SourceCheckException(
                entry.id,
                "Response from $url carries neither ETag nor Last-Modified",
            )
        }
        return SourceVersion(
            version =
                PackVersion(
                    value = value,
                    publishedAt = lastModifiedInstant,
                    sizeBytes = sizeBytes,
                ),
            url = url,
            fileName = entry.fileName,
            mirrors = entry.mirrors,
        )
    }

    private fun conditionalHeaders(
        signal: UpdateSignal,
        installed: PackVersion?,
    ): List<Pair<String, String>> {
        if (installed == null) return emptyList()
        return when (signal) {
            UpdateSignal.HTTP_ETAG -> {
                listOf("If-None-Match" to "\"${installed.value}\"")
            }

            UpdateSignal.HTTP_LAST_MODIFIED -> {
                if (parseHttpDate(installed.value) != null) {
                    listOf("If-Modified-Since" to installed.value)
                } else {
                    emptyList()
                }
            }

            else -> {
                emptyList()
            }
        }
    }

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_PARTIAL_CONTENT = 206
        const val HTTP_NOT_MODIFIED = 304
        const val HTTP_METHOD_NOT_ALLOWED = 405
        const val HTTP_NOT_IMPLEMENTED = 501
        const val RANGE_PROBE = "bytes=0-0"
    }
}

/** Removes the weak prefix and quotes from an `ETag`, returning `null` when empty. */
internal fun normalizeEtag(raw: String): String? {
    val trimmed = raw.trim()
    val withoutWeakness = if (trimmed.startsWith("W/")) trimmed.removePrefix("W/") else trimmed
    val unquoted = withoutWeakness.trim().removeSurrounding("\"")
    return unquoted.takeIf { it.isNotEmpty() }
}

/** Parses an HTTP date (RFC 1123), returning `null` for malformed values. */
internal fun parseHttpDate(raw: String): Instant? =
    runCatching {
        ZonedDateTime.parse(raw.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
    }.getOrNull()

/** Extracts the total size from a `Content-Range: bytes 0-0/<total>` header. */
internal fun contentRangeTotal(header: String?): Long? =
    header?.let {
        HttpRangePattern
            .find(it)
            ?.groupValues
            ?.get(1)
            ?.toLongOrNull()
    }

private val HttpRangePattern = Regex("^bytes \\d+-\\d+/(\\d+)$")
