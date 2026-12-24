package ua.stozhar.feature.tools.flashlight

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.tools.R

/**
 * Lifecycle-aware Flashlight & SOS Morse screen backed by [AndroidTorchController].
 *
 * The torch is guaranteed to turn off when the user selects OFF, when the host
 * lifecycle emits `ON_STOP`, or when this composable leaves the composition.
 */
@Composable
fun FlashlightScreen(
    modifier: Modifier = Modifier,
    torchController: TorchController? = null,
) {
    val context = LocalContext.current
    val resolvedController =
        remember(context, torchController) { torchController ?: AndroidTorchController(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    var mode by remember(resolvedController) { mutableStateOf(FlashlightMode.OFF) }
    var isLightOn by remember(resolvedController) { mutableStateOf(false) }
    var hasError by remember(resolvedController) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, resolvedController) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    mode = FlashlightMode.OFF
                    isLightOn = false
                    resolvedController.setTorch(false)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mode = FlashlightMode.OFF
            isLightOn = false
            resolvedController.setTorch(false)
        }
    }

    LaunchedEffect(mode, resolvedController) {
        applyFlashlightMode(
            mode = mode,
            controller = resolvedController,
            onLightStateChanged = { isLightOn = it },
            onError = {
                hasError = true
                isLightOn = false
                mode = FlashlightMode.OFF
            },
            onClearError = { hasError = false },
        )
    }

    val uiState =
        if (!resolvedController.isAvailable) {
            FlashlightUiState.Unavailable
        } else {
            FlashlightUiState.Ready(
                mode = mode,
                isLightOn = isLightOn,
                hasError = hasError,
            )
        }

    FlashlightContent(
        state = uiState,
        onSelectMode = { selected ->
            hasError = false
            mode = if (selected == mode) FlashlightMode.OFF else selected
        },
        modifier = modifier,
    )
}

/**
 * Stateless UI for the flashlight and SOS Morse tool.
 */
@Composable
fun FlashlightContent(
    state: FlashlightUiState,
    onSelectMode: (FlashlightMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = StozharDimens.ScreenPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.flashlight_title),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )

        when (state) {
            FlashlightUiState.Unavailable -> {
                FlashlightUnavailableSection()
            }

            is FlashlightUiState.Ready -> {
                FlashlightReadySection(
                    state = state,
                    onSelectMode = onSelectMode,
                )
            }
        }
    }
}

@Composable
private fun FlashlightUnavailableSection(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth().testTag("flashlight_unavailable"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.flashlight_unavailable_title),
                modifier =
                    Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.flashlight_unavailable_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun FlashlightReadySection(
    state: FlashlightUiState.Ready,
    onSelectMode: (FlashlightMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FlashlightStatusCard(
            mode = state.mode,
            isLightOn = state.isLightOn,
        )

        if (state.hasError) {
            FlashlightErrorCard()
        }

        val steadyActive = state.mode == FlashlightMode.STEADY
        FlashlightModeButton(
            label =
                stringResource(
                    if (steadyActive) R.string.flashlight_stop_steady else R.string.flashlight_start_steady,
                ),
            active = steadyActive,
            emergency = false,
            testTag = "flashlight_toggle_steady",
            onClick = { onSelectMode(FlashlightMode.STEADY) },
        )

        val sosActive = state.mode == FlashlightMode.SOS
        FlashlightModeButton(
            label =
                stringResource(
                    if (sosActive) R.string.flashlight_stop_sos else R.string.flashlight_start_sos,
                ),
            active = sosActive,
            emergency = true,
            testTag = "flashlight_toggle_sos",
            onClick = { onSelectMode(FlashlightMode.SOS) },
        )

        if (state.mode != FlashlightMode.OFF) {
            OutlinedButton(
                onClick = { onSelectMode(FlashlightMode.OFF) },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .testTag("flashlight_off"),
                shape = RoundedCornerShape(StozharDimens.CardCorner),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text(
                    text = stringResource(R.string.flashlight_turn_off),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        FlashlightSosLegendCard()
    }
}

@Composable
private fun FlashlightStatusCard(
    mode: FlashlightMode,
    isLightOn: Boolean,
    modifier: Modifier = Modifier,
) {
    val indicatorColor = statusIndicatorColor(mode = mode, isLightOn = isLightOn)
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("flashlight_status"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, indicatorColor),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(28.dp)
                        .background(color = indicatorColor, shape = CircleShape),
            )
            Text(
                text = stringResource(mode.statusLabelRes()),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (mode == FlashlightMode.SOS) {
                Text(
                    text = stringResource(R.string.flashlight_sos_pattern),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun FlashlightErrorCard(modifier: Modifier = Modifier) {
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("flashlight_error"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.flashlight_error_body),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun FlashlightSosLegendCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.flashlight_sos_legend_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.flashlight_sos_legend_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@StringRes
private fun FlashlightMode.statusLabelRes(): Int =
    when (this) {
        FlashlightMode.OFF -> R.string.flashlight_status_off
        FlashlightMode.STEADY -> R.string.flashlight_status_steady
        FlashlightMode.SOS -> R.string.flashlight_status_sos
    }

@Composable
private fun FlashlightModeButton(
    label: String,
    active: Boolean,
    emergency: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val activeContainer =
        if (emergency) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primary
    val activeContent =
        if (emergency) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimary
    val activeBorder =
        if (emergency) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Button(
        onClick = onClick,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = StozharDimens.MinTouchTarget)
                .testTag(testTag),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = if (active) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (active) activeContent else MaterialTheme.colorScheme.onSurface,
            ),
        border =
            BorderStroke(
                width = 1.dp,
                color = if (active) activeBorder else MaterialTheme.colorScheme.outline,
            ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun statusIndicatorColor(
    mode: FlashlightMode,
    isLightOn: Boolean,
): Color =
    when {
        isLightOn && mode == FlashlightMode.SOS -> MaterialTheme.colorScheme.error
        isLightOn -> MaterialTheme.colorScheme.primary
        mode == FlashlightMode.SOS -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.outlineVariant
    }
