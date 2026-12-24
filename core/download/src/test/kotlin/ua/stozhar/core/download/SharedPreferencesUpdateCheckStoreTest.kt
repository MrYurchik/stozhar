package ua.stozhar.core.download

import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SharedPreferencesUpdateCheckStoreTest {
    @Test
    fun `persists and reloads all snapshot fields across store instances`() =
        runBlocking {
            val prefs = InMemorySharedPreferences()
            val store = SharedPreferencesUpdateCheckStore(prefs)
            val info =
                PackUpdateInfo(
                    packId = "map-ukraine",
                    sourceId = "mapsforge-map-ukraine",
                    status = PackUpdateStatus.UPDATE_AVAILABLE,
                    installedVersionValue = "etag-v1",
                    availableVersionValue = "\"etag-v2\"",
                    availablePublishedAt = Instant.parse("2026-12-23T12:00:00Z"),
                    availableSizeBytes = 900_000_000L,
                    availableSha256 = "a".repeat(64),
                    resolvedUrl = "https://example.org/ukraine.map",
                    resolvedFileName = "ukraine.map",
                    mirrors =
                        listOf(
                            "https://mirror1.example.org/ukraine.map",
                            "https://mirror2.example.org/ukraine.map",
                        ),
                    checkedAt = 1_798_066_500_000L,
                    errorCode = "source_check_failed",
                )

            store.save(info)

            val reloaded = SharedPreferencesUpdateCheckStore(prefs)
            assertEquals(info, reloaded.find("map-ukraine"))
            assertEquals(listOf(info), reloaded.listAll())

            reloaded.delete("map-ukraine")
            val afterDelete = SharedPreferencesUpdateCheckStore(prefs)
            assertNull(afterDelete.find("map-ukraine"))
            assertTrue(afterDelete.listAll().isEmpty())
        }

    @Test
    fun `concurrent save saveAll and delete preserve all surviving pack ids`() =
        runBlocking {
            val prefs = InMemorySharedPreferences()
            val store = SharedPreferencesUpdateCheckStore(prefs)
            val packCount = 40
            val deletedIds = (0 until packCount step 4).map { "pack-$it" }.toSet()

            coroutineScope {
                for (index in 0 until packCount) {
                    launch(Dispatchers.Default) {
                        val info =
                            PackUpdateInfo(
                                packId = "pack-$index",
                                sourceId = "src-$index",
                                status = PackUpdateStatus.UP_TO_DATE,
                                availableVersionValue = "v1",
                                checkedAt = index.toLong(),
                            )
                        if (index % 2 == 0) {
                            store.save(info)
                        } else {
                            store.saveAll(listOf(info))
                        }
                    }
                }
            }

            coroutineScope {
                deletedIds.forEach { packId ->
                    launch(Dispatchers.Default) {
                        store.delete(packId)
                    }
                }
            }

            val expectedIds = (0 until packCount).map { "pack-$it" }.toSet() - deletedIds
            val inMemoryIds = store.listAll().map { it.packId }.toSet()
            val persistedIds = SharedPreferencesUpdateCheckStore(prefs).listAll().map { it.packId }.toSet()
            assertEquals(expectedIds, inMemoryIds)
            assertEquals(expectedIds, persistedIds)
        }
}

private class InMemorySharedPreferences : SharedPreferences {
    private val data = mutableMapOf<String, Any?>()
    private val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    override fun getAll(): MutableMap<String, *> = synchronized(data) { data.toMutableMap() }

    override fun getString(
        key: String?,
        defValue: String?,
    ): String? = synchronized(data) { (data[key] as? String) ?: defValue }

    override fun getStringSet(
        key: String?,
        defValues: MutableSet<String>?,
    ): MutableSet<String>? =
        synchronized(data) {
            @Suppress("UNCHECKED_CAST")
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        }

    override fun getInt(
        key: String?,
        defValue: Int,
    ): Int = synchronized(data) { (data[key] as? Int) ?: defValue }

    override fun getLong(
        key: String?,
        defValue: Long,
    ): Long = synchronized(data) { (data[key] as? Long) ?: defValue }

    override fun getFloat(
        key: String?,
        defValue: Float,
    ): Float = synchronized(data) { (data[key] as? Float) ?: defValue }

    override fun getBoolean(
        key: String?,
        defValue: Boolean,
    ): Boolean = synchronized(data) { (data[key] as? Boolean) ?: defValue }

    override fun contains(key: String?): Boolean = synchronized(data) { data.containsKey(key) }

    override fun edit(): SharedPreferences.Editor = InMemoryEditor()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) {
        if (listener != null) listeners.add(listener)
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) {
        if (listener != null) listeners.remove(listener)
    }

    private inner class InMemoryEditor : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private var clearAll = false

        override fun putString(
            key: String?,
            value: String?,
        ): SharedPreferences.Editor =
            apply {
                if (key != null) pending[key] = value
            }

        override fun putStringSet(
            key: String?,
            values: MutableSet<String>?,
        ): SharedPreferences.Editor =
            apply {
                if (key != null) pending[key] = values?.toSet()
            }

        override fun putInt(
            key: String?,
            value: Int,
        ): SharedPreferences.Editor =
            apply {
                if (key != null) pending[key] = value
            }

        override fun putLong(
            key: String?,
            value: Long,
        ): SharedPreferences.Editor =
            apply {
                if (key != null) pending[key] = value
            }

        override fun putFloat(
            key: String?,
            value: Float,
        ): SharedPreferences.Editor =
            apply {
                if (key != null) pending[key] = value
            }

        override fun putBoolean(
            key: String?,
            value: Boolean,
        ): SharedPreferences.Editor =
            apply {
                if (key != null) pending[key] = value
            }

        override fun remove(key: String?): SharedPreferences.Editor =
            apply {
                if (key != null) pending[key] = REMOVED
            }

        override fun clear(): SharedPreferences.Editor =
            apply {
                clearAll = true
            }

        override fun commit(): Boolean {
            applyChanges()
            return true
        }

        override fun apply() {
            applyChanges()
        }

        private fun applyChanges() {
            synchronized(data) {
                if (clearAll) data.clear()
                pending.forEach { (key, value) ->
                    if (value === REMOVED) {
                        data.remove(key)
                    } else {
                        data[key] = value
                    }
                }
            }
        }
    }

    private companion object {
        val REMOVED = Any()
    }
}
