package ua.stozhar.feature.map

import ua.stozhar.core.model.ShelterSource
import ua.stozhar.core.model.ShelterSourceFormat
import ua.stozhar.core.model.ShelterSourcePriority

/**
 * Curated allowlist of shelter data sources approved at owner checkpoint CP-3
 * (Variant A, documented in `docs/SHELTERS.md`).
 *
 * Explicitly excluded:
 * - OpenStreetMap `amenity=shelter` / `shelter_type` shelter tags (mostly bus/picnic stops).
 * - DSNS registry API (no published license or written permission; API unavailable).
 * - `nezlamnist.gov.ua` website and Telegram/Viber chatbot scraping.
 */
object ShelterSourceRegistry {
    const val ID_KYIV_SHELTERS = "kyiv-shelters"
    const val ID_KYIV_INVINCIBILITY = "kyiv-invincibility"
    const val ID_LVIV_PROTECTIVE = "lviv-protective"
    const val ID_LVIV_SIMPLE = "lviv-simple"
    const val ID_LVIV_DUAL_USE = "lviv-dual-use"
    const val ID_CHERNIVTSI_INVINCIBILITY = "chernivtsi-invincibility"
    const val ID_ZAKARPATTIA_SHELTERS = "zakarpattia-shelters"
    const val ID_MININFRA_BARRIER_FREE = "mininfra-barrier-free"

    private const val LICENSE_CC_BY_4 = "CC BY 4.0"
    private const val LICENSE_CC_BY = "CC BY"

