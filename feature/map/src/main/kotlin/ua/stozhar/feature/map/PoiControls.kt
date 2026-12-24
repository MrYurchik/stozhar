package ua.stozhar.feature.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory
import ua.stozhar.core.ui.theme.StozharDimens

private const val RADIUS_DP = 12
private const val PILL_RADIUS_DP = 24
private const val CHIP_RADIUS_DP = 8
private const val CATEGORY_DOT_SIZE_DP = 10

/**
 * Compact POI pill that expands into the layer toggle, category filters,
 * import status and the nearest POIs list.
 *
 * Expansion state is hoisted so the map viewport can hide controls that would
 * otherwise overlap the panel and keep the detail card out of its way.
 */
@Suppress("LongParameterList")
@Composable
internal fun PoiControls(
    poiState: PoiLayerState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onTogglePoiLayer: () -> Unit,
    onToggleCategory: (PoiCategory) -> Unit,
    onSelectPoi: (Poi) -> Unit,
    onRetryImport: () -> Unit,
    panelMaxHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PoiPanelPill(
            poiState = poiState,
            expanded = expanded,
            onToggle = { onExpandedChange(!expanded) },
        )
        if (expanded) {
            PoiFilterPanel(
                poiState = poiState,
                onToggleLayer = onTogglePoiLayer,
                onToggleCategory = onToggleCategory,
                onSelectPoi = onSelectPoi,
                onRetryImport = onRetryImport,
                panelMaxHeight = panelMaxHeight,
            )
        }
    }
}

@Composable
private fun PoiPanelPill(
    poiState: PoiLayerState,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val label =
        when {
            poiState.status is PoiLayerStatus.Ready && poiState.isLayerVisible && poiState.isViewportTruncated -> {
                stringResource(R.string.map_poi_pill_count_capped, poiState.visiblePoiCount)
            }

            poiState.status is PoiLayerStatus.Ready && poiState.isLayerVisible -> {
                stringResource(R.string.map_poi_pill_count, poiState.visiblePoiCount)
            }

            else -> {
                stringResource(R.string.map_poi_pill)
            }
        }
    val description =
        if (expanded) {
            stringResource(R.string.map_poi_close_filters)
        } else {
            stringResource(R.string.map_poi_open_filters)
        }
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(RADIUS_DP),
        color =
            if (expanded) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)
            },
        contentColor =
            if (expanded) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        modifier =
            Modifier
                .heightIn(min = StozharDimens.MinTouchTarget)
                .semantics { contentDescription = description }
                .testTag("poi_panel_toggle"),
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

@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PoiFilterPanel(
    poiState: PoiLayerState,
    onToggleLayer: () -> Unit,
    onToggleCategory: (PoiCategory) -> Unit,
    onSelectPoi: (Poi) -> Unit,
    onRetryImport: () -> Unit,
    panelMaxHeight: Dp,
) {
    Surface(
        shape = RoundedCornerShape(RADIUS_DP),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = panelMaxHeight)
                .testTag("poi_filter_panel"),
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PoiToggleChip(
                    label = stringResource(R.string.map_poi_layer_toggle),
                    selected = poiState.isLayerVisible,
                    dotColor = null,
                    onClick = onToggleLayer,
                    testTag = "poi_layer_toggle",
                )
                if (poiState.isLayerVisible) {
                    PoiDefaults.FILTER_CATEGORIES.forEach { category ->
                        PoiToggleChip(
                            label = poiCategoryLabel(category),
                            selected = category in poiState.enabledCategories,
                            dotColor = PoiCategoryColors.colorFor(category),
                            onClick = { onToggleCategory(category) },
                            testTag = "poi_filter_${category.name}",
                        )
                    }
                }
            }
            PoiStatusRow(poiState = poiState, onRetryImport = onRetryImport)
            if (poiState.isLayerVisible) {
                PoiNearestList(poiState = poiState, onSelectPoi = onSelectPoi)
            }
        }
    }
}

@Composable
private fun PoiToggleChip(
    label: String,
    selected: Boolean,
    dotColor: Int?,
    onClick: () -> Unit,
    testTag: String,
) {
    val stateText =
        if (selected) {
            stringResource(R.string.map_poi_filter_on)
        } else {
            stringResource(R.string.map_poi_filter_off)
        }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(PILL_RADIUS_DP),
        color =
            if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        contentColor =
            if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        border =
            BorderStroke(
                width = 1.dp,
                color =
                    if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
            ),
        modifier =
            Modifier
                .heightIn(min = StozharDimens.MinTouchTarget)
                .semantics { stateDescription = stateText }
                .testTag(testTag),
    ) {
        PoiChipContent(label = label, dotColor = dotColor)
    }
}

@Composable
private fun PoiChipContent(
    label: String,
    dotColor: Int?,
) {
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotColor != null) {
            Box(
                modifier =
                    Modifier
                        .size(CATEGORY_DOT_SIZE_DP.dp)
                        .background(Color(dotColor), CircleShape),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PoiStatusRow(
    poiState: PoiLayerState,
    onRetryImport: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().testTag("poi_status"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (val status = poiState.status) {
            PoiLayerStatus.Idle -> {
                // No status line until the pack import starts.
            }

            PoiLayerStatus.Importing -> {
                PoiStatusText(stringResource(R.string.map_poi_status_importing))
            }

            PoiLayerStatus.PackMissing -> {
                PoiStatusText(stringResource(R.string.map_poi_status_pack_missing))
            }

            is PoiLayerStatus.Error -> {
                Text(
                    text = stringResource(R.string.map_poi_status_error, status.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(
                    onClick = onRetryImport,
                    modifier =
                        Modifier
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("poi_retry"),
                ) {
                    Text(text = stringResource(R.string.map_poi_retry))
                }
            }

            is PoiLayerStatus.Ready -> {
                PoiStatusText(resolveReadyStatusText(poiState))
            }
        }
    }
}

@Composable
private fun resolveReadyStatusText(poiState: PoiLayerState): String =
    when {
        !poiState.isLayerVisible -> stringResource(R.string.map_poi_status_layer_hidden)
        poiState.visiblePoiCount == 0 -> stringResource(R.string.map_poi_status_empty)
        poiState.isViewportTruncated -> stringResource(R.string.map_poi_status_ready_capped, poiState.visiblePoiCount)
        else -> stringResource(R.string.map_poi_status_ready, poiState.visiblePoiCount)
    }

@Composable
private fun PoiStatusText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PoiNearestList(
    poiState: PoiLayerState,
    onSelectPoi: (Poi) -> Unit,
) {
    val nearest = poiState.nearest.take(PoiDefaults.PANEL_NEAREST_LIMIT)
    if (nearest.isEmpty()) return
    Text(
        text = stringResource(R.string.map_poi_nearest_title),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() },
    )
    nearest.forEach { item ->
        Surface(
            onClick = { onSelectPoi(item.poi) },
            shape = RoundedCornerShape(CHIP_RADIUS_DP),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .testTag("poi_nearest_item"),
        ) {
            PoiNearestRow(poi = item.poi, distanceMeters = item.distanceMeters)
        }
    }
}

@Composable
private fun PoiNearestRow(
    poi: Poi,
    distanceMeters: Double,
) {
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(CATEGORY_DOT_SIZE_DP.dp)
                    .background(Color(PoiCategoryColors.colorFor(poi.category)), CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = poiTitle(poi),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "[${poiCategoryLabel(poi.category)}] ${formatPoiDistance(distanceMeters)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
