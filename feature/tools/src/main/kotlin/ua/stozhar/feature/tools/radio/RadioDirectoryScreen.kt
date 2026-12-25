package ua.stozhar.feature.tools.radio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.tools.R

/**
 * Stateful entry point for the offline regional radio directory (APP-505).
 *
 * Reads the bundled asset through [RadioDirectoryViewModel] and Room, so the
 * frequency list, its source and dates are visible in airplane mode.
 */
@Composable
fun RadioDirectoryScreen(
    viewModel: RadioDirectoryViewModel,
    modifier: Modifier = Modifier,
    onOpenSourceLink: ((String) -> Boolean)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var linkError by remember { mutableStateOf(false) }

    RadioDirectoryContent(
        state = state,
        actions =
            RadioDirectoryActions(
                onQueryChange = viewModel::onQueryChange,
                onSelectChannel = viewModel::onSelectChannel,
                onClearFilters = viewModel::onClearFilters,
                onRetry = viewModel::onRetry,
                onOpenSource = { url ->
                    val opened = onOpenSourceLink?.invoke(url) ?: openRadioSourceLink(context, url)
                    linkError = !opened
                },
            ),
        linkError = linkError,
        modifier = modifier,
    )
}

/** Stateless radio directory UI, exposed for previews and tests. */
@Composable
fun RadioDirectoryContent(
    state: RadioDirectoryUiState,
    actions: RadioDirectoryActions,
    modifier: Modifier = Modifier,
    linkError: Boolean = false,
) {
    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("screen_radio"),
        contentPadding =
            PaddingValues(
                horizontal = StozharDimens.ScreenPadding,
                vertical = 16.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            RadioHeader()
        }
        state.source?.let { source ->
            item {
                RadioSourceCard(
                    source = source,
                    linkError = linkError,
                    onOpenSource = { actions.onOpenSource(source.url) },
                )
            }
        }
        item {
            RadioSearchField(
                query = state.query,
                onQueryChange = actions.onQueryChange,
            )
        }
        if (state.channels.size > 1) {
            item {
                RadioChannelFilterRow(
                    channels = state.channels,
                    selectedChannelId = state.selectedChannelId,
                    onSelectChannel = actions.onSelectChannel,
                )
            }
        }
        radioListItems(
            state = state,
            actions = actions,
        )
    }
}

@Composable
private fun RadioHeader() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.radio_directory_title),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.radio_directory_subtitle),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RadioSourceCard(
    source: RadioSourceInfo,
    linkError: Boolean,
    onOpenSource: () -> Unit,
) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("radio_source_card"),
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
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.radio_source_publisher, source.publisher),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text =
                    stringResource(
                        R.string.radio_source_dates,
                        formatSourceDate(source.publishedAt),
                        formatSourceDate(source.modifiedAt),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.radio_source_retrieved, formatSourceDate(source.retrievedAt)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.radio_offline_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            RadioSourceOpenButton(onOpenSource = onOpenSource)
            if (linkError) {
                Text(
                    text = stringResource(R.string.radio_source_open_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun RadioSourceOpenButton(onOpenSource: () -> Unit) {
    OutlinedButton(
        onClick = onOpenSource,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = StozharDimens.MinTouchTarget)
                .testTag("radio_open_source"),
    ) {
        Text(stringResource(R.string.radio_source_open))
    }
}

@Composable
private fun RadioSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("radio_search_field"),
        singleLine = true,
        label = { Text(stringResource(R.string.radio_search_label)) },
        placeholder = { Text(stringResource(R.string.radio_search_placeholder)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                TextButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("radio_search_clear"),
                ) {
                    Text(stringResource(R.string.radio_search_clear))
                }
            }
        },
    )
}

@Composable
private fun RadioChannelFilterRow(
    channels: List<RadioChannelOption>,
    selectedChannelId: String?,
    onSelectChannel: (String?) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selectedChannelId == null,
            onClick = { onSelectChannel(null) },
            label = { Text(stringResource(R.string.radio_channel_all)) },
            modifier = Modifier.testTag("radio_channel_all"),
        )
        channels.forEach { channel ->
            FilterChip(
                selected = selectedChannelId == channel.id,
                onClick = {
                    onSelectChannel(if (selectedChannelId == channel.id) null else channel.id)
                },
                label = { Text(channel.name) },
                modifier = Modifier.testTag("radio_channel_${channel.id}"),
            )
        }
    }
}
