package ua.stozhar.feature.map

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import ua.stozhar.core.model.GeoPoint
import java.io.IOException
import java.io.StringReader
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.parsers.ParserConfigurationException

/** Outcome of parsing a GPX document into [MapBookmark] entries. */
sealed interface GpxImportResult {
    data class Success(
        val bookmarks: List<MapBookmark>,
        val skippedCount: Int,
    ) : GpxImportResult

    data class Error(
        val message: String,
    ) : GpxImportResult
}

/**
 * Pure Kotlin GPX 1.1 encoder/decoder for [MapBookmark] waypoints (APP-308).
 *
 * Round-trips every bookmark field verbatim:
 * - `lat`, `lon` -> exact IEEE 754 `Double.toString()`
 * - `<name>` -> [MapBookmark.name]
 * - `<desc>` -> [MapBookmark.note] (omitted when `null` so `null` vs `""` round-trips)
 * - `<ele>` -> [MapBookmark.elevationMeters]
 * - `<type>` -> [BookmarkCategory.key]
 * - `<sym>` -> [MapBookmark.symbol]
 * - `<time>` -> [MapBookmark.createdAtEpochMs] (ISO-8601 UTC with millisecond precision)
 * - `<extensions>` (`stozhar:id`, `stozhar:color`, `stozhar:updatedAt`) -> stable id, colorHex, updatedAtEpochMs
 */
object GpxBookmarkCodec {
    private const val TAG_GPX = "gpx"
    private const val TAG_WPT = "wpt"
    private const val TAG_NAME = "name"
    private const val TAG_DESC = "desc"
    private const val TAG_CMT = "cmt"
    private const val TAG_ELE = "ele"
    private const val TAG_TIME = "time"
    private const val TAG_TYPE = "type"
    private const val TAG_SYM = "sym"
    private const val TAG_EXTENSIONS = "extensions"
    private const val TAG_EXT_ID = "id"
    private const val TAG_EXT_COLOR = "color"
    private const val TAG_EXT_UPDATED_AT = "updatedAt"
    private const val ATTR_LAT = "lat"
    private const val ATTR_LON = "lon"

    /** Serializes [bookmarks] as a UTF-8 GPX 1.1 XML document. */
    fun export(
        bookmarks: List<MapBookmark>,
        exportedAtEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val builder = StringBuilder()
        builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        builder.append("<gpx version=\"1.1\" ")
        builder.append("creator=\"${escapeXml(BookmarkDefaults.GPX_CREATOR)}\" ")
        builder.append("xmlns=\"${BookmarkDefaults.GPX_NAMESPACE}\" ")
        builder.append("xmlns:stozhar=\"${BookmarkDefaults.STOZHAR_GPX_NAMESPACE}\">\n")
        builder.append("  <metadata>\n")
        builder.append("    <name>Stozhar Bookmarks</name>\n")
        builder.append("    <time>${Instant.ofEpochMilli(exportedAtEpochMs)}</time>\n")
        builder.append("  </metadata>\n")

        bookmarks.forEach { bookmark ->
            appendWaypoint(builder, bookmark)
        }

        builder.append("</gpx>\n")
        return builder.toString()
    }

    /** Parses a GPX XML document into [MapBookmark] entries, skipping malformed waypoints. */
    fun import(
        xml: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        idGenerator: () -> String = { UUID.randomUUID().toString() },
    ): GpxImportResult {
        val parseError = validateAndParseRoot(xml)
        return when (parseError) {
            is RootParseResult.Failure -> GpxImportResult.Error(parseError.message)
            is RootParseResult.Success -> parseWaypoints(parseError.root, nowEpochMs, idGenerator)
        }
    }

    private sealed interface RootParseResult {
        data class Success(
            val root: Element,
        ) : RootParseResult

        data class Failure(
            val message: String,
        ) : RootParseResult
    }

    private fun validateAndParseRoot(xml: String): RootParseResult {
        if (xml.isBlank()) return RootParseResult.Failure("Empty GPX document")
        return try {
            val document = createSafeDocumentBuilderFactory().newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val root = document.documentElement
            val rootName = root?.let { it.localName ?: it.tagName }
            when {
                root == null -> {
                    RootParseResult.Failure("Missing GPX root element")
                }

                !rootName.equals(TAG_GPX, ignoreCase = true) -> {
                    RootParseResult.Failure("Unexpected root element: $rootName")
                }

                else -> {
                    RootParseResult.Success(root)
                }
            }
        } catch (error: ParserConfigurationException) {
            RootParseResult.Failure(error.message ?: error.javaClass.simpleName)
        } catch (error: SAXException) {
            RootParseResult.Failure(error.message ?: error.javaClass.simpleName)
        } catch (error: IOException) {
            RootParseResult.Failure(error.message ?: error.javaClass.simpleName)
        }
    }

    private fun parseWaypoints(
        root: Element,
        nowEpochMs: Long,
        idGenerator: () -> String,
    ): GpxImportResult.Success {
        val bookmarks = mutableListOf<MapBookmark>()
        var skippedCount = 0
        val childNodes = root.childNodes
        for (index in 0 until childNodes.length) {
            val element = childNodes.item(index) as? Element
            val tagName = element?.localName ?: element?.tagName
            if (element != null && tagName.equals(TAG_WPT, ignoreCase = true)) {
                val parsed = parseWaypoint(element, nowEpochMs, idGenerator)
                if (parsed != null) {
                    bookmarks.add(parsed)
                } else {
                    skippedCount += 1
                }
            }
        }
        return GpxImportResult.Success(bookmarks = bookmarks, skippedCount = skippedCount)
    }

