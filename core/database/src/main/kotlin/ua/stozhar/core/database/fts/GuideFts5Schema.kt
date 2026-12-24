package ua.stozhar.core.database.fts

import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.execSQL

/**
 * DDL for the FTS5 search index over `guides`.
 *
 * Mirrors [PoiFts5Schema]: `guides_fts` is an external content FTS5 table
 * backed by `guides.rowid` with the `unicode61 remove_diacritics 1` tokenizer
 * so Ukrainian-specific letters stay distinct and Cyrillic prefix search works
 * identically offline on every supported Android release.
 */
internal object GuideFts5Schema {
    /** Name of the FTS5 virtual table. */
    const val TABLE = "guides_fts"

    private const val TRIGGER_AFTER_INSERT = "guides_fts_after_insert"
    private const val TRIGGER_AFTER_DELETE = "guides_fts_after_delete"
    private const val TRIGGER_AFTER_UPDATE = "guides_fts_after_update"

    /** Statement that rebuilds the index from every row in `guides`. */
    const val REBUILD_STATEMENT = "INSERT INTO $TABLE($TABLE) VALUES('rebuild')"

    /** Statements that create the virtual table and its sync triggers. */
    val CREATE_STATEMENTS: List<String> =
        listOf(
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS $TABLE USING fts5(
                title,
                bodyMarkdown,
                content='guides',
                content_rowid='rowid',
                tokenize='unicode61 remove_diacritics 1'
            )
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_INSERT AFTER INSERT ON guides BEGIN
                INSERT INTO $TABLE(rowid, title, bodyMarkdown) VALUES (new.rowid, new.title, new.bodyMarkdown);
            END
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_DELETE AFTER DELETE ON guides BEGIN
                INSERT INTO $TABLE($TABLE, rowid, title, bodyMarkdown)
                VALUES ('delete', old.rowid, old.title, old.bodyMarkdown);
            END
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_UPDATE AFTER UPDATE ON guides BEGIN
                INSERT INTO $TABLE($TABLE, rowid, title, bodyMarkdown)
                VALUES ('delete', old.rowid, old.title, old.bodyMarkdown);
                INSERT INTO $TABLE(rowid, title, bodyMarkdown) VALUES (new.rowid, new.title, new.bodyMarkdown);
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

    /** Rebuilds the index from every row currently stored in `guides`. */
    fun rebuild(connection: SQLiteConnection) {
        connection.execSQL(REBUILD_STATEMENT)
    }

    /** Rebuilds the index from every row currently stored in `guides`. */
    fun rebuild(db: SupportSQLiteDatabase) {
        db.execSQL(REBUILD_STATEMENT)
    }
}

/**
 * Creates the `guides_fts` schema when Room creates a fresh database file.
 */
internal object GuideFts5Callback : RoomDatabase.Callback() {
    override fun onCreate(connection: SQLiteConnection) {
        GuideFts5Schema.create(connection)
    }

    override fun onCreate(db: SupportSQLiteDatabase) {
        GuideFts5Schema.create(db)
    }
}
