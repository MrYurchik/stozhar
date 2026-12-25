package ua.stozhar.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room representation of a user-saved map bookmark (APP-308).
 *
 * [id] is a stable string identifier (UUID by default) preserved verbatim
 * across GPX export/import round-trips via the `stozhar:id` extension element.
 */
@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val name: String,
    val note: String? = null,
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Double? = null,
    val category: String = DEFAULT_CATEGORY,
    val symbol: String? = null,
    val colorHex: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
) {
    companion object {
        const val DEFAULT_CATEGORY: String = "general"
    }
}
