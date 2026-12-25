package ua.stozhar.core.rag

import ua.stozhar.core.model.GuideDomain

/**
 * Deterministic Ukrainian (plus common acronym/loanword) rule scorer for topic
 * routing across [GuideDomain.MEDICINE], [GuideDomain.SURVIVAL],
 * [GuideDomain.SAFETY] and [GuideDomain.GENERAL].
 *
 * Stems use prefix matching so Ukrainian inflections match without bundling a
 * morphological analyzer.
 */
object TopicKeywordRules {
    private const val STRONG_WEIGHT = 1.0
    private const val PHRASE_WEIGHT = 1.4
    private const val NORMALIZATION_SCALE = 1.4
    private const val MAX_SCORE = 1.0

    private val apostropheRegex = Regex("[’ʼ`]")
    private val tokenSplitRegex = Regex("""[^\p{L}\p{Nd}]+""")

    private data class DomainLexicon(
        val stems: Set<String>,
        val phrases: Set<String>,
    )

    private val lexicons: Map<GuideDomain, DomainLexicon> =
        mapOf(
            GuideDomain.MEDICINE to
                DomainLexicon(
                    stems =
                        setOf(
                            "кровотеч",
                            "кровотечі",
                            "кров",
                            "турнікет",
                            "джгут",
                            "слр",
                            "cpr",
                            "реанімац",
                            "серцев",
                            "диханн",
                            "свідомост",
                            "непритомн",
                            "поранен",
                            "ран",
                            "перелом",
                            "вивих",
                            "опік",
                            "обморож",
                            "гіпотермі",
                            "переохолод",
                            "бинт",
                            "пов'язк",
                            "тампонуван",
                            "аптечк",
                            "постраждал",
                            "симптом",
                            "пульс",
                            "шок",
                            "алергі",
                            "отруєн",
                            "антибіотик",
                            "знеболюв",
                            "ліки",
                            "лікар",
                            "швидк",
                            "тиск",
                            "інсульт",
                            "інфаркт",
                            "домедичн",
                            "медичн",
                            "травм",
                        ),
                    phrases =
                        setOf(
                            "перша допомога",
                            "першу допомогу",
                            "першої допомоги",
                            "домедична допомога",
                            "домедичної допомоги",
                            "критична кровотеча",
                            "критичну кровотечу",
                            "штучне дихання",
                            "серцево легенев",
                            "натискань на грудн",
                        ),
                ),
            GuideDomain.SURVIVAL to
                DomainLexicon(
                    stems =
                        setOf(
                            "вод",
                            "вода",
                            "воду",
                            "води",
                            "воді",
                            "водою",
                            "пити",
                            "питн",
                            "кип'ят",
                            "знезараж",
                            "знезараз",
                            "йод",
                            "фільтр",
                            "активован",
                            "вугілл",
                            "марганцівк",
                            "колодяз",
                            "свердловин",
                            "багатт",
                            "вогнищ",
                            "притулок",
                            "намет",
                            "пальник",
                            "газов",
                            "генератор",
                            "блекаут",
                            "світл",
                            "електроенерг",
                            "ліхтар",
                            "павербанк",
                            "акумулятор",
                            "продукт",
                            "харчуван",
                            "консерв",
                            "їж",
                            "їжу",
                            "розігріт",
                            "приготуват",
                            "компас",
                            "орієнтуван",
                            "координат",
                            "виживан",
                            "обігрів",
                            "утеплен",
                            "зимов",
                            "спальник",
                        ),
                    phrases =
                        setOf(
                            "немає світла",
                            "без світла",
                            "під час блекауту",
                            "очистити воду",
                            "знезаразити воду",
                            "зберігати продукти",
                            "газовий пальник",
                            "газового пальника",
                            "приготувати їжу",
                            "тривожна валіза",
                        ),
                ),
            GuideDomain.SAFETY to
                DomainLexicon(
                    stems =
                        setOf(
                            "обстріл",
                            "бомбардув",
                            "артилерій",
                            "ракет",
                            "сирен",
                            "тривог",
                            "укритт",
                            "бомбосховищ",
                            "мін",
                            "міни",
                            "мінно",
                            "мінного",
                            "вибухонебезпеч",
                            "боєприпас",
                            "гранат",
                            "снаряд",
                            "протипіхотн",
                            "протитанков",
                            "радіац",
                            "радіацій",
                            "ядерн",
                            "аес",
                            "хімічн",
                            "евакуац",
                            "евакуюват",
                            "уламк",
                            "пожеж",
                            "димов",
                            "комендантськ",
                            "блокпост",
                            "безпек",
                            "небезпек",
                            "заражен",
                            "протигаз",
                            "респіратор",
                            "вибух",
                            "окупац",
                            "рятувальн",
                            "дснс",
                        ),
                    phrases =
                        setOf(
                            "повітряна тривога",
                            "під час обстрілу",
                            "артилерійського обстрілу",
                            "вибухонебезпечний предмет",
                            "мінної безпеки",
                            "радіаційна небезпека",
                            "радіаційній небезпеці",
                            "хімічної атаки",
                            "хімічна атака",
                            "правило двох стін",
                        ),
                ),
            GuideDomain.GENERAL to
                DomainLexicon(
                    stems =
                        setOf(
                            "хто",
                            "коли",
                            "столиц",
                            "населен",
                            "площа",
                            "історі",
                            "географі",
                            "біографі",
                            "фізик",
                            "математик",
                            "астроном",
                            "планет",
                            "відстань",
                            "літератур",
                            "письменник",
                            "роман",
                            "поет",
                            "держав",
                            "континент",
                            "океан",
                            "річк",
                            "гора",
                            "кількість",
                            "називається",
                            "означає",
                            "поясни",
                            "винайшов",
                            "відкрив",
                            "відбул",
                            "заснован",
                            "валют",
                            "мов",
                            "країн",
                        ),
                    phrases =
                        setOf(
                            "хто такий",
                            "хто така",
                            "хто написав",
                            "коли відбул",
                            "коли заснува",
                            "столиця ",
                            "що означає",
                            "у якому році",
                            "в якому році",
                            "як називається",
                            "розкажи про",
                        ),
                ),
        )

