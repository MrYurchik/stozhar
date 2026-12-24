package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory

class PoiClustererTest {
    @Test
    fun clustersDistantPoisAtCountryZoom() {
        val pois =
            listOf(
                poi("poi/hospital", PoiCategory.HOSPITAL, 50.4501, 30.5234),
                poi("poi/pharmacy", PoiCategory.PHARMACY, 50.4520, 30.5260),
                poi("poi/fuel", PoiCategory.FUEL, 50.4400, 30.5100),
            )

        val clusters = PoiClusterer.cluster(pois, zoomLevel = 6)

        assertEquals(1, clusters.size)
        assertEquals(3, clusters.single().count)
        assertFalse(clusters.single().isSingle)
        // HOSPITAL wins ties between categories.
        assertEquals(PoiCategory.HOSPITAL, clusters.single().dominantCategory)
    }

    @Test
    fun splitsPoisIntoIndividualMarkersAtStreetZoom() {
        val pois =
            listOf(
                poi("poi/hospital", PoiCategory.HOSPITAL, 50.4501, 30.5234),
                poi("poi/pharmacy", PoiCategory.PHARMACY, 50.4520, 30.5260),
                poi("poi/fuel", PoiCategory.FUEL, 50.4400, 30.5100),
            )

        val clusters = PoiClusterer.cluster(pois, zoomLevel = 17)

        assertEquals(3, clusters.size)
        assertTrue(clusters.all { it.isSingle })
        assertEquals(setOf("poi/hospital", "poi/pharmacy", "poi/fuel"), clusters.map { it.singlePoi?.id }.toSet())
        assertEquals(
            listOf("poi/fuel", "poi/hospital", "poi/pharmacy"),
            clusters.map { it.singlePoi?.id },
        )
    }

    @Test
    fun mergesCoLocatedPoisEvenAtHighZoom() {
        val pois =
            listOf(
                poi("poi/a", PoiCategory.PHARMACY, 50.4501, 30.5234),
                poi("poi/b", PoiCategory.PHARMACY, 50.4501, 30.5234),
            )

        val cluster = PoiClusterer.cluster(pois, zoomLevel = 18).single()

        assertEquals(2, cluster.count)
        assertFalse(cluster.isSingle)
        assertEquals(PoiCategory.PHARMACY, cluster.dominantCategory)
        assertEquals(50.4501, cluster.center.latitude, 1e-9)
        assertEquals(30.5234, cluster.center.longitude, 1e-9)
    }

    @Test
    fun dominantCategoryPrefersHigherCountThenPriority() {
        val twoPharmaciesOneHospital =
            listOf(
                poi("poi/h", PoiCategory.HOSPITAL, 50.4501, 30.5234),
                poi("poi/p1", PoiCategory.PHARMACY, 50.4501, 30.5234),
                poi("poi/p2", PoiCategory.PHARMACY, 50.4501, 30.5234),
            )
        assertEquals(
            PoiCategory.PHARMACY,
            PoiClusterer.cluster(twoPharmaciesOneHospital, zoomLevel = 8).single().dominantCategory,
        )

        val tie =
            listOf(
                poi("poi/police", PoiCategory.POLICE, 50.4501, 30.5234),
                poi("poi/dsns", PoiCategory.DSNS, 50.4501, 30.5234),
                poi("poi/pharmacy", PoiCategory.PHARMACY, 50.4501, 30.5234),
                poi("poi/police2", PoiCategory.POLICE, 50.4501, 30.5234),
                poi("poi/dsns2", PoiCategory.DSNS, 50.4501, 30.5234),
                poi("poi/pharmacy2", PoiCategory.PHARMACY, 50.4501, 30.5234),
            )
        assertEquals(
            PoiCategory.PHARMACY,
            PoiClusterer.cluster(tie, zoomLevel = 8).single().dominantCategory,
        )
    }

    @Test
    fun centerIsAverageOfClusterMembers() {
        val pois =
            listOf(
                poi("poi/a", PoiCategory.HOSPITAL, 50.4500, 30.5200),
                poi("poi/b", PoiCategory.HOSPITAL, 50.4520, 30.5240),
            )

        val cluster = PoiClusterer.cluster(pois, zoomLevel = 6).single()

        assertEquals(50.4510, cluster.center.latitude, 1e-9)
        assertEquals(30.5220, cluster.center.longitude, 1e-9)
    }

    @Test
    fun multiClustersComeBeforeSinglesSortedDeterministically() {
        val pois =
            listOf(
                // Cluster of three in the south, cluster of two in the north, single in the middle.
                poi("poi/s1", PoiCategory.FUEL, 50.4000, 30.6000),
                poi("poi/s2", PoiCategory.FUEL, 50.4001, 30.6001),
                poi("poi/s3", PoiCategory.FUEL, 50.4002, 30.6002),
                poi("poi/n1", PoiCategory.POLICE, 50.5000, 30.7000),
                poi("poi/n2", PoiCategory.POLICE, 50.5001, 30.7001),
                poi("poi/m1", PoiCategory.PHARMACY, 50.4500, 30.6500),
            )

        val clusters = PoiClusterer.cluster(pois, zoomLevel = 10)

        assertEquals(listOf(3, 2, 1), clusters.map { it.count })
        assertTrue(clusters[0].isSingle.not())
        assertTrue(clusters[2].isSingle)
        assertEquals("poi/m1", clusters[2].singlePoi?.id)
    }

    @Test
    fun emptyInputAndInvalidTileSize() {
        assertTrue(PoiClusterer.cluster(emptyList(), zoomLevel = 10).isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            PoiClusterer.cluster(listOf(poi("poi/a", PoiCategory.FUEL, 50.45, 30.52)), zoomLevel = 10, tileSizePx = 0)
        }
    }

    private fun poi(
        id: String,
        category: PoiCategory,
        latitude: Double,
        longitude: Double,
    ): Poi =
        Poi(
            id = id,
            name = id,
            category = category,
            location = GeoPoint(latitude = latitude, longitude = longitude),
            sourceId = PoiDefaults.SOURCE_ID,
        )
}
