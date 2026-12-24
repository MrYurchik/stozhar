package ua.stozhar.feature.tools.compass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import ua.stozhar.feature.tools.R
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val FULL_DEGREES = 360
private const val TICK_STEP_DEGREES = 5
private const val MAJOR_TICK_STEP_DEGREES = 30
private const val CARDINAL_STEP_DEGREES = 90
private const val NORTH_ANGLE_DEGREES = 0
private const val EAST_ANGLE_DEGREES = 90
private const val SOUTH_ANGLE_DEGREES = 180
private const val WEST_ANGLE_DEGREES = 270
private const val NORTH_TOP_OFFSET_DEGREES = 90
private const val RING_RADIUS_RATIO = 0.44f
private const val OUTER_TICK_OFFSET = 0.94f
private const val MINOR_TICK_INNER_RATIO = 0.87f
private const val MAJOR_TICK_INNER_RATIO = 0.80f
private const val NORTH_POINTER_LENGTH_RATIO = 0.24f
private const val NORTH_POINTER_HALF_WIDTH_RATIO = 0.08f
private const val NORTH_POINTER_BASE_RATIO = OUTER_TICK_OFFSET - NORTH_POINTER_LENGTH_RATIO
private const val MIN_CARDINAL_LABEL_RADIUS_RATIO = 0.32f
private const val PREFERRED_CARDINAL_LABEL_RADIUS_RATIO = 0.54f

/**
 * Pure-black OLED compass rose that rotates smoothly against a fixed top lubber
 * marker indicating the device heading.
 */
@Composable
fun CompassDial(
    azimuthDegrees: Float,
    cardinal: CardinalDirection,
    modifier: Modifier = Modifier,
) {
    val displayDegrees = CompassMath.formatAzimuthDegrees(azimuthDegrees)
    val directionName = stringResource(cardinal.fullLabelRes())
    val dialDescription = stringResource(R.string.compass_azimuth_content_description, displayDegrees, directionName)

    val colors =
        CompassDialColors(
            ring = MaterialTheme.colorScheme.outlineVariant,
            tick = MaterialTheme.colorScheme.onSurfaceVariant,
            majorTick = MaterialTheme.colorScheme.onBackground,
            north = MaterialTheme.colorScheme.primary,
            lubber = MaterialTheme.colorScheme.error,
        )

    val textMeasurer = rememberTextMeasurer()
    val cardinalLabels = rememberCardinalDialLabels(northColor = colors.north, otherColor = colors.majorTick)

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .sizeIn(maxWidth = 300.dp, maxHeight = 300.dp)
                .aspectRatio(1f)
                .semantics(mergeDescendants = true) {
                    contentDescription = dialDescription
                },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension * RING_RADIUS_RATIO
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCompassFace(
                center = center,
                radius = radius,
                azimuthDegrees = azimuthDegrees,
                textMeasurer = textMeasurer,
                cardinalLabels = cardinalLabels,
                colors = colors,
            )
        }
    }
}

private data class CompassDialColors(
    val ring: Color,
    val tick: Color,
    val majorTick: Color,
    val north: Color,
    val lubber: Color,
)

@Suppress("LongParameterList")
private fun DrawScope.drawCompassFace(
    center: Offset,
    radius: Float,
    azimuthDegrees: Float,
    textMeasurer: TextMeasurer,
    cardinalLabels: List<CardinalDialLabel>,
    colors: CompassDialColors,
) {
    drawCircle(
        color = colors.ring,
        radius = radius,
        center = center,
        style = Stroke(width = 2.dp.toPx()),
    )
    rotate(degrees = -azimuthDegrees, pivot = center) {
        drawDegreeTicks(
            center = center,
            radius = radius,
            minorColor = colors.tick,
            majorColor = colors.majorTick,
            northColor = colors.north,
        )
        drawNorthMarker(center = center, radius = radius, color = colors.north)
    }
    drawCardinalLabels(
        textMeasurer = textMeasurer,
        labels = cardinalLabels,
        azimuthDegrees = azimuthDegrees,
        center = center,
        radius = radius,
    )
    // Fixed lubber line at the top showing where the device points.
    drawLine(
        color = colors.lubber,
        start = Offset(center.x, center.y - radius - 14.dp.toPx()),
        end = Offset(center.x, center.y - radius + 10.dp.toPx()),
        strokeWidth = 4.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawCircle(color = colors.majorTick, radius = 4.dp.toPx(), center = center)
}

private data class CardinalDialLabel(
    val degrees: Int,
    val text: String,
    val style: androidx.compose.ui.text.TextStyle,
)

@Composable
private fun rememberCardinalDialLabels(
    northColor: Color,
    otherColor: Color,
): List<CardinalDialLabel> {
    val northStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = northColor)
    val otherCardinalStyle = MaterialTheme.typography.titleSmall.copy(color = otherColor)
    return listOf(
        CardinalDialLabel(NORTH_ANGLE_DEGREES, stringResource(R.string.compass_dir_n), northStyle),
        CardinalDialLabel(EAST_ANGLE_DEGREES, stringResource(R.string.compass_dir_e), otherCardinalStyle),
        CardinalDialLabel(SOUTH_ANGLE_DEGREES, stringResource(R.string.compass_dir_s), otherCardinalStyle),
        CardinalDialLabel(WEST_ANGLE_DEGREES, stringResource(R.string.compass_dir_w), otherCardinalStyle),
    )
}

