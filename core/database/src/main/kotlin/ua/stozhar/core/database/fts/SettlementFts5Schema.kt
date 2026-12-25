package ua.stozhar.core.database.fts

import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.execSQL

/**
 * DDL for the external content FTS5 search index over `settlements`.
 *
 * `searchText` stores apostrophe-folded, lowercased Ukrainian and Latin names
 * so searches work consistently across all Ukrainian apostrophe variants
 * (`'`, `’`, `ʼ`, etc.) and when the apostrophe is omitted.
 */
internal object SettlementFts5Schema {
    /** Name of the FTS5 virtual table. */
    const val TABLE = "settlements_fts"

    private const val TRIGGER_AFTER_INSERT = "settlements_fts_after_insert"
    private const val TRIGGER_AFTER_DELETE = "settlements_fts_after_delete"
    private const val TRIGGER_AFTER_UPDATE = "settlements_fts_after_update"

    /** Statement that rebuilds the index from every row in `settlements`. */
    const val REBUILD_STATEMENT = "INSERT INTO $TABLE($TABLE) VALUES('rebuild')"

    /** Statements that create the virtual table and its sync triggers. */
    val CREATE_STATEMENTS: List<String> =
        listOf(
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS $TABLE USING fts5(
                name,
                searchText,
                content='settlements',
                content_rowid='rowid',
                tokenize='unicode61 remove_diacritics 1'
            )
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_INSERT AFTER INSERT ON settlements BEGIN
                INSERT INTO $TABLE(rowid, name, searchText) VALUES (new.rowid, new.name, new.searchText);
            END
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_DELETE AFTER DELETE ON settlements BEGIN
                INSERT INTO $TABLE($TABLE, rowid, name, searchText)
                VALUES ('delete', old.rowid, old.name, old.searchText);
            END
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_UPDATE AFTER UPDATE ON settlements BEGIN
                INSERT INTO $TABLE($TABLE, rowid, name, searchText)
                VALUES ('delete', old.rowid, old.name, old.searchText);
                INSERT INTO $TABLE(rowid, name, searchText) VALUES (new.rowid, new.name, new.searchText);
            END
            """.trimIndent(),
        )

    /** Creates the FTS5 table, its shadow tables and sync triggers if missing. */
    fun create(connection: SQLiteConnection) {
        CREATE_STATEMENTS.forEach { statement -> connection.execSQL(statement) }
    }

    /** Creates the FTS5 table, its shadow tables and sync triggers if missing. */
    fun create(db: SupportSQLiteDatabase) {
        CREATE_STATEMENTS.forEach { statement -> db.execSQL(statement) }
    }

    /** Rebuilds the index from every row currently stored in `settlements`. */
    fun rebuild(connection: SQLiteConnection) {
        connection.execSQL(REBUILD_STATEMENT)
    }

    /** Rebuilds the index from every row currently stored in `settlements`. */
    fun rebuild(db: SupportSQLiteDatabase) {
        db.execSQL(REBUILD_STATEMENT)
    }
}

/**
 * Creates `settlements_fts` when Room opens a fresh database file.
 */
internal object SettlementFts5Callback : RoomDatabase.Callback() {
    override fun onCreate(connection: SQLiteConnection) {
        SettlementFts5Schema.create(connection)
    }

    override fun onCreate(db: SupportSQLiteDatabase) {
        SettlementFts5Schema.create(db)
    }
}
