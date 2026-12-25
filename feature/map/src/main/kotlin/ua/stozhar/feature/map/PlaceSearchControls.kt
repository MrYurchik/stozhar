package ua.stozhar.feature.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import ua.stozhar.core.ui.theme.StozharDimens

private const val PANEL_RADIUS_DP = 12
private const val PILL_RADIUS_DP = 24
private const val ROW_RADIUS_DP = 8

/**
 * Compact search pill that toggles the offline place search panel.
 */
@Composable
internal fun PlaceSearchPill(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description =
        if (expanded) {
            stringResource(R.string.map_search_close)
        } else {
            stringResource(R.string.map_search_open)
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
                .testTag("map_search_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.map_search_pill),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Expandable offline search panel supporting GeoNames UA settlements,
 * POI names (no address search in MVP), and WGS84 / MGRS coordinates.
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
internal fun PlaceSearchPanel(
    searchState: PlaceSearchState,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSelectResult: (PlaceSearchResult) -> Unit,
    onRetryImport: () -> Unit,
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
                .testTag("map_search_panel"),
    ) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text(text = stringResource(R.string.map_search_hint)) },
                trailingIcon = {
                    if (searchState.query.isNotEmpty()) {
                        TextButton(
                            onClick = onClearQuery,
                            modifier = Modifier.testTag("map_search_clear"),
                        ) {
                            Text(text = stringResource(R.string.map_search_clear))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("map_search_input"),
            )

            SettlementStatusBanner(
                status = searchState.settlementStatus,
                onRetryImport = onRetryImport,
            )

            when {
                searchState.lastError != null -> {
                    Text(
                        text = stringResource(R.string.map_search_error, searchState.lastError),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                searchState.query.isBlank() -> {
                    Text(
                        text = stringResource(R.string.map_search_empty_prompt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                searchState.isSearching -> {
                    Text(
                        text = stringResource(R.string.map_search_searching),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                searchState.results.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.map_search_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("map_search_empty"),
                    )
                }

                else -> {
                    searchState.results.forEachIndexed { index, result ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        PlaceSearchResultRow(
                            result = result,
                            onClick = { onSelectResult(result) },
                        )
                    }
                    if (searchState.results.any { it is PlaceSearchResult.Settlement }) {
                        Text(
                            text = stringResource(R.string.map_search_geonames_attribution),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettlementStatusBanner(
    status: SettlementImportStatus,
    onRetryImport: () -> Unit,
) {
    when (status) {
        SettlementImportStatus.Idle,
        is SettlementImportStatus.Ready,
        -> {
            Unit
        }

        SettlementImportStatus.Importing -> {
            Text(
                text = stringResource(R.string.map_search_settlements_importing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettlementImportStatus.PackMissing -> {
            Text(
                text = stringResource(R.string.map_search_settlements_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("map_search_settlements_missing"),
            )
        }

        is SettlementImportStatus.Error -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.map_search_settlements_error, status.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRetryImport) {
                    Text(text = stringResource(R.string.map_poi_retry))
                }
            }
        }
    }
}

@Composable
private fun PlaceSearchResultRow(
    result: PlaceSearchResult,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(ROW_RADIUS_DP.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.0f),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = StozharDimens.MinTouchTarget)
                .testTag("map_search_result_${result.stableKey}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = resultTitle(result),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = resultSubtitle(result),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun resultTitle(result: PlaceSearchResult): String =
    when (result) {
        is PlaceSearchResult.Coordinates -> result.formattedWgs84
        is PlaceSearchResult.Settlement -> result.name
        is PlaceSearchResult.PoiItem -> result.poi.name
    }

@Composable
private fun resultSubtitle(result: PlaceSearchResult): String =
    when (result) {
        is PlaceSearchResult.Coordinates -> {
            val kind =
                if (result.isMgrsInput) {
                    stringResource(R.string.map_search_kind_mgrs)
                } else {
                    stringResource(R.string.map_search_kind_coordinates)
                }
            if (result.formattedMgrs != null) {
                stringResource(R.string.map_search_coord_subtitle, kind, result.formattedMgrs)
            } else {
                kind
            }
        }

        is PlaceSearchResult.Settlement -> {
            val kind =
                when (result.featureCode) {
                    "PPLC" -> stringResource(R.string.map_search_kind_capital)
                    "PPLA" -> stringResource(R.string.map_search_kind_oblast_center)
                    else -> stringResource(R.string.map_search_kind_settlement)
                }
            if (result.population > 0L) {
                stringResource(R.string.map_search_settlement_subtitle, kind, result.population)
            } else {
                kind
            }
        }

        is PlaceSearchResult.PoiItem -> {
            stringResource(R.string.map_search_poi_subtitle, poiCategoryLabel(result.poi.category))
        }
    }