    private fun appendWaypoint(
        builder: StringBuilder,
        bookmark: MapBookmark,
    ) {
        builder.append("  <wpt lat=\"${bookmark.point.latitude}\" lon=\"${bookmark.point.longitude}\">\n")
        bookmark.elevationMeters?.let { elevation ->
            builder.append("    <ele>$elevation</ele>\n")
        }
        builder.append("    <time>${Instant.ofEpochMilli(bookmark.createdAtEpochMs)}</time>\n")
        builder.append("    <name>${escapeXml(bookmark.name)}</name>\n")
        bookmark.note?.let { note ->
            builder.append("    <desc>${escapeXml(note)}</desc>\n")
        }
        bookmark.symbol?.let { symbol ->
            builder.append("    <sym>${escapeXml(symbol)}</sym>\n")
        }
        builder.append("    <type>${escapeXml(bookmark.category.key)}</type>\n")
        builder.append("    <extensions>\n")
        builder.append("      <stozhar:id>${escapeXml(bookmark.id)}</stozhar:id>\n")
        bookmark.colorHex?.let { colorHex ->
            builder.append("      <stozhar:color>${escapeXml(colorHex)}</stozhar:color>\n")
        }
        val updatedAtIso = Instant.ofEpochMilli(bookmark.updatedAtEpochMs)
        builder.append("      <stozhar:updatedAt>$updatedAtIso</stozhar:updatedAt>\n")
        builder.append("    </extensions>\n")
        builder.append("  </wpt>\n")
    }

    private fun parseLatLon(element: Element): GeoPoint? {
        val lat = element.getAttribute(ATTR_LAT).trim().toDoubleOrNull()
        val lon = element.getAttribute(ATTR_LON).trim().toDoubleOrNull()
        return if (lat != null && lon != null) GeoPoint.ofOrNull(lat, lon) else null
    }

    private fun parseWaypoint(
        element: Element,
        nowEpochMs: Long,
        idGenerator: () -> String,
    ): MapBookmark? {
        val point = parseLatLon(element) ?: return null

        val rawName = directChildText(element, TAG_NAME)
        val name = if (rawName.isNullOrBlank()) BookmarkDefaults.DEFAULT_BOOKMARK_NAME else rawName
        val note = directChildText(element, TAG_DESC) ?: directChildText(element, TAG_CMT)
        val elevationMeters = directChildText(element, TAG_ELE)?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() }
        val createdAtEpochMs = parseInstantOrNull(directChildText(element, TAG_TIME)) ?: nowEpochMs
        val category = BookmarkCategory.fromKey(directChildText(element, TAG_TYPE))
        val symbol = directChildText(element, TAG_SYM)

        val extensions = directChildElement(element, TAG_EXTENSIONS)
        val extId =
            extensions
                ?.let { directChildText(it, TAG_EXT_ID, BookmarkDefaults.STOZHAR_GPX_NAMESPACE) }
                ?.takeIf { it.isNotBlank() }
        val extColor =
            extensions
                ?.let { directChildText(it, TAG_EXT_COLOR, BookmarkDefaults.STOZHAR_GPX_NAMESPACE) }
                ?.takeIf { it.isNotBlank() }
        val extUpdatedAt =
            extensions
                ?.let {
                    parseInstantOrNull(
                        directChildText(it, TAG_EXT_UPDATED_AT, BookmarkDefaults.STOZHAR_GPX_NAMESPACE),
                    )
                }

        return MapBookmark(
            id = extId ?: idGenerator(),
            name = name,
            point = point,
            note = note,
            elevationMeters = elevationMeters,
            category = category,
            symbol = symbol,
            colorHex = extColor,
            createdAtEpochMs = createdAtEpochMs,
            updatedAtEpochMs = extUpdatedAt ?: createdAtEpochMs,
        )
    }

    internal fun escapeXml(value: String): String =
        buildString(value.length) {
            value.forEach { ch ->
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    '\r' -> append("&#13;")
                    else -> append(ch)
                }
            }
        }
}

private fun directChildElement(
    parent: Element,
    localName: String,
    namespaceUri: String? = null,
): Element? {
    val children = parent.childNodes
    for (i in 0 until children.length) {
        val node = children.item(i)
        if (node.nodeType != Node.ELEMENT_NODE) continue
        val element = node as Element
        val matches =
            if (namespaceUri != null) {
                element.namespaceURI == namespaceUri && element.localName == localName
            } else {
                val name = element.localName ?: element.tagName
                val unqualified = name.substringAfter(':')
                name.equals(localName, ignoreCase = true) || unqualified.equals(localName, ignoreCase = true)
            }
        if (matches) {
            return element
        }
    }
    return null
}

private fun directChildText(
    parent: Element,
    localName: String,
    namespaceUri: String? = null,
): String? = directChildElement(parent, localName, namespaceUri)?.textContent

private fun parseInstantOrNull(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    return try {
        Instant.parse(raw.trim()).toEpochMilli()
    } catch (_: DateTimeParseException) {
        null
    }
}

private fun createSafeDocumentBuilderFactory(): DocumentBuilderFactory =
    DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isExpandEntityReferences = false
        trySetFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        trySetFeature("http://xml.org/sax/features/external-general-entities", false)
        trySetFeature("http://xml.org/sax/features/external-parameter-entities", false)
        trySetFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        try {
            isXIncludeAware = false
        } catch (_: UnsupportedOperationException) {
            // Android XML parsers may not implement XInclude configuration.
        }
    }

private fun DocumentBuilderFactory.trySetFeature(
    name: String,
    value: Boolean,
) {
    try {
        setFeature(name, value)
    } catch (_: ParserConfigurationException) {
        // Ignore unsupported parser feature flags on Android ART.
    }
}
