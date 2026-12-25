package ua.stozhar.core.database

import android.content.Context
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ua.stozhar.core.database.dao.PoiDao
import ua.stozhar.core.database.entity.PoiEntity
import ua.stozhar.core.database.search.PoiSearch
import ua.stozhar.core.model.PoiCategory

/**
 * Instrumented tests for the Room + BundledSQLiteDriver + FTS5 setup.
 *
 * They run against a real database file opened through [StozharDatabase.create]
 * (the production path) and assert that Ukrainian POI text is found through
 * the external content FTS5 index.
 */
@RunWith(AndroidJUnit4::class)
class PoiFts5SearchTest {
    private lateinit var context: Context
    private lateinit var database: StozharDatabase
    private lateinit var poiDao: PoiDao

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(DATABASE_NAME)
        database = StozharDatabase.create(context, DATABASE_NAME)
        poiDao = database.poiDao()
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun findsUkrainianPoiByNameWithCaseInsensitivePrefix() =
        runBlocking {
            poiDao.upsertAll(samplePois())

            val lowerCase = search("аптек")
            assertEquals(setOf("node/1", "node/5"), lowerCase.map { it.id }.toSet())
            assertEquals(PoiCategory.PHARMACY, lowerCase.first { it.id == "node/1" }.category)

            assertEquals(listOf("node/1", "node/5").toSet(), search("АПТЕКА").map { it.id }.toSet())
            assertEquals(listOf("node/2"), search("ЛІКАРН").map { it.id })
            assertEquals(listOf("node/3"), search("незламност").map { it.id })
            assertEquals(listOf("node/5"), search("поділ").map { it.id })
        }

    @Test
    fun findsUkrainianPoiByAddress() =
        runBlocking {
            poiDao.upsertAll(samplePois())

            assertEquals(listOf("node/1"), search("Хрещатик").map { it.id })
            assertEquals(listOf("node/2"), search("шевченка").map { it.id })
        }

    @Test
    fun requiresAllTermsAndSearchesAcrossNameAndAddress() =
        runBlocking {
            poiDao.upsertAll(samplePois())

            assertEquals(listOf("node/5"), search("аптека поділ").map { it.id })
            assertEquals(listOf("node/2"), search("лікарня шевченка").map { it.id })
            assertTrue(search("аптека космодром").isEmpty())
        }

    @Test
    fun doesNotMixUkrainianAndLatinTokens() =
        runBlocking {
            poiDao.upsertAll(samplePois())

            assertEquals(listOf("node/4"), search("pharmacy").map { it.id })
            assertTrue(search("аптека").none { it.id == "node/4" })
        }

    @Test
    fun returnsEmptyResultsForBlankOrUnknownText() =
        runBlocking {
            poiDao.upsertAll(samplePois())

            assertNull(PoiSearch.query("   "))
            assertNull(PoiSearch.query("--- ***"))
            assertTrue(search("космодром").isEmpty())
        }

    @Test
    fun treatsFts5OperatorsAsPlainText() =
        runBlocking {
            poiDao.upsertAll(samplePois())

            assertTrue(search("аптека OR лікарня").isEmpty())
            assertTrue(search("name:лікарня").isEmpty())
            assertTrue(search("NEAR(аптека").isEmpty())

            // A would-be injection attempt is quoted and cannot drop the table.
            assertTrue(search("\"; DROP TABLE pois; --").isEmpty())
            assertEquals(samplePois().size, poiDao.count())
        }

    @Test
    fun keepsFts5IndexInSyncOnUpdateAndDelete() =
        runBlocking {
            poiDao.upsertAll(samplePois())

            poiDao.upsert(pharmacy(id = "node/1", name = "Медпункт «Дніпро»"))
            assertTrue(search("аптек").none { it.id == "node/1" })
            assertEquals(listOf("node/1"), search("медпункт").map { it.id })
            assertEquals("Медпункт «Дніпро»", search("дніпро").single().name)

            poiDao.deleteById("node/5")
            assertTrue(search("аптек").isEmpty())
            assertEquals(4, poiDao.count())

            poiDao.deleteAll()
            assertTrue(search("лікарн").isEmpty())
        }

