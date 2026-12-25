package ua.stozhar.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.mapsforge.map.android.view.MapView
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind
import ua.stozhar.core.ui.theme.StozharDimens

/**
 * Callbacks used by [MapScreenContent] to keep composable signatures compact.
 */
@Immutable
internal data class MapScreenActions(
    val onRetry: () -> Unit = {},
    val onZoomIn: () -> Unit = {},
    val onZoomOut: () -> Unit = {},
    val onToggleTheme: (MapTheme) -> Unit = {},
    val onRequestGps: () -> Unit = {},
    val onToggleManualPinMode: () -> Unit = {},
    val onPinAtCenter: () -> Unit = {},
    val onCancelManualPinMode: () -> Unit = {},
    val onClearManualPin: () -> Unit = {},
    val onTogglePoiLayer: () -> Unit = {},
    val onTogglePoiCategory: (PoiCategory) -> Unit = {},
    val onSelectPoi: (Poi) -> Unit = {},
    val onShowPoiOnMap: (Poi) -> Unit = {},
    val onClosePoiDetails: () -> Unit = {},
    val onRetryPoiImport: () -> Unit = {},
    val onToggleShelterLayer: () -> Unit = {},
    val onToggleShelterKind: (ShelterKind) -> Unit = {},
    val onSelectShelter: (Shelter) -> Unit = {},
    val onShowShelterOnMap: (Shelter) -> Unit = {},
    val onCloseShelterDetails: () -> Unit = {},
    val onRefreshShelters: () -> Unit = {},
    val onSearchQueryChange: (String) -> Unit = {},
    val onClearSearchQuery: () -> Unit = {},
    val onSelectSearchResult: (PlaceSearchResult) -> Unit = {},
    val onRetrySettlementImport: () -> Unit = {},
    val onSelectRouteProfile: (RouteProfile) -> Unit = {},
    val onPickRouteStart: () -> Unit = {},
    val onPickRouteEnd: () -> Unit = {},
    val onCancelRoutePick: () -> Unit = {},
    val onUseCurrentPositionAsRouteStart: () -> Unit = {},
    val onSwapRouteEndpoints: () -> Unit = {},
    val onClearRoute: () -> Unit = {},
    val onAddBookmarkAtCenter: () -> Unit = {},
    val onPickBookmarkLocation: () -> Unit = {},
    val onCancelBookmarkPick: () -> Unit = {},
    val onSelectBookmark: (MapBookmark) -> Unit = {},
    val onShowBookmarkOnMap: (MapBookmark) -> Unit = {},
    val onEditBookmark: (MapBookmark) -> Unit = {},
    val onDeleteBookmark: (MapBookmark) -> Unit = {},
    val onSaveBookmark: (MapBookmark) -> Unit = {},
    val onDismissBookmarkEditor: () -> Unit = {},
    val onCloseBookmarkDetails: () -> Unit = {},
    val onExportBookmarksGpx: () -> Unit = {},
    val onImportBookmarksGpx: () -> Unit = {},
    val attachMapView: (MapView) -> Unit = {},
    val detachMapView: () -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MapTopStatusBar(
    zoomLevel: Int,
    theme: MapTheme,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        MapInfoPill(
            text =
                stringResource(
                    R.string.map_status_badge,
                    stringResource(R.string.map_offline_badge),
                    stringResource(R.string.map_zoom_level, zoomLevel),
                ),
        )
        val themeActionLabel =
            if (theme == MapTheme.DARK) {
                stringResource(R.string.map_theme_switch_to_light)
            } else {
                stringResource(R.string.map_theme_switch_to_dark)
            }
        val themeLabel =
            if (theme == MapTheme.DARK) {
                stringResource(R.string.map_theme_dark)
            } else {
                stringResource(R.string.map_theme_light)
            }
        Surface(
            onClick = onToggleTheme,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .semantics { contentDescription = themeActionLabel }
                    .testTag("map_theme_toggle"),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = themeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun MapZoomControls(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(end = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ZoomControlButton(
            symbol = "+",
            description = stringResource(R.string.map_zoom_in),
            onClick = onZoomIn,
            testTag = "map_zoom_in",
        )
        ZoomControlButton(
            symbol = "−",
            description = stringResource(R.string.map_zoom_out),
            onClick = onZoomOut,
            testTag = "map_zoom_out",
        )
    }
}

@Composable
private fun MapInfoPill(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ZoomControlButton(
    symbol: String,
    description: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier =
            Modifier
                .sizeIn(
                    minWidth = StozharDimens.MinTouchTarget,
                    minHeight = StozharDimens.MinTouchTarget,
                ).semantics { contentDescription = description }
                .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.headlineSmall,
            )
        }
    }
}

@Composable
internal fun OsmAttributionBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.testTag("map_osm_attribution"),
    ) {
        Text(
            text = stringResource(R.string.map_osm_attribution),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}
