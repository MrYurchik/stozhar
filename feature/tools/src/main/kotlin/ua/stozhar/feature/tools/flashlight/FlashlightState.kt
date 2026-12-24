package ua.stozhar.feature.tools.flashlight

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Operating mode of the flashlight tool.
 */
enum class FlashlightMode {
    OFF,
    STEADY,
    SOS,
}

/**
 * UI state for the flashlight and SOS Morse screen.
 */
sealed interface FlashlightUiState {
    /** Device does not expose a camera flash/torch. */
    data object Unavailable : FlashlightUiState

    /** Device exposes a torch that can be toggled in steady or SOS Morse mode. */
    data class Ready(
        val mode: FlashlightMode = FlashlightMode.OFF,
        val isLightOn: Boolean = false,
        val hasError: Boolean = false,
    ) : FlashlightUiState
}

/**
 * Repeats [sequence] until the coroutine is cancelled or [onLightChange] returns `false`.
 *
 * Always invokes `onLightChange(false)` in a `finally` block so the torch is turned off
 * on cancellation, stop, or hardware error.
 */
suspend fun runSosLoop(
    sequence: List<MorsePulse>,
    onLightChange: (Boolean) -> Boolean,
    delayFn: suspend (Long) -> Unit = { delay(it) },
) {
    if (sequence.isEmpty()) {
        onLightChange(false)
        return
    }
    try {
        while (currentCoroutineContext().isActive) {
            if (!emitPulseSequence(sequence, onLightChange, delayFn)) {
                return
            }
        }
    } finally {
        onLightChange(false)
    }
}

/**
 * Applies [mode] to [controller] and suspends while active, guaranteeing the
 * torch is turned off when cancelled or when hardware rejects a request.
 */
internal suspend fun applyFlashlightMode(
    mode: FlashlightMode,
    controller: TorchController,
    onLightStateChanged: (Boolean) -> Unit,
    onError: () -> Unit,
    onClearError: () -> Unit,
) {
    if (!controller.isAvailable) {
        onLightStateChanged(false)
        return
    }
    when (mode) {
        FlashlightMode.OFF -> {
            onLightStateChanged(false)
            controller.setTorch(false)
        }

        FlashlightMode.STEADY -> {
            if (!controller.setTorch(true)) {
                onError()
                return
            }
            onClearError()
            onLightStateChanged(true)
            try {
                awaitCancellation()
            } finally {
                onLightStateChanged(false)
                controller.setTorch(false)
            }
        }

        FlashlightMode.SOS -> {
            onClearError()
            runSosLoop(
                sequence = MorseSignal.sosSequence(),
                onLightChange = { on ->
                    val ok = controller.setTorch(on)
                    if (!ok && on) {
                        onError()
                        false
                    } else {
                        onLightStateChanged(on && ok)
                        true
                    }
                },
            )
        }
    }
}

private suspend fun emitPulseSequence(
    sequence: List<MorsePulse>,
    onLightChange: (Boolean) -> Boolean,
    delayFn: suspend (Long) -> Unit,
): Boolean {
    for (pulse in sequence) {
        if (!onLightChange(pulse.isOn)) {
            return false
        }
        delayFn(pulse.durationMs)
    }
    return true
}
