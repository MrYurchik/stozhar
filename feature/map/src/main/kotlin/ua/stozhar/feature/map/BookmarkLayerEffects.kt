package ua.stozhar.feature.map

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Side effects wiring Room-backed bookmarks into the map screen overlay and
 * state holder.
 */
@Composable
internal fun BookmarkLayerEffects(
    engine: MapsforgeMapEngine,
    bookmarkRepository: BookmarkRepository,
    bookmarkController: BookmarkController,
    bookmarkState: BookmarkLayerState,
) {
    LaunchedEffect(engine, bookmarkController) {
        engine.bookmarkOverlay.onBookmarkTapListener = bookmarkController::selectBookmark
        engine.bookmarkOverlay.onMapTapListener = bookmarkController::handleMapTap
    }

    LaunchedEffect(bookmarkRepository, bookmarkController) {
        bookmarkRepository.observeBookmarks().collect { bookmarks ->
            bookmarkController.setBookmarks(bookmarks)
        }
    }

    LaunchedEffect(engine, bookmarkState) {
        engine.bookmarkOverlay.update(bookmarkState)
    }
}

internal suspend fun exportBookmarksToUri(
    contentResolver: android.content.ContentResolver,
    uri: Uri,
    bookmarkRepository: BookmarkRepository,
    bookmarkController: BookmarkController,
) {
    bookmarkController.setStatus(BookmarkStatus.Working)
    try {
        val all = bookmarkRepository.getAll()
        val xml = GpxBookmarkCodec.export(all)
        withContext(Dispatchers.IO) {
            contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(xml.toByteArray(Charsets.UTF_8))
            } ?: throw IOException("Output stream unavailable")
        }
        bookmarkController.setStatus(BookmarkStatus.Exported(all.size))
    } catch (error: IOException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    } catch (error: SecurityException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    }
}

internal suspend fun importBookmarksFromUri(
    contentResolver: android.content.ContentResolver,
    uri: Uri,
    bookmarkRepository: BookmarkRepository,
    bookmarkController: BookmarkController,
) {
    bookmarkController.setStatus(BookmarkStatus.Working)
    try {
        val xml =
            withContext(Dispatchers.IO) {
                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: throw IOException("Input stream unavailable")
            }
        when (val result = bookmarkRepository.importGpx(xml)) {
            is GpxImportResult.Success -> {
                bookmarkController.setStatus(BookmarkStatus.Imported(result.bookmarks.size, result.skippedCount))
            }

            is GpxImportResult.Error -> {
                bookmarkController.setStatus(BookmarkStatus.Error(result.message))
            }
        }
    } catch (error: IOException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    } catch (error: SecurityException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    }
}
