package ua.stozhar.core.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.execSQL
import ua.stozhar.core.database.fts.GuideFts5Schema
import ua.stozhar.core.database.fts.PoiFts5Schema
import ua.stozhar.core.database.fts.RagChunkFts5Schema
import ua.stozhar.core.database.fts.SettlementFts5Schema

/**
 * Schema migrations for the Stozhar database.
 *
 * Every exported schema version lives in `core/database/schemas/`. A new
 * change bumps `StozharDatabase.VERSION`, adds a migration here, wires it
 * into [ALL] and adds a case to the migration instrumented test.
 */
object DatabaseMigrations {
    /**
     * Version 1 stored only the `pois` table; version 2 introduces full-text
     * search over POI names and addresses. Existing rows are backfilled by
     * rebuilding the FTS5 index after the virtual table is created.
     */
    val MIGRATION_1_2: Migration =
        object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                PoiFts5Schema.createLegacy(connection)
                PoiFts5Schema.rebuild(connection)
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                PoiFts5Schema.createLegacy(db)
                PoiFts5Schema.rebuild(db)
            }
        }

    /**
     * Version 3 adds the `downloads` table that stores the durable state of a
     * resumable pack download: resolved URL and mirrors, target file name,
     * version identity, optional SHA-256, byte counters, `PackState` and the
     * last failure code. Existing tables are untouched.
     */
    val MIGRATION_2_3: Migration =
        object : Migration(VERSION_2, VERSION_3) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(CREATE_DOWNLOADS_TABLE)
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_DOWNLOADS_TABLE)
            }
        }

    /**
     * Version 4 adds the `guides` table and its external content FTS5 index
     * `guides_fts` (with sync triggers) for offline emergency guide search.
     */
    val MIGRATION_3_4: Migration =
        object : Migration(VERSION_3, VERSION_4) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(CREATE_GUIDES_TABLE)
                GuideFts5Schema.create(connection)
                GuideFts5Schema.rebuild(connection)
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_GUIDES_TABLE)
                GuideFts5Schema.create(db)
                GuideFts5Schema.rebuild(db)
            }
        }

    /**
     * Version 5 adds the `radio_frequencies` table that stores the offline
     * Ukrainian Radio frequency directory (APP-505). Existing tables are
     * untouched; the rows are filled from the bundled asset on first open.
     */
    val MIGRATION_4_5: Migration =
        object : Migration(VERSION_4, VERSION_5) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(CREATE_RADIO_FREQUENCIES_TABLE)
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_RADIO_FREQUENCIES_TABLE)
            }
        }

    /**
     * Version 6 adds the `rag_chunks` table, its secondary indexes and its
     * external content FTS5 index `rag_chunks_fts` (with sync triggers) for
     * the hybrid RAG index (APP-604). Existing tables are untouched.
     */
    val MIGRATION_5_6: Migration =
        object : Migration(VERSION_5, VERSION_6) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(CREATE_RAG_CHUNKS_TABLE)
                connection.execSQL(CREATE_RAG_CHUNKS_SOURCE_INDEX)
                connection.execSQL(CREATE_RAG_CHUNKS_DOMAIN_INDEX)
                RagChunkFts5Schema.create(connection)
                RagChunkFts5Schema.rebuild(connection)
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_RAG_CHUNKS_TABLE)
                db.execSQL(CREATE_RAG_CHUNKS_SOURCE_INDEX)
                db.execSQL(CREATE_RAG_CHUNKS_DOMAIN_INDEX)
                RagChunkFts5Schema.create(db)
                RagChunkFts5Schema.rebuild(db)
            }
        }

    /**
     * Version 7 adds the `shelters` and `shelter_sync_state` tables for the
     * CP-3 approved open-data shelters map layer (APP-305). Existing tables
     * are untouched.
     */
    val MIGRATION_6_7: Migration =
        object : Migration(VERSION_6, VERSION_7) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(CREATE_SHELTERS_TABLE)
                connection.execSQL(CREATE_SHELTER_SYNC_STATE_TABLE)
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_SHELTERS_TABLE)
                db.execSQL(CREATE_SHELTER_SYNC_STATE_TABLE)
            }
        }

    /**
     * Version 8 adds the `settlements` table and its external content FTS5
     * index `settlements_fts` (with sync triggers) for offline GeoNames UA
     * place search (APP-306). Existing tables are untouched.
     */
    val MIGRATION_7_8: Migration =
        object : Migration(VERSION_7, VERSION_8) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(CREATE_SETTLEMENTS_TABLE)
                SettlementFts5Schema.create(connection)
                SettlementFts5Schema.rebuild(connection)
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_SETTLEMENTS_TABLE)
                SettlementFts5Schema.create(db)
                SettlementFts5Schema.rebuild(db)
            }
        }

    /**
     * Version 9 adds an apostrophe-folded `nameSearchText` column to `pois`
     * and recreates `pois_fts` to index it, enabling apostrophe-insensitive
     * name-only search across U+0027, U+2019, U+02BC and omitted apostrophes.
     */
    val MIGRATION_8_9: Migration =
        object : Migration(VERSION_8, VERSION_9) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(ADD_POIS_NAME_SEARCH_TEXT_COLUMN)
                connection.execSQL(BACKFILL_POIS_NAME_SEARCH_TEXT)
                PoiFts5Schema.recreateAndRebuild(connection)
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(ADD_POIS_NAME_SEARCH_TEXT_COLUMN)
                db.execSQL(BACKFILL_POIS_NAME_SEARCH_TEXT)
                PoiFts5Schema.recreateAndRebuild(db)
            }
        }

    /**
     * Version 10 adds the `bookmarks` table for user-saved map bookmarks and
     * GPX import/export (APP-308). Existing tables are untouched.
     */
    val MIGRATION_9_10: Migration =
        object : Migration(VERSION_9, VERSION_10) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(CREATE_BOOKMARKS_TABLE)
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_BOOKMARKS_TABLE)
            }
        }

    /** Every migration known to the application, in ascending order. */
    val ALL: Array<Migration> =
        arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
        )

    private const val VERSION_2 = 2
    private const val VERSION_3 = 3
    private const val VERSION_4 = 4
    private const val VERSION_5 = 5
    private const val VERSION_6 = 6
    private const val VERSION_7 = 7
    private const val VERSION_8 = 8
    private const val VERSION_9 = 9
    private const val VERSION_10 = 10

    private const val CREATE_BOOKMARKS_TABLE =
        "CREATE TABLE IF NOT EXISTS `bookmarks` (" +
            "`id` TEXT NOT NULL, " +
            "`name` TEXT NOT NULL, " +
            "`note` TEXT, " +
            "`latitude` REAL NOT NULL, " +
            "`longitude` REAL NOT NULL, " +
            "`elevationMeters` REAL, " +
            "`category` TEXT NOT NULL, " +
            "`symbol` TEXT, " +
            "`colorHex` TEXT, " +
            "`createdAtEpochMs` INTEGER NOT NULL, " +
            "`updatedAtEpochMs` INTEGER NOT NULL, " +
            "PRIMARY KEY(`id`))"

    private const val ADD_POIS_NAME_SEARCH_TEXT_COLUMN =
        "ALTER TABLE `pois` ADD COLUMN `nameSearchText` TEXT NOT NULL DEFAULT ''"

    private const val BACKFILL_POIS_NAME_SEARCH_TEXT =
        "UPDATE `pois` SET `nameSearchText` = " +
            "REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(" +
            "name, '''', ''), '’', ''), 'ʼ', ''), '‘', ''), '`', ''), '′', ''), '‛', ''), 'ʹ', '')"

    private const val CREATE_SETTLEMENTS_TABLE =
        "CREATE TABLE IF NOT EXISTS `settlements` (" +
            "`id` INTEGER NOT NULL, " +
            "`name` TEXT NOT NULL, " +
            "`asciiName` TEXT NOT NULL, " +
            "`searchText` TEXT NOT NULL, " +
            "`latitude` REAL NOT NULL, " +
            "`longitude` REAL NOT NULL, " +
            "`featureCode` TEXT NOT NULL, " +
            "`admin1Code` TEXT NOT NULL, " +
            "`population` INTEGER NOT NULL, " +
            "`sourceId` TEXT NOT NULL, " +
            "PRIMARY KEY(`id`))"

    private const val CREATE_SHELTERS_TABLE =
        "CREATE TABLE IF NOT EXISTS `shelters` (" +
            "`id` TEXT NOT NULL, " +
            "`name` TEXT NOT NULL, " +
            "`kind` TEXT NOT NULL, " +
            "`latitude` REAL NOT NULL, " +
            "`longitude` REAL NOT NULL, " +
            "`address` TEXT, " +
            "`phone` TEXT, " +
            "`workingHours` TEXT, " +
            "`capacity` INTEGER, " +
            "`areaSqm` REAL, " +
            "`access24h` INTEGER, " +
            "`accessible` INTEGER, " +
            "`sourceId` TEXT NOT NULL, " +
            "`sourcePublisher` TEXT NOT NULL, " +
            "`sourceUrl` TEXT NOT NULL, " +
            "`datasetDate` TEXT NOT NULL, " +
            "`isStale` INTEGER NOT NULL, " +
            "`isMonitoringSnapshot` INTEGER NOT NULL, " +
            "`mergedSourceIds` TEXT NOT NULL, " +
            "PRIMARY KEY(`id`))"

    private const val CREATE_SHELTER_SYNC_STATE_TABLE =
        "CREATE TABLE IF NOT EXISTS `shelter_sync_state` (" +
            "`sourceId` TEXT NOT NULL, " +
            "`etag` TEXT, " +
            "`lastModified` TEXT, " +
            "`datasetDate` TEXT NOT NULL, " +
            "`recordCount` INTEGER NOT NULL, " +
            "`updatedAtEpochMs` INTEGER NOT NULL, " +
            "`lastStatus` TEXT NOT NULL, " +
            "PRIMARY KEY(`sourceId`))"

    private const val CREATE_RAG_CHUNKS_TABLE =
        "CREATE TABLE IF NOT EXISTS `rag_chunks` (" +
            "`id` TEXT NOT NULL, " +
            "`sourceId` TEXT NOT NULL, " +
            "`sourceTitle` TEXT NOT NULL, " +
            "`domain` TEXT NOT NULL, " +
            "`critical` INTEGER NOT NULL, " +
            "`heading` TEXT NOT NULL, " +
            "`headingPath` TEXT NOT NULL, " +
            "`content` TEXT NOT NULL, " +
            "`ordinal` INTEGER NOT NULL, " +
            "`sourceUrl` TEXT NOT NULL, " +
            "`sourceDate` TEXT NOT NULL, " +
            "`sourceSha256` TEXT NOT NULL, " +
            "`embeddingModel` TEXT, " +
            "`embedding` BLOB, " +
            "PRIMARY KEY(`id`))"

    private const val CREATE_RAG_CHUNKS_SOURCE_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_rag_chunks_sourceId` ON `rag_chunks` (`sourceId`)"

    private const val CREATE_RAG_CHUNKS_DOMAIN_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_rag_chunks_domain` ON `rag_chunks` (`domain`)"

    private const val CREATE_RADIO_FREQUENCIES_TABLE =
        "CREATE TABLE IF NOT EXISTS `radio_frequencies` (" +
            "`id` TEXT NOT NULL, " +
            "`oblastId` TEXT NOT NULL, " +
            "`oblastName` TEXT NOT NULL, " +
            "`oblastOrder` INTEGER NOT NULL, " +
            "`channelId` TEXT NOT NULL, " +
            "`channelName` TEXT NOT NULL, " +
            "`settlement` TEXT NOT NULL, " +
            "`frequencyMhz` REAL NOT NULL, " +
            "`isOblastCenter` INTEGER NOT NULL, " +
            "`note` TEXT, " +
            "`sortOrder` INTEGER NOT NULL, " +
            "`sourcePublisher` TEXT NOT NULL, " +
            "`sourceUrl` TEXT NOT NULL, " +
            "`sourcePublishedAt` TEXT NOT NULL, " +
            "`sourceModifiedAt` TEXT NOT NULL, " +
            "`retrievedAt` TEXT NOT NULL, " +
            "`sourceSnapshotSha256` TEXT NOT NULL, " +
            "PRIMARY KEY(`id`))"

    private const val CREATE_GUIDES_TABLE =
        "CREATE TABLE IF NOT EXISTS `guides` (" +
            "`id` TEXT NOT NULL, " +
            "`title` TEXT NOT NULL, " +
            "`domain` TEXT NOT NULL, " +
            "`critical` INTEGER NOT NULL, " +
            "`sourceUrl` TEXT NOT NULL, " +
            "`sourceDate` TEXT NOT NULL, " +
            "`retrievedAt` TEXT NOT NULL, " +
            "`sourceSha256` TEXT NOT NULL, " +
            "`status` TEXT NOT NULL, " +
            "`bodyMarkdown` TEXT NOT NULL, " +
            "`assetFile` TEXT NOT NULL, " +
            "PRIMARY KEY(`id`))"

    private const val CREATE_DOWNLOADS_TABLE =
        "CREATE TABLE IF NOT EXISTS `downloads` (" +
            "`packId` TEXT NOT NULL, " +
            "`sourceId` TEXT NOT NULL, " +
            "`url` TEXT NOT NULL, " +
            "`mirrors` TEXT NOT NULL, " +
            "`fileName` TEXT NOT NULL, " +
            "`versionValue` TEXT NOT NULL, " +
            "`validator` TEXT, " +
            "`expectedSha256` TEXT, " +
            "`expectedSizeBytes` INTEGER, " +
            "`totalBytes` INTEGER, " +
            "`downloadedBytes` INTEGER NOT NULL, " +
            "`state` TEXT NOT NULL, " +
            "`errorCode` TEXT, " +
            "`attempts` INTEGER NOT NULL, " +
            "`updatedAt` INTEGER NOT NULL, " +
            "PRIMARY KEY(`packId`))"
}
