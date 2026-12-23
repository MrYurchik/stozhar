package ua.stozhar.core.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.execSQL
import ua.stozhar.core.database.fts.PoiFts5Schema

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
                PoiFts5Schema.create(connection)
                PoiFts5Schema.rebuild(connection)
            }

            override fun migrate(db: SupportSQLiteDatabase) {
                PoiFts5Schema.create(db)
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

    /** Every migration known to the application, in ascending order. */
    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

    private const val VERSION_2 = 2
    private const val VERSION_3 = 3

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
