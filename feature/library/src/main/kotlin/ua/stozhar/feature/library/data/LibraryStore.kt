package ua.stozhar.feature.library.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistence contract for offline library bookmarks and reader font size.
 */
interface LibraryPreferencesStore {
    fun loadBookmarks(): List<LibraryBookmark>

    fun saveBookmarks(bookmarks: List<LibraryBookmark>)

    fun loadFontScalePercent(): Int

    fun saveFontScalePercent(percent: Int)
}

/**
 * [LibraryPreferencesStore] backed by app-private SharedPreferences.
 *
 * Stores bookmarks as a compact JSON array so no Room schema migration is
 * required by `:feature:library`.
 */
class SharedPreferencesLibraryStore(
    private val preferences: SharedPreferences,
) : LibraryPreferencesStore {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    override fun loadBookmarks(): List<LibraryBookmark> {
        val raw = preferences.getString(KEY_BOOKMARKS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let(::parseBookmark)
            }
        }.getOrDefault(emptyList())
    }

    override fun saveBookmarks(bookmarks: List<LibraryBookmark>) {
        val array = JSONArray()
        bookmarks.forEach { bookmark ->
            val obj =
                JSONObject()
                    .put(FIELD_ARCHIVE_ID, bookmark.archiveId)
                    .put(FIELD_ARCHIVE_TITLE, bookmark.archiveTitle)
                    .put(FIELD_PATH, bookmark.path)
                    .put(FIELD_TITLE, bookmark.title)
                    .put(FIELD_SAVED_AT, bookmark.savedAtEpochMs)
            array.put(obj)
        }
        preferences.edit { putString(KEY_BOOKMARKS, array.toString()) }
    }

    override fun loadFontScalePercent(): Int {
        val stored = preferences.getInt(KEY_FONT_SCALE, LibraryFontScale.DEFAULT_PERCENT)
        return LibraryFontScale.clamp(stored)
    }

    override fun saveFontScalePercent(percent: Int) {
        preferences.edit { putInt(KEY_FONT_SCALE, LibraryFontScale.clamp(percent)) }
    }

    private fun parseBookmark(item: JSONObject): LibraryBookmark? {
        val archiveId = item.optString(FIELD_ARCHIVE_ID)
        val path = item.optString(FIELD_PATH)
        return if (archiveId.isBlank() || path.isBlank()) {
            null
        } else {
            LibraryBookmark(
                archiveId = archiveId,
                archiveTitle = item.optString(FIELD_ARCHIVE_TITLE),
                path = path,
                title = item.optString(FIELD_TITLE).ifBlank { path },
                savedAtEpochMs = item.optLong(FIELD_SAVED_AT, 0L),
            )
        }
    }

    private companion object {
        const val PREFS_NAME = "stozhar_library_prefs"
        const val KEY_BOOKMARKS = "bookmarks_json"
        const val KEY_FONT_SCALE = "font_scale_percent"
        const val FIELD_ARCHIVE_ID = "archiveId"
        const val FIELD_ARCHIVE_TITLE = "archiveTitle"
        const val FIELD_PATH = "path"
        const val FIELD_TITLE = "title"
        const val FIELD_SAVED_AT = "savedAtEpochMs"
    }
}
