package ua.stozhar.feature.tools.coordinates

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.tools.R

private data class OutputCardModel(
    @param:StringRes val titleRes: Int,
    val value: String,
    val copyTag: String,
    val valueTag: String,
)

/**
 * Persists the user-editable coordinates state across Activity recreation
 * (rotation, font-scale change, «Don't keep activities»).
 *
 * The input mode, input text, precision and the resolved point are stored;
 * [restoreCoordinatesUiState] rebuilds the derived outputs. The point is kept
 * as `NaN` when no coordinate could be resolved (empty or invalid input), so
 * the restored state is identical to the state before recreation.
 */
internal val CoordinatesUiStateSaver: Saver<CoordinatesUiState, Any> =
    listSaver(
        save = { state ->
            listOf(
                state.inputMode.name,
                state.inputText,
                state.precision,
                state.point?.latitude ?: Double.NaN,
                state.point?.longitude ?: Double.NaN,
            )
        },
        restore = { saved ->
            val latitude = saved[3] as Double
            val longitude = saved[4] as Double
            restoreCoordinatesUiState(
                inputMode = CoordinateInputMode.valueOf(saved[0] as String),
                inputText = saved[1] as String,
                precision = saved[2] as Int,
                point = if (latitude.isNaN() || longitude.isNaN()) null else GeoPoint(latitude, longitude),
            )
        },
    )

/**
 * Stateful entry point for the offline WGS84 / MGRS coordinates converter tool.
 *
 * Uses the platform [ClipboardManager] for one-tap copying with zero network
 * access or runtime permissions.
 */
@Composable
fun CoordinatesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var state by rememberSaveable(stateSaver = CoordinatesUiStateSaver) {
        mutableStateOf(CoordinatesUiState())
    }

    CoordinatesContent(
        state = state,
        actions =
            CoordinatesActions(
                onInputChange = { state = state.withConvertedInput(it) },
                onModeSelect = { state = state.withInputMode(it) },
                onPrecisionSelect = { state = state.withPrecision(it) },
                onClear = { state = state.withConvertedInput("") },
                onCopy = { kind, label, value ->
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
                    state = state.copy(copiedCoordinate = kind)
                },
            ),
        modifier = modifier,
    )
}

/**
 * Stateless OLED UI for displaying, converting, and copying WGS84 and MGRS coordinates.
 */