    @Test
    fun persistsIndexedPoisAcrossDatabaseReopen() =
        runBlocking {
            poiDao.upsertAll(samplePois())
            database.close()

            database = StozharDatabase.create(context, DATABASE_NAME)
            poiDao = database.poiDao()

            assertEquals(listOf("node/2"), search("лікарн").map { it.id })
        }

    @Test
    fun observesSearchResultsAsFlow() =
        runBlocking {
            poiDao.upsertAll(samplePois())

            val query = requireQuery("пункт")
            assertEquals(listOf("node/3"), poiDao.observeSearch(query).first().map { it.id })
        }

    @Test
    fun nameOnlySearchNeverMatchesAddressOnMultiTermQueries() =
        runBlocking {
            poiDao.upsertAll(
                samplePois() +
                    pharmacy(id = "node/7", name = "Аптека 24", address = "вул. Подільська"),
            )

            assertTrue(searchByName("аптека хрещатик").isEmpty())
            assertTrue(searchByName("аптека подільська").isEmpty())
            assertTrue(searchByName("лікарня шевченка").isEmpty())
            assertEquals(listOf("node/5"), searchByName("аптека поділ").map { it.id })
        }

    @Test
    fun nameOnlySearchFoldsAllApostropheVariantsAndOmittedApostrophes() =
        runBlocking {
            poiDao.upsertAll(
                listOf(
                    pharmacy(id = "ap/1", name = "Аптека Здоров'я"),
                    pharmacy(id = "ap/2", name = "Аптека Здоров’я"),
                    pharmacy(id = "ap/3", name = "Аптека Здоровʼя"),
                ),
            )
            val expectedIds = setOf("ap/1", "ap/2", "ap/3")
            assertEquals(expectedIds, searchByName("Аптека Здоров'я").map { it.id }.toSet())
            assertEquals(expectedIds, searchByName("Аптека Здоров’я").map { it.id }.toSet())
            assertEquals(expectedIds, searchByName("Аптека Здоровʼя").map { it.id }.toSet())
            assertEquals(expectedIds, searchByName("Аптека Здоровя").map { it.id }.toSet())
            assertEquals(expectedIds, searchByName("здоровя").map { it.id }.toSet())
        }

    private suspend fun search(text: String): List<PoiEntity> = poiDao.search(requireQuery(text))

    private suspend fun searchByName(text: String): List<PoiEntity> =
        poiDao.search(requireNotNull(PoiSearch.queryByName(text)))

    private fun requireQuery(text: String): SupportSQLiteQuery =
        requireNotNull(PoiSearch.query(text)) { "Expected a search query for non-blank text: '$text'" }

    private fun samplePois(): List<PoiEntity> =
        listOf(
            pharmacy(id = "node/1", name = "Аптека «Дніпро»", address = "вул. Хрещатик, 1"),
            PoiEntity(
                id = "node/2",
                name = "Лікарня №1",
                category = PoiCategory.HOSPITAL,
                latitude = 49.8397,
                longitude = 24.0297,
                sourceId = "osm_poi_ukraine",
                address = "вул. Шевченка, 10",
            ),
            PoiEntity(
                id = "node/3",
                name = "Пункт незламності",
                category = PoiCategory.SHELTER,
                latitude = 50.4501,
                longitude = 30.5234,
            ),
            PoiEntity(
                id = "node/4",
                name = "Pharmacy Center",
                category = PoiCategory.PHARMACY,
                latitude = 50.4547,
                longitude = 30.5238,
                address = "Kyiv",
            ),
            pharmacy(id = "node/5", name = "Аптека Поділ", address = "вул. Сагайдачного, 5"),
        )

    private fun pharmacy(
        id: String,
        name: String,
        address: String? = null,
    ): PoiEntity =
        PoiEntity(
            id = id,
            name = name,
            category = PoiCategory.PHARMACY,
            latitude = 50.4501,
            longitude = 30.5234,
            sourceId = "osm_poi_ukraine",
            address = address,
        )

    private companion object {
        const val DATABASE_NAME = "poi-fts5-test.db"
    }
}
