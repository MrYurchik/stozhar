package ua.stozhar.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import ua.stozhar.core.database.dao.BookmarkDao
import ua.stozhar.core.database.dao.DownloadDao
import ua.stozhar.core.database.dao.GuideDao
import ua.stozhar.core.database.dao.PoiDao
import ua.stozhar.core.database.dao.RadioFrequencyDao
import ua.stozhar.core.database.dao.RagChunkDao
import ua.stozhar.core.database.dao.SettlementDao
import ua.stozhar.core.database.dao.ShelterDao
import ua.stozhar.core.database.entity.BookmarkEntity
import ua.stozhar.core.database.entity.DownloadEntity
import ua.stozhar.core.database.entity.GuideEntity
import ua.stozhar.core.database.entity.PoiEntity
import ua.stozhar.core.database.entity.RadioFrequencyEntity
import ua.stozhar.core.database.entity.RagChunkEntity
import ua.stozhar.core.database.entity.SettlementEntity
import ua.stozhar.core.database.entity.ShelterEntity
import ua.stozhar.core.database.entity.ShelterSyncStateEntity
import ua.stozhar.core.database.fts.GuideFts5Callback
import ua.stozhar.core.database.fts.PoiFts5Callback
import ua.stozhar.core.database.fts.RagChunkFts5Callback
import ua.stozhar.core.database.fts.SettlementFts5Callback
import ua.stozhar.core.database.migration.DatabaseMigrations

/**
 * Root Room database of Stozhar.
 *
 * Schema history:
 * - version 1: relational tables only (`pois`).
 * - version 2: FTS5 search index (`pois_fts`) with sync triggers over `pois`.
 * - version 3: `downloads` table with the durable state of pack downloads.
 * - version 4: `guides` table and FTS5 search index (`guides_fts`) for offline guides.
 * - version 5: `radio_frequencies` table for the offline Ukrainian Radio directory.
 * - version 6: `rag_chunks` table and FTS5 search index (`rag_chunks_fts`) for hybrid RAG.
 * - version 7: `shelters` and `shelter_sync_state` tables for the shelters map layer.
 * - version 8: `settlements` table and FTS5 search index (`settlements_fts`) for offline place search.
 * - version 9: `nameSearchText` column on `pois` and updated `pois_fts` for apostrophe-insensitive name search.
 * - version 10: `bookmarks` table for user map bookmarks and GPX import/export.
 *
 * Room has no FTS5 entity annotations, so the virtual tables and triggers are
 * created by [PoiFts5Callback] / [GuideFts5Callback] / [RagChunkFts5Callback] /
 * [SettlementFts5Callback] on a fresh install and by [DatabaseMigrations.MIGRATION_1_2] /
 * [DatabaseMigrations.MIGRATION_3_4] / [DatabaseMigrations.MIGRATION_5_6] /
 * [DatabaseMigrations.MIGRATION_7_8] on upgrade. Both paths run the same SQL.
 *
 * The database always uses [BundledSQLiteDriver] so every device ships the
 * same SQLite build with FTS5 enabled instead of relying on the OS version.
 */
@Database(
    entities = [
        PoiEntity::class,
        DownloadEntity::class,
        GuideEntity::class,
        RadioFrequencyEntity::class,
        RagChunkEntity::class,
        ShelterEntity::class,
        ShelterSyncStateEntity::class,
        SettlementEntity::class,
        BookmarkEntity::class,
    ],
    version = StozharDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(StozharTypeConverters::class)
abstract class StozharDatabase : RoomDatabase() {
    abstract fun poiDao(): PoiDao

    abstract fun downloadDao(): DownloadDao

    abstract fun guideDao(): GuideDao

    abstract fun radioFrequencyDao(): RadioFrequencyDao

    abstract fun ragChunkDao(): RagChunkDao

    abstract fun shelterDao(): ShelterDao

    abstract fun settlementDao(): SettlementDao

    abstract fun bookmarkDao(): BookmarkDao

    companion object {
        /** Default database file name on the device. */
        const val NAME = "stozhar.db"

        /** Current schema version; see the class documentation for the history. */
        const val VERSION = 10

        /**
         * Returns a builder wired with the bundled SQLite driver, every known
         * migration and the FTS5 schema callbacks.
         */
        fun builder(
            context: Context,
            name: String = NAME,
        ): Builder<StozharDatabase> {
            val builder = Room.databaseBuilder(context.applicationContext, StozharDatabase::class.java, name)
            builder.setDriver(BundledSQLiteDriver())
            builder.addCallback(PoiFts5Callback)
            builder.addCallback(GuideFts5Callback)
            builder.addCallback(RagChunkFts5Callback)
            builder.addCallback(SettlementFts5Callback)
            DatabaseMigrations.ALL.forEach { migration -> builder.addMigrations(migration) }
            return builder
        }

        /** Opens (and creates or migrates if needed) the on-device database. */
        fun create(
            context: Context,
            name: String = NAME,
        ): StozharDatabase = builder(context, name).build()
    }
}
