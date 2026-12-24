package ua.stozhar.feature.packs

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ua.stozhar.core.download.UpdateCheckFormatter
import ua.stozhar.core.model.PackState
import ua.stozhar.core.ui.theme.StozharDimens

private const val PERCENT_MAX = 100

/** Callbacks emitted by one [PackCard]. */
data class PackItemActions(
    val onDownload: () -> Unit,
    val onPause: () -> Unit,
    val onResume: () -> Unit,
    val onRetry: () -> Unit,
    val onCancel: () -> Unit,
    val onUpdate: () -> Unit,
    val onDelete: () -> Unit,
)

/** Card displaying a single data pack, its state, progress and actions. */
@Composable
fun PackCard(
    item: PackItemUiModel,
    actions: PackItemActions,
) {
    val context = LocalContext.current
    val title = PackLabels.displayName(context, item.packId, item.fileName)
    val typeLabel = stringResource(PackLabels.typeLabelRes(item.packType))
    val statusLabel = resolveStatusText(item)
    val accentColor = packAccentColor(item)

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("pack_card_${item.packId}"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "$typeLabel · $statusLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = accentColor,
            )
            PackSizeInfo(item = item)
            PackUpdateMetaText(item = item)
            if (item.showProgress) {
                PackProgressSection(item = item)
            }
            if (item.state == PackState.FAILED && item.errorCode != null) {
                Text(
                    text = PackLabels.errorMessage(context, item.errorCode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (!item.isBundled && !item.isQueryOnly) {
                PackActionsRow(item = item, actions = actions)
            }
        }
    }
}

@Composable
private fun PackUpdateMetaText(item: PackItemUiModel) {
    if (!item.updateAvailable) return
    val meta = formatUpdateMeta(item) ?: return
    Text(
        text = stringResource(R.string.packs_update_meta, meta),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun PackSizeInfo(item: PackItemUiModel) {
    val context = LocalContext.current
    val sizeText =
        when {
            item.diskSizeBytes > 0L -> {
                stringResource(
                    R.string.packs_storage_pack_size,
                    Formatter.formatShortFileSize(context, item.diskSizeBytes),
                )
            }

            item.expectedSizeBytes != null && item.expectedSizeBytes > 0L -> {
                stringResource(
                    R.string.packs_storage_expected_size,
                    Formatter.formatShortFileSize(context, item.expectedSizeBytes),
                )
            }

            else -> {
                null
            }
        }
    if (sizeText != null) {
        Text(
            text = sizeText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PackProgressSection(item: PackItemUiModel) {
    val context = LocalContext.current
    val fraction = item.progressFraction
    if (fraction != null && item.state != PackState.VERIFYING) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth(),
        )
        val percent = (fraction * PERCENT_MAX).toInt().coerceIn(0, PERCENT_MAX)
        val downloadedText = Formatter.formatShortFileSize(context, item.downloadedBytes)
        val totalText = Formatter.formatShortFileSize(context, item.totalBytes ?: 0L)
        Text(
            text = stringResource(R.string.packs_progress_known, downloadedText, totalText, percent),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        val downloadedText = Formatter.formatShortFileSize(context, item.downloadedBytes)
        Text(
            text = stringResource(R.string.packs_progress_unknown, downloadedText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PackActionsRow(
    item: PackItemUiModel,
    actions: PackItemActions,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (item.canDownload) {
            PrimaryActionButton(R.string.packs_action_download, actions.onDownload)
        }
        if (item.canUpdate) {
            PrimaryActionButton(R.string.packs_action_update, actions.onUpdate)
        }
        if (item.canPause) {
            SecondaryActionButton(R.string.packs_action_pause, actions.onPause)
        }
        if (item.canResume) {
            PrimaryActionButton(R.string.packs_action_resume, actions.onResume)
        }
        if (item.canRetry) {
            PrimaryActionButton(R.string.packs_action_retry, actions.onRetry)
        }
        if (item.canCancel) {
            SecondaryActionButton(R.string.packs_action_cancel, actions.onCancel)
        }
        if (item.canDelete) {
            OutlinedButton(
                onClick = actions.onDelete,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
            ) {
                Text(
                    text = stringResource(R.string.packs_action_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun PrimaryActionButton(
    labelRes: Int,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
    ) {
        Text(text = stringResource(labelRes))
    }
}

@Composable
private fun SecondaryActionButton(
    labelRes: Int,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
    ) {
        Text(text = stringResource(labelRes))
    }
}

@Composable
private fun resolveStatusText(item: PackItemUiModel): String =
    when {
        item.isBundled -> {
            stringResource(R.string.packs_state_bundled)
        }

        item.isQueryOnly -> {
            stringResource(R.string.packs_state_query_only)
        }

        item.updateAvailable -> {
            stringResource(R.string.packs_state_update_available)
        }

        else -> {
            val resId =
                when (item.state) {
                    PackState.NOT_INSTALLED -> R.string.packs_state_not_installed
                    PackState.QUEUED -> R.string.packs_state_queued
                    PackState.DOWNLOADING -> R.string.packs_state_downloading
                    PackState.PAUSED -> R.string.packs_state_paused
                    PackState.VERIFYING -> R.string.packs_state_verifying
                    PackState.INSTALLED -> R.string.packs_state_installed
                    PackState.FAILED -> R.string.packs_state_failed
                }
            stringResource(resId)
        }
    }

@Composable
private fun packAccentColor(item: PackItemUiModel) =
    when {
        item.state == PackState.FAILED -> MaterialTheme.colorScheme.error
        item.updateAvailable -> MaterialTheme.colorScheme.primary
        item.state == PackState.INSTALLED -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

@Composable
private fun formatUpdateMeta(item: PackItemUiModel): String? {
    val context = LocalContext.current
    val date = item.availablePublishedAt?.let { UpdateCheckFormatter.formatDate(it) }
    val size = item.availableSizeBytes?.let { Formatter.formatShortFileSize(context, it) }
    return when {
        date != null && size != null -> stringResource(R.string.packs_update_meta_date_size, date, size)
        date != null -> date
        size != null -> size
        else -> null
    }
}
