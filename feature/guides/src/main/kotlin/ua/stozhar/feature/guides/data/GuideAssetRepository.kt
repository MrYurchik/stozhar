package ua.stozhar.feature.guides.data

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ua.stozhar.core.database.dao.GuideDao
import ua.stozhar.core.database.entity.GuideEntity
import ua.stozhar.core.database.search.GuideSearch
import ua.stozhar.core.model.GuideDomain

/**
 * Synchronizes the variant-filtered `assets/guides/` bundle into Room and
 * exposes reactive offline listing and FTS5 search over stored guides.
 */
class GuideAssetRepository(
    private val assetManager: AssetManager,
    private val guideDao: GuideDao,
) {
    private val syncMutex = Mutex()

    @Volatile
    private var synced = false

    /**
     * Loads `guides/index.json` and every listed Markdown file from assets,
     * upserts them into Room, and removes any stale rows omitted by the
     * current build variant (for example drafts hidden in alpha builds).
     */
    suspend fun syncFromAssets(force: Boolean = false) {
        if (synced && !force) return
        syncMutex.withLock {
            if (synced && !force) return@withLock
            withContext(Dispatchers.IO) {
                val indexJson =
                    assetManager.open(INDEX_ASSET_PATH).bufferedReader(Charsets.UTF_8).use { reader ->
                        reader.readText()
                    }
                val entries = GuideIndexParser.parseIndex(indexJson)
                val entities =
                    entries.map { entry ->
                        val assetPath = resolveAssetPath(entry.file)
                        val rawMarkdown =
                            assetManager.open(assetPath).bufferedReader(Charsets.UTF_8).use { reader ->
                                reader.readText()
                            }
                        GuideIndexParser.toEntity(entry, rawMarkdown)
                    }
                if (entities.isEmpty()) {
                    guideDao.deleteAll()
                } else {
                    guideDao.upsertAll(entities)
                    guideDao.deleteNotIn(entities.map { it.id })
                }
                synced = true
            }
        }
    }

    fun observeGuides(
        domain: GuideDomain?,
        query: String,
    ): Flow<List<GuideEntity>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            if (domain == null) guideDao.observeAll() else guideDao.observeByDomain(domain)
        } else {
            val ftsQuery = GuideSearch.query(trimmed, domain) ?: return flowOf(emptyList())
            guideDao.observeSearch(ftsQuery)
        }
    }

    suspend fun getGuideById(id: String): GuideEntity? {
        syncFromAssets()
        return guideDao.findById(id)
    }

    companion object {
        const val ASSETS_DIR = "guides"
        const val INDEX_ASSET_PATH = "$ASSETS_DIR/index.json"

        internal fun resolveAssetPath(entryFile: String): String {
            val normalized = entryFile.trimStart('/')
            return if (normalized.startsWith("$ASSETS_DIR/")) {
                normalized
            } else {
                "$ASSETS_DIR/$normalized"
            }
        }
    }
}
