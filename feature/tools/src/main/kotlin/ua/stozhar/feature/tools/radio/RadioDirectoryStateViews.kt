package ua.stozhar.feature.tools.radio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ua.stozhar.core.database.entity.RadioFrequencyEntity
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.tools.R

internal fun LazyListScope.radioListItems(
    state: RadioDirectoryUiState,
    actions: RadioDirectoryActions,
) {
    when {
        state.isLoading && state.totalCount == 0 -> {
            item { RadioLoadingState() }
        }

        state.hasError && state.totalCount == 0 -> {
            item { RadioErrorState(onRetry = actions.onRetry) }
        }

        state.isEmpty -> {
            item { RadioEmptyState() }
        }

        state.isNoMatches -> {
            item {
                RadioNoMatchesState(
                    query = state.query,
                    onClearFilters = actions.onClearFilters,
                )
            }
        }

        else -> {
            if (state.hasError) {
                item { RadioErrorState(onRetry = actions.onRetry) }
            }
            state.groups.forEach { group ->
                item(key = "radio_oblast_${group.oblastId}") {
                    RadioOblastHeader(group = group)
                }
                items(items = group.entries, key = { it.id }) { entry ->
                    RadioEntryRow(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun RadioLoadingState() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp)
                .testTag("radio_loading"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator()
            Text(
                text = stringResource(R.string.radio_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun RadioErrorState(onRetry: () -> Unit) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("radio_error"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border =
            BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.error,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.radio_error_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.radio_error_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onRetry,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .testTag("radio_retry"),
            ) {
                Text(stringResource(R.string.radio_retry))
            }
        }
    }
}

@Composable
private fun RadioEmptyState() {
    Text(
        text = stringResource(R.string.radio_empty),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp)
                .testTag("radio_empty")
                .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun RadioNoMatchesState(
    query: String,
    onClearFilters: () -> Unit,
) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("radio_no_matches"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border =
            BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text =
                    if (query.isBlank()) {
                        stringResource(R.string.radio_no_matches)
                    } else {
                        stringResource(R.string.radio_no_matches_query, query.trim())
                    },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                text = stringResource(R.string.radio_no_matches_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onClearFilters,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .testTag("radio_clear_filters"),
            ) {
                Text(stringResource(R.string.radio_clear_filters))
            }
        }
    }
}

@Composable
private fun RadioOblastHeader(group: RadioOblastGroup) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .testTag("radio_oblast_${group.oblastId}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = group.oblastName,
            modifier =
                Modifier
                    .weight(1f)
                    .semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.radio_oblast_count, group.entries.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RadioEntryRow(entry: RadioFrequencyEntity) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("radio_entry_${entry.id}"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border =
            BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioEntryTextColumn(entry = entry)
            Text(
                text = formatFrequency(entry.frequencyMhz),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RowScope.RadioEntryTextColumn(entry: RadioFrequencyEntity) {
    Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = entry.settlement,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
            )
            if (entry.isOblastCenter) {
                RadioOblastCenterBadge()
            }
        }
        Text(
            text = entry.channelName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        entry.note?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RadioOblastCenterBadge() {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            text = stringResource(R.string.radio_oblast_center_badge),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}
