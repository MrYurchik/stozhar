package ua.stozhar.core.database.fts

import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.execSQL

/**
 * DDL for the FTS5 search index over `pois`.
 *
 * `pois_fts` is an external content FTS5 table: the inverted index is stored
 * in the virtual table, while the indexed text is read from `pois` via
 * `rowid`. This keeps the database small and makes `pois` the single source
 * of truth for POI data. The `unicode61` tokenizer handles Cyrillic and
 * Ukrainian letters; `remove_diacritics 1` keeps Ukrainian-specific letters
 * distinct instead of folding them into Russian equivalents.
 *
 * Triggers mirror every insert, update and delete of `pois` into the index.
 * They are created here (not by Room) because Room cannot declare FTS5
 * entities or triggers on its own tables.
 */
internal object PoiFts5Schema {
    /** Name of the FTS5 virtual table. */
    const val TABLE = "pois_fts"

    private const val TRIGGER_AFTER_INSERT = "pois_fts_after_insert"
    private const val TRIGGER_AFTER_DELETE = "pois_fts_after_delete"
    private const val TRIGGER_AFTER_UPDATE = "pois_fts_after_update"

    /** Statement that rebuilds the index from every row in `pois`. */
    const val REBUILD_STATEMENT = "INSERT INTO $TABLE($TABLE) VALUES('rebuild')"

    /** Statements that drop the virtual table and its sync triggers (for schema upgrades). */
    val DROP_STATEMENTS: List<String> =
        listOf(
            "DROP TRIGGER IF EXISTS $TRIGGER_AFTER_INSERT",
            "DROP TRIGGER IF EXISTS $TRIGGER_AFTER_DELETE",
            "DROP TRIGGER IF EXISTS $TRIGGER_AFTER_UPDATE",
            "DROP TABLE IF EXISTS $TABLE",
        )

    /**
     * Legacy version 2..8 statements indexing only `name` and `address`.
     * Kept for [ua.stozhar.core.database.migration.DatabaseMigrations.MIGRATION_1_2]
     * so upgrades from version 1 succeed before `MIGRATION_8_9` adds `nameSearchText`.
     */
    val CREATE_LEGACY_STATEMENTS: List<String> =
        listOf(
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS $TABLE USING fts5(
                name,
                address,
                content='pois',
                content_rowid='rowid',
                tokenize='unicode61 remove_diacritics 1'
            )
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_INSERT AFTER INSERT ON pois BEGIN
                INSERT INTO $TABLE(rowid, name, address) VALUES (new.rowid, new.name, new.address);
            END
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_DELETE AFTER DELETE ON pois BEGIN
                INSERT INTO $TABLE($TABLE, rowid, name, address) VALUES ('delete', old.rowid, old.name, old.address);
            END
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_UPDATE AFTER UPDATE ON pois BEGIN
                INSERT INTO $TABLE($TABLE, rowid, name, address) VALUES ('delete', old.rowid, old.name, old.address);
                INSERT INTO $TABLE(rowid, name, address) VALUES (new.rowid, new.name, new.address);
            END
            """.trimIndent(),
        )

    /** Statements that create the current (v9+) virtual table and its sync triggers. */
    val CREATE_STATEMENTS: List<String> =
        listOf(
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS $TABLE USING fts5(
                name,
                address,
                nameSearchText,
                content='pois',
                content_rowid='rowid',
                tokenize='unicode61 remove_diacritics 1'
            )
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_INSERT AFTER INSERT ON pois BEGIN
                INSERT INTO $TABLE(rowid, name, address, nameSearchText)
                VALUES (new.rowid, new.name, new.address, new.nameSearchText);
            END
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_DELETE AFTER DELETE ON pois BEGIN
                INSERT INTO $TABLE($TABLE, rowid, name, address, nameSearchText)
                VALUES ('delete', old.rowid, old.name, old.address, old.nameSearchText);
            END
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_UPDATE AFTER UPDATE ON pois BEGIN
                INSERT INTO $TABLE($TABLE, rowid, name, address, nameSearchText)
                VALUES ('delete', old.rowid, old.name, old.address, old.nameSearchText);
                INSERT INTO $TABLE(rowid, name, address, nameSearchText)
                VALUES (new.rowid, new.name, new.address, new.nameSearchText);
            END
            """.trimIndent(),
        )

    /** Creates the legacy v2..8 FTS5 table and sync triggers (no `nameSearchText`). */
    fun createLegacy(connection: SQLiteConnection) {
        CREATE_LEGACY_STATEMENTS.forEach { statement -> connection.execSQL(statement) }
    }

    /** Creates the legacy v2..8 FTS5 table and sync triggers (no `nameSearchText`). */
    fun createLegacy(db: SupportSQLiteDatabase) {
        CREATE_LEGACY_STATEMENTS.forEach { statement -> db.execSQL(statement) }
    }

    /** Drops, recreates (with `nameSearchText`), and rebuilds `pois_fts`. */
    fun recreateAndRebuild(connection: SQLiteConnection) {
        DROP_STATEMENTS.forEach { statement -> connection.execSQL(statement) }
        create(connection)
        rebuild(connection)
    }

    /** Drops, recreates (with `nameSearchText`), and rebuilds `pois_fts`. */
    fun recreateAndRebuild(db: SupportSQLiteDatabase) {
        DROP_STATEMENTS.forEach { statement -> db.execSQL(statement) }
        create(db)
        rebuild(db)
    }

    /** Creates the FTS5 table, its shadow tables and sync triggers if missing. */
    fun create(connection: SQLiteConnection) {
        CREATE_STATEMENTS.forEach { statement -> connection.execSQL(statement) }
    }

    /** Creates the FTS5 table, its shadow tables and sync triggers if missing. */
    fun create(db: SupportSQLiteDatabase) {
        CREATE_STATEMENTS.forEach { statement -> db.execSQL(statement) }
    }

    /**
     * Rebuilds the index from every row currently stored in `pois`.
     *
     * Needed after creating the virtual table on an existing database (a
     * migration), because rows written before the triggers existed are not in
     * the index yet.
     */
    fun rebuild(connection: SQLiteConnection) {
        connection.execSQL(REBUILD_STATEMENT)
    }

    /**
     * Rebuilds the index from every row currently stored in `pois`.
     *
     * Needed after creating the virtual table on an existing database (a
     * migration), because rows written before the triggers existed are not in
     * the index yet.
     */
    fun rebuild(db: SupportSQLiteDatabase) {
        db.execSQL(REBUILD_STATEMENT)
    }
}

/**
 * Creates the FTS5 schema when Room creates a fresh database file. Databases
 * upgraded from an older version get the same SQL from the migration.
 *
 * Room invokes the [SQLiteConnection] overload when the database is built with
 * a `SQLiteDriver` such as [androidx.sqlite.driver.bundled.BundledSQLiteDriver];
 * the `SupportSQLiteDatabase` overload covers the legacy open-helper path.
 */
internal object PoiFts5Callback : RoomDatabase.Callback() {
    override fun onCreate(connection: SQLiteConnection) {
        PoiFts5Schema.create(connection)
    }

    override fun onCreate(db: SupportSQLiteDatabase) {
        PoiFts5Schema.create(db)
    }
}
