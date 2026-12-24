package ua.stozhar.feature.library.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.library.R
import ua.stozhar.feature.library.data.LibraryArchive
import ua.stozhar.feature.library.data.LibraryBookmark
import ua.stozhar.feature.library.data.LibrarySearchHit

private const val BYTES_PER_UNIT = 1024.0

@Composable
internal fun LibraryCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val cardModifier =
        if (onClick != null) {
            modifier
                .fillMaxWidth()
                .heightIn(min = StozharDimens.MinTouchTarget)
                .clickable(onClick = onClick)
        } else {
            modifier.fillMaxWidth()
        }
    Surface(
        modifier = cardModifier,
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ArchiveCard(
    archive: LibraryArchive,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formattedSize = formatArchiveSize(archive.fileSizeBytes)
    LibraryCard(modifier = modifier, onClick = onClick) {
        Text(
            text = archive.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        archive.description?.let { description ->
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ArchiveMetadataRow(archive = archive, formattedSize = formattedSize)
        Text(
            text =
                stringResource(
                    if (archive.hasFulltextIndex) {
                        R.string.library_archive_fulltext_yes
                    } else {
                        R.string.library_archive_fulltext_no
                    },
                ),
            style = MaterialTheme.typography.labelMedium,
            color =
                if (archive.hasFulltextIndex) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchiveMetadataRow(
    archive: LibraryArchive,
    formattedSize: String,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.library_archive_articles_count, archive.articleCount),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = formattedSize,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        archive.language?.let { language ->
            Text(
                text = stringResource(R.string.library_archive_language, language),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        archive.date?.let { date ->
            Text(
                text = stringResource(R.string.library_archive_date, date),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun SearchHitCard(
    hit: LibrarySearchHit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LibraryCard(modifier = modifier, onClick = onClick) {
        Text(
            text = hit.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = hit.archiveTitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        if (hit.snippet.isNotBlank()) {
            Text(
                text = hit.snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun BookmarkCard(
    bookmark: LibraryBookmark,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LibraryCard(modifier = modifier, onClick = onOpen) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = bookmark.archiveTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(StozharDimens.MinTouchTarget),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_library_delete),
                    contentDescription = stringResource(R.string.library_bookmark_delete_desc, bookmark.title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun LibraryEmptyCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    LibraryCard(modifier = modifier) {
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun LibraryErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LibraryCard(modifier = modifier) {
        Text(
            text = message,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        OutlinedButton(
            onClick = onRetry,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = StozharDimens.MinTouchTarget),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        ) {
            Text(text = stringResource(R.string.library_retry))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ArchiveFilterChips(
    archives: List<LibraryArchive>,
    selectedArchiveId: String?,
    onSelect: (String?) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val chipColors =
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        FilterChip(
            selected = selectedArchiveId == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.library_search_filter_all)) },
            colors = chipColors,
        )
        archives.forEach { archive ->
            FilterChip(
                selected = selectedArchiveId == archive.id,
                onClick = { onSelect(archive.id) },
                label = { Text(archive.title) },
                colors = chipColors,
            )
        }
    }
}

@Composable
internal fun LibraryLoadingRow(
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun formatArchiveSize(bytes: Long): String {
    val kb = bytes / BYTES_PER_UNIT
    val mb = kb / BYTES_PER_UNIT
    val gb = mb / BYTES_PER_UNIT
    return when {
        bytes < BYTES_PER_UNIT -> stringResource(R.string.library_size_bytes, bytes)
        kb < BYTES_PER_UNIT -> stringResource(R.string.library_size_kb, kb)
        mb < BYTES_PER_UNIT -> stringResource(R.string.library_size_mb, mb)
        else -> stringResource(R.string.library_size_gb, gb)
    }
}
