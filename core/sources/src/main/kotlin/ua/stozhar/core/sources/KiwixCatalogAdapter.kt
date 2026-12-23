package ua.stozhar.core.sources

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import ua.stozhar.core.model.PackVersion
import java.io.IOException
import java.io.StringReader
import java.time.Instant
import javax.xml.parsers.DocumentBuilder
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.parsers.ParserConfigurationException

/**
 * Adapter for the Kiwix OPDS catalogue.
 *
 * The catalogue is an Atom feed; each `<entry>` carries the ZIM base `<name>`,
 * its `<flavour>`, the `<dc:issued>` date and an acquisition `<link>` with the
 * ZIM URL and `length`. The entry configured in the registry selects one ZIM
 * by base name and flavour; when the catalogue lists several snapshots for that
 * pair, the newest `<dc:issued>` wins.
 *
 * The version token is the ZIM file name (it embeds the snapshot date), the
 * size comes from the acquisition link and the publication date from
 * `<dc:issued>` (falling back to `<updated>`). When `checksumSidecar` is set,
 * the SHA-256 is read from the `.sha256` file next to the ZIM; a missing or
 * malformed sidecar leaves the checksum empty instead of failing the check,
 * because the checksum is optional integrity metadata.
 */
class KiwixCatalogAdapter(
    private val client: OkHttpClient,
    private val userAgent: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SourceAdapter<KiwixEntry> {
    override suspend fun check(
        entry: KiwixEntry,
        installed: PackVersion?,
    ): SourceVersion =
        withContext(ioDispatcher) {
            val catalogUrl =
                entry.dataSource.url
                    ?: throw SourceCheckException(entry.id, "Kiwix source '${entry.id}' has no catalogue URL")
            val feed = fetchText(catalogUrl, entry.id)
            val items = parseCatalog(feed, catalogUrl, entry.id)
            val latest =
                items
                    .filter { item ->
                        item.name == entry.catalogName &&
                            (entry.flavour == null || item.flavour == entry.flavour)
                    }.maxWithOrNull(CATALOG_ITEM_ORDER)
                    ?: throw SourceCheckException(
                        entry.id,
                        "Kiwix catalogue has no entry for name '${entry.catalogName}' " +
                            "flavour '${entry.flavour}'",
                    )
            val fileName = latest.url.substringAfterLast('/')
            if (fileName.isBlank()) {
                throw SourceCheckException(
                    entry.id,
                    "Kiwix catalogue entry for '${entry.catalogName}' has no file name",
                )
            }
            val sha256 = if (entry.checksumSidecar) fetchChecksum(latest.url, entry.id) else null
            SourceVersion(
                version =
                    PackVersion(
                        value = fileName,
                        publishedAt = latest.issued,
                        sizeBytes = latest.sizeBytes,
                        sha256 = sha256,
                    ),
                url = latest.url,
                fileName = fileName,
            )
        }

    private fun fetchText(
        url: String,
        sourceId: String,
    ): String {
        val httpUrl =
            url.toHttpUrlOrNull()
                ?: throw SourceCheckException(sourceId, "Invalid catalogue URL '$url'")
        val request =
            Request
                .Builder()
                .url(httpUrl)
                .header("User-Agent", userAgent)
                .header("Accept", ACCEPT_FEED)
                .get()
                .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw SourceCheckException(sourceId, "HTTP ${response.code} from $url")
            }
            response.body.string()
        }
    }

    private fun parseCatalog(
        xml: String,
        baseUrl: String,
        sourceId: String,
    ): List<CatalogItem> {
        val document = parseXml(xml, sourceId)
        val root = document.documentElement
        return root
            ?.childElements("entry")
            .orEmpty()
            .mapNotNull { toCatalogItem(it, baseUrl) }
    }

    private fun parseXml(
        xml: String,
        sourceId: String,
    ): Document {
        val factory =
            DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                isExpandEntityReferences = false
                XML_HARDENING.forEach { (feature, enabled) ->
                    runCatching { setFeature(feature, enabled) }.getOrElse {
                        // Best effort: Android's XML parser does not support every JAXP feature.
                    }
                }
                listOf(ACCESS_EXTERNAL_DTD, ACCESS_EXTERNAL_SCHEMA).forEach { attribute ->
                    runCatching { setAttribute(attribute, "") }.getOrElse {
                        // Best effort: external DTD/schema access is blocked only where supported.
                    }
                }
            }
        val builder =
            try {
                factory.newDocumentBuilder()
            } catch (e: ParserConfigurationException) {
                throw SourceCheckException(sourceId, "Cannot create an XML parser for the Kiwix catalogue", e)
            }
        return parseDocument(builder, xml, sourceId)
    }

    private fun parseDocument(
        builder: DocumentBuilder,
        xml: String,
        sourceId: String,
    ): Document =
        try {
            builder.parse(InputSource(StringReader(xml)))
        } catch (e: SAXException) {
            throw SourceCheckException(sourceId, "Kiwix catalogue is not valid XML", e)
        } catch (e: IOException) {
            throw SourceCheckException(sourceId, "Cannot read the Kiwix catalogue XML", e)
        }

    private fun toCatalogItem(
        element: Element,
        baseUrl: String,
    ): CatalogItem? {
        val name = element.childText("name")
        val acquisition = element.childElements("link").firstOrNull(::isAcquisitionLink)
        val href = acquisition?.getAttribute("href")?.takeIf { it.isNotBlank() }
        val absoluteUrl = if (href == null) null else resolveUrl(baseUrl, href)
        return if (name == null || absoluteUrl == null || acquisition == null) {
            null
        } else {
            CatalogItem(
                name = name,
                flavour = element.childText("flavour"),
                url = absoluteUrl,
                sizeBytes = acquisition.getAttribute("length").toLongOrNull()?.takeIf { it >= 0 },
                issued = parseIsoInstant(element.childText("issued") ?: element.childText("updated")),
            )
        }
    }

    private fun isAcquisitionLink(link: Element): Boolean {
        val rel = link.getAttribute("rel")
        val type = link.getAttribute("type")
        return link.getAttribute("href").isNotBlank() &&
            (rel.contains("acquisition") || type == ZIM_MEDIA_TYPE)
    }

    private fun resolveUrl(
        baseUrl: String,
        href: String,
    ): String? =
        baseUrl
            .toHttpUrlOrNull()
            ?.resolve(href)
            ?.takeIf { it.scheme == "http" || it.scheme == "https" }
            ?.toString()

    private fun fetchChecksum(
        zimUrl: String,
        sourceId: String,
    ): String? {
        val checksumUrl = "$zimUrl$CHECKSUM_SIDECAR_SUFFIX"
        return runCatching {
            val httpUrl =
                checksumUrl.toHttpUrlOrNull()
                    ?: throw SourceCheckException(sourceId, "Invalid checksum URL '$checksumUrl'")
            val request =
                Request
                    .Builder()
                    .url(httpUrl)
                    .header("User-Agent", userAgent)
                    .get()
                    .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    SHA256_PATTERN.find(response.body.string())?.value?.lowercase()
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun parseIsoInstant(raw: String?): Instant? =
        raw?.let { runCatching { Instant.parse(it.trim()) }.getOrNull() }

    private data class CatalogItem(
        val name: String,
        val flavour: String?,
        val url: String,
        val sizeBytes: Long?,
        val issued: Instant?,
    )

    private companion object {
        const val ACCEPT_FEED = "application/atom+xml;profile=opds-catalog, application/xml;q=0.9"
        const val ZIM_MEDIA_TYPE = "application/x-zim"
        const val CHECKSUM_SIDECAR_SUFFIX = ".sha256"
        const val ACCESS_EXTERNAL_DTD = "http://javax.xml.XMLConstants/property/accessExternalDTD"
        const val ACCESS_EXTERNAL_SCHEMA = "http://javax.xml.XMLConstants/property/accessExternalSchema"
        val SHA256_PATTERN = Regex("[0-9a-fA-F]{64}")
        val CATALOG_ITEM_ORDER: Comparator<CatalogItem> =
            compareBy<CatalogItem>({ it.issued ?: Instant.EPOCH }, { it.url })
        val XML_HARDENING: List<Pair<String, Boolean>> =
            listOf(
                "http://apache.org/xml/features/disallow-doctype-decl" to true,
                "http://xml.org/sax/features/external-general-entities" to false,
                "http://xml.org/sax/features/external-parameter-entities" to false,
                "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false,
            )
    }
}

private fun Element.childElements(localName: String): List<Element> {
    val result = mutableListOf<Element>()
    val children = childNodes
    for (index in 0 until children.length) {
        val node = children.item(index)
        if (node is Element && node.elementName() == localName) {
            result += node
        }
    }
    return result
}

private fun Element.elementName(): String = localName ?: nodeName.substringAfter(':')

private fun Element.childText(localName: String): String? =
    childElements(localName)
        .firstOrNull()
        ?.textContent
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
