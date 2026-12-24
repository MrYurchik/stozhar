package ua.stozhar.feature.tools.radio

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ua.stozhar.core.database.dao.RadioFrequencyDao
import ua.stozhar.core.database.entity.RadioFrequencyEntity

/**
 * Synchronizes the bundled `assets/radio/frequencies.json` directory into Room
 * and exposes reactive offline reads for the radio directory screen (APP-505).
 *
 * Works fully offline: the asset ships in the APK and the database is local.
 * Stale rows from a previous content version are deleted after every sync.
 */
class RadioDirectoryRepository(
    private val assetManager: AssetManager,
    private val radioFrequencyDao: RadioFrequencyDao,
) {
    private val syncMutex = Mutex()

    @Volatile
    private var cachedSource: RadioSourceInfo? = null

    /**
     * Parses the bundled asset and upserts its rows into Room. Subsequent calls
     * return the cached attribution unless [force] requests a fresh sync (used
     * by the retry action after an error).
     */
    suspend fun syncFromAssets(force: Boolean = false): RadioSourceInfo {
        cachedSource?.let { if (!force) return it }
        return syncMutex.withLock {
            cachedSource?.let { if (!force) return@withLock it }
            withContext(Dispatchers.IO) {
                val rawJson =
                    assetManager.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use { reader ->
                        reader.readText()
                    }
                val content = RadioDirectoryParser.parse(rawJson)
                if (content.entries.isEmpty()) {
                    radioFrequencyDao.deleteAll()
                } else {
                    radioFrequencyDao.upsertAll(content.entries)
                    radioFrequencyDao.deleteNotIn(content.entries.map { it.id })
                }
                cachedSource = content.source
                content.source
            }
        }
    }

    /** Observes every stored frequency row in curator (source) order. */
    fun observeEntries(): Flow<List<RadioFrequencyEntity>> = radioFrequencyDao.observeAll()

    /** One-shot read used by tests and non-reactive callers. */
    suspend fun getEntries(): List<RadioFrequencyEntity> {
        syncFromAssets()
        return radioFrequencyDao.getAll()
    }

    companion object {
        const val ASSET_DIR = "radio"
        const val ASSET_PATH = "$ASSET_DIR/frequencies.json"
    }
}
