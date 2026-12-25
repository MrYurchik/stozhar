package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint

class BookmarkControllerTest {
    private val kyiv = GeoPoint(latitude = 50.4501, longitude = 30.5234)
    private val lviv = GeoPoint(latitude = 49.8397, longitude = 24.0297)

    private val sample =
        MapBookmark(
            id = "b1",
            name = "Київ",
            point = kyiv,
            category = BookmarkCategory.GENERAL,
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 2L,
        )

    @Test
    fun selectBookmarkUpdatesSelectionEventAndClearsPickMode() {
        val controller = BookmarkController()
        controller.startPickingLocation()
        assertTrue(controller.state.value.isPickingLocation)

        controller.selectBookmark(sample)
        val state = controller.state.value
        assertEquals(sample, state.selectedBookmark)
        assertFalse(state.isPickingLocation)
        assertEquals(1L, state.selectionEvent)
    }

    @Test
    fun setBookmarksRefreshesSelectedAndDropsDeleted() {
        val controller = BookmarkController()
        controller.selectBookmark(sample)

        val updated = sample.copy(name = "Київ (оновлено)")
        controller.setBookmarks(listOf(updated))
        assertEquals(
            "Київ (оновлено)",
            controller.state.value.selectedBookmark
                ?.name,
        )

        controller.setBookmarks(emptyList())
        assertNull(controller.state.value.selectedBookmark)
    }

    @Test
    fun mapTapOpensCreateEditorOnlyWhenPickingLocation() {
        val controller = BookmarkController()
        controller.handleMapTap(lviv)
        assertFalse(controller.state.value.isEditorOpen)

        controller.startPickingLocation()
        controller.handleMapTap(lviv)
        val state = controller.state.value
        assertTrue(state.isEditorOpen)
        assertFalse(state.isPickingLocation)
        assertNull(state.editingBookmark)
        assertEquals(lviv, state.editorInitialPoint)

        controller.dismissEditor()
        assertFalse(controller.state.value.isEditorOpen)
        assertNull(controller.state.value.editorInitialPoint)
    }

    @Test
    fun openEditEditorPopulatesEditingBookmark() {
        val controller = BookmarkController()
        controller.openEditEditor(sample)
        val state = controller.state.value
        assertTrue(state.isEditorOpen)
        assertEquals(sample, state.editingBookmark)
        assertEquals(kyiv, state.editorInitialPoint)
    }
}
