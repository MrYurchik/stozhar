package ua.stozhar.feature.tools.compass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.stozhar.feature.tools.R
import kotlin.math.cos
import kotlin.math.sin

private const val FULL_DEGREES = 360
private const val TICK_STEP_DEGREES = 5
private const val MAJOR_TICK_STEP_DEGREES = 30
private const val CARDINAL_STEP_DEGREES = 90
private const val NORTH_ANGLE_DEGREES = 0
private const val NORTH_TOP_OFFSET_DEGREES = 90
private const val RING_RADIUS_RATIO = 0.44f
private const val OUTER_TICK_OFFSET = 0.94f
private const val MINOR_TICK_INNER_RATIO = 0.87f
private const val MAJOR_TICK_INNER_RATIO = 0.80f
private const val NORTH_POINTER_LENGTH_RATIO = 0.24f
private const val NORTH_POINTER_HALF_WIDTH_RATIO = 0.08f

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

    val ringColor = MaterialTheme.colorScheme.outlineVariant
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val majorTickColor = MaterialTheme.colorScheme.onBackground
    val northColor = MaterialTheme.colorScheme.primary
    val lubberColor = MaterialTheme.colorScheme.error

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

            drawCircle(
                color = ringColor,
                radius = radius,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )

            rotate(degrees = -azimuthDegrees, pivot = center) {
                drawDegreeTicks(
                    center = center,
                    radius = radius,
                    minorColor = tickColor,
                    majorColor = majorTickColor,
                    northColor = northColor,
                )
                drawNorthMarker(
                    center = center,
                    radius = radius,
                    color = northColor,
                )
            }

            // Fixed lubber line at the top showing where the device points.
            drawLine(
                color = lubberColor,
                start = Offset(center.x, center.y - radius - 14.dp.toPx()),
                end = Offset(center.x, center.y - radius + 10.dp.toPx()),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(color = majorTickColor, radius = 4.dp.toPx(), center = center)
        }

        CompassCardinalGuides(modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun CompassCardinalGuides(modifier: Modifier = Modifier) {
    // Subtle fixed cardinal guide around the dial keeps text readable at 200% font scale.
    Box(modifier = modifier) {
        Text(
            text = stringResource(R.string.compass_dir_n),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 44.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.compass_dir_s),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.compass_dir_e),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 44.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.compass_dir_w),
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 44.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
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
