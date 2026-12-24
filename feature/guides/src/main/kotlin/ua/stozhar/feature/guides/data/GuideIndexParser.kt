package ua.stozhar.feature.guides.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ua.stozhar.core.database.entity.GuideEntity
import ua.stozhar.core.model.GuideDomain

@Serializable
data class GuideIndexDocument(
    val schema: Int,
    val guides: List<GuideIndexEntry>,
)

@Serializable
data class GuideIndexEntry(
    val file: String,
    val id: String,
    val title: String,
    val domain: String,
    val critical: Boolean,
    @SerialName("source_url") val sourceUrl: String,
    @SerialName("source_date") val sourceDate: String,
    @SerialName("retrieved_at") val retrievedAt: String,
    @SerialName("source_sha256") val sourceSha256: String,
    val status: String,
)

/**
 * Parses the generated `assets/guides/index.json` manifest and strips YAML
 * frontmatter from a guide Markdown file without modifying the body text.
 */
object GuideIndexParser {
    private const val FRONTMATTER_OPEN = "---\n"
    private const val FRONTMATTER_CLOSE = "\n---\n"
    private const val FRONTMATTER_TRAILING_CLOSE = "\n---"
    private val json = Json { ignoreUnknownKeys = true }

    fun parseIndex(rawJson: String): List<GuideIndexEntry> = json.decodeFromString<GuideIndexDocument>(rawJson).guides

    /**
     * Returns the verbatim body after the leading YAML frontmatter block
     * (`---` ... `---`). Only line-ending normalization for header detection
     * is performed; the body characters are kept untouched.
     */
    fun stripFrontmatter(rawMarkdown: String): String {
        val withoutBom = rawMarkdown.removePrefix("\uFEFF")
        val normalized = withoutBom.replace("\r\n", "\n").replace("\r", "\n")
        return if (!normalized.startsWith(FRONTMATTER_OPEN)) {
            normalized.trim()
        } else {
            val startOffset = FRONTMATTER_OPEN.length
            val closingIndex = normalized.indexOf(FRONTMATTER_CLOSE, startIndex = startOffset)
            if (closingIndex != -1) {
                normalized.substring(closingIndex + FRONTMATTER_CLOSE.length).trim()
            } else {
                val trailingClose = normalized.indexOf(FRONTMATTER_TRAILING_CLOSE, startIndex = startOffset)
                if (trailingClose == -1) {
                    normalized.trim()
                } else {
                    normalized.substring(trailingClose + FRONTMATTER_TRAILING_CLOSE.length).trim()
                }
            }
        }
    }

    fun toEntity(
        entry: GuideIndexEntry,
        rawMarkdown: String,
    ): GuideEntity {
        val domain = GuideDomain.fromKey(entry.domain) ?: GuideDomain.GENERAL
        return GuideEntity(
            id = entry.id,
            title = entry.title,
            domain = domain,
            critical = entry.critical,
            sourceUrl = entry.sourceUrl,
            sourceDate = entry.sourceDate,
            retrievedAt = entry.retrievedAt,
            sourceSha256 = entry.sourceSha256,
            status = entry.status,
            bodyMarkdown = stripFrontmatter(rawMarkdown),
            assetFile = entry.file,
        )
    }
}
