package ua.stozhar.feature.tools.coordinates

import androidx.annotation.StringRes
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.MgrsConverter
import ua.stozhar.core.model.MgrsCoordinate
import ua.stozhar.feature.tools.R

/**
 * Active input format for the coordinates converter.
 */
enum class CoordinateInputMode { WGS84, MGRS }

/**
 * Which formatted coordinate string was copied last.
 */
enum class CopiedCoordinate { WGS84_DECIMAL, WGS84_DMS, MGRS }

/**
 * Callbacks emitted by the coordinates converter UI.
 */
data class CoordinatesActions(
    val onInputChange: (String) -> Unit,
    val onModeSelect: (CoordinateInputMode) -> Unit,
    val onPrecisionSelect: (Int) -> Unit,
    val onClear: () -> Unit,
    val onCopy: (CopiedCoordinate, String, String) -> Unit,
)

/**
 * Immutable UI state for the offline coordinates converter screen.
 */
data class CoordinatesUiState(
    val inputMode: CoordinateInputMode = CoordinateInputMode.WGS84,
    val inputText: String = DEFAULT_WGS84_INPUT,
    val precision: Int = MgrsCoordinate.MAX_PRECISION,
    val point: GeoPoint? = DEFAULT_POINT,
    val wgs84Decimal: String = MgrsConverter.formatWgs84Decimal(DEFAULT_POINT),
    val wgs84Dms: String = MgrsConverter.formatWgs84Dms(DEFAULT_POINT),
    val mgrs: String = MgrsConverter.formatMgrs(DEFAULT_POINT, MgrsCoordinate.MAX_PRECISION),
    @param:StringRes val errorMessageRes: Int? = null,
    val copiedCoordinate: CopiedCoordinate? = null,
) {
    companion object {
        /** Kyiv (Maidan Nezalezhnosti) as the initial offline reference example. */
        val DEFAULT_POINT: GeoPoint = GeoPoint(50.4501, 30.5234)
        val DEFAULT_WGS84_INPUT: String = MgrsConverter.formatWgs84Decimal(DEFAULT_POINT)

        val SUPPORTED_PRECISIONS: List<Int> = listOf(3, 4, 5)
    }
}

/**
 * Converts raw [input] according to [mode] and [precision] into a new [CoordinatesUiState].
 */
fun CoordinatesUiState.withConvertedInput(
    input: String,
    mode: CoordinateInputMode = inputMode,
    precision: Int = this.precision,
): CoordinatesUiState {
    val trimmed = input.trim()
    val base = copy(inputMode = mode, inputText = input, precision = precision, copiedCoordinate = null)
    val parsed =
        when {
            trimmed.isEmpty() -> null
            mode == CoordinateInputMode.WGS84 -> MgrsConverter.parseWgs84OrNull(trimmed)
            else -> MgrsConverter.fromMgrsOrNull(trimmed)
        }
    return when {
        trimmed.isEmpty() -> base.cleared()
        parsed == null -> base.cleared(errorRes = invalidInputError(mode))
        else -> base.withParsedPoint(parsed, precision)
    }
}

private fun CoordinatesUiState.cleared(
    @StringRes errorRes: Int? = null,
): CoordinatesUiState = copy(point = null, wgs84Decimal = "", wgs84Dms = "", mgrs = "", errorMessageRes = errorRes)

private fun CoordinatesUiState.withParsedPoint(
    parsed: GeoPoint,
    precision: Int,
): CoordinatesUiState {
    val mgrsText = MgrsConverter.toMgrsOrNull(parsed, precision)?.format(spaced = true)
    return copy(
        point = parsed,
        wgs84Decimal = MgrsConverter.formatWgs84Decimal(parsed),
        wgs84Dms = MgrsConverter.formatWgs84Dms(parsed),
        mgrs = mgrsText.orEmpty(),
        errorMessageRes = if (mgrsText == null) R.string.coordinates_error_polar_unsupported else null,
    )
}

/**
 * Rebuilds a [CoordinatesUiState] from the user-editable fields persisted
 * across Activity recreation (rotation, font-scale change, «Don't keep
 * activities»).
 *
 * [inputText], [inputMode] and [precision] are saved; the derived fields
 * (parsed point, formatted outputs, error message) are recomputed so the
 * restored state is identical to typing the same input. The transient copy
 * confirmation is intentionally cleared.
 *
 * When the resolved [point] is supplied, the outputs are derived from it
 * instead of re-parsing [inputText]. That keeps the restored state exactly
 * equal to the state before recreation even when a precision change rewrote an
 * MGRS input to a truncated grid reference while the full-precision point was
 * still kept for the WGS84 outputs.
 */
fun restoreCoordinatesUiState(
    inputMode: CoordinateInputMode,
    inputText: String,
    precision: Int,
    point: GeoPoint? = null,
): CoordinatesUiState {
    val safePrecision = precision.coerceIn(0, MgrsCoordinate.MAX_PRECISION)
    val empty =
        CoordinatesUiState(
            inputMode = inputMode,
            inputText = inputText,
            precision = safePrecision,
            point = null,
            wgs84Decimal = "",
            wgs84Dms = "",
            mgrs = "",
            errorMessageRes = null,
            copiedCoordinate = null,
        )
    if (point != null) {
        return empty.withParsedPoint(point, safePrecision)
    }
    return empty.withConvertedInput(input = inputText, mode = inputMode, precision = safePrecision)
}

private fun invalidInputError(mode: CoordinateInputMode): Int =
    when (mode) {
        CoordinateInputMode.WGS84 -> R.string.coordinates_error_invalid_wgs84
        CoordinateInputMode.MGRS -> R.string.coordinates_error_invalid_mgrs
    }

/**
 * Switches between WGS84 and MGRS input modes, populating the input field with
 * the currently valid coordinate formatted in the newly selected mode.
 */
fun CoordinatesUiState.withInputMode(mode: CoordinateInputMode): CoordinatesUiState {
    if (mode == inputMode) return this
    val currentPoint = point
    val nextInput =
        when {
            currentPoint == null -> ""
            mode == CoordinateInputMode.WGS84 -> MgrsConverter.formatWgs84Decimal(currentPoint)
            else -> MgrsConverter.toMgrsOrNull(currentPoint, precision)?.format(spaced = true).orEmpty()
        }
    return withConvertedInput(input = nextInput, mode = mode, precision = precision)
}

/**
 * Updates the MGRS grid precision and reformats the current coordinate if present.
 */
fun CoordinatesUiState.withPrecision(precision: Int): CoordinatesUiState {
    val safePrecision = precision.coerceIn(0, MgrsCoordinate.MAX_PRECISION)
    val currentPoint = point
    return if (safePrecision == this.precision) {
        this
    } else if (currentPoint == null) {
        copy(precision = safePrecision)
    } else {
        val nextMgrs = MgrsConverter.toMgrsOrNull(currentPoint, safePrecision)?.format(spaced = true).orEmpty()
        copy(
            precision = safePrecision,
            inputText = if (inputMode == CoordinateInputMode.MGRS) nextMgrs else inputText,
            mgrs = nextMgrs,
            copiedCoordinate = null,
        )
    }
}
