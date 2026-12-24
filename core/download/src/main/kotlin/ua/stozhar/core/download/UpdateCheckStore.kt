package ua.stozhar.core.download

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

/**
 * Durable storage for the latest pack update check snapshots.
 *
 * Keeping this behind an interface lets the update checker be unit-tested on
 * the JVM with an in-memory store, while production persists snapshots in
 * `SharedPreferences` without requiring a Room database schema migration.
 */
interface UpdateCheckStore {
    /** Returns the stored check snapshot for [packId], or `null` if never checked. */
    suspend fun find(packId: String): PackUpdateInfo?

    /** Returns all stored check snapshots. */
    suspend fun listAll(): List<PackUpdateInfo>

    /** Persists one pack's check snapshot. */
    suspend fun save(info: PackUpdateInfo)

    /** Persists a batch of check snapshots atomically from observers' perspective. */
    suspend fun saveAll(items: List<PackUpdateInfo>)

    /** Removes the stored check snapshot for [packId]. */
    suspend fun delete(packId: String)

    /** Observes the snapshot for [packId]. */
    fun observe(packId: String): Flow<PackUpdateInfo?>

    /** Observes every stored check snapshot. */
    fun observeAll(): Flow<List<PackUpdateInfo>>
}

/**
 * [UpdateCheckStore] backed by private `SharedPreferences`.
 *
 * Each field is stored under a flat `pack:<packId>:<field>` key so arbitrary
 * ETag values, URLs and version tokens require no custom escaping.
 */