private fun DrawScope.drawCardinalLabels(
    textMeasurer: TextMeasurer,
    labels: List<CardinalDialLabel>,
    azimuthDegrees: Float,
    center: Offset,
    radius: Float,
) {
    val measured = labels.map { label -> label to textMeasurer.measure(text = label.text, style = label.style) }
    val maxHalfExtent =
        measured.maxOf { (_, layout) ->
            max(layout.size.width, layout.size.height) / 2f
        }
    val maxSafeRadius = radius * NORTH_POINTER_BASE_RATIO - maxHalfExtent - 6.dp.toPx()
    val minSafeRadius = radius * MIN_CARDINAL_LABEL_RADIUS_RATIO
    val labelRadius =
        minOf(radius * PREFERRED_CARDINAL_LABEL_RADIUS_RATIO, maxSafeRadius)
            .coerceAtLeast(minSafeRadius)

    measured.forEach { (label, layout) ->
        drawUprightCardinalLabel(
            layout = layout,
            degrees = label.degrees,
            azimuthDegrees = azimuthDegrees,
            center = center,
            labelRadius = labelRadius,
        )
    }
}

private fun DrawScope.drawUprightCardinalLabel(
    layout: TextLayoutResult,
    degrees: Int,
    azimuthDegrees: Float,
    center: Offset,
    labelRadius: Float,
) {
    val radians = Math.toRadians((degrees - azimuthDegrees - NORTH_TOP_OFFSET_DEGREES).toDouble())
    val labelCenterX = center.x + (labelRadius * cos(radians)).toFloat()
    val labelCenterY = center.y + (labelRadius * sin(radians)).toFloat()
    val topLeft =
        Offset(
            x = labelCenterX - layout.size.width / 2f,
            y = labelCenterY - layout.size.height / 2f,
        )
    drawText(textLayoutResult = layout, topLeft = topLeft)
}

private fun DrawScope.drawDegreeTicks(
    center: Offset,
    radius: Float,
    minorColor: Color,
    majorColor: Color,
    northColor: Color,
) {
    var degree = 0
    while (degree < FULL_DEGREES) {
        val isMajor = degree % MAJOR_TICK_STEP_DEGREES == 0
        val isCardinal = degree % CARDINAL_STEP_DEGREES == 0
        val isNorth = degree == NORTH_ANGLE_DEGREES

        val radians = Math.toRadians((degree - NORTH_TOP_OFFSET_DEGREES).toDouble())
        val outerRadius = radius * OUTER_TICK_OFFSET
        val innerRadius =
            radius * if (isMajor) MAJOR_TICK_INNER_RATIO else MINOR_TICK_INNER_RATIO

        val start =
            Offset(
                x = center.x + (innerRadius * cos(radians)).toFloat(),
                y = center.y + (innerRadius * sin(radians)).toFloat(),
            )
        val end =
            Offset(
                x = center.x + (outerRadius * cos(radians)).toFloat(),
                y = center.y + (outerRadius * sin(radians)).toFloat(),
            )

        val tickColor =
            when {
                isNorth -> northColor
                isCardinal || isMajor -> majorColor
                else -> minorColor
            }
        val strokeWidth =
            when {
                isNorth -> 4.dp.toPx()
                isCardinal -> 3.dp.toPx()
                isMajor -> 2.dp.toPx()
                else -> 1.dp.toPx()
            }

        drawLine(
            color = tickColor,
            start = start,
            end = end,
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        degree += TICK_STEP_DEGREES
    }
}

private fun DrawScope.drawNorthMarker(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val tipY = center.y - radius * OUTER_TICK_OFFSET
    val baseY = tipY + radius * NORTH_POINTER_LENGTH_RATIO
    val halfWidth = radius * NORTH_POINTER_HALF_WIDTH_RATIO

    val triangle =
        Path().apply {
            moveTo(center.x, tipY)
            lineTo(center.x - halfWidth, baseY)
            lineTo(center.x + halfWidth, baseY)
            close()
        }
    drawPath(path = triangle, color = color)
}
