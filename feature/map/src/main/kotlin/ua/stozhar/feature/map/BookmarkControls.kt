package ua.stozhar.feature.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import java.util.UUID

private const val PANEL_RADIUS_DP = 12
private const val PILL_RADIUS_DP = 24
private const val CATEGORY_DOT_DP = 12

/** Compact pill toggling the saved bookmarks and GPX panel. */
@Composable
internal fun BookmarkPanelPill(
    bookmarkState: BookmarkLayerState,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = bookmarkState.bookmarks.size
    val label =
        if (count > 0) {
            stringResource(R.string.map_bookmark_pill_count, count)
        } else {
            stringResource(R.string.map_bookmark_pill)
        }
    val description =
        if (expanded) {
            stringResource(R.string.map_bookmark_close)
        } else {
            stringResource(R.string.map_bookmark_open)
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
                .testTag("map_bookmark_pill"),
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

/** Instruction bar shown while tapping the map to pick a bookmark location. */
@Composable
internal fun BookmarkPickModeBar(
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(PANEL_RADIUS_DP.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .testTag("map_bookmark_pick_bar"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.map_bookmark_pick_hint),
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

/** Expandable bookmarks panel with create, edit, delete and GPX export/import actions. */
@Suppress("LongMethod", "LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BookmarkPanel(
    bookmarkState: BookmarkLayerState,
    onAddAtCenter: () -> Unit,
    onPickOnMap: () -> Unit,
    onExportGpx: () -> Unit,
    onImportGpx: () -> Unit,
    onSelectBookmark: (MapBookmark) -> Unit,
    onEditBookmark: (MapBookmark) -> Unit,
    onDeleteBookmark: (MapBookmark) -> Unit,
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
                .testTag("map_bookmark_panel"),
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
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = onAddAtCenter,
                    modifier =
                        Modifier
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("map_bookmark_add_center"),
                ) {
                    Text(text = stringResource(R.string.map_bookmark_add))
                }
                OutlinedButton(
                    onClick = onPickOnMap,
                    modifier =
                        Modifier
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("map_bookmark_add_pick"),
                ) {
                    Text(text = stringResource(R.string.map_bookmark_pick_on_map))
                }
                OutlinedButton(
                    onClick = onExportGpx,
                    enabled = bookmarkState.bookmarks.isNotEmpty(),
                    modifier =
                        Modifier
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("map_bookmark_export_gpx"),
                ) {
                    Text(text = stringResource(R.string.map_bookmark_export_gpx))
                }
                OutlinedButton(
                    onClick = onImportGpx,
                    modifier =
                        Modifier
                            .heightIn(min = StozharDimens.MinTouchTarget)
                            .testTag("map_bookmark_import_gpx"),
                ) {
                    Text(text = stringResource(R.string.map_bookmark_import_gpx))
                }
            }

            BookmarkStatusBanner(status = bookmarkState.status)

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (bookmarkState.bookmarks.isEmpty()) {
                Text(
                    text = stringResource(R.string.map_bookmark_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("map_bookmark_empty"),
                )
            } else {
                bookmarkState.bookmarks.forEachIndexed { index, bookmark ->
                    BookmarkRow(
                        bookmark = bookmark,
                        onSelect = { onSelectBookmark(bookmark) },
                        onEdit = { onEditBookmark(bookmark) },
                        onDelete = { onDeleteBookmark(bookmark) },
                    )
                    if (index < bookmarkState.bookmarks.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarkStatusBanner(status: BookmarkStatus) {
    val (text, isError) =
        when (status) {
            BookmarkStatus.Idle -> {
                return
            }

            BookmarkStatus.Working -> {
                stringResource(R.string.map_bookmark_working) to false
            }

            is BookmarkStatus.Saved -> {
                stringResource(R.string.map_bookmark_status_saved, status.name) to false
            }

            is BookmarkStatus.Deleted -> {
                stringResource(R.string.map_bookmark_status_deleted, status.name) to false
            }

            is BookmarkStatus.Exported -> {
                stringResource(R.string.map_bookmark_status_exported, status.count) to false
            }

            is BookmarkStatus.Imported -> {
                if (status.skippedCount > 0) {
                    val msg =
                        stringResource(
                            R.string.map_bookmark_status_imported_skipped,
                            status.count,
                            status.skippedCount,
                        )
                    msg to false
                } else {
                    stringResource(R.string.map_bookmark_status_imported, status.count) to false
                }
            }

            is BookmarkStatus.Error -> {
                stringResource(R.string.map_bookmark_status_error, status.message) to true
            }
        }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier =
            Modifier
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("map_bookmark_status"),
    )
}

@Suppress("LongMethod")
@Composable
private fun BookmarkRow(
    bookmark: MapBookmark,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onSelect)
                .padding(vertical = 4.dp)
                .testTag("map_bookmark_row_${bookmark.id}"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(CATEGORY_DOT_DP.dp)
                        .clip(CircleShape)
                        .background(Color(BookmarkMarkerLayer.resolveBookmarkColor(bookmark))),
            )
            Text(
                text = bookmark.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text =
                stringResource(
                    R.string.map_bookmark_row_subtitle,
                    bookmarkCategoryLabel(bookmark.category),
                    formatCoordinates(bookmark.point),
                ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!bookmark.note.isNullOrBlank()) {
            Text(
                text = bookmark.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = onEdit,
                modifier =
                    Modifier
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .testTag("map_bookmark_edit_${bookmark.id}"),
            ) {
                Text(text = stringResource(R.string.map_bookmark_edit))
            }
            TextButton(
                onClick = onDelete,
                modifier =
                    Modifier
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .testTag("map_bookmark_delete_${bookmark.id}"),
            ) {
                Text(
                    text = stringResource(R.string.map_bookmark_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** Compact detail card shown when a bookmark is selected on the map. */
@Suppress("LongMethod", "LongParameterList")
@Composable
internal fun BookmarkDetailCard(
    bookmark: MapBookmark,
    onShowOnMap: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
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
                .padding(12.dp)
                .testTag("map_bookmark_detail_card"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(CATEGORY_DOT_DP.dp)
                            .clip(CircleShape)
                            .background(Color(BookmarkMarkerLayer.resolveBookmarkColor(bookmark))),
                )
                Text(
                    text = bookmark.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text =
                    stringResource(
                        R.string.map_bookmark_row_subtitle,
                        bookmarkCategoryLabel(bookmark.category),
                        formatCoordinates(bookmark.point),
                    ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            bookmark.elevationMeters?.let { elevation ->
                val formatted = String.format(Locale.ROOT, "%.1f", elevation)
                Text(
                    text = stringResource(R.string.map_bookmark_detail_elevation, formatted),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!bookmark.note.isNullOrBlank()) {
                Text(
                    text = bookmark.note,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onShowOnMap,
                    modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.map_poi_show_on_map))
                }
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.map_bookmark_edit))
                }
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
                ) {
                    Text(
                        text = stringResource(R.string.map_bookmark_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                TextButton(
                    onClick = onClose,
                    modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.map_poi_close))
                }
            }
        }
    }
}

/** Dialog to create or edit a bookmark with validation. */
@Suppress("LongMethod", "CyclomaticComplexMethod")
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BookmarkEditorDialog(
    editingBookmark: MapBookmark?,
    initialPoint: GeoPoint,
    onSave: (MapBookmark) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(editingBookmark, initialPoint) { mutableStateOf(editingBookmark?.name.orEmpty()) }
    var note by remember(editingBookmark, initialPoint) { mutableStateOf(editingBookmark?.note.orEmpty()) }
    val initialLatText =
        remember(editingBookmark, initialPoint) {
            String.format(Locale.ROOT, "%.6f", (editingBookmark?.point ?: initialPoint).latitude)
        }
    val initialLonText =
        remember(editingBookmark, initialPoint) {
            String.format(Locale.ROOT, "%.6f", (editingBookmark?.point ?: initialPoint).longitude)
        }
    var latText by remember(editingBookmark, initialPoint) { mutableStateOf(initialLatText) }
    var lonText by remember(editingBookmark, initialPoint) { mutableStateOf(initialLonText) }
    var eleText by remember(editingBookmark, initialPoint) {
        mutableStateOf(editingBookmark?.elevationMeters?.toString().orEmpty())
    }
    var category by remember(editingBookmark, initialPoint) {
        mutableStateOf(editingBookmark?.category ?: BookmarkCategory.GENERAL)
    }
    var errorText by remember(editingBookmark, initialPoint) { mutableStateOf<String?>(null) }

    val nameError = stringResource(R.string.map_bookmark_validation_name)
    val coordsError = stringResource(R.string.map_bookmark_validation_coords)
    val eleError = stringResource(R.string.map_bookmark_validation_elevation)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text =
                    if (editingBookmark == null) {
                        stringResource(R.string.map_bookmark_dialog_create_title)
                    } else {
                        stringResource(R.string.map_bookmark_dialog_edit_title)
                    },
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.map_bookmark_field_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("map_bookmark_field_name"),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.map_bookmark_field_note)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("map_bookmark_field_note"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = {
                            latText = it
                            errorText = null
                        },
                        label = { Text(stringResource(R.string.map_bookmark_field_lat)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("map_bookmark_field_lat"),
                    )
                    OutlinedTextField(
                        value = lonText,
                        onValueChange = {
                            lonText = it
                            errorText = null
                        },
                        label = { Text(stringResource(R.string.map_bookmark_field_lon)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("map_bookmark_field_lon"),
                    )
                }
                OutlinedTextField(
                    value = eleText,
                    onValueChange = {
                        eleText = it
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.map_bookmark_field_elevation)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("map_bookmark_field_elevation"),
                )
                Text(
                    text = stringResource(R.string.map_bookmark_field_category),
                    style = MaterialTheme.typography.labelMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BookmarkCategory.entries.forEach { entry ->
                        FilterChip(
                            selected = category == entry,
                            onClick = { category = entry },
                            label = { Text(bookmarkCategoryLabel(entry)) },
                            modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
                        )
                    }
                }
                errorText?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) {
                        errorText = nameError
                        return@Button
                    }
                    val originalPoint = editingBookmark?.point
                    val lat =
                        if (originalPoint != null && latText == initialLatText) {
                            originalPoint.latitude
                        } else {
                            latText.trim().replace(',', '.').toDoubleOrNull()
                        }
                    val lon =
                        if (originalPoint != null && lonText == initialLonText) {
                            originalPoint.longitude
                        } else {
                            lonText.trim().replace(',', '.').toDoubleOrNull()
                        }
                    val point = if (lat != null && lon != null) GeoPoint.ofOrNull(lat, lon) else null
                    if (point == null) {
                        errorText = coordsError
                        return@Button
                    }
                    val elevation =
                        if (eleText.isBlank()) {
                            null
                        } else {
                            eleText
                                .trim()
                                .replace(',', '.')
                                .toDoubleOrNull()
                                ?.takeIf { it.isFinite() }
                                ?: run {
                                    errorText = eleError
                                    return@Button
                                }
                        }
                    val now = System.currentTimeMillis()
                    val resolvedNote =
                        when {
                            note.isNotEmpty() -> note
                            editingBookmark?.note == "" -> ""
                            else -> null
                        }
                    val result =
                        MapBookmark(
                            id = editingBookmark?.id ?: UUID.randomUUID().toString(),
                            name = trimmedName,
                            point = point,
                            note = resolvedNote,
                            elevationMeters = elevation,
                            category = category,
                            symbol = editingBookmark?.symbol,
                            colorHex = editingBookmark?.colorHex,
                            createdAtEpochMs = editingBookmark?.createdAtEpochMs ?: now,
                            updatedAtEpochMs = now,
                        )
                    onSave(result)
                },
                modifier =
                    Modifier
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .testTag("map_bookmark_save"),
            ) {
                Text(text = stringResource(R.string.map_bookmark_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.map_manual_pin_cancel))
            }
        },
    )
}

@Composable
private fun bookmarkCategoryLabel(category: BookmarkCategory): String =
    when (category) {
        BookmarkCategory.GENERAL -> stringResource(R.string.map_bookmark_cat_general)
        BookmarkCategory.WATER -> stringResource(R.string.map_bookmark_cat_water)
        BookmarkCategory.SHELTER -> stringResource(R.string.map_bookmark_cat_shelter)
        BookmarkCategory.MEDICAL -> stringResource(R.string.map_bookmark_cat_medical)
        BookmarkCategory.DANGER -> stringResource(R.string.map_bookmark_cat_danger)
        BookmarkCategory.CAMP -> stringResource(R.string.map_bookmark_cat_camp)
        BookmarkCategory.SUPPLY -> stringResource(R.string.map_bookmark_cat_supply)
        BookmarkCategory.OTHER -> stringResource(R.string.map_bookmark_cat_other)
    }