    /** All CP-3 approved open-data shelter sources in authority priority order. */
    val approvedSources: List<ShelterSource> =
        listOf(
            ShelterSource(
                id = ID_KYIV_SHELTERS,
                name = "Kyiv protective structures",
                publisher = "Kyiv City State Administration / Department of Municipal Security",
                license = LICENSE_CC_BY_4,
                pageUrl = "https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8",
                downloadUrl =
                    "https://gis.kyivcity.gov.ua/server/rest/services/KYIV_API/stiykist/MapServer/0/" +
                        "query?where=1%3D1&outFields=*&f=geojson",
                format = ShelterSourceFormat.ARCGIS_JSON,
                priority = ShelterSourcePriority.MUNICIPAL,
                defaultDatasetDate = "2026-12-23",
                requiresBrowserUserAgent = true,
            ),
            ShelterSource(
                id = ID_KYIV_INVINCIBILITY,
                name = "Kyiv Points of Invincibility",
                publisher = "Kyiv City State Administration / Department of Municipal Security",
                license = LICENSE_CC_BY_4,
                pageUrl = "https://data.gov.ua/dataset/b1e080c9-f5e8-413e-b6fc-7a755ed367c0",
                downloadUrl =
                    "https://gis.kyivcity.gov.ua/server/rest/services/KYIV_API/stiykist/MapServer/2/" +
                        "query?where=1%3D1&outFields=*&f=geojson",
                format = ShelterSourceFormat.ARCGIS_JSON,
                priority = ShelterSourcePriority.MUNICIPAL,
                defaultDatasetDate = "2026-12-18",
                requiresBrowserUserAgent = true,
            ),
            ShelterSource(
                id = ID_LVIV_PROTECTIVE,
                name = "Lviv protective structures",
                publisher = "Lviv City Council",
                license = LICENSE_CC_BY,
                pageUrl = "https://opendata.city-adm.lviv.ua/dataset/zahysni-sporudy-lvivska-mth",
                downloadUrl =
                    "https://opendata.city-adm.lviv.ua/dataset/fd53f07e-f24c-46b8-a144-af4dc2517242/" +
                        "resource/d0b78f95-4059-46f7-8e46-0ccfa0b9f477/download/shelters.csv",
                format = ShelterSourceFormat.LVIV_PROTECTIVE_CSV,
                priority = ShelterSourcePriority.MUNICIPAL,
                defaultDatasetDate = "2026-12-02",
                requiresBrowserUserAgent = true,
            ),
            ShelterSource(
                id = ID_LVIV_SIMPLE,
                name = "Lviv simplest shelters",
                publisher = "Lviv City Council",
                license = LICENSE_CC_BY,
                pageUrl = "https://opendata.city-adm.lviv.ua/dataset/ukryttia_lviv_ns",
                downloadUrl =
                    "https://opendata.city-adm.lviv.ua/dataset/f2aac59a-b533-45ba-a8b9-7e4c6dd4c8e8/" +
                        "resource/ad333fef-61cd-4415-bb5b-486bc27c6bc3/download/simpleshelter.csv",
                format = ShelterSourceFormat.LVIV_SIMPLE_CSV,
                priority = ShelterSourcePriority.MUNICIPAL,
                defaultDatasetDate = "2026-12-21",
                requiresBrowserUserAgent = true,
            ),
            ShelterSource(
                id = ID_LVIV_DUAL_USE,
                name = "Lviv dual-use structures",
                publisher = "Lviv City Council",
                license = LICENSE_CC_BY,
                pageUrl = "https://opendata.city-adm.lviv.ua/dataset/sporudy-podviynoho-pryznachennia-lvivska-mtg",
                downloadUrl =
                    "https://opendata.city-adm.lviv.ua/dataset/513062e9-7962-4bc6-b973-970092eb9521/" +
                        "resource/ea0a9269-c05d-40bd-81f5-0cafb3e3f476/download/shelters.csv",
                format = ShelterSourceFormat.LVIV_DUAL_USE_CSV,
                priority = ShelterSourcePriority.MUNICIPAL,
                defaultDatasetDate = "2026-10-30",
                requiresBrowserUserAgent = true,
            ),
            ShelterSource(
                id = ID_CHERNIVTSI_INVINCIBILITY,
                name = "Chernivtsi Points of Invincibility",
                publisher = "Chernivtsi Regional State Administration",
                license = LICENSE_CC_BY_4,
                pageUrl = "https://data.gov.ua/dataset/538d77ae-f0ed-461e-8f35-ed910ea8094a",
                downloadUrl =
                    "https://data.gov.ua/dataset/ff20d3d8-d384-4230-bbd2-a6623711cb7b/" +
                        "resource/c7b1bad9-3b4e-4f8b-a2f4-4757ebf2e6de/download/pointinvincibility.json",
                format = ShelterSourceFormat.CHERNIVTSI_JSON,
                priority = ShelterSourcePriority.MUNICIPAL,
                defaultDatasetDate = "2026-08-26",
            ),
            ShelterSource(
                id = ID_ZAKARPATTIA_SHELTERS,
                name = "Zakarpattia shelters",
                publisher = "Department of Civil Protection and Defence Work of Zakarpattia RSA",
                license = LICENSE_CC_BY_4,
                pageUrl = "https://data.carpathia.gov.ua/dataset/a5d41e84-071a-4841-b23d-c69da873e6cc",
                downloadUrl =
                    "https://testdata.carpathia.gov.ua/dataset/f9a3dd3a-0204-490d-b6e0-013ddecfcc4c/" +
                        "resource/07b0c2e9-6456-4096-ba67-09e230f68fe1/download/transcarpathianbombshelters.geojson",
                format = ShelterSourceFormat.ZAKARPATTIA_GEOJSON,
                priority = ShelterSourcePriority.MUNICIPAL,
                defaultDatasetDate = "2024-06-20",
                isStale = true,
            ),
            ShelterSource(
                id = ID_MININFRA_BARRIER_FREE,
                name = "Ministry barrier-free monitoring (2025)",
                publisher = "Ministry for Communities, Territories and Infrastructure Development of Ukraine",
                license = LICENSE_CC_BY_4,
                pageUrl = "https://data.gov.ua/dataset/38997a1f-2e86-4bd7-9054-cd9cd206d825",
                downloadUrl =
                    "https://data.gov.ua/dataset/546b7215-44f3-42eb-bf16-f74c9883a0b8/" +
                        "resource/c052e365-a0a0-4120-a16c-6eebe2107ab1/download/bombshelters.geojson",
                format = ShelterSourceFormat.MINISTRY_GEOJSON,
                priority = ShelterSourcePriority.MINISTRY_MONITORING,
                defaultDatasetDate = "2025-12-24",
                isMonitoringSnapshot = true,
                // Live Content-Length is 27,188,175 B (~27.2 MB); disabled by default until
                // streaming import is implemented so refreshFromAllowlist() cannot OOM devices.
                isEnabledByDefault = false,
            ),
        )

    private val byId: Map<String, ShelterSource> = approvedSources.associateBy { it.id }

    /** Returns the approved source for [sourceId], or `null` if not allowlisted. */
    fun findById(sourceId: String): ShelterSource? = byId[sourceId]

    /** Returns true only when [sourceId] belongs to the CP-3 approved allowlist. */
    fun isApproved(sourceId: String): Boolean = sourceId in byId

    /** Returns the authority priority for a source id, treating unknown ids as lowest priority. */
    fun priorityOf(sourceId: String): ShelterSourcePriority =
        byId[sourceId]?.priority ?: ShelterSourcePriority.MINISTRY_MONITORING

    /** Expected snapshot file extension for a source format. */
    fun fileExtensionFor(format: ShelterSourceFormat): String =
        when (format) {
            ShelterSourceFormat.LVIV_PROTECTIVE_CSV,
            ShelterSourceFormat.LVIV_SIMPLE_CSV,
            ShelterSourceFormat.LVIV_DUAL_USE_CSV,
            -> "csv"

            ShelterSourceFormat.ZAKARPATTIA_GEOJSON,
            ShelterSourceFormat.MINISTRY_GEOJSON,
            -> "geojson"

            ShelterSourceFormat.ARCGIS_JSON,
            ShelterSourceFormat.CHERNIVTSI_JSON,
            -> "json"
        }
}
