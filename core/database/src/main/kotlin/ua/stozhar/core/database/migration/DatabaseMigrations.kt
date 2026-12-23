package ua.stozhar.core.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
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

    /** Every migration known to the application, in ascending order. */
    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
