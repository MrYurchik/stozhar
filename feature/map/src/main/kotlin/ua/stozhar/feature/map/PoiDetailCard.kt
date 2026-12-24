package ua.stozhar.feature.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.stozhar.core.database.search.NearestPoiSearch
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.ui.theme.StozharDimens

private const val DETAIL_DOT_SIZE_DP = 12

/** Bottom detail card for a selected POI with distance, contact fields and actions. */
@Composable
internal fun PoiDetailCard(
    poi: Poi,
    position: GeoPoint?,
    onShowOnMap: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val categoryLabel = poiCategoryLabel(poi.category)
    val distanceMeters = position?.let { origin -> NearestPoiSearch.haversineMeters(origin, poi.location) }
    Surface(
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.fillMaxWidth().testTag("poi_detail_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PoiDetailHeader(poi = poi, categoryLabel = categoryLabel)
            if (distanceMeters != null) {
                PoiDetailLine(stringResource(R.string.map_poi_detail_distance, formatPoiDistance(distanceMeters)))
            }
            PoiDetailContactLines(poi)
            PoiDetailSource(sourceId = poi.sourceId)
            PoiDetailActions(onShowOnMap = onShowOnMap, onClose = onClose)
        }
    }
}

@Composable
internal fun BoxScope.PoiDetailOverlay(
    poiState: PoiLayerState,
    positionState: PositionState,
    actions: MapScreenActions,
) {
    val poi = poiState.selectedPoi ?: return
    PoiDetailCard(
        poi = poi,
        position = positionState.effectivePosition,
        onShowOnMap = { actions.onShowPoiOnMap(poi) },
        onClose = actions.onClosePoiDetails,
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 12.dp, end = 12.dp, bottom = 148.dp),
    )
}

@Composable
private fun PoiDetailHeader(
    poi: Poi,
    categoryLabel: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(DETAIL_DOT_SIZE_DP.dp)
                    .background(Color(PoiCategoryColors.colorFor(poi.category)), CircleShape),
        )
        Text(
            text = poiTitle(poi),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
    }
    Text(
        text = categoryLabel,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PoiDetailContactLines(poi: Poi) {
    poi.address?.takeIf { it.isNotBlank() }?.let { address ->
        PoiDetailLine(stringResource(R.string.map_poi_detail_address, address))
    }
    poi.phone?.takeIf { it.isNotBlank() }?.let { phone ->
        PoiDetailLine(stringResource(R.string.map_poi_detail_phone, phone))
    }
    poi.openingHours?.takeIf { it.isNotBlank() }?.let { hours ->
        PoiDetailLine(stringResource(R.string.map_poi_detail_hours, hours))
    }
}

@Composable
private fun PoiDetailSource(sourceId: String?) {
    val sourceLabel =
        if (sourceId == PoiDefaults.SOURCE_ID) {
            stringResource(R.string.map_poi_source_osm)
        } else {
            sourceId?.takeIf { it.isNotBlank() } ?: stringResource(R.string.map_poi_source_unknown)
        }
    Text(
        text = stringResource(R.string.map_poi_detail_source, sourceLabel),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PoiDetailActions(
    onShowOnMap: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onShowOnMap,
            modifier =
                Modifier
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .testTag("poi_show_on_map"),
        ) {
            Text(text = stringResource(R.string.map_poi_show_on_map))
        }
        TextButton(
            onClick = onClose,
            modifier =
                Modifier
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .testTag("poi_close"),
        ) {
            Text(text = stringResource(R.string.map_poi_close))
        }
    }
}

@Composable
private fun PoiDetailLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}
