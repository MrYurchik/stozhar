package ua.stozhar.app.report

/**
 * Removes location-shaped values from diagnostic text before it is stored or
 * exported. It is a defense-in-depth layer on top of the report allow-list.
 */
object SensitiveDataFilter {
    private const val REDACTED_COORDINATES = "<redacted-coordinates>"
    private const val REDACTED_VALUE = "<redacted>"

    private val geoUriPattern =
        Regex(
            """(?i)geo:\s*-?\d+(?:\.\d+)?\s*,\s*-?\d+(?:\.\d+)?""",
        )
    private val labeledCoordinatePattern =
        Regex(
            """(?i)\b(lat|latitude|lon|lng|longitude)\s*[:=]\s*-?\d+(?:\.\d+)?""",
        )
    private val decimalPairPattern =
        Regex(
            """-?\d{1,2}\.\d{3,}\s*[,;]\s*-?\d{1,3}\.\d{3,}""",
        )

    /**
     * Collapses control characters into spaces and replaces location-shaped
     * values with fixed placeholders.
     */
    fun redact(text: String): String {
        var result =
            text
                .replace('\r', ' ')
                .replace('\n', ' ')
                .replace('\t', ' ')
                .trim()
        result = geoUriPattern.replace(result, REDACTED_COORDINATES)
        result =
            labeledCoordinatePattern.replace(result) { match ->
                "${match.groupValues[1]}=$REDACTED_VALUE"
            }
        result = decimalPairPattern.replace(result, REDACTED_COORDINATES)
        return result
    }
}
