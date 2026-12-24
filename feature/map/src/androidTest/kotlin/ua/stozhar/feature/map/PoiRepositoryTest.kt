package ua.stozhar.feature.map

import android.content.Context
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ua.stozhar.core.database.StozharDatabase
import ua.stozhar.core.database.dao.PoiDao
import ua.stozhar.core.database.poi.MapsforgePoiPackReader
import ua.stozhar.core.database.search.GeoBounds
import ua.stozhar.core.database.search.NearestPoiSearch
import ua.stozhar.core.database.search.PoiSearch
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.PoiCategory
import java.io.File

/**
 * Instrumented integration test for the offline POI pipeline: a Mapsforge v5
 * `.poi` pack fixture (real SQLite schema with R-Tree index and `\r`-separated
 * tags) is read through [MapsforgePoiPackReader] with the bundled SQLite
 * driver, stored in the real Room database, and queried for the map viewport
 * and nearest POIs on Kyiv test coordinates.
 */
@RunWith(AndroidJUnit4::class)
class PoiRepositoryTest {
    private lateinit var context: Context
    private lateinit var database: StozharDatabase
    private lateinit var poiDao: PoiDao
    private lateinit var packsRoot: File
    private lateinit var packFile: File
    private lateinit var repository: PoiRepository

    // Maidan Nezalezhnosti, Kyiv.
    private val center = GeoPoint(latitude = 50.4501, longitude = 30.5234)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val suffix = System.nanoTime().toString()
        context.deleteDatabase("poi-repository-$suffix.db")
        database = StozharDatabase.create(context, "poi-repository-$suffix.db")
        poiDao = database.poiDao()
        packsRoot = File(context.cacheDir, "poi-packs-$suffix")
        packFile = File(File(packsRoot, PoiDefaults.PACK_ID), PoiDefaults.PACK_FILE_NAME)
        packFile.parentFile?.mkdirs()
        writeFixturePack(packFile)
        repository =
            PoiRepository(
                poiDao = poiDao,
                locator = PoiPackLocator(packsRoot),
                reader = MapsforgePoiPackReader(),
            )
    }

    @After
    fun tearDown() {
        database.close()
        packsRoot.deleteRecursively()
    }

    @Test
    fun importsSupportedCategoriesIntoRoomAndIsIdempotent() =
        runBlocking {
            val first = repository.importIfNeeded()

            assertEquals(PoiImportOutcome.Ready(imported = true, count = 7), first)
            assertEquals(7, poiDao.countBySource(PoiDefaults.SOURCE_ID))
            assertEquals(7, repository.countImported())

            val hospital = requireNotNull(poiDao.findById("${PoiDefaults.SOURCE_ID}/1001"))
            assertEquals("Лікарня швидкої допомоги", hospital.name)
            assertEquals(PoiCategory.HOSPITAL, hospital.category)
            assertEquals("вул. Шевченка, 10, Київ", hospital.address)
            assertEquals("+380441112233", hospital.phone)
            assertEquals("24/7", hospital.openingHours)
            assertEquals(PoiDefaults.SOURCE_ID, hospital.sourceId)

            val pharmacy = requireNotNull(poiDao.findById("${PoiDefaults.SOURCE_ID}/1002"))
            assertEquals("Аптека «Дніпро»", pharmacy.name)
            assertEquals(PoiCategory.PHARMACY, pharmacy.category)
            assertEquals("Mo-Su 08:00-20:00", pharmacy.openingHours)

            val water = requireNotNull(poiDao.findById("${PoiDefaults.SOURCE_ID}/1007"))
            assertEquals(PoiCategory.DRINKING_WATER, water.category)
            assertEquals("", water.name)

            assertEquals(PoiCategory.FUEL, poiDao.findById("${PoiDefaults.SOURCE_ID}/1004")?.category)
            assertEquals(PoiCategory.POLICE, poiDao.findById("${PoiDefaults.SOURCE_ID}/1005")?.category)
            assertEquals(PoiCategory.DSNS, poiDao.findById("${PoiDefaults.SOURCE_ID}/1006")?.category)
            assertNull(
                "Unsupported Food category must not be imported",
                poiDao.findById("${PoiDefaults.SOURCE_ID}/1008"),
            )

            // FTS5 search from APP-103 finds the imported Ukrainian names.
            val matches = poiDao.search(requireNotNull(PoiSearch.query("аптека")))
            val expectedPharmacyIds =
                setOf("${PoiDefaults.SOURCE_ID}/1002", "${PoiDefaults.SOURCE_ID}/1003")
            assertEquals(expectedPharmacyIds, matches.map { entity -> entity.id }.toSet())

            // A second call is a no-op because the marker matches the pack version.
            val second = repository.importIfNeeded()
            assertEquals(PoiImportOutcome.Ready(imported = false, count = 7), second)
            assertEquals(7, poiDao.countBySource(PoiDefaults.SOURCE_ID))
        }

    @Test
    fun reimportsWhenPackVersionChangesWithoutDuplicatingRows() =
        runBlocking {
            assertEquals(PoiImportOutcome.Ready(imported = true, count = 7), repository.importIfNeeded())

            assertTrue(packFile.setLastModified(packFile.lastModified() + MARKER_TIME_SHIFT_MS))
            val reimported = repository.importIfNeeded()

            assertEquals(PoiImportOutcome.Ready(imported = true, count = 7), reimported)
            assertEquals(7, poiDao.countBySource(PoiDefaults.SOURCE_ID))
        }

    @Test
    fun nearestPoiRankingMatchesTestCoordinates() =
        runBlocking {
            repository.importIfNeeded()

            val nearest =
                repository.nearest(
                    center = center,
                    categories = PoiDefaults.FILTER_CATEGORY_SET,
                    radiusMeters = 5_000.0,
                    limit = PoiDefaults.NEAREST_LIMIT,
                )

            assertEquals(
                listOf("1002", "1003", "1001", "1004", "1005", "1006"),
                nearest.map { item -> item.poi.id.substringAfterLast('/') },
            )
            // R-Tree coordinates are stored as 32-bit floats, so pack distances are
            // accurate to about a meter while the ranking order stays exact.
            assertEquals(100.08, nearest[0].distanceMeters, 1.5)
            assertEquals(1100.83, nearest[2].distanceMeters, 1.5)
            assertTrue(nearest.all { item -> item.distanceMeters <= 5_000.0 })
            assertTrue(nearest.none { item -> item.poi.category == PoiCategory.DRINKING_WATER })

            val pharmacies =
                repository.nearest(
                    center = center,
                    categories = setOf(PoiCategory.PHARMACY),
                    radiusMeters = 5_000.0,
                    limit = PoiDefaults.NEAREST_LIMIT,
                )
            assertEquals(listOf("1002", "1003"), pharmacies.map { item -> item.poi.id.substringAfterLast('/') })

            val within300m =
                repository.nearest(
                    center = center,
                    categories = PoiDefaults.FILTER_CATEGORY_SET,
                    radiusMeters = 300.0,
                    limit = PoiDefaults.NEAREST_LIMIT,
                )
            assertEquals(listOf("1002", "1003"), within300m.map { item -> item.poi.id.substringAfterLast('/') })

            val hospitalOnly =
                repository.nearest(
                    center = center,
                    categories = setOf(PoiCategory.HOSPITAL),
                    radiusMeters = 5_000.0,
                    limit = PoiDefaults.NEAREST_LIMIT,
                )
            assertEquals(listOf("1001"), hospitalOnly.map { item -> item.poi.id.substringAfterLast('/') })
        }

    @Test
    fun viewportQueryFiltersByBoundsAndCategories() =
        runBlocking {
            repository.importIfNeeded()

            val nearBox = NearestPoiSearch.boundingBox(center, radiusMeters = 500.0)
            val nearPois = repository.queryVisible(nearBox, PoiDefaults.FILTER_CATEGORY_SET, center)
            assertEquals(
                listOf("1002", "1003"),
                nearPois.map { poi -> poi.id.substringAfterLast('/') },
            )

            val wideBox = NearestPoiSearch.boundingBox(center, radiusMeters = 1_500.0)
            val hospitals = repository.queryVisible(wideBox, setOf(PoiCategory.HOSPITAL), center)
            assertEquals(listOf("1001"), hospitals.map { poi -> poi.id.substringAfterLast('/') })

            val extendedBounds =
                GeoBounds(
                    minLatitude = nearBox.minLatitude - 1.0,
                    maxLatitude = nearBox.maxLatitude + 1.0,
                    minLongitude = nearBox.minLongitude - 1.0,
                    maxLongitude = nearBox.maxLongitude + 1.0,
                )
            assertTrue(repository.queryVisible(extendedBounds, emptySet(), center).isEmpty())
        }

    @Test
    fun viewportQueryReportsTruncationOnlyWhenMorePoisExistThanLimit() =
        runBlocking {
            repository.importIfNeeded()

            val box = NearestPoiSearch.boundingBox(center, radiusMeters = 5_000.0)
            val capped =
                repository.queryViewport(
                    bounds = box,
                    categories = PoiDefaults.FILTER_CATEGORY_SET,
                    center = center,
                    limit = 2,
                )
            assertTrue(capped.truncated)
            assertEquals(listOf("1002", "1003"), capped.pois.map { poi -> poi.id.substringAfterLast('/') })

            val exactLimit =
                repository.queryViewport(
                    bounds = box,
                    categories = PoiDefaults.FILTER_CATEGORY_SET,
                    center = center,
                    limit = 7,
                )
            assertFalse(exactLimit.truncated)
            assertEquals(7, exactLimit.pois.size)

            val belowLimit =
                repository.queryViewport(
                    bounds = box,
                    categories = PoiDefaults.FILTER_CATEGORY_SET,
                    center = center,
                    limit = 10,
                )
            assertFalse(belowLimit.truncated)
            assertEquals(7, belowLimit.pois.size)

            val emptyCategories =
                repository.queryViewport(
                    bounds = box,
                    categories = emptySet(),
                    center = center,
                    limit = 10,
                )
            assertFalse(emptyCategories.truncated)
            assertTrue(emptyCategories.pois.isEmpty())
        }

    @Test
    fun missingPackReportsPackMissingAndKeepsLayerEmpty() =
        runBlocking {
            val emptyRoot = File(context.cacheDir, "poi-packs-missing-${System.nanoTime()}")
            val emptyRepository =
                PoiRepository(
                    poiDao = poiDao,
                    locator = PoiPackLocator(emptyRoot),
                    reader = MapsforgePoiPackReader(),
                )

            assertEquals(PoiImportOutcome.PackMissing, emptyRepository.importIfNeeded())
            assertEquals(0, emptyRepository.countImported())
            assertTrue(
                emptyRepository
                    .nearest(
                        center = center,
                        categories = PoiDefaults.FILTER_CATEGORY_SET,
                        radiusMeters = 5_000.0,
                        limit = PoiDefaults.NEAREST_LIMIT,
                    ).isEmpty(),
            )
        }

    private fun writeFixturePack(file: File) {
        val driver = BundledSQLiteDriver()
        driver.open(file.absolutePath).use { connection ->
            connection.execSQL(
                "CREATE TABLE poi_categories (id INTEGER, name TEXT, parent INTEGER, PRIMARY KEY (id))",
            )
            connection.execSQL("CREATE TABLE poi_data (id INTEGER, data TEXT, PRIMARY KEY (id))")
            connection.execSQL(
                "CREATE TABLE poi_category_map (id INTEGER, category INTEGER, PRIMARY KEY (id, category))",
            )
            connection.execSQL("CREATE VIRTUAL TABLE poi_index USING rtree(id, minLat, maxLat, minLon, maxLon)")
            connection.execSQL("CREATE TABLE metadata (name TEXT, value TEXT)")

            connection.insertCategory(3, "de=Trinkwasser\ren=Drinking water sources\rnl=Drinkwater", 10)
            connection.insertCategory(10, "de=Essen\ren=Food\rnl=Eten", 70)
            connection.insertCategory(24, "de=Tankstellen\ren=Fuel stations\rnl=Tankstations", 29)
            connection.insertCategory(34, "de=Apotheken\ren=Pharmacies\rnl=Apotheken", 41)
            connection.insertCategory(35, "de=Krankenhäuser\ren=Hospitals\rnl=Ziekenhuizen", 41)
            connection.insertCategory(54, "de=Feuerwachen\ren=Fire stations\rnl=Brandweerkazernes", 69)
            connection.insertCategory(59, "de=Polizeiwachen\ren=Police stations\rnl=Politiebureaus", 69)

            connection.insertPoi(
                id = 1001,
                latitude = 50.4600,
                longitude = 30.5234,
                categoryId = 35,
                tags =
                    listOf(
                        "amenity=hospital",
                        "name=Лікарня швидкої допомоги",
                        "name:uk=Лікарня швидкої допомоги",
                        "addr:street=вул. Шевченка",
                        "addr:housenumber=10",
                        "addr:city=Київ",
                        "phone=+380441112233",
                        "opening_hours=24/7",
                        "normalized_name=лікарня швидкої допомоги",
                    ).joinToString("\r"),
            )
            connection.insertPoi(
                id = 1002,
                latitude = 50.4510,
                longitude = 30.5234,
                categoryId = 34,
                tags =
                    listOf(
                        "amenity=pharmacy",
                        "name=Аптека Днепр",
                        "name:uk=Аптека «Дніпро»",
                        "opening_hours=Mo-Su 08:00-20:00",
                    ).joinToString("\r"),
            )
            connection.insertPoi(
                id = 1003,
                latitude = 50.4520,
                longitude = 30.5242,
                categoryId = 34,
                tags = listOf("amenity=pharmacy", "name=Аптека «Поділ»").joinToString("\r"),
            )
            connection.insertPoi(
                id = 1004,
                latitude = 50.4400,
                longitude = 30.5000,
                categoryId = 24,
                tags = listOf("amenity=fuel", "name=АЗС").joinToString("\r"),
            )
            connection.insertPoi(
                id = 1005,
                latitude = 50.4700,
                longitude = 30.5500,
                categoryId = 59,
                tags = listOf("amenity=police", "name=Поліція").joinToString("\r"),
            )
            connection.insertPoi(
                id = 1006,
                latitude = 50.4800,
                longitude = 30.5600,
                categoryId = 54,
                tags = listOf("amenity=fire_station", "name=ДСНС").joinToString("\r"),
            )
            connection.insertPoi(
                id = 1007,
                latitude = 50.4900,
                longitude = 30.5700,
                categoryId = 3,
                tags = listOf("amenity=drinking_water", "man_made=water_tap").joinToString("\r"),
            )
            connection.insertPoi(
                id = 1008,
                latitude = 50.4510,
                longitude = 30.5234,
                categoryId = 10,
                tags = listOf("amenity=restaurant", "name=Ресторан").joinToString("\r"),
            )
        }
    }

    private fun SQLiteConnection.insertCategory(
        id: Int,
        name: String,
        parent: Int,
    ) {
        prepare("INSERT INTO poi_categories (id, name, parent) VALUES (?, ?, ?)").use { statement ->
            statement.bindLong(1, id.toLong())
            statement.bindText(2, name)
            statement.bindLong(3, parent.toLong())
            statement.step()
        }
    }

    private fun SQLiteConnection.insertPoi(
        id: Int,
        latitude: Double,
        longitude: Double,
        categoryId: Int,
        tags: String,
    ) {
        prepare("INSERT INTO poi_data (id, data) VALUES (?, ?)").use { statement ->
            statement.bindLong(1, id.toLong())
            statement.bindText(2, tags)
            statement.step()
        }
        prepare("INSERT INTO poi_category_map (id, category) VALUES (?, ?)").use { statement ->
            statement.bindLong(1, id.toLong())
            statement.bindLong(2, categoryId.toLong())
            statement.step()
        }
        prepare("INSERT INTO poi_index (id, minLat, maxLat, minLon, maxLon) VALUES (?, ?, ?, ?, ?)").use { statement ->
            statement.bindLong(1, id.toLong())
            statement.bindDouble(2, latitude)
            statement.bindDouble(3, latitude)
            statement.bindDouble(4, longitude)
            statement.bindDouble(5, longitude)
            statement.step()
        }
    }

    private companion object {
        const val MARKER_TIME_SHIFT_MS = 2_000L
    }
}
