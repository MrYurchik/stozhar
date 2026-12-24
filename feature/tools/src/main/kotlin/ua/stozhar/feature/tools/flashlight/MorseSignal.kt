package ua.stozhar.feature.tools.flashlight

/**
 * A single on/off segment of a Morse code light transmission.
 */
data class MorsePulse(
    val isOn: Boolean,
    val durationMs: Long,
)

/**
 * International Morse code timing generator.
 *
 * Uses standard ITU unit ratios:
 * - dot (`.`): 1 unit ON
 * - dash (`-`): 3 units ON
 * - gap between elements of the same letter: 1 unit OFF
 * - gap between letters: 3 units OFF
 * - gap between words / repeat cycles: 7 units OFF
 */
object MorseSignal {
    /** Default duration of a single Morse time unit in milliseconds. */
    const val DEFAULT_UNIT_MS: Long = 200L

    const val DOT_UNITS: Int = 1
    const val DASH_UNITS: Int = 3
    const val ELEMENT_GAP_UNITS: Int = 1
    const val LETTER_GAP_UNITS: Int = 3
    const val WORD_GAP_UNITS: Int = 7

    /** International distress signal pattern (`S O S`). */
    val SOS_LETTERS: List<String> = listOf("...", "---", "...")

    /**
     * Builds the SOS pulse cycle including the trailing word gap before repeat.
     */
    fun sosSequence(unitMs: Long = DEFAULT_UNIT_MS): List<MorsePulse> =
        buildSequence(
            letters = SOS_LETTERS,
            unitMs = unitMs,
            trailingGapUnits = WORD_GAP_UNITS,
        )

    /**
     * Converts a list of Morse letter patterns (`.` and `-`) into timed on/off pulses.
     */
    fun buildSequence(
        letters: List<String>,
        unitMs: Long = DEFAULT_UNIT_MS,
        trailingGapUnits: Int = WORD_GAP_UNITS,
    ): List<MorsePulse> {
        require(unitMs > 0L) { "unitMs must be positive, was $unitMs" }
        require(trailingGapUnits >= 0) { "trailingGapUnits must be non-negative, was $trailingGapUnits" }
        if (letters.isEmpty()) return emptyList()

        val pulses = mutableListOf<MorsePulse>()
        letters.forEachIndexed { letterIndex, pattern ->
            require(pattern.isNotEmpty()) { "Morse letter pattern at index $letterIndex must not be empty" }
            pattern.forEachIndexed { symbolIndex, symbol ->
                val units =
                    when (symbol) {
                        '.' -> DOT_UNITS
                        '-' -> DASH_UNITS
                        else -> throw IllegalArgumentException("Unsupported Morse symbol: '$symbol'")
                    }
                pulses += MorsePulse(isOn = true, durationMs = units * unitMs)
                if (symbolIndex < pattern.lastIndex) {
                    pulses += MorsePulse(isOn = false, durationMs = ELEMENT_GAP_UNITS * unitMs)
                }
            }
            if (letterIndex < letters.lastIndex) {
                pulses += MorsePulse(isOn = false, durationMs = LETTER_GAP_UNITS * unitMs)
            }
        }
        if (trailingGapUnits > 0) {
            pulses += MorsePulse(isOn = false, durationMs = trailingGapUnits * unitMs)
        }
        return pulses
    }

    /**
     * Returns the total duration of [pulses] in milliseconds.
     */
    fun cycleDurationMs(pulses: List<MorsePulse>): Long = pulses.sumOf { it.durationMs }
}
