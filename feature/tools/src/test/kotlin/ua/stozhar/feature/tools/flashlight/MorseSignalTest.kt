package ua.stozhar.feature.tools.flashlight

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MorseSignalTest {
    @Test
    fun sosSequenceFollowsStandardItuTimingRatios() {
        val unitMs = 100L
        val pulses = MorseSignal.sosSequence(unitMs)

        val expected =
            listOf(
                // S: . . .
                MorsePulse(isOn = true, durationMs = 100L),
                MorsePulse(isOn = false, durationMs = 100L),
                MorsePulse(isOn = true, durationMs = 100L),
                MorsePulse(isOn = false, durationMs = 100L),
                MorsePulse(isOn = true, durationMs = 100L),
                // Gap between S and O
                MorsePulse(isOn = false, durationMs = 300L),
                // O: - - -
                MorsePulse(isOn = true, durationMs = 300L),
                MorsePulse(isOn = false, durationMs = 100L),
                MorsePulse(isOn = true, durationMs = 300L),
                MorsePulse(isOn = false, durationMs = 100L),
                MorsePulse(isOn = true, durationMs = 300L),
                // Gap between O and S
                MorsePulse(isOn = false, durationMs = 300L),
                // S: . . .
                MorsePulse(isOn = true, durationMs = 100L),
                MorsePulse(isOn = false, durationMs = 100L),
                MorsePulse(isOn = true, durationMs = 100L),
                MorsePulse(isOn = false, durationMs = 100L),
                MorsePulse(isOn = true, durationMs = 100L),
                // Word gap before repeating
                MorsePulse(isOn = false, durationMs = 700L),
            )

        assertEquals(expected, pulses)
        assertEquals(3400L, MorseSignal.cycleDurationMs(pulses))
    }

    @Test
    fun defaultSosCycleIsThirtyFourUnitsAtDefaultSpeed() {
        val pulses = MorseSignal.sosSequence()
        assertEquals(18, pulses.size)
        assertEquals(34L * MorseSignal.DEFAULT_UNIT_MS, MorseSignal.cycleDurationMs(pulses))
    }

    @Test
    fun buildSequenceHandlesEmptyLetters() {
        assertTrue(MorseSignal.buildSequence(emptyList()).isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun buildSequenceRejectsNonPositiveUnitMs() {
        MorseSignal.buildSequence(listOf("."), unitMs = 0L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun buildSequenceRejectsNegativeTrailingGap() {
        MorseSignal.buildSequence(listOf("."), trailingGapUnits = -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun buildSequenceRejectsUnsupportedSymbol() {
        MorseSignal.buildSequence(listOf(".x"))
    }

    @Test
    fun runSosLoopTurnsTorchOffWhenCancelled() =
        runBlocking {
            val events = mutableListOf<Boolean>()
            val delays = mutableListOf<Long>()
            val sequence = MorseSignal.sosSequence(unitMs = 50L)

            val job =
                launch {
                    runSosLoop(
                        sequence = sequence,
                        onLightChange = { on ->
                            events += on
                            true
                        },
                        delayFn = { durationMs ->
                            delays += durationMs
                            kotlinx.coroutines.awaitCancellation()
                        },
                    )
                }

            kotlinx.coroutines.yield()
            job.cancelAndJoin()

            assertEquals(listOf(true, false), events)
            assertEquals(listOf(50L), delays)
        }

    @Test
    fun runSosLoopStopsAndTurnsOffOnHardwareFailure() =
        runBlocking {
            val events = mutableListOf<Boolean>()
            var calls = 0

            runSosLoop(
                sequence = listOf(MorsePulse(true, 100L), MorsePulse(false, 100L)),
                onLightChange = { on ->
                    events += on
                    calls++
                    // Fail on the very first ON request
                    calls != 1
                },
                delayFn = { },
            )

            assertEquals(listOf(true, false), events)
            assertFalse(events.last())
        }
}
