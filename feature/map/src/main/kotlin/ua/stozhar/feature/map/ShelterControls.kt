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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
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
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind
import ua.stozhar.core.ui.theme.StozharDimens

private const val RADIUS_DP = 12
private const val PILL_RADIUS_DP = 24
private const val CHIP_RADIUS_DP = 8
private const val DIAMOND_SIZE_DP = 9
private const val DIAMOND_ROTATION_DEG = 45f

/** Compact pill that opens/closes the shelters layer panel. */
@Composable
internal fun ShelterPanelPill(
    shelterState: ShelterLayerState,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label =
        when {
            shelterState.status is ShelterLayerStatus.Ready &&
                shelterState.isLayerVisible &&
                shelterState.isViewportTruncated -> {
                stringResource(R.string.map_shelter_pill_count_capped, shelterState.visibleShelterCount)
            }

            shelterState.status is ShelterLayerStatus.Ready && shelterState.isLayerVisible -> {
                stringResource(R.string.map_shelter_pill_count, shelterState.visibleShelterCount)
            }

            else -> {
                stringResource(R.string.map_shelter_pill)
            }
        }
    val description =
        if (expanded) {
            stringResource(R.string.map_shelter_close_filters)
        } else {
            stringResource(R.string.map_shelter_open_filters)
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
            modifier
                .heightIn(min = StozharDimens.MinTouchTarget)
                .semantics { contentDescription = description }
                .testTag("shelter_panel_toggle"),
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

/** Collapsible shelters panel with disclaimer, filters, source dates, refresh and nearest list. */
@Suppress("LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShelterFilterPanel(
    shelterState: ShelterLayerState,
    onToggleLayer: () -> Unit,
    onToggleKind: (ShelterKind) -> Unit,
    onSelectShelter: (Shelter) -> Unit,
    onRefresh: () -> Unit,
    panelMaxHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(RADIUS_DP),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .heightIn(max = panelMaxHeight)
                .testTag("shelter_filter_panel"),
    ) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShelterDisclaimerBanner()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ShelterToggleChip(
                    label = stringResource(R.string.map_shelter_layer_toggle),
                    selected = shelterState.isLayerVisible,
                    dotColor = null,
                    onClick = onToggleLayer,
                    testTag = "shelter_layer_toggle",
                )
                if (shelterState.isLayerVisible) {
                    ShelterDefaults.FILTER_KINDS.forEach { kind ->
                        ShelterToggleChip(
                            label = shelterKindLabel(kind),
                            selected = kind in shelterState.enabledKinds,
                            dotColor = ShelterKindColors.colorFor(kind),
                            onClick = { onToggleKind(kind) },
                            testTag = "shelter_filter_${kind.name}",
                        )
                    }
                }
            }
            ShelterStatusSection(shelterState = shelterState, onRefresh = onRefresh)
            ShelterSourcesSummary(sources = shelterState.sources)
            if (shelterState.isLayerVisible) {
                ShelterNearestList(shelterState = shelterState, onSelectShelter = onSelectShelter)
            }
        }
    }
}

