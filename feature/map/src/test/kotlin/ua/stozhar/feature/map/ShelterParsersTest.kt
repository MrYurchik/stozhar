package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.ShelterKind

class ShelterParsersTest {
    @Test
    fun parsesKyivArcGisShelterAndSkipsMissingCoordinates() {
        val source = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_KYIV_SHELTERS)!!
        val raw =
            """
            {
              "features": [
                {
                  "geometry": {"type": "Point", "coordinates": [30.5234, 50.4501]},
                  "properties": {
                    "objectid": 1,
                    "district": "Шевченківський",
                    "address": "вул. Хрещатик, 1",
                    "type": "найпростіше укриття",
                    "tel": "+380441112233",
                    "working_time": "24/7"
                  }
                },
                {
                  "geometry": null,
                  "properties": {"objectid": 2, "address": "без координат"}
                }
              ]
            }
            """.trimIndent()

        val result = ShelterParsers.parse(source, raw, "2026-12-23")
        assertEquals(1, result.size)
        val item = result.first()
        assertEquals(ShelterKind.SIMPLE_SHELTER, item.kind)
        assertEquals(50.4501, item.location.latitude, 0.0001)
        assertEquals(30.5234, item.location.longitude, 0.0001)
        assertEquals("2026-12-23", item.datasetDate)
        assertEquals("+380441112233", item.phone)
    }

    @Test
    fun parsesKyivInvincibilityPoint() {
        val source = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_KYIV_INVINCIBILITY)!!
        val raw =
            """
            {
              "features": [
                {
                  "attributes": {
                    "objectid": 10,
                    "name_po": "Пункт #1",
                    "address": "вул. Саксаганського, 5",
                    "count_people": 200,
                    "square": 150.5,
                    "lat": 50.4401,
                    "long": 30.5101,
                    "pandus": "так"
                  }
                }
              ]
            }
            """.trimIndent()

        val result = ShelterParsers.parse(source, raw)
        assertEquals(1, result.size)
        assertEquals(ShelterKind.INVINCIBILITY_POINT, result.first().kind)
        assertEquals(200, result.first().capacity)
        assertEquals(true, result.first().accessible)
    }

    @Test
    fun parsesLvivProtectiveCsvWithQuotedFieldsAndBom() {
        val source = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_LVIV_PROTECTIVE)!!
        val raw =
            "\uFEFFsettlement,district,street_type,street_name,housenumber,object_type," +
                "24/7_access,area,capacity,longitude,latitude\r\n" +
                "Львів,Галицький,вул.," +
                "\"Свободи, просп.\",1,Сховище,так,320.5,400,24.0297,49.8397\r\n"

        val result = ShelterParsers.parse(source, raw)
        assertEquals(1, result.size)
        val item = result.first()
        assertEquals(ShelterKind.PROTECTIVE_STRUCTURE, item.kind)
        assertEquals(400, item.capacity)
        assertEquals(true, item.access24h)
        assertEquals(49.8397, item.location.latitude, 0.0001)
    }

    @Test
    fun parsesChernivtsiJsonArray() {
        val source = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_CHERNIVTSI_INVINCIBILITY)!!
        val raw =
            """
            [
              {
                "name": "Ліцей №1",
                "addressPostName": "Чернівці",
                "addressThoroughfare": "вул. Головна",
                "addressLocatorDesignator": "10",
                "capacityPeople": 180,
                "timeWork": "цілодобово",
                "Lat": 48.2921,
                "Long": 25.9358
              }
            ]
            """.trimIndent()

        val result = ShelterParsers.parse(source, raw)
        assertEquals(1, result.size)
        assertEquals(ShelterKind.INVINCIBILITY_POINT, result.first().kind)
        assertEquals(180, result.first().capacity)
    }

    @Test
    fun parsesZakarpattiaAndMinistryGeoJsonFlags() {
        val zakSource = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_ZAKARPATTIA_SHELTERS)!!
        val zakRaw =
            """
            {
              "type": "FeatureCollection",
              "features": [{
                "geometry": {"type": "Point", "coordinates": [22.2879, 48.6208]},
                "properties": {"Number": "42", "City": "Ужгород", "Adress": "пл. Народна, 4", "People": 90}
              }]
            }
            """.trimIndent()
        val zakResult = ShelterParsers.parse(zakSource, zakRaw)
        assertEquals(1, zakResult.size)
        assertTrue(zakResult.first().isStale)

        val minSource = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_MININFRA_BARRIER_FREE)!!
        val minRaw =
            """
            {
              "type": "FeatureCollection",
              "features": [{
                "geometry": {"type": "Point", "coordinates": [30.5234, 50.4501]},
                "properties": {
                  "id": "m-1",
                  "title": "Укриття М",
                  "addressPostName": "Київ",
                  "addressThoroughfare": "вул. Хрещатик",
                  "addressLocatorDesignator": "1",
                  "lat": 50.4501,
                  "lon": 30.5234,
                  "rating": 0.8,
                  "updateDate": "2025-11-12T10:00:00Z"
                }
              }]
            }
            """.trimIndent()
        val minResult = ShelterParsers.parse(minSource, minRaw)
        assertEquals(1, minResult.size)
        assertTrue(minResult.first().isMonitoringSnapshot)
        assertEquals("2025-11-12", minResult.first().datasetDate)
        assertEquals(true, minResult.first().accessible)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsHtmlPayloadBeforeParsing() {
        val source = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_LVIV_DUAL_USE)!!
        ShelterParsers.parse(source, "<!DOCTYPE html><html><body>Just a moment...</body></html>")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsCkanPackageShowEnvelopeForZakarpattiaGeoJson() {
        val source = ShelterSourceRegistry.findById(ShelterSourceRegistry.ID_ZAKARPATTIA_SHELTERS)!!
        val wrapper = """{"help":"x","success":true,"result":{"resources":[]}}"""
        ShelterParsers.parse(source, wrapper)
    }

    @Test
    fun resolvesLatestHttpsCkanResourceUrl() {
        val raw =
            """
            {
              "success": true,
              "result": {
                "resources": [
                  {"format": "GeoJSON", "url": "https://example.org/old.geojson", "last_modified": "2024-01-01"},
                  {"format": "GeoJSON", "url": "https://example.org/new.geojson", "last_modified": "2026-05-01"},
                  {"format": "PDF", "url": "https://example.org/doc.pdf", "last_modified": "2026-06-01"}
                ]
              }
            }
            """.trimIndent()
        assertEquals("https://example.org/new.geojson", ShelterParsers.resolveCkanResourceUrl(raw))
    }
}
