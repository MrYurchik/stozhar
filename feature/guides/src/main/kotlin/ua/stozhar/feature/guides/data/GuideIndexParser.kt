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
    private val json = Json { ignoreUnknownKeys = true }

    fun parseIndex(rawJson: String): List<GuideIndexEntry> =
        json.decodeFromString<GuideIndexDocument>(rawJson).guides

    /**
     * Returns the verbatim body after the leading YAML frontmatter block
     * (`---` ... `---`). Only line-ending normalization for header detection
     * is performed; the body characters are kept untouched.
     */
    fun stripFrontmatter(rawMarkdown: String): String {
        val withoutBom = rawMarkdown.removePrefix("\uFEFF")
        val normalized = withoutBom.replace("\r\n", "\n").replace("\r", "\n")
        if (!normalized.startsWith("---\n")) return normalized.trim()
        val closingIndex = normalized.indexOf("\n---\n", startIndex = 4)
        if (closingIndex == -1) {
            val trailingClose = normalized.indexOf("\n---", startIndex = 4)
            return if (trailingClose == -1) normalized.trim() else normalized.substring(trailingClose + 4).trim()
        }
        return normalized.substring(closingIndex + 5).trim()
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
