package ua.stozhar.feature.map

import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Maximum GPX file size accepted via SAF import (16 MiB). */
internal const val MAX_GPX_IMPORT_BYTES: Long = 16L * 1024L * 1024L

/**
 * Side effects wiring Room-backed bookmarks into the map screen overlay and
 * state holder.
 */
@Suppress("LongParameterList")
@Composable
internal fun BookmarkLayerEffects(
    engine: MapsforgeMapEngine,
    bookmarkRepository: BookmarkRepository,
    bookmarkController: BookmarkController,
    poiController: PoiLayerController,
    shelterController: ShelterLayerController,
    bookmarkState: BookmarkLayerState,
) {
    LaunchedEffect(engine, bookmarkController, poiController, shelterController) {
        engine.bookmarkOverlay.onBookmarkTapListener = { bookmark ->
            poiController.selectPoi(null)
            shelterController.selectShelter(null)
            bookmarkController.selectBookmark(bookmark)
        }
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

internal fun readBoundedUtf8Text(
    input: InputStream,
    maxBytes: Long = MAX_GPX_IMPORT_BYTES,
): String {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        total += read
        if (total > maxBytes) {
            throw IOException("GPX file exceeds $maxBytes bytes limit")
        }
        output.write(buffer, 0, read)
    }
    return output.toString(Charsets.UTF_8.name())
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
    } catch (error: SQLiteException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    } catch (error: IllegalStateException) {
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
                contentResolver.openInputStream(uri)?.use { stream ->
                    readBoundedUtf8Text(stream)
                } ?: throw IOException("Input stream unavailable")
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
    } catch (error: SQLiteException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    } catch (error: IllegalStateException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    }
}

internal suspend fun saveBookmarkWithFeedback(
    bookmark: MapBookmark,
    bookmarkRepository: BookmarkRepository,
    bookmarkController: BookmarkController,
) {
    try {
        bookmarkRepository.save(bookmark)
        bookmarkController.dismissEditor()
        bookmarkController.setStatus(BookmarkStatus.Saved(bookmark.name))
    } catch (error: SQLiteException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    } catch (error: IOException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    } catch (error: IllegalStateException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    }
}

internal suspend fun deleteBookmarkWithFeedback(
    bookmark: MapBookmark,
    bookmarkRepository: BookmarkRepository,
    bookmarkController: BookmarkController,
) {
    try {
        bookmarkRepository.delete(bookmark.id)
        if (bookmarkController.state.value.selectedBookmark
                ?.id == bookmark.id
        ) {
            bookmarkController.clearSelection()
        }
        bookmarkController.setStatus(BookmarkStatus.Deleted(bookmark.name))
    } catch (error: SQLiteException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    } catch (error: IOException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    } catch (error: IllegalStateException) {
        bookmarkController.setStatus(BookmarkStatus.Error(error.message ?: error.javaClass.simpleName))
    }
}