class SharedPreferencesUpdateCheckStore internal constructor(
    private val preferences: SharedPreferences,
) : UpdateCheckStore {
    private val lock = Any()
    private val state = MutableStateFlow(loadAll())

    override suspend fun find(packId: String): PackUpdateInfo? = state.value[packId]

    override suspend fun listAll(): List<PackUpdateInfo> = state.value.values.toList()

    override suspend fun save(info: PackUpdateInfo) {
        saveAll(listOf(info))
    }

    override suspend fun saveAll(items: List<PackUpdateInfo>) {
        if (items.isEmpty()) return
        synchronized(lock) {
            val updated = state.value.toMutableMap()
            val ids = preferences.getStringSet(KEY_PACK_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            preferences.edit {
                items.forEach { info ->
                    ids.add(info.packId)
                    updated[info.packId] = info
                    writeInfo(info)
                }
                putStringSet(KEY_PACK_IDS, ids)
            }
            state.value = updated
        }
    }

    override suspend fun delete(packId: String) {
        synchronized(lock) {
            val ids = preferences.getStringSet(KEY_PACK_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            ids.remove(packId)
            preferences.edit {
                removeInfo(packId)
                putStringSet(KEY_PACK_IDS, ids)
            }
            state.value = state.value - packId
        }
    }

    override fun observe(packId: String): Flow<PackUpdateInfo?> = state.map { it[packId] }

    override fun observeAll(): Flow<List<PackUpdateInfo>> = state.map { it.values.toList() }

    private fun loadAll(): Map<String, PackUpdateInfo> {
        val ids = preferences.getStringSet(KEY_PACK_IDS, emptySet()).orEmpty()
        val result = mutableMapOf<String, PackUpdateInfo>()
        ids.forEach { packId ->
            readPackUpdateInfo(preferences, packId)?.let { result[packId] = it }
        }
        return result
    }

    private fun SharedPreferences.Editor.writeInfo(info: PackUpdateInfo) {
        writePackUpdateInfo(this, info)
    }

    private fun SharedPreferences.Editor.removeInfo(packId: String) {
        removePackUpdateInfo(this, packId)
    }

    companion object {
        private const val PREFERENCES_NAME = "stozhar_pack_updates"
        private const val KEY_PACK_IDS = "pack_ids"

        /** Opens the update check store for the application context of [context]. */
        fun create(context: Context): SharedPreferencesUpdateCheckStore =
            SharedPreferencesUpdateCheckStore(
                context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE),
            )
    }
}

private const val KEY_PREFIX = "pack:"
private const val FIELD_SOURCE_ID = "source_id"
private const val FIELD_STATUS = "status"
private const val FIELD_INSTALLED_VERSION = "installed_version"
private const val FIELD_AVAILABLE_VERSION = "available_version"
private const val FIELD_AVAILABLE_PUBLISHED_AT = "available_published_at"
private const val FIELD_AVAILABLE_SIZE = "available_size"
private const val FIELD_AVAILABLE_SHA256 = "available_sha256"
private const val FIELD_RESOLVED_URL = "resolved_url"
private const val FIELD_RESOLVED_FILE_NAME = "resolved_file_name"
private const val FIELD_MIRRORS = "mirrors"
private const val FIELD_CHECKED_AT = "checked_at"
private const val FIELD_ERROR_CODE = "error_code"

private val ALL_UPDATE_FIELDS =
    listOf(
        FIELD_SOURCE_ID,
        FIELD_STATUS,
        FIELD_INSTALLED_VERSION,
        FIELD_AVAILABLE_VERSION,
        FIELD_AVAILABLE_PUBLISHED_AT,
        FIELD_AVAILABLE_SIZE,
        FIELD_AVAILABLE_SHA256,
        FIELD_RESOLVED_URL,
        FIELD_RESOLVED_FILE_NAME,
        FIELD_MIRRORS,
        FIELD_CHECKED_AT,
        FIELD_ERROR_CODE,
    )

private fun updateKeyPrefix(packId: String): String = "$KEY_PREFIX$packId:"

private fun writePackUpdateInfo(
    editor: SharedPreferences.Editor,
    info: PackUpdateInfo,
) {
    val prefix = updateKeyPrefix(info.packId)
    editor.putString("$prefix$FIELD_SOURCE_ID", info.sourceId)
    editor.putString("$prefix$FIELD_STATUS", info.status.name)
    editor.putOptionalString("$prefix$FIELD_INSTALLED_VERSION", info.installedVersionValue)
    editor.putOptionalString("$prefix$FIELD_AVAILABLE_VERSION", info.availableVersionValue)
    editor.putOptionalLong("$prefix$FIELD_AVAILABLE_PUBLISHED_AT", info.availablePublishedAt?.toEpochMilli())
    editor.putOptionalLong("$prefix$FIELD_AVAILABLE_SIZE", info.availableSizeBytes)
    editor.putOptionalString("$prefix$FIELD_AVAILABLE_SHA256", info.availableSha256)
    editor.putOptionalString("$prefix$FIELD_RESOLVED_URL", info.resolvedUrl)
    editor.putOptionalString("$prefix$FIELD_RESOLVED_FILE_NAME", info.resolvedFileName)
    editor.putString("$prefix$FIELD_MIRRORS", encodeMirrors(info.mirrors))
    editor.putLong("$prefix$FIELD_CHECKED_AT", info.checkedAt)
    editor.putOptionalString("$prefix$FIELD_ERROR_CODE", info.errorCode)
}

private fun removePackUpdateInfo(
    editor: SharedPreferences.Editor,
    packId: String,
) {
    val prefix = updateKeyPrefix(packId)
    ALL_UPDATE_FIELDS.forEach { field -> editor.remove("$prefix$field") }
}

private fun readPackUpdateInfo(
    preferences: SharedPreferences,
    packId: String,
): PackUpdateInfo? {
    val prefix = updateKeyPrefix(packId)
    val sourceId = preferences.getString("$prefix$FIELD_SOURCE_ID", null) ?: return null
    val statusName = preferences.getString("$prefix$FIELD_STATUS", null)
    val status =
        statusName?.let { runCatching { PackUpdateStatus.valueOf(it) }.getOrNull() }
            ?: PackUpdateStatus.FAILED
    val publishedAtMillis = preferences.readOptionalLong("$prefix$FIELD_AVAILABLE_PUBLISHED_AT")
    val mirrorsEncoded = preferences.getString("$prefix$FIELD_MIRRORS", "").orEmpty()
    return PackUpdateInfo(
        packId = packId,
        sourceId = sourceId,
        status = status,
        installedVersionValue = preferences.getString("$prefix$FIELD_INSTALLED_VERSION", null),
        availableVersionValue = preferences.getString("$prefix$FIELD_AVAILABLE_VERSION", null),
        availablePublishedAt = publishedAtMillis?.let(Instant::ofEpochMilli),
        availableSizeBytes = preferences.readOptionalLong("$prefix$FIELD_AVAILABLE_SIZE"),
        availableSha256 = preferences.getString("$prefix$FIELD_AVAILABLE_SHA256", null),
        resolvedUrl = preferences.getString("$prefix$FIELD_RESOLVED_URL", null),
        resolvedFileName = preferences.getString("$prefix$FIELD_RESOLVED_FILE_NAME", null),
        mirrors = decodeMirrors(mirrorsEncoded),
        checkedAt = preferences.getLong("$prefix$FIELD_CHECKED_AT", 0L),
        errorCode = preferences.getString("$prefix$FIELD_ERROR_CODE", null),
    )
}

private fun SharedPreferences.readOptionalLong(key: String): Long? = if (contains(key)) getLong(key, 0L) else null

private fun SharedPreferences.Editor.putOptionalString(
    key: String,
    value: String?,
) {
    if (value == null) remove(key) else putString(key, value)
}

private fun SharedPreferences.Editor.putOptionalLong(
    key: String,
    value: Long?,
) {
    if (value == null) remove(key) else putLong(key, value)
}
