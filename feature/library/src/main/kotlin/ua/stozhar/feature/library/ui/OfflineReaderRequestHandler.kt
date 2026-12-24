package ua.stozhar.feature.library.ui

import ua.stozhar.feature.library.data.LibraryResource
import ua.stozhar.feature.library.data.LibraryUrlResolver

/** Outcome of resolving one WebView subresource request for the offline reader. */
internal sealed interface OfflineReaderResponse {
    /** The themed HTML document of the currently opened article. */
    data class Document(
        val html: String,
    ) : OfflineReaderResponse

    /** An embedded resource (CSS, image, font) read from the local ZIM archive. */
    data class Resource(
        val resource: LibraryResource,
    ) : OfflineReaderResponse

    /** Explicit HTTP failure status returned to WebView. */
    data class HttpError(
        val statusCode: Int,
        val reason: String,
    ) : OfflineReaderResponse

    /** Request handled locally by WebView itself (`data:`, `about:`, `blob:`). */
    data object PassThrough : OfflineReaderResponse
}

/**
 * Resolves WebView resource requests for one opened offline article.
 *
 * The reader loads articles from [LibraryUrlResolver.SYNTHETIC_ORIGIN] and
 * serves both the main document and its embedded resources from this handler:
 * - the URL of the current article returns the themed HTML document;
 * - any other synthetic-origin URL is read from the local ZIM archive;
 * - inline local schemes (`data:image/...`, `about:`, `blob:`) are passed through
 *   so WebView renders them natively without any network access;
 * - everything else (external hosts, missing entries) is rejected with an
 *   explicit HTTP status instead of being fetched from the network.
 */
internal class OfflineReaderRequestHandler(
    private val archiveId: String,
    articlePath: String,
    private val articleHtml: String,
    private val loadResourceBlocking: (archiveId: String, path: String) -> LibraryResource?,
) {
    private val currentPath = LibraryUrlResolver.normalizeZimPath(articlePath)

    fun handle(url: String): OfflineReaderResponse {
        if (LibraryUrlResolver.isInlineLocalUrl(url)) {
            return OfflineReaderResponse.PassThrough
        }
        val path =
            if (LibraryUrlResolver.isSyntheticOriginUrl(url)) {
                LibraryUrlResolver.extractZimPath(url)
            } else {
                null
            }
        return when {
            path == null -> rejectNonArchiveUrl(url)
            path == currentPath -> OfflineReaderResponse.Document(articleHtml)
            else -> loadArchiveResource(path)
        }
    }

    private fun rejectNonArchiveUrl(url: String): OfflineReaderResponse =
        if (LibraryUrlResolver.isSyntheticOriginUrl(url)) {
            OfflineReaderResponse.HttpError(STATUS_NOT_FOUND, "Not Found")
        } else {
            OfflineReaderResponse.HttpError(STATUS_FORBIDDEN, "Forbidden")
        }

    private fun loadArchiveResource(path: String): OfflineReaderResponse {
        val resource =
            loadResourceBlocking(archiveId, path)
                ?: return OfflineReaderResponse.HttpError(STATUS_NOT_FOUND, "Not Found")
        return OfflineReaderResponse.Resource(resource)
    }

    companion object {
        const val STATUS_FORBIDDEN = 403
        const val STATUS_NOT_FOUND = 404
    }
}
