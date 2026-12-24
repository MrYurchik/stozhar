package ua.stozhar.feature.packs

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.stozhar.core.ui.theme.StozharDimens

/**
 * Packs management screen: browse offline packs, inspect used storage,
 * toggle Wi-Fi-only downloads, check for updates and download, pause,
 * resume, update or delete packs.
 */
@Composable
fun PacksScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenOnboarding: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val viewModel: PacksViewModel = viewModel(factory = PacksViewModel.factory(context))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshEnvironment()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PacksScreenContent(
        state = state,
        actions =
            PacksScreenActions(
                onBack = onBack,
                onRetryLoad = viewModel::retryLoad,
                onCheckUpdates = viewModel::checkForUpdates,
                onWifiOnlyChange = viewModel::setWifiOnly,
                onDownload = viewModel::downloadPack,
                onPause = viewModel::pausePack,
                onResume = viewModel::resumePack,
                onRetry = viewModel::retryPack,
                onCancel = viewModel::cancelDownload,
                onUpdate = viewModel::updatePack,
                onRequestDelete = viewModel::requestDeletePack,
                onDismissDelete = viewModel::dismissDeleteDialog,
                onConfirmDelete = viewModel::confirmDeletePack,
                onDismissMessage = viewModel::dismissMessage,
                onOpenOnboarding = onOpenOnboarding,
            ),
        modifier = modifier,
    )
}

/**
 * Stateless content composable for [PacksScreen], separated so previews and
 * tests can render every state directly.
 */
@Composable
fun PacksScreenContent(
    state: PacksUiState,
    actions: PacksScreenActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .testTag("packs_list"),
        contentPadding =
            PaddingValues(
                horizontal = StozharDimens.ScreenPadding,
                vertical = 16.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") { PacksHeader(onBack = actions.onBack) }
        item(key = "subtitle") {
            Text(
                text = stringResource(R.string.packs_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.isOffline) {
            item(key = "offline_banner") { OfflineBanner() }
        }
        state.message?.let { message ->
            item(key = "message_banner") {
                MessageBanner(message = message, onDismiss = actions.onDismissMessage)
            }
        }
        if (!state.loadFailed) {
            item(key = "storage_summary") {
                StorageSummaryCard(state = state, actions = actions)
            }
            actions.onOpenOnboarding?.let { openOnboarding ->
                item(key = "open_onboarding") {
                    OutlinedButton(
                        onClick = openOnboarding,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = StozharDimens.MinTouchTarget)
                                .testTag("packs_open_onboarding_button"),
                    ) {
                        Text(text = stringResource(R.string.packs_open_onboarding))
                    }
                }
            }
        }
        packsListBody(state = state, actions = actions)
    }

    state.pendingDelete?.let { pending ->
        DeletePackDialog(
            item = pending,
            onDismiss = actions.onDismissDelete,
            onConfirm = actions.onConfirmDelete,
        )
    }
}

private fun LazyListScope.packsListBody(
    state: PacksUiState,
    actions: PacksScreenActions,
) {
    when {
        state.isLoading -> {
            item(key = "loading") { LoadingStateCard() }
        }

        state.loadFailed -> {
            item(key = "error") { ErrorStateCard(onRetry = actions.onRetryLoad) }
        }

        state.isEmpty -> {
            item(key = "empty") { EmptyStateCard(onRetry = actions.onRetryLoad) }
        }

        else -> {
            items(items = state.items, key = { it.packId }) { item ->
                PackCard(
                    item = item,
                    actions =
                        PackItemActions(
                            onDownload = { actions.onDownload(item.packId) },
                            onPause = { actions.onPause(item.packId) },
                            onResume = { actions.onResume(item.packId) },
                            onRetry = { actions.onRetry(item.packId) },
                            onCancel = { actions.onCancel(item.packId) },
                            onUpdate = { actions.onUpdate(item.packId) },
                            onDelete = { actions.onRequestDelete(item.packId) },
                        ),
                )
            }
        }
    }
}

@Composable
private fun PacksHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(StozharDimens.MinTouchTarget),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_packs_back),
                contentDescription = stringResource(R.string.packs_action_back),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.packs_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun OfflineBanner() {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("packs_offline_banner"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.packs_offline_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.packs_offline_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun MessageBanner(
    message: PacksMessage,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("packs_message_banner"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = resolveMessageText(message),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.packs_action_dismiss))
            }
        }
    }
}

@Composable
private fun StorageSummaryCard(
    state: PacksUiState,
    actions: PacksScreenActions,
) {
    val context = LocalContext.current
    val usedText = Formatter.formatShortFileSize(context, state.usedStorageBytes)
    val freeText = Formatter.formatShortFileSize(context, state.freeStorageBytes)
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("packs_storage_card"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.packs_storage_heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.packs_storage_used, usedText),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.packs_storage_free, freeText),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            WifiOnlyRow(checked = state.wifiOnly, onCheckedChange = actions.onWifiOnlyChange)
            val labelRes =
                if (state.isRefreshingUpdates) R.string.packs_checking_updates else R.string.packs_check_updates
            Button(
                onClick = actions.onCheckUpdates,
                enabled = !state.isRefreshingUpdates,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .testTag("packs_check_updates_button"),
            ) {
                Text(text = stringResource(labelRes))
            }
        }
    }
}

@Composable
private fun WifiOnlyRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = StozharDimens.MinTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.packs_wifi_only_label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.packs_wifi_only_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag("packs_wifi_switch"),
        )
    }
}
