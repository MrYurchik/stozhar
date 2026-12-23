package ua.stozhar.core.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.DataSource
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal
import java.io.File

class SourceRegistryTest {
    private fun bundledJson(): String {
        val candidates =
            listOf(
                File("src/main/assets/sources.json"),
                File("core/sources/src/main/assets/sources.json"),
            )
        val file =
            candidates.firstOrNull { it.isFile }
                ?: throw AssertionError(
                    "Bundled sources.json not found from ${File(".").absolutePath}",
                )
        return file.readText(Charsets.UTF_8)
    }

    private fun registryJson(vararg entries: String): String =
        """{"schemaVersion": 1, "sources": [${entries.joinToString(",")}]}"""

    private fun httpEntryJson(
        id: String = "map-ukraine",
        packId: String = "map-ukraine",
        packType: String = "MAP",
        signal: String = "HTTP_ETAG",
        extra: String = "",
    ): String =
        """
        {
          "id": "$id",
          "packId": "$packId",
          "packType": "$packType",
          "type": "HTTP_FILE",
          "updateSignal": "$signal",
          "url": "https://example.org/ukraine.map",
          "fileName": "ukraine.map",
          "expectedSizeBytes": 10,
          "license": "ODbL 1.0",
          "attribution": "OpenStreetMap contributors"
          $extra
        }
        """.trimIndent()

    private fun kiwixEntryJson(
        id: String = "kiwix-top-mini",
        packId: String = "wikipedia-top-mini",
        catalogNameField: String = """"catalogName": "wikipedia_uk_top",""",
        extra: String = "",
    ): String =
        """
        {
          "id": "$id",
          "packId": "$packId",
          "packType": "WIKIPEDIA",
          "type": "KIWIX_CATALOG",
          "updateSignal": "CATALOG_DATE",
          "url": "https://library.kiwix.org/catalog/v2/entries?lang=ukr",
          $catalogNameField
          "flavour": "mini",
          "license": "CC BY-SA 4.0",
          "attribution": "Wikipedia contributors"
          $extra
        }
        """.trimIndent()

    @Test
    fun `bundled registry parses and matches the verified APP-201 sources`() {
        val registry = SourceRegistry.parse(bundledJson())

        assertEquals(SourceRegistry.SCHEMA_VERSION, 1)
        assertEquals("2026-12-23", registry.verifiedAt)
        assertEquals(28, registry.entries.size)
        assertEquals(
            28,
            registry.entries
                .map { it.id }
                .distinct()
                .size,
        )
        assertEquals(
            28,
            registry.entries
                .map { it.packId }
                .distinct()
                .size,
        )
        assertTrue(registry.entries.all { it.dataSource.license!!.isNotBlank() })
        assertTrue(registry.entries.all { it.dataSource.attribution!!.isNotBlank() })
    }

    @Test
    fun `bundled map and poi entries use the verified v5 paths with mirrors`() {
        val registry = SourceRegistry.parse(bundledJson())

        val map = registry.byId("mapsforge-map-ukraine") as HttpFileEntry
        assertEquals("https://download.mapsforge.org/maps/v5/europe/ukraine.map", map.dataSource.url)
        assertEquals(
            listOf(
                "https://ftp-stud.hs-esslingen.de/pub/Mirrors/download.mapsforge.org/maps/v5/europe/ukraine.map",
            ),
            map.mirrors,
        )
        assertEquals(873985569L, map.expectedSizeBytes)
        assertEquals("ukraine.map", map.fileName)
        assertEquals(UpdateSignal.HTTP_ETAG, map.dataSource.updateSignal)
        assertEquals(PackType.MAP, map.packType)

        val poi = registry.byPackId("poi-ukraine") as HttpFileEntry
        assertEquals("https://download.mapsforge.org/pois/v5/europe/ukraine.poi", poi.dataSource.url)
        assertEquals(269451264L, poi.expectedSizeBytes)
        assertTrue(poi.mirrors.single().contains("/pois/v5/europe/ukraine.poi"))
        assertTrue(poi.dataSource.url!!.contains("/pois/v5/"))

        val settlements = registry.byId("geonames-settlements-ukraine") as HttpFileEntry
        assertEquals("https://download.geonames.org/export/dump/UA.zip", settlements.dataSource.url)
        assertEquals(2397717L, settlements.expectedSizeBytes)
    }

