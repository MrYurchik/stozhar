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
import java.io.File

/**
 * Verifies the Room migration path with the exported schema files and the
 * bundled SQLite driver used in production.
 *
 * The version 1 schema has no search index, so the first test inserts a POI
 * with Ukrainian text, migrates to the current version and asserts that the
 * migration both created the FTS5 table with triggers and backfilled the
 * index from existing rows. The second test starts from the exported version 2
 * schema and checks that the `downloads` table added in version 3 accepts a
 * persisted download row while an existing POI row is preserved.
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
        listOf(databaseFile, File("${databaseFile.path}-wal"), File("${databaseFile.path}-shm")).forEach { file ->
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

    @Test
    fun migration2To3CreatesDownloadsTableAndKeepsPoiSearch() {
        helper.createDatabase(2).apply {
            execSQL(
                "INSERT INTO pois (id, name, category, latitude, longitude, sourceId, address, phone, openingHours) " +
                    "VALUES ('node/20', 'Пункт незламності «Львів»', 'SHELTER', 49.8429, 24.0311, " +
                    "'osm_poi_ukraine', 'вул. Городоцька, 1', NULL, NULL)",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                StozharDatabase.VERSION,
                DatabaseMigrations.ALL.toList(),
            )

        // The migration must not disturb existing POI rows. FTS5 is created by
        // the version 1 -> 2 migration (covered by the first test), so a
        // version 2 schema created from the exported file has no virtual table.
        migrated.prepare("SELECT name FROM pois WHERE id = ?").use { statement ->
            statement.bindText(1, "node/20")
            assertTrue("Expected the POI row to survive migration", statement.step())
            assertEquals("Пункт незламності «Львів»", statement.getText(0))
        }

        migrated.execSQL(
            "INSERT INTO downloads (packId, sourceId, url, mirrors, fileName, versionValue, validator, " +
                "expectedSha256, expectedSizeBytes, totalBytes, downloadedBytes, state, errorCode, attempts, " +
                "updatedAt) VALUES ('map-ukraine', 'mapsforge-map-ukraine', " +
                "'https://download.mapsforge.org/maps/v5/europe/ukraine.map', '', 'ukraine.map', " +
                "'3417f621-65c30ce9c8d16', '\"3417f621-65c30ce9c8d16\"', NULL, 873985569, 873985569, " +
                "438000000, 'PAUSED', NULL, 1, 1798060391000)",
        )

        val statement =
            migrated.prepare(
                "SELECT state, downloadedBytes, errorCode FROM downloads WHERE packId = ?",
            )
        statement.use { query ->
            query.bindText(1, "map-ukraine")
            assertTrue("Expected the downloads row to exist", query.step())
            assertEquals("PAUSED", query.getText(0))
            assertEquals(438000000L, query.getLong(1))
            assertTrue("Expected no error code", query.isNull(2))
        }
    }

    @Test
    fun migration3To4CreatesGuidesTableAndFts5Index() {
        helper.createDatabase(3).apply {
            execSQL(
                "INSERT INTO downloads (packId, sourceId, url, mirrors, fileName, versionValue, validator, " +
                    "expectedSha256, expectedSizeBytes, totalBytes, downloadedBytes, state, errorCode, attempts, " +
                    "updatedAt) VALUES ('map-ukraine', 'mapsforge-map-ukraine', " +
                    "'https://download.mapsforge.org/maps/v5/europe/ukraine.map', '', 'ukraine.map', " +
                    "'3417f621-65c30ce9c8d16', '\"3417f621-65c30ce9c8d16\"', NULL, 873985569, 873985569, " +
                    "100, 'PAUSED', NULL, 1, 1798060391000)",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                StozharDatabase.VERSION,
                DatabaseMigrations.ALL.toList(),
            )

        migrated.prepare("SELECT state FROM downloads WHERE packId = ?").use { statement ->
            statement.bindText(1, "map-ukraine")
            assertTrue("Expected the downloads row to survive migration", statement.step())
            assertEquals("PAUSED", statement.getText(0))
        }

        migrated.execSQL(
            "INSERT INTO guides (id, title, domain, critical, sourceUrl, sourceDate, retrievedAt, " +
                "sourceSha256, status, bodyMarkdown, assetFile) VALUES (" +
                "'first-aid-basic', 'МОЗ нагадує: базові правила домедичної допомоги', 'medicine', 1, " +
                "'https://moz.gov.ua/uk/moz-nagadue-bazovi-pravila-domedichnoi-dopomogi', '2022-10-10', " +
                "'2026-12-23', 'abc', 'source_verified', '1. Зупиніть кровотечу турнікетом.', " +
                "'guides/first-aid-basic.md')",
        )

        migrated
            .prepare(
                "SELECT guides.id FROM guides JOIN guides_fts ON guides_fts.rowid = guides.rowid " +
                    "WHERE guides_fts MATCH ?",
            ).use { statement ->
                statement.bindText(1, "\"турнікет\"*")
                assertTrue("Expected an FTS5 match in guides_fts", statement.step())
                assertEquals("first-aid-basic", statement.getText(0))
                assertFalse("Expected a single FTS5 match", statement.step())
            }
    }

    @Test
    fun migration4To5CreatesRadioFrequenciesTable() {
        helper.createDatabase(4).apply {
            execSQL(
                "INSERT INTO guides (id, title, domain, critical, sourceUrl, sourceDate, retrievedAt, " +
                    "sourceSha256, status, bodyMarkdown, assetFile) VALUES (" +
                    "'first-aid-basic', 'МОЗ нагадує: базові правила домедичної допомоги', 'medicine', 1, " +
                    "'https://moz.gov.ua/uk/moz-nagadue-bazovi-pravila-domedichnoi-dopomogi', '2022-10-10', " +
                    "'2026-12-23', 'abc', 'source_verified', '1. Зупиніть кровотечу турнікетом.', " +
                    "'guides/first-aid-basic.md')",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                StozharDatabase.VERSION,
                DatabaseMigrations.ALL.toList(),
            )

        migrated.prepare("SELECT title FROM guides WHERE id = ?").use { statement ->
            statement.bindText(1, "first-aid-basic")
            assertTrue("Expected the guide row to survive migration", statement.step())
            assertEquals("МОЗ нагадує: базові правила домедичної допомоги", statement.getText(0))
        }

        migrated.execSQL(
            "INSERT INTO radio_frequencies (id, oblastId, oblastName, oblastOrder, channelId, channelName, " +
                "settlement, frequencyMhz, isOblastCenter, note, sortOrder, sourcePublisher, sourceUrl, " +
                "sourcePublishedAt, sourceModifiedAt, retrievedAt, sourceSnapshotSha256) VALUES (" +
                "'kyiv|ukrainske_radio|Київ|105.0', 'kyiv', 'Київ та область', 0, 'ukrainske_radio', " +
                "'Українське Радіо', 'Київ', 105.0, 1, NULL, 0, 'Суспільне Мовлення', " +
                "'https://corp.suspilne.media/novyny/54406', '2025-10-22', '2026-02-03', '2026-12-25', 'abc')",
        )

        migrated
            .prepare(
                "SELECT oblastName, frequencyMhz FROM radio_frequencies WHERE id = ?",
            ).use { statement ->
                statement.bindText(1, "kyiv|ukrainske_radio|Київ|105.0")
                assertTrue("Expected the radio frequency row to exist", statement.step())
                assertEquals("Київ та область", statement.getText(0))
                assertEquals(105.0, statement.getDouble(1), 0.0001)
            }
    }

    @Test
    fun migration5To6CreatesRagChunksTableAndFts5Index() {
        helper.createDatabase(5).apply {
            execSQL(
                "INSERT INTO radio_frequencies (id, oblastId, oblastName, oblastOrder, channelId, channelName, " +
                    "settlement, frequencyMhz, isOblastCenter, note, sortOrder, sourcePublisher, sourceUrl, " +
                    "sourcePublishedAt, sourceModifiedAt, retrievedAt, sourceSnapshotSha256) VALUES (" +
                    "'kyiv|ukrainske_radio|Київ|105.0', 'kyiv', 'Київ та область', 0, 'ukrainske_radio', " +
                    "'Українське Радіо', 'Київ', 105.0, 1, NULL, 0, 'Суспільне Мовлення', " +
                    "'https://corp.suspilne.media/novyny/54406', '2025-10-22', '2026-02-03', '2026-12-25', 'abc')",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                StozharDatabase.VERSION,
                DatabaseMigrations.ALL.toList(),
            )

        migrated.prepare("SELECT oblastName FROM radio_frequencies WHERE id = ?").use { statement ->
            statement.bindText(1, "kyiv|ukrainske_radio|Київ|105.0")
            assertTrue("Expected the radio frequency row to survive migration", statement.step())
            assertEquals("Київ та область", statement.getText(0))
        }

        migrated.execSQL(
            "INSERT INTO rag_chunks (id, sourceId, sourceTitle, domain, critical, heading, headingPath, " +
                "content, ordinal, sourceUrl, sourceDate, sourceSha256, embeddingModel, embedding) VALUES (" +
                "'warmth-hypothermia#0', 'warmth-hypothermia', 'Гіпотермія', 'survival', 1, " +
                "'Перша допомога при обмороженні', 'Перша допомога при обмороженні', " +
                "'Перемістіть постраждалого у тепле приміщення.', 0, " +
                "'https://bezpeka.dsns.gov.ua/materials/hipotermiya', '2026-01-13', 'abc', NULL, NULL)",
        )

        migrated
            .prepare(
                "SELECT rag_chunks.id, rag_chunks.domain FROM rag_chunks " +
                    "JOIN rag_chunks_fts ON rag_chunks_fts.rowid = rag_chunks.rowid " +
                    "WHERE rag_chunks_fts MATCH ?",
            ).use { statement ->
                statement.bindText(1, "\"обморожен\"*")
                assertTrue("Expected an FTS5 match in rag_chunks_fts", statement.step())
                assertEquals("warmth-hypothermia#0", statement.getText(0))
                assertEquals("survival", statement.getText(1))
                assertFalse("Expected a single FTS5 match", statement.step())
            }
    }

    @Test
    fun migration6To7CreatesSheltersTables() {
        helper.createDatabase(6).apply {
            execSQL(
                "INSERT INTO rag_chunks (id, sourceId, sourceTitle, domain, critical, heading, headingPath, " +
                    "content, ordinal, sourceUrl, sourceDate, sourceSha256, embeddingModel, embedding) VALUES (" +
                    "'warmth-hypothermia#0', 'warmth-hypothermia', 'Гіпотермія', 'survival', 1, " +
                    "'Перша допомога при обмороженні', 'Перша допомога при обмороженні', " +
                    "'Перемістіть постраждалого у тепле приміщення.', 0, " +
                    "'https://bezpeka.dsns.gov.ua/materials/hipotermiya', '2026-01-13', 'abc', NULL, NULL)",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                StozharDatabase.VERSION,
                DatabaseMigrations.ALL.toList(),
            )

        migrated.prepare("SELECT domain FROM rag_chunks WHERE id = ?").use { statement ->
            statement.bindText(1, "warmth-hypothermia#0")
            assertTrue("Expected the rag_chunks row to survive migration", statement.step())
            assertEquals("survival", statement.getText(0))
        }

        migrated.execSQL(
            "INSERT INTO shelters (id, name, kind, latitude, longitude, address, phone, workingHours, " +
                "capacity, areaSqm, access24h, accessible, sourceId, sourcePublisher, sourceUrl, " +
                "datasetDate, isStale, isMonitoringSnapshot, mergedSourceIds) VALUES (" +
                "'kyiv-shelters:1', 'Укриття 1', 'SIMPLE_SHELTER', 50.4501, 30.5234, " +
                "'вул. Хрещатик, 1', NULL, NULL, 120, NULL, 1, NULL, 'kyiv-shelters', " +
                "'Kyiv City State Administration', " +
                "'https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8', " +
                "'2026-12-23', 0, 0, '')",
        )
        migrated.prepare("SELECT kind, sourceId FROM shelters WHERE id = ?").use { statement ->
            statement.bindText(1, "kyiv-shelters:1")
            assertTrue("Expected the shelter row to exist", statement.step())
            assertEquals("SIMPLE_SHELTER", statement.getText(0))
            assertEquals("kyiv-shelters", statement.getText(1))
        }

        migrated.execSQL(
            "INSERT INTO shelter_sync_state (sourceId, etag, lastModified, datasetDate, recordCount, " +
                "updatedAtEpochMs, lastStatus) VALUES ('kyiv-shelters', NULL, NULL, '2026-12-23', 1, 1000, 'ok')",
        )
        migrated.prepare("SELECT recordCount FROM shelter_sync_state WHERE sourceId = ?").use { statement ->
            statement.bindText(1, "kyiv-shelters")
            assertTrue("Expected the sync state row to exist", statement.step())
            assertEquals(1, statement.getInt(0))
        }
    }

    @Test
    fun migration7To8CreatesSettlementsTableAndFts5Index() {
        helper.createDatabase(7).apply {
            execSQL(
                "INSERT INTO shelters (id, name, kind, latitude, longitude, address, phone, workingHours, " +
                    "capacity, areaSqm, access24h, accessible, sourceId, sourcePublisher, sourceUrl, " +
                    "datasetDate, isStale, isMonitoringSnapshot, mergedSourceIds) VALUES (" +
                    "'kyiv-shelters:7', 'Укриття 7', 'SIMPLE_SHELTER', 50.4501, 30.5234, " +
                    "'вул. Хрещатик, 7', NULL, NULL, 100, NULL, 1, NULL, 'kyiv-shelters', " +
                    "'Kyiv City State Administration', " +
                    "'https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8', " +
                    "'2026-12-23', 0, 0, '')",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                StozharDatabase.VERSION,
                DatabaseMigrations.ALL.toList(),
            )

        migrated.prepare("SELECT name FROM shelters WHERE id = ?").use { statement ->
            statement.bindText(1, "kyiv-shelters:7")
            assertTrue("Expected the shelter row to survive migration", statement.step())
            assertEquals("Укриття 7", statement.getText(0))
        }

        migrated.execSQL(
            "INSERT INTO settlements (id, name, asciiName, searchText, latitude, longitude, " +
                "featureCode, admin1Code, population, sourceId) VALUES (" +
                "706950, 'Кам’янець-Подільський', 'Kamyanets-Podilskyi', " +
                "'камянець подільський kamyanets podilskyy', 48.68056, 26.58056, " +
                "'PPLA2', '09', 109000, 'geonames_ua')",
        )

        migrated
            .prepare(
                "SELECT settlements.id, settlements.name FROM settlements " +
                    "JOIN settlements_fts ON settlements_fts.rowid = settlements.rowid " +
                    "WHERE settlements_fts MATCH ?",
            ).use { statement ->
                statement.bindText(1, "\"камянець\"*")
                assertTrue("Expected an FTS5 match in settlements_fts", statement.step())
                assertEquals(706950L, statement.getLong(0))
                assertEquals("Кам’янець-Подільський", statement.getText(1))
                assertFalse("Expected a single FTS5 match", statement.step())
            }
    }

    @Test
    fun migration8To9AddsNameSearchTextAndRebuildsPoiFts5Index() {
        helper.createDatabase(8).apply {
            execSQL(
                "INSERT INTO pois (id, name, category, latitude, longitude, sourceId, address, phone, openingHours) " +
                    "VALUES ('node/30', 'Аптека Здоровʼя', 'PHARMACY', 50.4501, 30.5234, " +
                    "'osm_poi_ukraine', 'вул. Хрещатик, 10', NULL, NULL)",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                StozharDatabase.VERSION,
                DatabaseMigrations.ALL.toList(),
            )

        migrated
            .prepare(
                "SELECT pois.id FROM pois JOIN pois_fts ON pois_fts.rowid = pois.rowid " +
                    "WHERE pois_fts MATCH ?",
            ).use { statement ->
                statement.bindText(1, "nameSearchText : (\"аптека\" \"здоровя\"*)")
                assertTrue("Expected apostrophe-folded match for U+02BC POI", statement.step())
                assertEquals("node/30", statement.getText(0))
                assertFalse("Expected a single FTS5 match", statement.step())
            }

        migrated
            .prepare(
                "SELECT pois.id FROM pois JOIN pois_fts ON pois_fts.rowid = pois.rowid " +
                    "WHERE pois_fts MATCH ?",
            ).use { statement ->
                statement.bindText(1, "nameSearchText : (\"аптека\" \"хрещатик\"*)")
                assertFalse("Expected multi-term query never to match address", statement.step())
            }
    }

    @Test
    fun migration9To10CreatesBookmarksTable() {
        helper.createDatabase(9).apply {
            execSQL(
                "INSERT INTO pois (id, name, category, latitude, longitude, sourceId, " +
                    "address, phone, openingHours, nameSearchText) " +
                    "VALUES ('node/40', 'Джерело', 'WATER', 50.4501, 30.5234, " +
                    "'osm_poi_ukraine', NULL, NULL, NULL, 'джерело')",
            )
            close()
        }

        val migrated =
            helper.runMigrationsAndValidate(
                StozharDatabase.VERSION,
                DatabaseMigrations.ALL.toList(),
            )

        migrated.prepare("SELECT name FROM pois WHERE id = ?").use { statement ->
            statement.bindText(1, "node/40")
            assertTrue("Expected the POI row to survive migration", statement.step())
            assertEquals("Джерело", statement.getText(0))
        }

        migrated.execSQL(
            "INSERT INTO bookmarks (id, name, note, latitude, longitude, elevationMeters, category, symbol, " +
                "colorHex, createdAtEpochMs, updatedAtEpochMs) VALUES (" +
                "'bm-1', 'Джерело у лісі', 'Питна вода', 50.4501, 30.5234, 185.5, 'water', 'drinking_water', " +
                "'#29B6F6', 1798180000000, 1798180100000)",
        )

        migrated
            .prepare("SELECT name, note, elevationMeters, category, symbol, colorHex FROM bookmarks WHERE id = ?")
            .use { statement ->
                statement.bindText(1, "bm-1")
                assertTrue("Expected the bookmark row to exist", statement.step())
                assertEquals("Джерело у лісі", statement.getText(0))
                assertEquals("Питна вода", statement.getText(1))
                assertEquals(185.5, statement.getDouble(2), 0.0001)
                assertEquals("water", statement.getText(3))
                assertEquals("drinking_water", statement.getText(4))
                assertEquals("#29B6F6", statement.getText(5))
            }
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
