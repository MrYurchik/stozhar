package ua.stozhar.feature.map

import androidx.compose.runtime.Immutable
import ua.stozhar.core.database.entity.BookmarkEntity
import ua.stozhar.core.model.GeoPoint

/**
 * Categories for user-saved map bookmarks (APP-308).
 *
 * Stored in Room and exported to GPX `<type>` using the stable [key].
 */
enum class BookmarkCategory(
    val key: String,
    val colorArgb: Int,
) {
    GENERAL("general", 0xFFFFB300.toInt()),
    WATER("water", 0xFF29B6F6.toInt()),
    SHELTER("shelter", 0xFF66BB6A.toInt()),
    MEDICAL("medical", 0xFFEF5350.toInt()),
    DANGER("danger", 0xFFFF5252.toInt()),
    CAMP("camp", 0xFFAB47BC.toInt()),
    SUPPLY("supply", 0xFF26A69A.toInt()),
    OTHER("other", 0xFF90A4AE.toInt()),
    ;

    companion object {
        /** Maps a stored or GPX `<type>` value back to a category, defaulting to [GENERAL]. */
        fun fromKey(key: String?): BookmarkCategory {
            if (key.isNullOrBlank()) return GENERAL
            val normalized = key.trim().lowercase()
            return entries.firstOrNull { it.key == normalized || it.name.lowercase() == normalized } ?: GENERAL
        }
    }
}

/**
 * Immutable domain model for a saved map bookmark.
 */
@Immutable
data class MapBookmark(
    val id: String,
    val name: String,
    val point: GeoPoint,
    val note: String? = null,
    val elevationMeters: Double? = null,
    val category: BookmarkCategory = BookmarkCategory.GENERAL,
    val symbol: String? = null,
    val colorHex: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

/** Converts a Room [BookmarkEntity] into a [MapBookmark] domain model. */
fun BookmarkEntity.toBookmark(): MapBookmark =
    MapBookmark(
        id = id,
        name = name,
        point = GeoPoint(latitude = latitude, longitude = longitude),
        note = note,
        elevationMeters = elevationMeters,
        category = BookmarkCategory.fromKey(category),
        symbol = symbol,
        colorHex = colorHex,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )

/** Converts a [MapBookmark] domain model into a Room [BookmarkEntity]. */
fun MapBookmark.toEntity(): BookmarkEntity =
    BookmarkEntity(
        id = id,
        name = name,
        note = note,
        latitude = point.latitude,
        longitude = point.longitude,
        elevationMeters = elevationMeters,
        category = category.key,
        symbol = symbol,
        colorHex = colorHex,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )

/** Transient feedback shown inside the bookmarks panel. */
sealed interface BookmarkStatus {
    data object Idle : BookmarkStatus

    data object Working : BookmarkStatus

    data class Saved(
        val name: String,
    ) : BookmarkStatus

    data class Deleted(
        val name: String,
    ) : BookmarkStatus

    data class Exported(
        val count: Int,
    ) : BookmarkStatus

    data class Imported(
        val count: Int,
        val skippedCount: Int,
    ) : BookmarkStatus

    data class Error(
        val message: String,
    ) : BookmarkStatus
}

/**
 * Immutable UI state for the bookmarks overlay and editor.
 */
@Immutable
data class BookmarkLayerState(
    val bookmarks: List<MapBookmark> = emptyList(),
    val selectedBookmark: MapBookmark? = null,
    val editingBookmark: MapBookmark? = null,
    val editorInitialPoint: GeoPoint? = null,
    val isEditorOpen: Boolean = false,
    val isPickingLocation: Boolean = false,
    val status: BookmarkStatus = BookmarkStatus.Idle,
    val selectionEvent: Long = 0L,
)

/** Shared constants for bookmarks and GPX export/import. */
object BookmarkDefaults {
    const val GPX_MIME_TYPE: String = "application/gpx+xml"
    const val GPX_FILE_NAME: String = "stozhar-bookmarks.gpx"
    const val GPX_CREATOR: String = "Stozhar"
    const val GPX_NAMESPACE: String = "http://www.topografix.com/GPX/1/1"
    const val STOZHAR_GPX_NAMESPACE: String = "https://stozhar.ua/gpx/1"
    const val DEFAULT_BOOKMARK_NAME: String = "Bookmark"
}
