package ua.stozhar.feature.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.ui.theme.StozharDimens
import java.util.Locale
import kotlin.math.roundToInt

private const val PANEL_RADIUS_DP = 12
private const val PILL_RADIUS_DP = 24
private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60L
private const val ROUTE_METERS_PER_KILOMETER = 1000.0

/** Compact pill toggling the offline BRouter routing panel. */
@Composable
internal fun RoutePanelPill(
    routingState: RoutingState,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val readyRoute = (routingState.status as? RouteStatus.Ready)?.route
    val label =
        if (readyRoute != null) {
            stringResource(R.string.map_route_pill_distance, formatRouteDistance(readyRoute.distanceMeters))
        } else {
            stringResource(R.string.map_route_pill)
        }
    val description =
        if (expanded) {
            stringResource(R.string.map_route_close)
        } else {
            stringResource(R.string.map_route_open)
        }
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(PILL_RADIUS_DP.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = if (expanded) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier =
            modifier
                .heightIn(min = StozharDimens.MinTouchTarget)
                .semantics { contentDescription = description }
                .testTag("map_route_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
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

/** Instruction bar shown while tapping the map to pick route start or end. */
@Composable
internal fun RoutePickModeBar(
    target: RoutePointTarget,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message =
        if (target == RoutePointTarget.START) {
            stringResource(R.string.map_route_pick_start_hint)
        } else {
            stringResource(R.string.map_route_pick_end_hint)
        }
    Surface(
        shape = RoundedCornerShape(PANEL_RADIUS_DP.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .testTag("map_route_pick_bar"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onCancel,
                modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.map_manual_pin_cancel))
            }
        }
    }
}

/** Expandable offline routing panel with foot/car profile switch and segment status. */
@Suppress("LongMethod", "LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoutePanel(
    routingState: RoutingState,
    currentPosition: GeoPoint?,
    onSelectProfile: (RouteProfile) -> Unit,
    onPickStartOnMap: () -> Unit,
    onPickEndOnMap: () -> Unit,
    onUseCurrentPositionAsStart: () -> Unit,
    onSwapEndpoints: () -> Unit,
    onClearRoute: () -> Unit,
    panelMaxHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(PANEL_RADIUS_DP.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .heightIn(max = panelMaxHeight)
                .testTag("map_route_panel"),
    ) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = routingState.profile == RouteProfile.FOOT,
                    onClick = { onSelectProfile(RouteProfile.FOOT) },
                    label = { Text(text = stringResource(R.string.map_route_profile_foot)) },
                    modifier =
                        Modifier
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("map_route_profile_foot"),
                )
                FilterChip(
                    selected = routingState.profile == RouteProfile.CAR,
                    onClick = { onSelectProfile(RouteProfile.CAR) },
                    label = { Text(text = stringResource(R.string.map_route_profile_car)) },
                    modifier =
                        Modifier
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("map_route_profile_car"),
                )
            }

            Text(
                text =
                    stringResource(
                        R.string.map_route_segments_count,
                        routingState.installedTiles.size,
                        BRouterTiles.ukraineTiles.size,
                    ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("map_route_segments_count"),
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            RouteEndpointRow(
                label = stringResource(R.string.map_route_start_label),
                point = routingState.start,
                onPickOnMap = onPickStartOnMap,
                pickTestTag = "map_route_pick_start",
            )
            if (currentPosition != null) {
                TextButton(
                    onClick = onUseCurrentPositionAsStart,
                    modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.map_route_use_my_location))
                }
            }
            RouteEndpointRow(
                label = stringResource(R.string.map_route_end_label),
                point = routingState.end,
                onPickOnMap = onPickEndOnMap,
                pickTestTag = "map_route_pick_end",
            )

            if (routingState.start != null || routingState.end != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (routingState.start != null && routingState.end != null) {
                        TextButton(
                            onClick = onSwapEndpoints,
                            modifier =
                                Modifier
                                    .heightIn(min = StozharDimens.MinTouchTarget)
                                    .testTag("map_route_swap"),
                        ) {
                            Text(text = stringResource(R.string.map_route_swap))
                        }
                    }
                    TextButton(
                        onClick = onClearRoute,
                        modifier =
                            Modifier
                                .heightIn(min = StozharDimens.MinTouchTarget)
                                .testTag("map_route_clear"),
                    ) {
                        Text(text = stringResource(R.string.map_route_clear))
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            RouteStatusSection(status = routingState.status)
        }
    }
}

@Composable
private fun RouteEndpointRow(
    label: String,
    point: GeoPoint?,
    onPickOnMap: () -> Unit,
    pickTestTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = point?.let(::formatCoordinates) ?: stringResource(R.string.map_route_point_unset),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = onPickOnMap,
            modifier =
                Modifier
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .testTag(pickTestTag),
        ) {
            Text(text = stringResource(R.string.map_route_pick_on_map))
        }
    }
}

@Composable
private fun RouteStatusSection(status: RouteStatus) {
    when (status) {
        RouteStatus.Idle -> {
            Text(
                text = stringResource(R.string.map_route_idle_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        RouteStatus.Calculating -> {
            Text(
                text = stringResource(R.string.map_route_calculating),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("map_route_calculating"),
            )
        }

        is RouteStatus.Ready -> {
            ReadyRouteSummary(route = status.route)
        }

        is RouteStatus.MissingSegment -> {
            val tilesLabel = status.missingTileNames.joinToString(separator = ", ") { "$it.rd5" }
            Text(
                text = stringResource(R.string.map_route_missing_segment, tilesLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier =
                    Modifier
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("map_route_missing_segment"),
            )
        }

        is RouteStatus.Error -> {
            Text(
                text = stringResource(R.string.map_route_error, status.message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier =
                    Modifier
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("map_route_error"),
            )
        }
    }
}

@Composable
private fun ReadyRouteSummary(route: ComputedRoute) {
    val profileLabel =
        if (route.profile == RouteProfile.FOOT) {
            stringResource(R.string.map_route_profile_foot)
        } else {
            stringResource(R.string.map_route_profile_car)
        }
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.testTag("map_route_summary"),
    ) {
        Text(
            text =
                stringResource(
                    R.string.map_route_summary,
                    formatRouteDistance(route.distanceMeters),
                    formatRouteDuration(route.durationSeconds),
                    profileLabel,
                ),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        if (route.ascentMeters > 0.0) {
            Text(
                text = stringResource(R.string.map_route_ascent, route.ascentMeters.roundToInt()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.map_route_attribution),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun formatRouteDistance(distanceMeters: Double): String =
    if (distanceMeters < ROUTE_METERS_PER_KILOMETER) {
        stringResource(R.string.map_poi_distance_meters, distanceMeters.roundToInt())
    } else {
        val formatted = String.format(Locale.ROOT, "%.1f", distanceMeters / ROUTE_METERS_PER_KILOMETER)
        stringResource(R.string.map_poi_distance_kilometers, formatted)
    }

@Composable
private fun formatRouteDuration(seconds: Long): String {
    val totalMinutes = (seconds / SECONDS_PER_MINUTE).coerceAtLeast(1L)
    val hours = totalMinutes / MINUTES_PER_HOUR
    val minutes = totalMinutes % MINUTES_PER_HOUR
    return if (hours > 0L) {
        stringResource(R.string.map_route_duration_hm, hours, minutes)
    } else {
        stringResource(R.string.map_route_duration_m, minutes)
    }
}
