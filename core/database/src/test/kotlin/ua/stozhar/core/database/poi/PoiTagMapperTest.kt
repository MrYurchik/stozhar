package ua.stozhar.core.database.poi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.PoiCategory

class PoiTagMapperTest {
    @Test
    fun parsesCarriageReturnSeparatedMapsforgeTags() {
        val raw =
            "amenity=pharmacy\raddr:city=Київ\raddr:housenumber=22\raddr:street=Хрещатик\r" +
                "name=Аптека «Дніпро»\ropening_hours=Mo-Su 08:00-20:00\rphone=+380441234567"

        val tags = PoiTagMapper.parseTags(raw)

        assertEquals(7, tags.size)
        assertEquals("pharmacy", tags["amenity"])
        assertEquals("Аптека «Дніпро»", tags["name"])
        assertEquals("Хрещатик", tags["addr:street"])
        assertEquals("+380441234567", tags["phone"])
    }

    @Test
    fun keepsFirstOccurrenceAndSkipsMalformedEntries() {
        val tags = PoiTagMapper.parseTags("name=Перша\rname=Друга\rbroken\r=noname\rname:uk=Аптека")

        assertEquals("Перша", tags["name"])
        assertEquals("Аптека", tags["name:uk"])
        assertEquals(2, tags.size)
    }

    @Test
    fun prefersUkrainianNameAndFallsBackToOtherNames() {
        assertEquals(
            "Аптека «Дніпро»",
            PoiTagMapper.displayName(PoiTagMapper.parseTags("name=Аптека Днепр\rname:uk=Аптека «Дніпро»")),
        )
        assertEquals("Лікарня", PoiTagMapper.displayName(PoiTagMapper.parseTags("name=Лікарня\rname:uk=  ")))
        assertEquals("Центр", PoiTagMapper.displayName(PoiTagMapper.parseTags("official_name=Центр")))
        assertEquals("Бренд", PoiTagMapper.displayName(PoiTagMapper.parseTags("brand=Бренд")))
        assertEquals("Оператор", PoiTagMapper.displayName(PoiTagMapper.parseTags("operator=Оператор")))
        assertEquals("", PoiTagMapper.displayName(PoiTagMapper.parseTags("amenity=pharmacy")))
    }

    @Test
    fun classifiesRequiredCategoriesFromTags() {
        val cases =
            mapOf(
                "amenity=hospital" to PoiCategory.HOSPITAL,
                "amenity=clinic" to PoiCategory.HOSPITAL,
                "healthcare=clinic" to PoiCategory.HOSPITAL,
                "healthcare=doctor;clinic" to PoiCategory.HOSPITAL,
                "amenity=pharmacy" to PoiCategory.PHARMACY,
                "healthcare=pharmacy" to PoiCategory.PHARMACY,
                "amenity=drinking_water" to PoiCategory.DRINKING_WATER,
                "man_made=water_tap" to PoiCategory.DRINKING_WATER,
                "amenity=water_point" to PoiCategory.DRINKING_WATER,
                "amenity=fuel" to PoiCategory.FUEL,
                "amenity=police" to PoiCategory.POLICE,
                "amenity=fire_station" to PoiCategory.DSNS,
            )
        cases.forEach { (raw, expected) ->
            assertEquals("Tags: $raw", expected, PoiTagMapper.categoryFromTags(PoiTagMapper.parseTags(raw)))
        }
        assertNull(PoiTagMapper.categoryFromTags(PoiTagMapper.parseTags("amenity=bench")))
        assertNull(PoiTagMapper.categoryFromTags(emptyMap()))
    }

    @Test
    fun buildsAddressPhoneAndOpeningHours() {
        val tags =
            PoiTagMapper.parseTags(
                "addr:city=Київ\raddr:housenumber=10\raddr:street=вул. Шевченка\r" +
                    "contact:phone=+380671112233\ropening_hours=Mo-Fr 09:00-18:00",
            )

        assertEquals("вул. Шевченка, 10, Київ", PoiTagMapper.address(tags))
        assertEquals("+380671112233", PoiTagMapper.phone(tags))
        assertEquals("Mo-Fr 09:00-18:00", PoiTagMapper.openingHours(tags))

        val fullAddress = PoiTagMapper.parseTags("addr:full=Київ, Хрещатик, 1")
        assertEquals("Київ, Хрещатик, 1", PoiTagMapper.address(fullAddress))

        val cityOnly = PoiTagMapper.parseTags("addr:city=Львів")
        assertEquals("Львів", PoiTagMapper.address(cityOnly))

        assertNull(PoiTagMapper.address(emptyMap()))
        assertNull(PoiTagMapper.phone(emptyMap()))
        assertNull(PoiTagMapper.openingHours(emptyMap()))
    }

    @Test
    fun buildsEntityAndRejectsUnsupportedRows() {
        val tags =
            PoiTagMapper.parseTags(
                "amenity=fire_station\raddr:street=вул. Січових Стрільців\rname:uk=ДСНС частина №1",
            )

        val entity =
            PoiTagMapper.toEntity(
                id = "mapsforge-poi-ukraine/42",
                sourceId = "mapsforge-poi-ukraine",
                location = GeoPoint(latitude = 50.45, longitude = 30.52),
                tags = tags,
            )

        requireNotNull(entity)
        assertEquals("mapsforge-poi-ukraine/42", entity.id)
        assertEquals(PoiCategory.DSNS, entity.category)
        assertEquals("ДСНС частина №1", entity.name)
        assertEquals("вул. Січових Стрільців", entity.address)
        assertEquals("mapsforge-poi-ukraine", entity.sourceId)

        assertNull(
            PoiTagMapper.toEntity(
                id = "unsupported/1",
                sourceId = "mapsforge-poi-ukraine",
                location = GeoPoint(latitude = 50.45, longitude = 30.52),
                tags = PoiTagMapper.parseTags("amenity=bench"),
            ),
        )
        val fallback =
            PoiTagMapper.toEntity(
                id = "fallback/1",
                sourceId = "mapsforge-poi-ukraine",
                location = GeoPoint(latitude = 50.45, longitude = 30.52),
                tags = PoiTagMapper.parseTags("name=Поліклініка"),
                fallbackCategory = PoiCategory.HOSPITAL,
            )
        requireNotNull(fallback)
        assertEquals(PoiCategory.HOSPITAL, fallback.category)
    }
}