    @Test
    fun `bundled brouter entries cover the fifteen Ukraine tiles with verified sizes`() {
        val registry = SourceRegistry.parse(bundledJson())

        val tiles = registry.byType(SourceType.HTTP_FILE).filter { it.packType == PackType.ROUTES }
        assertEquals(15, tiles.size)
        assertEquals(501961543L, tiles.sumOf { it.expectedSizeBytes!! })
        assertTrue(tiles.all { (it as HttpFileEntry).dataSource.updateSignal == UpdateSignal.HTTP_LAST_MODIFIED })
        assertTrue(tiles.all { it.dataSource.url!!.startsWith("https://brouter.de/brouter/segments4/") })
        assertNotNull(registry.byPackId("routes-e30-n50"))
    }

    @Test
    fun `bundled kiwix entries select wikipedia names and flavours`() {
        val registry = SourceRegistry.parse(bundledJson())

        val kiwix = registry.byType(SourceType.KIWIX_CATALOG).map { it as KiwixEntry }
        assertEquals(5, kiwix.size)
        assertTrue(
            kiwix.all {
                it.dataSource.url!!.startsWith("https://library.kiwix.org/catalog/v2/entries")
            },
        )
        assertTrue(kiwix.all { it.checksumSidecar })
        assertTrue(kiwix.all { it.dataSource.updateSignal == UpdateSignal.CATALOG_DATE })
        val topMini = registry.byPackId("wikipedia-uk-top-mini") as KiwixEntry
        assertEquals("wikipedia_uk_top", topMini.catalogName)
        assertEquals("mini", topMini.flavour)
        assertTrue(topMini.packType == PackType.WIKIPEDIA)
    }

    @Test
    fun `bundled hugging face entries pin revisions and derive resolve urls`() {
        val registry = SourceRegistry.parse(bundledJson())

        val models = registry.byType(SourceType.HUGGING_FACE).map { it as HuggingFaceEntry }
        assertEquals(3, models.size)
        assertTrue(models.all { it.revision.length == 40 })
        val qwen = registry.byPackId("ai-model-qwen3-1-7b-q8") as HuggingFaceEntry
        assertEquals("Qwen/Qwen3-1.7B-GGUF", qwen.repoId)
        assertEquals("90862c4b9d2787eaed51d12237eafdfe7c5f6077", qwen.revision)
        assertEquals("Qwen3-1.7B-Q8_0.gguf", qwen.fileName)
        assertEquals(1834426016L, qwen.expectedSizeBytes)
        assertEquals(
            "https://huggingface.co/Qwen/Qwen3-1.7B-GGUF/resolve/" +
                "90862c4b9d2787eaed51d12237eafdfe7c5f6077/Qwen3-1.7B-Q8_0.gguf",
            qwen.dataSource.url,
        )
        assertTrue(models.none { it.repoId.contains("gemma-3-4b") })
    }

    @Test
    fun `bundled overpass and bundled guides entries are valid`() {
        val registry = SourceRegistry.parse(bundledJson())

        val overpass = registry.byId("overpass-poi") as OverpassEntry
        assertEquals(
            listOf(
                "https://overpass.openstreetmap.fr/api/interpreter",
                "https://ovp.dresel.systems/api/interpreter",
            ),
            overpass.endpoints,
        )
        assertEquals(overpass.endpoints.first(), overpass.dataSource.url)
        assertTrue(overpass.probeQuery.contains("amenity"))
        assertEquals(UpdateSignal.QUERY_DATE, overpass.dataSource.updateSignal)

        val guides = registry.byId("bundled-guides") as BundledEntry
        assertNull(guides.dataSource.url)
        assertEquals(UpdateSignal.APP_VERSION, guides.dataSource.updateSignal)
        assertEquals(PackType.GUIDES, guides.packType)
    }

