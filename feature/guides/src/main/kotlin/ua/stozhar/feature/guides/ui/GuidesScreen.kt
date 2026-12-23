package ua.stozhar.feature.guides.ui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.stozhar.core.database.entity.GuideEntity
import ua.stozhar.core.model.GuideDomain
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.guides.R

/**
 * Emergency guides list screen: emergency quick-dial strip, FTS5 search,
 * topic filter chips and clickable cards ordered with critical guides first.
 */
@Composable
fun GuidesScreen(
    viewModel: GuidesViewModel,
    onGuideClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    GuidesScreenContent(
        state = state,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSelectDomain = viewModel::onSelectDomain,
        onGuideClick = onGuideClick,
        onRetry = viewModel::onRetry,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
fun GuidesScreenContent(
    state: GuidesUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectDomain: (GuideDomain?) -> Unit,
    onGuideClick: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("screen_guides"),
        contentPadding =
            PaddingValues(
                horizontal = StozharDimens.ScreenPadding,
                vertical = 16.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GuidesHeader(
                title = stringResource(R.string.guides_title),
                onBack = onBack,
            )
        }
        item {
            EmergencyNumbersBar()
        }
        item {
            GuideSearchField(
                query = state.searchQuery,
                onQueryChange = onSearchQueryChange,
            )
        }
        item {
            TopicFilterRow(
                selectedDomain = state.selectedDomain,
                onSelectDomain = onSelectDomain,
            )
        }
        when {
            state.isLoading && state.guides.isEmpty() -> {
                item {
                    LoadingState()
                }
            }
            state.hasError && state.guides.isEmpty() -> {
                item {
                    ErrorState(onRetry = onRetry)
                }
            }
            state.guides.isEmpty() -> {
                item {
                    val isFiltered = state.searchQuery.isNotBlank() || state.selectedDomain != null
                    EmptyState(isFiltered = isFiltered)
                }
            }
            else -> {
                items(items = state.guides, key = { it.id }) { guide ->
                    GuideListCard(
                        guide = guide,
                        onClick = { onGuideClick(guide.id) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun GuidesHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(StozharDimens.MinTouchTarget),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_guides_back),
                contentDescription = stringResource(R.string.guides_back),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun GuideSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth().testTag("guides_search_input"),
        singleLine = true,
        placeholder = { Text(text = stringResource(R.string.guides_search_placeholder)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                TextButton(onClick = { onQueryChange("") }) {
                    Text(text = stringResource(R.string.guides_search_clear))
                }
            }
        },
    )
}

@Composable
private fun TopicFilterRow(
    selectedDomain: GuideDomain?,
    onSelectDomain: (GuideDomain?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TopicChip(
            label = stringResource(R.string.guides_topic_all),
            selected = selectedDomain == null,
            tag = "guides_topic_all",
            onClick = { onSelectDomain(null) },
        )
        GuideDomain.entries.forEach { domain ->
            TopicChip(
                label = stringResource(domainLabelRes(domain)),
                selected = selectedDomain == domain,
                tag = "guides_topic_${domain.key}",
                onClick = { onSelectDomain(domain) },
            )
        }
    }
}

@Composable
private fun TopicChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
        modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget).testTag(tag),
        colors =
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            ),
    )
}

@Composable
private fun GuideListCard(
    guide: GuideEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val domainLabel = stringResource(domainLabelRes(guide.domain))
    val sourceHost = rememberSourceHost(guide.sourceUrl)
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = StozharDimens.MinTouchTarget)
                .testTag("guide_card_${guide.id}")
                .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border =
            BorderStroke(
                width = 1.dp,
                color =
                    if (guide.critical) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (guide.critical) {
                    StatusBadge(
                        text = stringResource(R.string.guides_critical_badge),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                StatusBadge(
                    text = domainLabel,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Text(
                text = guide.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.guides_meta_line, sourceHost, guide.sourceDate),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun StatusBadge(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color),
        color = MaterialTheme.colorScheme.background,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

@Composable
private fun LoadingState(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Text(
            text = stringResource(R.string.guides_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyState(
    isFiltered: Boolean,
    modifier: Modifier = Modifier,
) {
    val textRes = if (isFiltered) R.string.guides_empty_filtered else R.string.guides_empty_all
    Text(
        text = stringResource(textRes),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ErrorState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.guides_error_load),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
        )
        Button(
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth().heightIn(min = StozharDimens.MinTouchTarget),
        ) {
            Text(text = stringResource(R.string.guides_retry))
        }
    }
}

internal fun domainLabelRes(domain: GuideDomain): Int =
    when (domain) {
        GuideDomain.MEDICINE -> R.string.guides_topic_medicine
        GuideDomain.SAFETY -> R.string.guides_topic_safety
        GuideDomain.SURVIVAL -> R.string.guides_topic_survival
        GuideDomain.GENERAL -> R.string.guides_topic_general
    }

internal fun rememberSourceHost(url: String): String =
    Uri.parse(url).host?.removePrefix("www.") ?: url
