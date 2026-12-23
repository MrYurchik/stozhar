package ua.stozhar.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ua.stozhar.core.database.migration.DatabaseMigrations

/**
 * Verifies the Room migration path with the exported schema files and the
 * bundled SQLite driver used in production.
 *
 * The version 1 schema has no search index, so the test inserts a POI with
 * Ukrainian text, migrates to version 2 and asserts that the migration both
 * created the FTS5 table with triggers and backfilled the index from existing
 * rows.
 */
@RunWith(AndroidJUnit4::class)
class StozharDatabaseMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val databaseFile = instrumentation.targetContext.getDatabasePath(DATABASE_NAME)

    @get:Rule
    val helper: MigrationTestHelper =
        MigrationTestHelper(
            instrumentation = instrumentation,
            file = databaseFile,
            driver = BundledSQLiteDriver(),
            databaseClass = StozharDatabase::class,
        )

    @Before
    fun deleteDatabaseFile() {
        listOf(databaseFile, databaseFile.resolve("-wal"), databaseFile.resolve("-shm")).forEach { file ->
            if (file.exists()) {
                assertTrue("Could not delete ${file.name}", file.delete())
            }
        }
    }

    @Test
    fun migration1To2CreatesFts5IndexAndBackfillsExistingPois() {
        helper.createDatabase(1).apply {
            execSQL(
                "INSERT INTO pois (id, name, category, latitude, longitude, sourceId, address, phone, openingHours) " +
                    "VALUES ('node/10', 'Аптека «Карпати»', 'PHARMACY', 49.8397, 24.0297, " +
                    "'osm_poi_ukraine', 'вул. Лесі Українки, 2', NULL, NULL)",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                StozharDatabase.VERSION,
                DatabaseMigrations.ALL.toList(),
            )

        migrated.queryFirstId("карпат*") { it == "node/10" }

        // The triggers created by the migration must keep indexing new rows.
        migrated.execSQL(
            "INSERT INTO pois (id, name, category, latitude, longitude, sourceId, address, phone, openingHours) " +
                "VALUES ('node/11', 'Лікарня «Надвірна»', 'HOSPITAL', 48.6887, 24.6272, " +
                "'osm_poi_ukraine', NULL, NULL, NULL)",
        )
        migrated.queryFirstId("лікарн*") { it == "node/11" }
    }

    private fun androidx.sqlite.SQLiteConnection.queryFirstId(
        match: String,
        expected: (String) -> Boolean,
    ) {
        prepare(
            "SELECT pois.id FROM pois JOIN pois_fts ON pois_fts.rowid = pois.rowid WHERE pois_fts MATCH ?",
        ).use { statement ->
            statement.bindText(1, match)
            assertTrue("Expected an FTS5 match for '$match'", statement.step())
            val id = statement.getText(0)
            assertTrue("Unexpected id '$id' for '$match'", expected(id))
            assertFalse("Expected a single FTS5 match for '$match'", statement.step())
        }
    }

    private companion object {
        const val DATABASE_NAME = "migration-test.db"
    }
}
