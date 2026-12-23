package ua.stozhar.core.sources

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import ua.stozhar.core.model.PackVersion
import java.time.Instant

/**
 * Adapter for a single GGUF file on Hugging Face.
 *
 * Two public API requests are made:
 * 1. `/api/models/<repo>/revision/<revision>` resolves the configured revision
 *    (a commit SHA or a branch/tag) to the commit SHA and its modification
 *    date.
 * 2. `/api/models/<repo>/tree/<sha>` locates the configured file and returns
 *    its size and, for LFS files, the SHA-256 in `lfs.oid`.
 *
 * The version token is the resolved commit SHA, the size is the file size and
 * the checksum is the LFS SHA-256 when the file is stored in LFS (small files
 * are regular git blobs, so they have no SHA-256 and only their size is
 * reported). The returned download URL pins the resolved commit SHA so the
 * bytes cannot change between the version check and the download.
 *
 * Gated repositories answer anonymous API calls with HTTP 401, which surfaces
 * as a [SourceCheckException]; the registry only lists non-gated repositories.
 */
class HuggingFaceAdapter(
    private val client: OkHttpClient,
    private val userAgent: String,
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SourceAdapter<HuggingFaceEntry> {
    override suspend fun check(
        entry: HuggingFaceEntry,
        installed: PackVersion?,
    ): SourceVersion =
        withContext(ioDispatcher) {
            val metadata = fetchJson<RevisionDto>(revisionUrl(entry), entry.id)
            val commitSha = metadata.sha.trim()
            if (commitSha.isEmpty()) {
                throw SourceCheckException(entry.id, "Hugging Face API returned an empty revision sha")
            }
            val tree = fetchJson<List<TreeItemDto>>(treeUrl(entry, commitSha), entry.id)
            val file =
                tree.firstOrNull { it.path == entry.fileName && it.type != DIRECTORY_TYPE }
                    ?: throw SourceCheckException(
                        entry.id,
                        "Hugging Face revision $commitSha has no file '${entry.fileName}'",
                    )
            val sha256 =
                file.lfs
                    ?.oid
                    ?.trim()
                    ?.lowercase()
                    ?.takeIf { SHA256_HEX.matches(it) }
            val sizeBytes = (file.lfs?.size ?: file.size)?.takeIf { it >= 0 }
            SourceVersion(
                version =
                    PackVersion(
                        value = commitSha,
                        publishedAt = parseIsoInstant(metadata.lastModified),
                        sizeBytes = sizeBytes,
                        sha256 = sha256,
                    ),
                url = resolveUrl(entry, commitSha).toString(),
                fileName = entry.fileName,
            )
        }

    private inline fun <reified T> fetchJson(
        url: HttpUrl,
        sourceId: String,
    ): T {
        val request =
            Request
                .Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .get()
                .build()
        val payload =
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw SourceCheckException(
                        sourceId,
                        "Hugging Face API returned HTTP ${response.code} for $url",
                    )
                }
                response.body.string()
            }
        return try {
            apiJson.decodeFromString<T>(payload)
        } catch (e: IllegalArgumentException) {
            // SerializationException is an IllegalArgumentException, so one catch covers both.
            throw SourceCheckException(sourceId, "Malformed Hugging Face API response from $url", e)
        }
    }

    private fun revisionUrl(entry: HuggingFaceEntry): HttpUrl =
        baseUrl
            .newBuilder()
            .addPathSegments("api/models/${entry.repoId}/revision/${entry.revision}")
            .build()

    private fun treeUrl(
        entry: HuggingFaceEntry,
        commitSha: String,
    ): HttpUrl =
        baseUrl
            .newBuilder()
            .addPathSegments("api/models/${entry.repoId}/tree/$commitSha")
            .build()

    private fun resolveUrl(
        entry: HuggingFaceEntry,
        commitSha: String,
    ): HttpUrl =
        baseUrl
            .newBuilder()
            .addPathSegments(entry.repoId)
            .addPathSegment("resolve")
            .addPathSegment(commitSha)
            .addPathSegment(entry.fileName)
            .build()

    private fun parseIsoInstant(raw: String?): Instant? =
        raw?.let { runCatching { Instant.parse(it.trim()) }.getOrNull() }

    @Serializable
    private data class RevisionDto(
        val sha: String,
        val lastModified: String? = null,
    )

    @Serializable
    private data class TreeItemDto(
        val type: String? = null,
        val path: String,
        val size: Long? = null,
        val lfs: LfsDto? = null,
    )

    @Serializable
    private data class LfsDto(
        val oid: String,
        val size: Long? = null,
    )

    private companion object {
        val DEFAULT_BASE_URL: HttpUrl = "https://huggingface.co/".toHttpUrl()
        const val DIRECTORY_TYPE = "directory"
        val SHA256_HEX = Regex("^[0-9a-f]{64}$")
        val apiJson =
            Json {
                ignoreUnknownKeys = true
                isLenient = false
            }
    }
}
