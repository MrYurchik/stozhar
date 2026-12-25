package ua.stozhar.core.rag

import ua.stozhar.core.model.GuideDomain

/**
 * High-level classification of a [SafeAiResponse] returned by [SafeAiGuardrail].
 */
enum class SafeResponseKind {
    /** Opens a verbatim `source_verified` guide card instead of paraphrasing. */
    CRITICAL_GUIDE_CARD,

    /** Answers strictly from retrieved offline context with citations. */
    GROUNDED_ANSWER,

    /** Honest refusal when context is missing, unverified, or unsafe. */
    HONEST_REFUSAL,
}

/**
 * Machine-readable reason explaining why [SafeAiGuardrail] refused to answer.
 *
 * UI layers map [HonestRefusal.messageKey] to localized Ukrainian `strings.xml`
 * resources so no user-facing UI text is hardcoded in library code.
 */
enum class RefusalReason(
    val messageKey: String,
) {
    EMPTY_QUERY("ai_refusal_empty_query"),
    NO_RELEVANT_CONTEXT("ai_refusal_no_context"),
    CRITICAL_GUIDE_MISSING("ai_refusal_critical_guide_missing"),
    UNSAFE_OR_PROMPT_INJECTION("ai_refusal_unsafe_request"),
    UNVERIFIED_OUTPUT_BLOCKED("ai_refusal_unverified_output"),
}

/**
 * Provenance metadata for a `source_verified` emergency guide card.
 */
data class VerifiedGuideReference(
    val guideId: String,
    val title: String,
    val domain: GuideDomain,
    val sourceUrl: String,
    val sourceDate: String,
    val sourceSha256: String,
    val status: String,
) {
    /** True only when the guide passed dual-agent verification (`source_verified`). */
    val isSourceVerified: Boolean
        get() = status == SOURCE_VERIFIED_STATUS

    companion object {
        const val SOURCE_VERIFIED_STATUS = "source_verified"
    }
}

/**
 * Single grounded citation backing a [SafeAiResponse.GroundedAnswer] or
 * providing traceable context alongside a refusal or guide card.
 */
data class SafeCitation(
    val index: Int,
    val id: String,
    val title: String,
    val headingPath: String,
    val sourceUrl: String?,
    val sourceDate: String?,
    val sourceSha256: String?,
    val isZimArticle: Boolean,
    val snippet: String,
)

/**
 * Guardrailed response produced by [SafeAiGuardrail].
 */
sealed class SafeAiResponse {
    abstract val kind: SafeResponseKind
    abstract val decision: TopicRouteDecision
    abstract val citations: List<SafeCitation>

    /**
     * Instructs the UI to open the verbatim `source_verified` guide card at
     * `guides/{guide.guideId}`. No LLM text is generated for critical topics.
     */
    data class OpenVerifiedGuideCard(
        val guide: VerifiedGuideReference,
        val matchedCriticalTopic: Boolean,
        override val decision: TopicRouteDecision,
        override val citations: List<SafeCitation>,
    ) : SafeAiResponse() {
        override val kind: SafeResponseKind = SafeResponseKind.CRITICAL_GUIDE_CARD
    }

    /**
     * Verified non-critical answer grounded exclusively in [citations].
     */
    data class GroundedAnswer(
        val text: String,
        val systemPromptUsed: String,
        override val decision: TopicRouteDecision,
        override val citations: List<SafeCitation>,
    ) : SafeAiResponse() {
        override val kind: SafeResponseKind = SafeResponseKind.GROUNDED_ANSWER
    }

    /**
     * Honest refusal returned when no verified card or grounded context can
     * safely answer the query, or when post-generation verification blocked
     * an ungrounded/hallucinated output.
     */
    data class HonestRefusal(
        val reason: RefusalReason,
        val messageKey: String = reason.messageKey,
        val preferredGuideId: String? = null,
        val violations: List<String> = emptyList(),
        override val decision: TopicRouteDecision,
        override val citations: List<SafeCitation> = emptyList(),
    ) : SafeAiResponse() {
        override val kind: SafeResponseKind = SafeResponseKind.HONEST_REFUSAL
    }
}

/**
 * Lookup interface resolving `source_verified` emergency guides by id.
 */
interface VerifiedGuideLookup {
    /** Returns the guide matching [guideId] only if its status is `source_verified`. */
    suspend fun findVerifiedById(guideId: String): VerifiedGuideReference?

    /** Returns all `source_verified` guides matching any id in [guideIds]. */
    suspend fun findVerifiedByIds(guideIds: Collection<String>): List<VerifiedGuideReference>
}

/**
 * Default empty [VerifiedGuideLookup] used when no guide store is wired.
 */
object EmptyVerifiedGuideLookup : VerifiedGuideLookup {
    override suspend fun findVerifiedById(guideId: String): VerifiedGuideReference? = null

    override suspend fun findVerifiedByIds(guideIds: Collection<String>): List<VerifiedGuideReference> = emptyList()
}

/**
 * Minimal abstraction over local LLM text generation used by [SafeAiGuardrail].
 */
fun interface SafeTextGenerator {
    /** Generates a response from [systemPrompt] and [userPrompt], or `null` when unavailable. */
    suspend fun generate(
        systemPrompt: String,
        userPrompt: String,
    ): String?
}
