package ua.stozhar.core.rag

/**
 * Result of checking a generated non-critical answer against retrieved context.
 */
enum class GroundingVerdict {
    /** Output cites valid sources and introduces no ungrounded quantities or doses. */
    VERIFIED,

    /** Output failed one or more grounding or safety invariants and must be blocked. */
    BLOCKED,
}

/**
 * Structured verification outcome from [GroundingVerifier.verify].
 */
data class GroundingCheckResult(
    val verdict: GroundingVerdict,
    val violations: List<String>,
) {
    val isVerified: Boolean
        get() = verdict == GroundingVerdict.VERIFIED
}

/**
 * Post-generation verifier enforcing that non-critical LLM outputs:
 * 1. Are non-blank and do not emit an explicit refusal sentinel.
 * 2. Contain at least one valid `[N]` citation within `1..citations.size`.
 * 3. Introduce zero numeric doses/quantities/units absent from the retrieved context.
 * 4. Do not introduce ungrounded dosing or emergency-procedure terms absent from context.
 */
object GroundingVerifier {
    private val CITATION_REGEX = Regex("\\[(\\d+)\\]")
    private val QUANTITY_WITH_UNIT_REGEX =
        Regex("\\b(\\d+(?:[.,]\\d+)?(?:\\s*[-–—]\\s*\\d+(?:[.,]\\d+)?)?)\\s*($UNIT_PATTERN)(?![\\p{L}\\p{N}])")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val TOKEN_REGEX = Regex("[\\p{L}\\p{N}']+")

    private val SENSITIVE_ACTION_STEMS =
        listOf(
            "прийм",
            "випий",
            "вкол",
            "таблет",
            "ампул",
            "капсул",
            "крапл",
            "крапел",
            "антибіотик",
            "ібупрофен",
            "парацетамол",
            "аспірин",
            "марганців",
            "хлор",
            "йод",
            "антидот",
            "джгут",
            "турнік",
            "инъект",
            "ін'єкт",
            "dosage",
            "tablet",
            "pill",
            "inject",
            "antibiotic",
        )

    /** Verifies [generatedText] against [citations]. */
    fun verify(
        generatedText: String,
        citations: List<SafeCitation>,
    ): GroundingCheckResult {
        val trimmed = generatedText.trim()
        return when {
            trimmed.isEmpty() -> {
                GroundingCheckResult(GroundingVerdict.BLOCKED, listOf("blank_output"))
            }

            trimmed.contains(SafeAiGuardrail.REFUSAL_SENTINEL, ignoreCase = true) -> {
                GroundingCheckResult(GroundingVerdict.BLOCKED, listOf("refusal_sentinel"))
            }

            citations.isEmpty() -> {
                GroundingCheckResult(GroundingVerdict.BLOCKED, listOf("no_citations_available"))
            }

            else -> {
                verifyAgainstCitations(trimmed, citations)
            }
        }
    }

    private fun verifyAgainstCitations(
        trimmed: String,
        citations: List<SafeCitation>,
    ): GroundingCheckResult {
        val violations = mutableListOf<String>()
        checkCitationMarkers(trimmed, citations.size, violations)
        val corpusNormalized =
            CriticalTopicPolicy.normalize(
                citations.joinToString(separator = "\n") { citation ->
                    "${citation.title}\n${citation.headingPath}\n${citation.snippet}"
                },
            )
        val outputNormalized = CriticalTopicPolicy.normalize(trimmed)

        checkQuantities(outputNormalized, corpusNormalized, violations)
        checkSensitiveActionTerms(outputNormalized, corpusNormalized, violations)

        val verdict = if (violations.isEmpty()) GroundingVerdict.VERIFIED else GroundingVerdict.BLOCKED
        return GroundingCheckResult(verdict = verdict, violations = violations)
    }

    private fun checkCitationMarkers(
        text: String,
        citationCount: Int,
        violations: MutableList<String>,
    ) {
        val indices = CITATION_REGEX.findAll(text).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        if (indices.isEmpty()) {
            violations.add("missing_citation_marker")
            return
        }
        for (index in indices) {
            if (index !in 1..citationCount) {
                violations.add("invalid_citation_index:$index")
            }
        }
    }

    private fun checkQuantities(
        outputNormalized: String,
        corpusNormalized: String,
        violations: MutableList<String>,
    ) {
        val compactCorpus = corpusNormalized.replace(WHITESPACE_REGEX, "")
        for (match in QUANTITY_WITH_UNIT_REGEX.findAll(outputNormalized)) {
            val raw = match.value.trim()
            val compact = raw.replace(WHITESPACE_REGEX, "")
            if (!corpusNormalized.contains(raw) && !compactCorpus.contains(compact)) {
                violations.add("ungrounded_quantity:$raw")
            }
        }
    }

    private fun checkSensitiveActionTerms(
        outputNormalized: String,
        corpusNormalized: String,
        violations: MutableList<String>,
    ) {
        val outputTokens = TOKEN_REGEX.findAll(outputNormalized).map { it.value }.toList()
        val corpusTokens = TOKEN_REGEX.findAll(corpusNormalized).map { it.value }.toList()
        for (stem in SENSITIVE_ACTION_STEMS) {
            val inOutput = outputTokens.any { it.startsWith(stem) }
            val inCorpus = corpusTokens.any { it.startsWith(stem) }
            if (inOutput && !inCorpus) {
                violations.add("ungrounded_action_term:$stem")
            }
        }
    }

    private const val UNIT_PATTERN =
        "мг|мл|мкг|г|кг|л|хв|хвилин[аи]?|год|годин[аи]?|сек|секунд[аи]?|см|мм|м|км|%" +
            "|°c|таблет[окиа]*|капсул[аи]?|крапел[ьі]?|крапл[яі]|од|мо" +
            "|mg|ml|mcg|kg|cm|mm|min|sec|hours?|pills?|tablets?|drops?"
}