    @Test
    fun `lookup helpers filter entries by source type and pack type`() {
        val registry = SourceRegistry.parse(bundledJson())

        assertEquals(18, registry.byType(SourceType.HTTP_FILE).size)
        assertEquals(1, registry.byType(SourceType.OVERPASS).size)
        assertEquals(1, registry.byType(SourceType.BUNDLED).size)
        assertEquals(5, registry.byPackType(PackType.WIKIPEDIA).size)
        assertEquals(3, registry.byPackType(PackType.AI_MODEL).size)
        assertNull(registry.byId("missing"))
        assertNull(registry.byPackId("missing"))
    }

    @Test
    fun `loads from an input stream`() {
        val registry = SourceRegistry.load(bundledJson().byteInputStream())

        assertEquals(28, registry.entries.size)
    }

    @Test
    fun `rejects malformed json and unsupported schema versions`() {
        val malformed = assertThrows(SourceRegistryException::class.java) { SourceRegistry.parse("{") }
        assertTrue(malformed.message!!.contains("Malformed"))

        val schema =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse("""{"schemaVersion": 2, "sources": []}""")
            }
        assertTrue(schema.message!!.contains("Unsupported source registry schema 2"))

        val empty = assertThrows(SourceRegistryException::class.java) { SourceRegistry.parse(registryJson()) }
        assertTrue(empty.message!!.contains("no sources"))
    }

    @Test
    fun `rejects duplicate source and pack ids`() {
        val duplicateSource =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(
                    registryJson(
                        httpEntryJson(id = "dup", packId = "pack-a"),
                        httpEntryJson(id = "dup", packId = "pack-b"),
                    ),
                )
            }
        assertTrue(duplicateSource.message!!.contains("Duplicate source id values: dup"))

        val duplicatePack =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(
                    registryJson(
                        httpEntryJson(id = "source-a", packId = "dup"),
                        httpEntryJson(id = "source-b", packId = "dup"),
                    ),
                )
            }
        assertTrue(duplicatePack.message!!.contains("Duplicate pack id values: dup"))
    }

    @Test
    fun `rejects unknown enum values and unknown fields`() {
        val unknownType =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(
                    registryJson(httpEntryJson().replace("\"type\": \"HTTP_FILE\"", "\"type\": \"FTP\"")),
                )
            }
        assertTrue(unknownType.message!!.contains("unknown type 'FTP'"))

        val unknownPackType =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(registryJson(httpEntryJson(packType = "TILES")))
            }
        assertTrue(unknownPackType.message!!.contains("unknown packType 'TILES'"))

        val unknownSignal =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(
                    registryJson(
                        httpEntryJson().replace("\"updateSignal\": \"HTTP_ETAG\"", "\"updateSignal\": \"MAGIC\""),
                    ),
                )
            }
        assertTrue(unknownSignal.message!!.contains("unknown updateSignal 'MAGIC'"))

        val unknownField =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(registryJson(httpEntryJson(extra = ""","mirrorUrls": []""")))
            }
        assertTrue(unknownField.message!!.contains("Malformed"))
    }

    @Test
    fun `rejects an update signal that does not match the source type`() {
        val error =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(registryJson(httpEntryJson(signal = "CATALOG_DATE")))
            }
        assertTrue(error.message!!.contains("requires HTTP_ETAG or HTTP_LAST_MODIFIED"))
    }

    @Test
    fun `rejects missing and invalid fields per source type`() {
        val kiwixWithoutName =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(registryJson(kiwixEntryJson(catalogNameField = "")))
            }
        assertTrue(kiwixWithoutName.message!!.contains("catalogName"))

        val httpWithKiwixField =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(registryJson(httpEntryJson(extra = ""","catalogName": "wikipedia_uk_top"""")))
            }
        assertTrue(httpWithKiwixField.message!!.contains("fields of another source type"))

        val blankLicense =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(
                    registryJson(httpEntryJson().replace("\"license\": \"ODbL 1.0\"", "\"license\": \" \"")),
                )
            }
        assertTrue(blankLicense.message!!.contains("license"))

        val badUrl =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(
                    registryJson(
                        httpEntryJson().replace("https://example.org/ukraine.map", "ftp://example.org/ukraine.map"),
                    ),
                )
            }
        assertTrue(badUrl.message!!.contains("not an HTTP(S) URL"))

        val negativeSize =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(
                    registryJson(httpEntryJson().replace("\"expectedSizeBytes\": 10", "\"expectedSizeBytes\": -1")),
                )
            }
        assertTrue(negativeSize.message!!.contains("negative expectedSizeBytes"))
    }

    @Test
    fun `derives the hugging face resolve url and rejects a custom url`() {
        val validHf =
            """
            {
              "id": "hf-model",
              "packId": "ai-model",
              "packType": "AI_MODEL",
              "type": "HUGGING_FACE",
              "updateSignal": "REVISION_SHA256",
              "repoId": "Qwen/Qwen3-1.7B-GGUF",
              "revision": "main",
              "fileName": "Qwen3-1.7B-Q8_0.gguf",
              "license": "Apache-2.0",
              "attribution": "Qwen team"
            }
            """.trimIndent()
        val registry = SourceRegistry.parse(registryJson(validHf))
        val hf = registry.byId("hf-model") as HuggingFaceEntry
        assertEquals(
            "https://huggingface.co/Qwen/Qwen3-1.7B-GGUF/resolve/main/Qwen3-1.7B-Q8_0.gguf",
            hf.dataSource.url,
        )

        val customUrl =
            validHf.replace(
                "\"license\"",
                "\"url\": \"https://example.org/model.gguf\", \"license\"",
            )
        val wrongUrl =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(registryJson(customUrl))
            }
        assertTrue(wrongUrl.message!!.contains("derived Hugging Face resolve URL"))
    }

    @Test
    fun `rejects an overpass entry without endpoints`() {
        val overpassWithoutEndpoints =
            """
            {
              "id": "overpass",
              "packId": "poi-overpass",
              "packType": "POI",
              "type": "OVERPASS",
              "updateSignal": "QUERY_DATE",
              "probeQuery": "node(1);out;",
              "license": "ODbL 1.0",
              "attribution": "OSM"
            }
            """.trimIndent()
        val endpointsError =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(registryJson(overpassWithoutEndpoints))
            }
        assertTrue(endpointsError.message!!.contains("requires at least one endpoint"))
    }

    @Test
    fun `rejects a bundled entry with a url`() {
        val bundledWithUrl =
            """
            {
              "id": "guides",
              "packId": "guides",
              "packType": "GUIDES",
              "type": "BUNDLED",
              "updateSignal": "APP_VERSION",
              "url": "https://example.org/guides.zip",
              "license": "Per guide",
              "attribution": "MoH"
            }
            """.trimIndent()
        val bundledError =
            assertThrows(SourceRegistryException::class.java) {
                SourceRegistry.parse(registryJson(bundledWithUrl))
            }
        assertTrue(bundledError.message!!.contains("must not define a URL"))
    }

    @Test
    fun `keeps entry invariants when constructed directly`() {
        val httpSource =
            DataSource(
                id = "map",
                type = SourceType.HTTP_FILE,
                updateSignal = UpdateSignal.HTTP_ETAG,
                url = "https://example.org/ukraine.map",
            )
        assertThrows(IllegalArgumentException::class.java) {
            HttpFileEntry(
                id = "map",
                packId = "map",
                packType = PackType.MAP,
                dataSource = httpSource.copy(updateSignal = UpdateSignal.CATALOG_DATE),
                fileName = "ukraine.map",
            )
        }

        val overpassSource =
            DataSource(
                id = "overpass",
                type = SourceType.OVERPASS,
                updateSignal = UpdateSignal.QUERY_DATE,
                url = "https://overpass.example.org/api/interpreter",
            )
        assertThrows(IllegalArgumentException::class.java) {
            OverpassEntry(
                id = "overpass",
                packId = "poi-overpass",
                packType = PackType.POI,
                dataSource = overpassSource,
                endpoints = emptyList(),
                probeQuery = "node(1);out;",
            )
        }

        val kiwixSource =
            DataSource(
                id = "kiwix",
                type = SourceType.KIWIX_CATALOG,
                updateSignal = UpdateSignal.CATALOG_DATE,
                url = "https://library.kiwix.org/catalog/v2/entries?lang=ukr",
            )
        assertThrows(IllegalArgumentException::class.java) {
            KiwixEntry(
                id = "kiwix",
                packId = "wikipedia",
                packType = PackType.WIKIPEDIA,
                dataSource = kiwixSource,
                catalogName = " ",
            )
        }
    }
}
