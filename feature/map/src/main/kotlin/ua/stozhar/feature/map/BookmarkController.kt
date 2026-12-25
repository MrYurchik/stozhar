package ua.stozhar.feature.map

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.stozhar.core.model.GeoPoint

/**
 * Engine-independent state holder for map bookmarks, editor dialog state,
 * tap-to-pick location mode, and GPX import/export status (APP-308).
 */
class BookmarkController {
    private val mutableState = MutableStateFlow(BookmarkLayerState())
    val state: StateFlow<BookmarkLayerState> = mutableState.asStateFlow()

    fun setBookmarks(bookmarks: List<MapBookmark>) {
        mutableState.update { current ->
            val refreshedSelection =
                current.selectedBookmark?.let { selected ->
                    bookmarks.firstOrNull { it.id == selected.id }
                }
            current.copy(
                bookmarks = bookmarks,
                selectedBookmark = refreshedSelection,
            )
        }
    }

    fun selectBookmark(bookmark: MapBookmark) {
        mutableState.update { current ->
            current.copy(
                selectedBookmark = bookmark,
                isPickingLocation = false,
                selectionEvent = current.selectionEvent + 1L,
            )
        }
    }

    fun clearSelection() {
        mutableState.update { it.copy(selectedBookmark = null) }
    }

    fun openCreateEditor(initialPoint: GeoPoint) {
        mutableState.update { current ->
            current.copy(
                editingBookmark = null,
                editorInitialPoint = initialPoint,
                isEditorOpen = true,
                isPickingLocation = false,
            )
        }
    }

    fun openEditEditor(bookmark: MapBookmark) {
        mutableState.update { current ->
            current.copy(
                editingBookmark = bookmark,
                editorInitialPoint = bookmark.point,
                isEditorOpen = true,
                isPickingLocation = false,
            )
        }
    }

    fun dismissEditor() {
        mutableState.update { current ->
            current.copy(
                editingBookmark = null,
                editorInitialPoint = null,
                isEditorOpen = false,
            )
        }
    }

    fun startPickingLocation() {
        mutableState.update { current ->
            current.copy(
                isPickingLocation = true,
                isEditorOpen = false,
            )
        }
    }

    fun cancelPickingLocation() {
        mutableState.update { it.copy(isPickingLocation = false) }
    }

    fun handleMapTap(point: GeoPoint) {
        val picking = mutableState.value.isPickingLocation
        if (!picking) return
        openCreateEditor(point)
    }

    fun setStatus(status: BookmarkStatus) {
        mutableState.update { it.copy(status = status) }
    }
}
