package ua.stozhar.feature.packs

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ua.stozhar.core.ui.theme.StozharDimens

@Composable
internal fun LoadingStateCard() {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("packs_loading"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
            Text(
                text = stringResource(R.string.packs_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun ErrorStateCard(onRetry: () -> Unit) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("packs_error"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.packs_error_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.packs_error_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Button(
                onClick = onRetry,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = StozharDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.packs_action_retry_load))
            }
        }
    }
}

@Composable
internal fun EmptyStateCard(onRetry: () -> Unit) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("packs_empty"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.packs_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.packs_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onRetry,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = StozharDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.packs_action_retry_load))
            }
        }
    }
}

@Composable
fun DeletePackDialog(
    item: PackItemUiModel,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val context = LocalContext.current
    val name = PackLabels.displayName(context, item.packId, item.fileName)
    val freedSize = Formatter.formatShortFileSize(context, item.diskSizeBytes)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.packs_delete_dialog_title)) },
        text = { Text(text = stringResource(R.string.packs_delete_dialog_body, name, freedSize)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.packs_delete_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.packs_delete_dialog_cancel))
            }
        },
    )
}

@Composable
internal fun resolveMessageText(message: PacksMessage): String =
    when (message) {
        PacksMessage.UpdatesUpToDate -> {
            stringResource(R.string.packs_msg_updates_up_to_date)
        }

        is PacksMessage.UpdatesFound -> {
            stringResource(R.string.packs_msg_updates_found, message.count)
        }

        PacksMessage.UpdatesOffline -> {
            stringResource(R.string.packs_msg_updates_offline)
        }

        is PacksMessage.UpdatesPartialError -> {
            stringResource(
                R.string.packs_msg_updates_partial_error,
                message.failureCount,
            )
        }

        PacksMessage.UpdatesFailed -> {
            stringResource(R.string.packs_msg_updates_failed)
        }

        PacksMessage.DownloadOffline -> {
            stringResource(R.string.packs_msg_download_offline)
        }

        is PacksMessage.DownloadStartFailed -> {
            val context = LocalContext.current
            val errorCode = message.errorCode
            if (errorCode != null) {
                stringResource(
                    R.string.packs_msg_download_start_failed_detail,
                    PackLabels.errorMessage(context, errorCode),
                )
            } else {
                stringResource(R.string.packs_msg_download_start_failed)
            }
        }

        is PacksMessage.UpdateUnavailable -> {
            val context = LocalContext.current
            val errorCode = message.errorCode
            if (errorCode != null) {
                stringResource(
                    R.string.packs_msg_update_unavailable_detail,
                    PackLabels.errorMessage(context, errorCode),
                )
            } else {
                stringResource(R.string.packs_msg_update_unavailable)
            }
        }

        PacksMessage.DeleteFailed -> {
            stringResource(R.string.packs_msg_delete_failed)
        }

        PacksMessage.PackDeleted -> {
            stringResource(R.string.packs_msg_deleted)
        }
    }
