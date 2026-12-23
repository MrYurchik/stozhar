package ua.stozhar.core.model

/**
 * Knowledge domain of a verified emergency guide and of a RAG chunk.
 *
 * [key] is the stable identifier stored in guide metadata and the RAG index,
 * matching the values used by topic routing.
 */
enum class GuideDomain(
    val key: String,
) {
    MEDICINE("medicine"),
    SURVIVAL("survival"),
    SAFETY("safety"),
    GENERAL("general"),
    ;

    companion object {
        /** Resolves a metadata/index key, returning `null` for unknown values. */
        fun fromKey(key: String): GuideDomain? = entries.firstOrNull { it.key.equals(key.trim(), ignoreCase = true) }
    }
}