@Composable
fun CoordinatesContent(
    state: CoordinatesUiState,
    actions: CoordinatesActions,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = StozharDimens.ScreenPadding, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.coordinates_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            ModeToggleRow(selectedMode = state.inputMode, onSelect = actions.onModeSelect)
            CoordinatesInputField(state = state, onInputChange = actions.onInputChange)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = actions.onClear,
                    modifier =
                        Modifier
                            .weight(1f)
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("coordinates_clear"),
                ) {
                    Text(text = stringResource(R.string.coordinates_clear))
                }
                PrecisionRow(
                    selectedPrecision = state.precision,
                    onSelect = actions.onPrecisionSelect,
                    modifier = Modifier.weight(2f),
                )
            }
            CoordinateOutputCards(state = state, onCopy = actions.onCopy)
            Spacer(modifier = Modifier.height(8.dp))
            ConverterNoteCard()
        }
        // Copy confirmation is pinned to the top of the viewport outside the
        // scrolling content: tapping «Копіювати» on a card that is only
        // visible after scrolling (MGRS or the lower DMS card) keeps the
        // feedback on screen and never shifts the card being tapped.
        state.copiedCoordinate?.let { copied ->
            CopiedBanner(
                copied = copied,
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = StozharDimens.ScreenPadding, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun CoordinatesInputField(
    state: CoordinatesUiState,
    onInputChange: (String) -> Unit,
) {
    val placeholderRes =
        when (state.inputMode) {
            CoordinateInputMode.WGS84 -> R.string.coordinates_input_placeholder_wgs84
            CoordinateInputMode.MGRS -> R.string.coordinates_input_placeholder_mgrs
        }
    val labelRes =
        when (state.inputMode) {
            CoordinateInputMode.WGS84 -> R.string.coordinates_input_label_wgs84
            CoordinateInputMode.MGRS -> R.string.coordinates_input_label_mgrs
        }
    OutlinedTextField(
        value = state.inputText,
        onValueChange = onInputChange,
        modifier = Modifier.fillMaxWidth().testTag("coordinates_input"),
        label = { Text(text = stringResource(labelRes)) },
        placeholder = { Text(text = stringResource(placeholderRes)) },
        singleLine = true,
        isError = state.errorMessageRes != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
        supportingText =
            if (state.errorMessageRes != null) {
                {
                    Text(
                        text = stringResource(state.errorMessageRes),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            } else {
                null
            },
    )
}

@Composable
private fun CopiedBanner(
    copied: CopiedCoordinate,
    modifier: Modifier = Modifier,
) {
    val copiedLabelRes =
        when (copied) {
            CopiedCoordinate.WGS84_DECIMAL -> R.string.coordinates_copied_wgs84
            CopiedCoordinate.WGS84_DMS -> R.string.coordinates_copied_dms
            CopiedCoordinate.MGRS -> R.string.coordinates_copied_mgrs
        }
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("coordinates_copied_banner")
                .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shadowElevation = 4.dp,
    ) {
        Text(
            text = stringResource(copiedLabelRes),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun CoordinateOutputCards(
    state: CoordinatesUiState,
    onCopy: (CopiedCoordinate, String, String) -> Unit,
) {
    val wgs84Label = stringResource(R.string.coordinates_wgs84_label)
    CoordinateOutputCard(
        model =
            OutputCardModel(
                R.string.coordinates_wgs84_label,
                state.wgs84Decimal,
                "coordinates_copy_wgs84",
                "coordinates_value_wgs84",
            ),
        onCopy = { onCopy(CopiedCoordinate.WGS84_DECIMAL, wgs84Label, state.wgs84Decimal) },
    )
    val dmsLabel = stringResource(R.string.coordinates_wgs84_dms_label)
    CoordinateOutputCard(
        model =
            OutputCardModel(
                R.string.coordinates_wgs84_dms_label,
                state.wgs84Dms,
                "coordinates_copy_dms",
                "coordinates_value_dms",
            ),
        onCopy = { onCopy(CopiedCoordinate.WGS84_DMS, dmsLabel, state.wgs84Dms) },
    )
    val mgrsLabel = stringResource(R.string.coordinates_mgrs_label)
    CoordinateOutputCard(
        model =
            OutputCardModel(
                R.string.coordinates_mgrs_label,
                state.mgrs,
                "coordinates_copy_mgrs",
                "coordinates_value_mgrs",
            ),
        onCopy = { onCopy(CopiedCoordinate.MGRS, mgrsLabel, state.mgrs) },
    )
}

@Composable
private fun ConverterNoteCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.coordinates_note_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.coordinates_note_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ModeToggleRow(
    selectedMode: CoordinateInputMode,
    onSelect: (CoordinateInputMode) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoordinateInputMode.entries.forEach { mode ->
            val labelRes =
                when (mode) {
                    CoordinateInputMode.WGS84 -> R.string.coordinates_mode_wgs84
                    CoordinateInputMode.MGRS -> R.string.coordinates_mode_mgrs
                }
            val tag =
                when (mode) {
                    CoordinateInputMode.WGS84 -> "coordinates_mode_wgs84"
                    CoordinateInputMode.MGRS -> "coordinates_mode_mgrs"
                }
            SelectableChip(
                labelRes = labelRes,
                isSelected = mode == selectedMode,
                testTag = tag,
                onClick = { onSelect(mode) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PrecisionRow(
    selectedPrecision: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoordinatesUiState.SUPPORTED_PRECISIONS.forEach { precision ->
            val labelRes =
                when (precision) {
                    3 -> R.string.coordinates_precision_100m
                    4 -> R.string.coordinates_precision_10m
                    else -> R.string.coordinates_precision_1m
                }
            SelectableChip(
                labelRes = labelRes,
                isSelected = precision == selectedPrecision,
                testTag = "coordinates_precision_$precision",
                onClick = { onSelect(precision) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SelectableChip(
    @StringRes labelRes: Int,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = StozharDimens.MinTouchTarget).testTag(testTag),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color =
            if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor =
            if (isSelected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        border =
            BorderStroke(
                1.dp,
                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 12.dp).semantics {
                    selected =
                        isSelected
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun CoordinateOutputCard(
    model: OutputCardModel,
    onCopy: () -> Unit,
) {
    val copyDescription = stringResource(R.string.coordinates_copy_card, stringResource(model.titleRes))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(model.titleRes),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = model.value.ifEmpty { stringResource(R.string.coordinates_empty_value) },
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag(model.valueTag),
            )
            Button(
                onClick = onCopy,
                enabled = model.value.isNotEmpty(),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .testTag(model.copyTag)
                        .semantics { contentDescription = copyDescription },
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            ) {
                Text(
                    text = stringResource(R.string.coordinates_copy),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}
