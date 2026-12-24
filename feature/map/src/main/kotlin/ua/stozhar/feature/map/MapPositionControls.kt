package ua.stozhar.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.stozhar.core.ui.theme.StozharDimens
import kotlin.math.roundToInt

/**
 * Displays the active position status: manual override pin (when set for
 * GPS jamming), GPS accuracy band, permission-denied notice, or searching.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MapPositionStatusBanner(
    positionState: PositionState,
    onClearManualPin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusText = resolvePositionStatusText(positionState) ?: return
    val isErrorLike =
        positionState.gpsStatus is GpsStatus.PermissionDenied ||
            positionState.gpsStatus is GpsStatus.ProviderDisabled ||
            positionState.gpsStatus is GpsStatus.Unavailable
    val containerColor =
        when {
            positionState.isUsingManualPosition -> MaterialTheme.colorScheme.tertiaryContainer
            isErrorLike && positionState.manualPosition == null -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)
        }
    val contentColor =
        when {
            positionState.isUsingManualPosition -> MaterialTheme.colorScheme.onTertiaryContainer
            isErrorLike && positionState.manualPosition == null -> MaterialTheme.colorScheme.onErrorContainer
            else -> MaterialTheme.colorScheme.onSurface
        }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier =
            modifier
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("map_position_status"),
    ) {
        FlowRow(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (positionState.isUsingManualPosition) {
                TextButton(
                    onClick = onClearManualPin,
                    modifier =
                        Modifier
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("map_manual_pin_clear"),
                ) {
                    Text(text = stringResource(R.string.map_manual_pin_clear))
                }
            }
        }
    }
}

/** Instruction bar shown while the user is choosing a manual position pin. */
@Composable
internal fun ManualPinModeBar(
    onPinAtCenter: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .testTag("map_manual_pin_bar"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.map_manual_pin_hint),
                style = MaterialTheme.typography.bodySmall,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onPinAtCenter,
                    modifier =
                        Modifier
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("map_pin_at_center"),
                ) {
                    Text(text = stringResource(R.string.map_manual_pin_at_center))
                }
                TextButton(
                    onClick = onCancel,
                    modifier =
                        Modifier
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("map_pin_cancel"),
                ) {
                    Text(text = stringResource(R.string.map_manual_pin_cancel))
                }
            }
        }
    }
}

/** Bottom-end action controls for GPS locating and manual position pinning. */
@Composable
internal fun MapPositionControls(
    isManualPinMode: Boolean,
    onRequestGps: () -> Unit,
    onToggleManualPinMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(12.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val pinLabel =
            if (isManualPinMode) {
                stringResource(R.string.map_manual_pin_active_button)
            } else {
                stringResource(R.string.map_manual_pin_button)
            }
        PositionActionPill(
            label = pinLabel,
            highlighted = isManualPinMode,
            onClick = onToggleManualPinMode,
            testTag = "map_manual_pin_button",
        )
        PositionActionPill(
            label = stringResource(R.string.map_gps_button),
            highlighted = false,
            onClick = onRequestGps,
            testTag = "map_gps_button",
        )
    }
}

@Composable
private fun PositionActionPill(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val containerColor =
        if (highlighted) {
            MaterialTheme.colorScheme.tertiary
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)
        }
    val contentColor =
        if (highlighted) {
            MaterialTheme.colorScheme.onTertiary
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier =
            Modifier
                .heightIn(min = StozharDimens.MinTouchTarget)
                .semantics { contentDescription = label }
                .testTag(testTag),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun resolvePositionStatusText(positionState: PositionState): String? {
    val manual = positionState.manualPosition
    if (manual != null) {
        return stringResource(R.string.map_manual_pin_label, formatCoordinates(manual))
    }
    return when (val status = positionState.gpsStatus) {
        GpsStatus.Idle -> null
        GpsStatus.PermissionDenied -> stringResource(R.string.map_gps_permission_denied)
        GpsStatus.ProviderDisabled -> stringResource(R.string.map_gps_provider_disabled)
        GpsStatus.Searching -> stringResource(R.string.map_gps_searching)
        is GpsStatus.Unavailable -> stringResource(R.string.map_gps_unavailable)
        is GpsStatus.Tracking -> formatTrackingStatus(status.fix)
    }
}

@Composable
private fun formatTrackingStatus(fix: LocationFix): String {
    val accuracy = fix.accuracyMeters
    if (accuracy == null) {
        return stringResource(R.string.map_gps_accuracy_unknown)
    }
    val qualityLabel =
        when (classifyAccuracy(accuracy)) {
            AccuracyLevel.HIGH -> stringResource(R.string.map_gps_quality_high)
            AccuracyLevel.MEDIUM -> stringResource(R.string.map_gps_quality_medium)
            AccuracyLevel.LOW -> stringResource(R.string.map_gps_quality_low)
            AccuracyLevel.UNKNOWN -> stringResource(R.string.map_gps_quality_unknown)
        }
    return stringResource(R.string.map_gps_accuracy_value, accuracy.roundToInt(), qualityLabel)
}
