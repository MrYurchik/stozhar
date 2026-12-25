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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.stozhar.core.database.search.NearestPoiSearch
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.ui.theme.StozharDimens
import kotlin.math.roundToInt

private const val DETAIL_DIAMOND_SIZE_DP = 11
private const val DIAMOND_ROTATION_DEG = 45f

/**
 * Bottom detail card for a selected shelter showing details, source,
 * dataset date, merged provenance and the mandatory availability warning.
 */
@Composable
internal fun ShelterDetailCard(
    shelter: Shelter,
    position: GeoPoint?,
    onShowOnMap: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val distanceMeters = position?.let { origin -> NearestPoiSearch.haversineMeters(origin, shelter.location) }
    Surface(
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.fillMaxWidth().testTag("shelter_detail_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ShelterDetailHeader(shelter)
            if (distanceMeters != null) {
                ShelterDetailLine(stringResource(R.string.map_poi_detail_distance, formatPoiDistance(distanceMeters)))
            }
            ShelterDetailAttributes(shelter)
            ShelterDetailProvenance(shelter)
            Text(
                text = stringResource(R.string.map_shelter_verify_warning),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 2.dp).testTag("shelter_verify_warning"),
            )
            ShelterDetailActions(onShowOnMap = onShowOnMap, onClose = onClose)
        }
    }
}

@Composable
internal fun BoxScope.ShelterDetailOverlay(
    shelterState: ShelterLayerState,
    positionState: PositionState,
    actions: MapScreenActions,
) {
    val shelter = shelterState.selectedShelter ?: return
    ShelterDetailCard(
        shelter = shelter,
        position = positionState.effectivePosition,
        onShowOnMap = { actions.onShowShelterOnMap(shelter) },
        onClose = actions.onCloseShelterDetails,
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 12.dp, end = 12.dp, bottom = 148.dp),
    )
}

@Composable
private fun ShelterDetailHeader(shelter: Shelter) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(DETAIL_DIAMOND_SIZE_DP.dp)
                    .rotate(DIAMOND_ROTATION_DEG)
                    .background(Color(ShelterKindColors.colorFor(shelter.kind))),
        )
        Text(
            text = shelterTitle(shelter),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
    }
    Text(
        text = shelterKindLabel(shelter.kind),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ShelterDetailAttributes(shelter: Shelter) {
    shelter.address?.takeIf { it.isNotBlank() }?.let { address ->
        ShelterDetailLine(stringResource(R.string.map_poi_detail_address, address))
    }
    shelter.capacity?.let { capacity ->
        ShelterDetailLine(stringResource(R.string.map_shelter_detail_capacity, capacity))
    }
    shelter.areaSqm?.let { area ->
        ShelterDetailLine(stringResource(R.string.map_shelter_detail_area, area.roundToInt()))
    }
    shelter.access24h?.let { open24 ->
        val value =
            if (open24) {
                stringResource(R.string.map_shelter_yes)
            } else {
                stringResource(R.string.map_shelter_no)
            }
        ShelterDetailLine(stringResource(R.string.map_shelter_detail_access_24h, value))
    }
    shelter.workingHours?.takeIf { it.isNotBlank() }?.let { hours ->
        ShelterDetailLine(stringResource(R.string.map_poi_detail_hours, hours))
    }
    shelter.phone?.takeIf { it.isNotBlank() }?.let { phone ->
        ShelterDetailLine(stringResource(R.string.map_poi_detail_phone, phone))
    }
}

@Composable
private fun ShelterDetailProvenance(shelter: Shelter) {
    val sourceLabel = ShelterSourceRegistry.findById(shelter.sourceId)?.name ?: shelter.sourceId
    Text(
        text = stringResource(R.string.map_shelter_detail_source, sourceLabel, shelter.sourcePublisher),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = stringResource(R.string.map_shelter_detail_date, shelter.datasetDate),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (shelter.isStale) {
        Text(
            text = stringResource(R.string.map_shelter_stale_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (shelter.isMonitoringSnapshot) {
        Text(
            text = stringResource(R.string.map_shelter_monitoring_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (shelter.mergedSourceIds.isNotEmpty()) {
        Text(
            text = stringResource(R.string.map_shelter_merged_note, shelter.mergedSourceIds.joinToString(", ")),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(
        text = stringResource(R.string.map_shelter_detail_url, shelter.sourceUrl),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ShelterDetailActions(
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
                    .testTag("shelter_show_on_map"),
        ) {
            Text(text = stringResource(R.string.map_poi_show_on_map))
        }
        TextButton(
            onClick = onClose,
            modifier =
                Modifier
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .testTag("shelter_close"),
        ) {
            Text(text = stringResource(R.string.map_poi_close))
        }
    }
}

@Composable
private fun ShelterDetailLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}
