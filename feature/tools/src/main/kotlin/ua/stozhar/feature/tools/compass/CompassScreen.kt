package ua.stozhar.feature.tools.compass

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.tools.R

/**
 * Lifecycle-aware Compass screen backed by [AndroidCompassSensorSource].
 *
 * Sensor listeners are registered only while the host lifecycle is at least
 * `STARTED`, conserving battery in offline survival conditions.
 */
@Composable
fun CompassScreen(
    modifier: Modifier = Modifier,
    sensorSource: CompassSensorSource? = null,
) {
    val context = LocalContext.current
    val resolvedSource = remember(context, sensorSource) { sensorSource ?: AndroidCompassSensorSource(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    var state by remember(resolvedSource) {
        mutableStateOf<CompassUiState>(
            if (resolvedSource.isAvailable) CompassUiState.Loading else CompassUiState.Unavailable,
        )
    }

    LaunchedEffect(resolvedSource, lifecycleOwner) {
        if (!resolvedSource.isAvailable) {
            state = CompassUiState.Unavailable
            return@LaunchedEffect
        }
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            resolvedSource.readings().collect { reading ->
                state = reading.toUiState()
            }
        }
    }

    CompassContent(
        state = state,
        modifier = modifier,
    )
}

/**
 * Stateless compass UI supporting loading, unavailable (no magnetometer) and active states.
 */
@Composable
fun CompassContent(
    state: CompassUiState,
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
            text = stringResource(R.string.compass_title),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )

        when (state) {
            CompassUiState.Loading -> CompassLoadingSection()
            CompassUiState.Unavailable -> CompassUnavailableSection()
            is CompassUiState.Active -> CompassActiveSection(state = state)
        }
    }
}

@Composable
private fun CompassLoadingSection(modifier: Modifier = Modifier) {
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("compass_loading"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(
                text = stringResource(R.string.compass_loading),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CompassUnavailableSection(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().testTag("compass_unavailable"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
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
                    text = stringResource(R.string.compass_unavailable_title),
                    modifier =
                        Modifier.semantics {
                            heading()
                            liveRegion = LiveRegionMode.Polite
                        },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = stringResource(R.string.compass_unavailable_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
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
                    text = stringResource(R.string.compass_unavailable_tips_title),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.compass_unavailable_tips_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CompassActiveSection(
    state: CompassUiState.Active,
    modifier: Modifier = Modifier,
) {
    val displayDegrees = CompassMath.formatAzimuthDegrees(state.azimuthDegrees)
    var calibrationHelpExpanded by remember { mutableStateOf(false) }
    val showCalibrationPrompt = state.accuracy.needsCalibration || calibrationHelpExpanded

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("compass_active"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.compass_azimuth_format, displayDegrees),
            modifier = Modifier.testTag("compass_azimuth"),
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(state.cardinal.fullLabelRes()),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )

        CompassDial(
            azimuthDegrees = state.azimuthDegrees,
            cardinal = state.cardinal,
        )

        AccuracyCard(
            accuracy = state.accuracy,
            fieldStrengthMicroTesla = state.fieldStrengthMicroTesla,
        )

        if (showCalibrationPrompt) {
            CalibrationPromptCard(emphasized = state.accuracy.needsCalibration)
        }

        if (!state.accuracy.needsCalibration) {
            OutlinedButton(
                onClick = { calibrationHelpExpanded = !calibrationHelpExpanded },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = StozharDimens.MinTouchTarget),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                val labelRes =
                    if (calibrationHelpExpanded) {
                        R.string.compass_calibration_toggle_hide
                    } else {
                        R.string.compass_calibration_toggle_show
                    }
                Text(text = stringResource(labelRes))
            }
        }
    }
}

@Composable
private fun AccuracyCard(
    accuracy: CompassAccuracy,
    fieldStrengthMicroTesla: Float?,
    modifier: Modifier = Modifier,
) {
    val accentColor = accuracy.color()
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("compass_accuracy"),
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
                text = stringResource(R.string.compass_accuracy_heading),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(12.dp)
                            .background(color = accentColor, shape = CircleShape),
                )
                Text(
                    text = stringResource(accuracy.labelRes()),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor,
                )
            }
            if (fieldStrengthMicroTesla != null) {
                Text(
                    text = stringResource(R.string.compass_field_strength_format, fieldStrengthMicroTesla),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CalibrationPromptCard(
    emphasized: Boolean,
    modifier: Modifier = Modifier,
) {
    val borderColor =
        if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val titleColor =
        if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("compass_calibration_prompt"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.compass_calibration_title),
                modifier =
                    Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
            )
            Text(
                text = stringResource(R.string.compass_calibration_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@StringRes
internal fun CardinalDirection.fullLabelRes(): Int =
    when (this) {
        CardinalDirection.N -> R.string.compass_dir_full_n
        CardinalDirection.NE -> R.string.compass_dir_full_ne
        CardinalDirection.E -> R.string.compass_dir_full_e
        CardinalDirection.SE -> R.string.compass_dir_full_se
        CardinalDirection.S -> R.string.compass_dir_full_s
        CardinalDirection.SW -> R.string.compass_dir_full_sw
        CardinalDirection.W -> R.string.compass_dir_full_w
        CardinalDirection.NW -> R.string.compass_dir_full_nw
    }

@StringRes
private fun CompassAccuracy.labelRes(): Int =
    when (this) {
        CompassAccuracy.HIGH -> R.string.compass_accuracy_high
        CompassAccuracy.MEDIUM -> R.string.compass_accuracy_medium
        CompassAccuracy.LOW -> R.string.compass_accuracy_low
        CompassAccuracy.UNRELIABLE -> R.string.compass_accuracy_unreliable
        CompassAccuracy.UNKNOWN -> R.string.compass_accuracy_unknown
    }

@Composable
private fun CompassAccuracy.color(): Color =
    when (this) {
        CompassAccuracy.HIGH -> {
            MaterialTheme.colorScheme.secondary
        }

        CompassAccuracy.MEDIUM -> {
            MaterialTheme.colorScheme.primary
        }

        CompassAccuracy.LOW,
        CompassAccuracy.UNRELIABLE,
        CompassAccuracy.UNKNOWN,
        -> {
            MaterialTheme.colorScheme.error
        }
    }