@Composable
private fun ShelterDisclaimerBanner() {
    Surface(
        shape = RoundedCornerShape(CHIP_RADIUS_DP),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth().testTag("shelter_disclaimer_banner"),
    ) {
        Text(
            text = stringResource(R.string.map_shelter_disclaimer_banner),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ShelterToggleChip(
    label: String,
    selected: Boolean,
    dotColor: Int?,
    onClick: () -> Unit,
    testTag: String,
) {
    val stateText = stringResource(if (selected) R.string.map_poi_filter_on else R.string.map_poi_filter_off)
    val container =
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    val content =
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor =
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(PILL_RADIUS_DP),
        color = container,
        contentColor = content,
        border = BorderStroke(width = 1.dp, color = borderColor),
        modifier =
            Modifier
                .heightIn(min = StozharDimens.MinTouchTarget)
                .semantics { stateDescription = stateText }
                .testTag(testTag),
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
                            .size(DIAMOND_SIZE_DP.dp)
                            .rotate(DIAMOND_ROTATION_DEG)
                            .background(Color(dotColor)),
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
}

@Composable
private fun ShelterStatusSection(
    shelterState: ShelterLayerState,
    onRefresh: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().testTag("shelter_status"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (val status = shelterState.status) {
            ShelterLayerStatus.Idle -> {
                // No status text before initial load.
            }

            ShelterLayerStatus.Updating -> {
                ShelterStatusText(stringResource(R.string.map_shelter_status_updating))
            }

            ShelterLayerStatus.Empty -> {
                ShelterStatusText(stringResource(R.string.map_shelter_status_empty))
            }

            is ShelterLayerStatus.Error -> {
                Text(
                    text = stringResource(R.string.map_shelter_status_error, status.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            is ShelterLayerStatus.Ready -> {
                ShelterReadyStatus(shelterState = shelterState, status = status)
            }
        }
        TextButton(
            onClick = onRefresh,
            enabled = shelterState.status !is ShelterLayerStatus.Updating,
            modifier =
                Modifier
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .testTag("shelter_refresh"),
        ) {
            Text(text = stringResource(R.string.map_shelter_refresh))
        }
    }
}

@Composable
private fun ShelterReadyStatus(
    shelterState: ShelterLayerState,
    status: ShelterLayerStatus.Ready,
) {
    val text =
        when {
            !shelterState.isLayerVisible -> {
                stringResource(R.string.map_shelter_status_layer_hidden)
            }

            shelterState.visibleShelterCount == 0 -> {
                stringResource(R.string.map_shelter_status_no_match)
            }

            shelterState.isViewportTruncated -> {
                stringResource(R.string.map_shelter_status_ready_capped, shelterState.visibleShelterCount)
            }

            else -> {
                stringResource(R.string.map_shelter_status_ready, shelterState.visibleShelterCount)
            }
        }
    ShelterStatusText(text)
    if (status.mergedDuplicateCount > 0) {
        ShelterStatusText(
            stringResource(R.string.map_shelter_status_merged, status.mergedDuplicateCount),
        )
    }
    val failedCount = shelterState.sources.count { it.isError }
    if (failedCount > 0) {
        Text(
            text = stringResource(R.string.map_shelter_status_partial_failure, failedCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("shelter_partial_failure"),
        )
    }
}

@Composable
private fun ShelterSourcesSummary(sources: List<ShelterSourceSummary>) {
    if (sources.isEmpty()) return
    Text(
        text = stringResource(R.string.map_shelter_sources_title),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() },
    )
    sources.forEach { summary ->
        val errorReason = summary.errorReason
        val errorFlag = errorReason?.let { stringResource(R.string.map_shelter_flag_error, it) }
        val flags =
            buildList {
                if (summary.isStale) add(stringResource(R.string.map_shelter_flag_stale))
                if (summary.isMonitoringSnapshot) add(stringResource(R.string.map_shelter_flag_monitoring))
                if (errorFlag != null) add(errorFlag)
            }.joinToString(" · ")
        val line =
            when {
                summary.isError && summary.recordCount <= 0 -> {
                    stringResource(
                        R.string.map_shelter_source_summary_line_error,
                        summary.name,
                        errorFlag ?: stringResource(R.string.map_shelter_flag_error, summary.lastStatus.orEmpty()),
                    )
                }

                flags.isEmpty() -> {
                    stringResource(
                        R.string.map_shelter_source_summary_line,
                        summary.name,
                        summary.datasetDate,
                        summary.recordCount,
                    )
                }

                else -> {
                    stringResource(
                        R.string.map_shelter_source_summary_line_flagged,
                        summary.name,
                        summary.datasetDate,
                        summary.recordCount,
                        flags,
                    )
                }
            }
        Text(
            text = line,
            style = MaterialTheme.typography.labelSmall,
            color =
                if (summary.isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
    }
}

@Composable
private fun ShelterNearestList(
    shelterState: ShelterLayerState,
    onSelectShelter: (Shelter) -> Unit,
) {
    val nearest = shelterState.nearest.take(ShelterDefaults.PANEL_NEAREST_LIMIT)
    if (nearest.isEmpty()) return
    Text(
        text = stringResource(R.string.map_shelter_nearest_title),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() },
    )
    nearest.forEach { item ->
        Surface(
            onClick = { onSelectShelter(item.shelter) },
            shape = RoundedCornerShape(CHIP_RADIUS_DP),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .testTag("shelter_nearest_item"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(DIAMOND_SIZE_DP.dp)
                            .rotate(DIAMOND_ROTATION_DEG)
                            .background(Color(ShelterKindColors.colorFor(item.shelter.kind))),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shelterTitle(item.shelter),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "[${shelterKindLabel(item.shelter.kind)}] ${formatPoiDistance(item.distanceMeters)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelterStatusText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
