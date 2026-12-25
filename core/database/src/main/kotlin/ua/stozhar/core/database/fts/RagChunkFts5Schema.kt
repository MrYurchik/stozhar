package ua.stozhar.core.database.fts

import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.execSQL

/**
 * DDL for the FTS5 search index over `rag_chunks`.
 *
 * Mirrors [PoiFts5Schema] and [GuideFts5Schema]: `rag_chunks_fts` is an
 * external content FTS5 table backed by `rag_chunks.rowid` with the
 * `unicode61 remove_diacritics 1` tokenizer so Ukrainian-specific letters stay
 * distinct and Cyrillic prefix search works identically offline on every
 * supported Android release.
 */
internal object RagChunkFts5Schema {
    /** Name of the FTS5 virtual table. */
    const val TABLE = "rag_chunks_fts"

    private const val TRIGGER_AFTER_INSERT = "rag_chunks_fts_after_insert"
    private const val TRIGGER_AFTER_DELETE = "rag_chunks_fts_after_delete"
    private const val TRIGGER_AFTER_UPDATE = "rag_chunks_fts_after_update"

    /** Statement that rebuilds the index from every row in `rag_chunks`. */
    const val REBUILD_STATEMENT = "INSERT INTO $TABLE($TABLE) VALUES('rebuild')"

    /** Statements that create the virtual table and its sync triggers. */
    val CREATE_STATEMENTS: List<String> =
        listOf(
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS $TABLE USING fts5(
                sourceTitle,
                heading,
                headingPath,
                content,
                content='rag_chunks',
                content_rowid='rowid',
                tokenize='unicode61 remove_diacritics 1'
            )
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_INSERT AFTER INSERT ON rag_chunks BEGIN
                INSERT INTO $TABLE(rowid, sourceTitle, heading, headingPath, content)
                VALUES (new.rowid, new.sourceTitle, new.heading, new.headingPath, new.content);
            END
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_DELETE AFTER DELETE ON rag_chunks BEGIN
                INSERT INTO $TABLE($TABLE, rowid, sourceTitle, heading, headingPath, content)
                VALUES ('delete', old.rowid, old.sourceTitle, old.heading, old.headingPath, old.content);
            END
            """.trimIndent(),
            """
            CREATE TRIGGER IF NOT EXISTS $TRIGGER_AFTER_UPDATE AFTER UPDATE ON rag_chunks BEGIN
                INSERT INTO $TABLE($TABLE, rowid, sourceTitle, heading, headingPath, content)
                VALUES ('delete', old.rowid, old.sourceTitle, old.heading, old.headingPath, old.content);
                INSERT INTO $TABLE(rowid, sourceTitle, heading, headingPath, content)
                VALUES (new.rowid, new.sourceTitle, new.heading, new.headingPath, new.content);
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

    /** Rebuilds the index from every row currently stored in `rag_chunks`. */
    fun rebuild(connection: SQLiteConnection) {
        connection.execSQL(REBUILD_STATEMENT)
    }

    /** Rebuilds the index from every row currently stored in `rag_chunks`. */
    fun rebuild(db: SupportSQLiteDatabase) {
        db.execSQL(REBUILD_STATEMENT)
    }
}

/**
 * Creates the `rag_chunks_fts` schema when Room creates a fresh database file.
 */
internal object RagChunkFts5Callback : RoomDatabase.Callback() {
    override fun onCreate(connection: SQLiteConnection) {
        RagChunkFts5Schema.create(connection)
    }

    override fun onCreate(db: SupportSQLiteDatabase) {
        RagChunkFts5Schema.create(db)
    }
}