    /**
     * Normalizes [query] for deterministic rule matching: lowercase, unified
     * ASCII apostrophe, collapsed whitespace.
     */
    fun normalize(query: String): String =
        apostropheRegex
            .replace(query.lowercase(), "'")
            .trim()
            .replace(Regex("""\s+"""), " ")

    /**
     * Tokenizes normalized text into letter/digit words preserving internal
     * apostrophes so Ukrainian words like `кип'ятити` stay intact.
     */
    fun tokenize(normalized: String): List<String> =
        normalized
            .split(Regex("""[^\p{L}\p{Nd}']+"""))
            .map { it.trim('\'') }
            .filter { it.isNotEmpty() }

    /**
     * Computes normalized rule scores in `[0.0, 1.0]` for every [GuideDomain].
     */
    fun score(query: String): Map<GuideDomain, Double> {
        val normalized = normalize(query)
        if (normalized.isEmpty()) {
            return GuideDomain.entries.associateWith { 0.0 }
        }
        val tokens = tokenize(normalized)
        val strippedNormalized = tokenSplitRegex.replace(normalized, " ").trim()
        return GuideDomain.entries.associateWith { domain ->
            val lexicon = lexicons.getValue(domain)
            val rawScore = scoreLexicon(tokens, strippedNormalized, lexicon)
            (rawScore / NORMALIZATION_SCALE).coerceIn(0.0, MAX_SCORE)
        }
    }

    private fun scoreLexicon(
        tokens: List<String>,
        strippedNormalized: String,
        lexicon: DomainLexicon,
    ): Double {
        var total = 0.0
        val matchedStems = HashSet<String>()
        for (token in tokens) {
            val stem = lexicon.stems.firstOrNull { tokenMatchesStem(token, it) } ?: continue
            if (matchedStems.add(stem)) {
                total += STRONG_WEIGHT
            }
        }
        for (phrase in lexicon.phrases) {
            if (strippedNormalized.contains(phrase)) {
                total += PHRASE_WEIGHT
            }
        }
        return total
    }

    private fun tokenMatchesStem(
        token: String,
        stem: String,
    ): Boolean =
        if (stem.length <= MIN_SHORT_STEM_LENGTH) {
            token == stem
        } else {
            token.startsWith(stem)
        }

    private const val MIN_SHORT_STEM_LENGTH = 3
}
