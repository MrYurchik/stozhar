package ua.stozhar.feature.guides.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import ua.stozhar.core.database.entity.GuideEntity
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.guides.R
import ua.stozhar.feature.guides.data.GuideAssetRepository
import ua.stozhar.feature.guides.data.GuideContentBlock
import ua.stozhar.feature.guides.data.GuideMarkdownParser
import ua.stozhar.feature.guides.data.openGuideSourceLink

private sealed interface GuideDetailState {
    data object Loading : GuideDetailState

    data class Ready(
        val guide: GuideEntity,
        val blocks: List<GuideContentBlock>,
    ) : GuideDetailState

    data object NotFound : GuideDetailState

    data object Error : GuideDetailState
}

/**
 * Detail screen showing a verified emergency guide rendered verbatim as
 * step-by-step cards, with source URL, document/retrieved dates, verification
 * status and quick-dial emergency numbers.
 */
@Composable
fun GuideDetailScreen(
    guideId: String,
    repository: GuideAssetRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var state by remember(guideId) { mutableStateOf<GuideDetailState>(GuideDetailState.Loading) }
    var reloadKey by remember(guideId) { mutableIntStateOf(0) }

    LaunchedEffect(guideId, reloadKey) {
        state = GuideDetailState.Loading
        state =
            try {
                val guide = repository.getGuideById(guideId)
                if (guide != null) {
                    GuideDetailState.Ready(guide = guide, blocks = GuideMarkdownParser.parse(guide.bodyMarkdown))
                } else {
                    GuideDetailState.NotFound
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                GuideDetailState.Error
            }
    }

    GuideDetailContent(
        state = state,
        onBack = onBack,
        onRetry = { reloadKey += 1 },
        modifier = modifier,
    )
}

@Composable
private fun GuideDetailContent(
    state: GuideDetailState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    when (state) {
        GuideDetailState.Loading -> {
            GuideDetailMessageScaffold(onBack = onBack, modifier = modifier) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        GuideDetailState.NotFound -> {
            GuideDetailMessageScaffold(onBack = onBack, modifier = modifier) {
                Text(
                    text = stringResource(R.string.guides_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        GuideDetailState.Error -> {
            GuideDetailMessageScaffold(onBack = onBack, modifier = modifier) {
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

        is GuideDetailState.Ready -> {
            val guide = state.guide
            LazyColumn(
                modifier = modifier.fillMaxSize().testTag("screen_guide_detail"),
                contentPadding =
                    PaddingValues(
                        horizontal = StozharDimens.ScreenPadding,
                        vertical = 16.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { GuidesHeader(title = guide.title, onBack = onBack) }
                item { GuideBadgesRow(guide = guide) }
                item {
                    SourceMetadataCard(
                        guide = guide,
                        onOpenSource = { openGuideSourceLink(context, guide.sourceUrl) },
                    )
                }
                items(state.blocks) { block -> GuideBlockItem(block = block) }
                item { EmergencyNumbersBar() }
            }
        }
    }
}

@Composable
private fun GuideDetailMessageScaffold(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(StozharDimens.ScreenPadding).testTag("screen_guide_detail"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        GuidesHeader(title = stringResource(R.string.guides_title), onBack = onBack)
        content()
    }
}

@Composable
private fun GuideBadgesRow(guide: GuideEntity) {
    val statusLabelRes =
        when (guide.status) {
            "source_verified" -> R.string.guides_status_verified
            "draft" -> R.string.guides_status_draft
            else -> R.string.guides_status_blocked
        }
    val statusColor =
        if (guide.status == "source_verified") {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.error
        }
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
            text = stringResource(statusLabelRes),
            color = statusColor,
        )
        StatusBadge(
            text = stringResource(domainLabelRes(guide.domain)),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SourceMetadataCard(
    guide: GuideEntity,
    onOpenSource: () -> Boolean,
) {
    var linkFailed by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("guide_source_card"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.guides_source_heading),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.guides_source_date_format, guide.sourceDate),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.guides_retrieved_date_format, guide.retrievedAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = guide.sourceUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Button(
                onClick = { linkFailed = !onOpenSource() },
                modifier = Modifier.fillMaxWidth().heightIn(min = StozharDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.guides_open_source))
            }
            if (linkFailed) {
                Text(
                    text = stringResource(R.string.guides_link_error),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun GuideBlockItem(block: GuideContentBlock) {
    when (block) {
        is GuideContentBlock.Heading -> {
            Text(
                text = block.text,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                style =
                    if (block.level <= 2) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        is GuideContentBlock.StepCard -> {
            StepCardView(step = block)
        }

        is GuideContentBlock.BulletItem -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = block.text,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        is GuideContentBlock.Paragraph -> {
            Text(
                text = block.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun StepCardView(step: GuideContentBlock.StepCard) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("guide_step_${step.number}"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = step.number,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.guides_step_label, step.number),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = step.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
