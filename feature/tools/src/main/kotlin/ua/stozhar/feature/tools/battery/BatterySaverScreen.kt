package ua.stozhar.feature.tools.battery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.stozhar.core.model.PowerSavePolicy
import ua.stozhar.core.ui.power.PowerSaveSettings
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.tools.R

/**
 * Lifecycle-aware battery saver screen (APP-504) backed by [PowerSaveSettings].
 *
 * Toggling the switch publishes the new mode through the process-wide settings,
 * so the map GPS cadence, navigation animations, the local AI gate and this
 * screen's own status update in the same frame without a restart.
 */
@Composable
fun BatterySaverScreen(
    modifier: Modifier = Modifier,
    settings: PowerSaveSettings? = null,
) {
    val context = LocalContext.current
    val resolvedSettings = remember(context, settings) { settings ?: PowerSaveSettings.create(context) }
    val enabled by resolvedSettings.enabled.collectAsStateWithLifecycle()
    BatterySaverContent(
        state = BatterySaverUiState(isEnabled = enabled),
        onEnabledChange = resolvedSettings::setEnabled,
        modifier = modifier,
    )
}

/** Stateless battery saver UI, exposed for previews and tests. */
@Composable
fun BatterySaverContent(
    state: BatterySaverUiState,
    onEnabledChange: (Boolean) -> Unit,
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
    ) {
        Text(
            text = stringResource(R.string.battery_saver_title),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        BatterySaverToggleCard(state = state, onEnabledChange = onEnabledChange)
        BatterySaverStatusCard(state = state)
        BatterySaverEffectCard(
            title = stringResource(R.string.battery_saver_effect_gps_title),
            body =
                stringResource(
                    R.string.battery_saver_effect_gps_body,
                    PowerSavePolicy.gpsIntervalSeconds(true),
                    PowerSavePolicy.gpsIntervalSeconds(false),
                    PowerSavePolicy.gpsMinDistanceMeters(true).toInt(),
                ),
            testTag = "battery_saver_effect_gps",
        )
        BatterySaverEffectCard(
            title = stringResource(R.string.battery_saver_effect_animations_title),
            body = stringResource(R.string.battery_saver_effect_animations_body),
            testTag = "battery_saver_effect_animations",
        )
        BatterySaverEffectCard(
            title = stringResource(R.string.battery_saver_effect_ai_title),
            body = stringResource(R.string.battery_saver_effect_ai_body),
            testTag = "battery_saver_effect_ai",
        )
    }
}

@Composable
private fun BatterySaverToggleCard(
    state: BatterySaverUiState,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("battery_saver_toggle")
                .heightIn(min = StozharDimens.MinTouchTarget)
                .toggleable(
                    value = state.isEnabled,
                    role = Role.Switch,
                    onValueChange = onEnabledChange,
                ),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border =
            BorderStroke(
                width = 1.dp,
                color =
                    if (state.isEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
            ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.battery_saver_toggle_label),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.battery_saver_toggle_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = state.isEnabled, onCheckedChange = null)
        }
    }
}

@Composable
private fun BatterySaverStatusCard(
    state: BatterySaverUiState,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("battery_saver_status"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text =
                    stringResource(
                        if (state.isEnabled) {
                            R.string.battery_saver_summary_on
                        } else {
                            R.string.battery_saver_summary_off
                        },
                    ),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.battery_saver_gps_status, state.gpsIntervalSeconds),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text =
                    stringResource(
                        if (state.animationsEnabled) {
                            R.string.battery_saver_animations_enabled
                        } else {
                            R.string.battery_saver_animations_disabled
                        },
                    ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text =
                    stringResource(
                        if (state.localAiEnabled) {
                            R.string.battery_saver_ai_available
                        } else {
                            R.string.battery_saver_ai_disabled
                        },
                    ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun BatterySaverEffectCard(
    title: String,
    body: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(testTag),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
