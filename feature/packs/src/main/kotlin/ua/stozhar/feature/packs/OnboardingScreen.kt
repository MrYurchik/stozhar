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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
 * First-run onboarding wizard: shows device free storage and preset data
 * bundles (Minimal, Recommended, Full) with sizes derived from sources.
 * Bundles exceeding available storage are clearly blocked.
 */
@Composable
fun OnboardingScreen(
    onBack: () -> Unit,
    onComplete: (openPacks: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: OnboardingViewModel = viewModel(factory = OnboardingViewModel.factory(context))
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

    LaunchedEffect(state.completed, state.openPacksOnComplete) {
        if (state.completed) {
            onComplete(state.openPacksOnComplete)
        }
    }

    OnboardingScreenContent(
        state = state,
        actions =
            OnboardingScreenActions(
                onBack = onBack,
                onRetryLoad = viewModel::retryLoad,
                onSelectBundle = viewModel::selectBundle,
                onStartSelectedBundle = viewModel::startSelectedBundle,
                onSkip = viewModel::skipOnboarding,
                onDismissMessage = viewModel::dismissMessage,
            ),
        modifier = modifier,
    )
}

/** Stateless content composable for [OnboardingScreen]. */
@Composable
fun OnboardingScreenContent(
    state: OnboardingUiState,
    actions: OnboardingScreenActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .testTag("onboarding_list"),
        contentPadding =
            PaddingValues(
                horizontal = StozharDimens.ScreenPadding,
                vertical = 16.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") { OnboardingHeader(onBack = actions.onBack) }
        item(key = "subtitle") {
            Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.isOffline) {
            item(key = "offline_banner") { OnboardingOfflineBanner() }
        }
        state.message?.let { message ->
            item(key = "message_banner") {
                OnboardingMessageBanner(
                    message = message,
                    onDismiss = actions.onDismissMessage,
                )
            }
        }
        if (!state.isLoading && !state.loadFailed) {
            item(key = "device_storage") { DeviceStorageSummaryCard(state = state) }
        }
        onboardingBody(state = state, actions = actions)
    }
}

private fun LazyListScope.onboardingBody(
    state: OnboardingUiState,
    actions: OnboardingScreenActions,
) {
    when {
        state.isLoading -> {
            item(key = "loading") { OnboardingLoadingCard() }
        }

        state.loadFailed -> {
            item(key = "error") { OnboardingErrorCard(onRetry = actions.onRetryLoad) }
        }

        state.isEmpty -> {
            item(key = "empty") { EmptyStateCard(onRetry = actions.onRetryLoad) }
        }

        else -> {
            items(items = state.bundles, key = { it.id.name }) { bundle ->
                BundleCard(
                    bundle = bundle,
                    isSelected = bundle.id == state.selectedBundleId,
                    onSelect = { actions.onSelectBundle(bundle.id) },
                )
            }
            item(key = "actions") {
                OnboardingFooterActions(
                    state = state,
                    onStart = actions.onStartSelectedBundle,
                    onSkip = actions.onSkip,
                )
            }
        }
    }
}

@Composable
private fun OnboardingHeader(onBack: () -> Unit) {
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
            text = stringResource(R.string.onboarding_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun OnboardingOfflineBanner() {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("onboarding_offline_banner"),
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
                text = stringResource(R.string.onboarding_offline_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun OnboardingMessageBanner(
    message: OnboardingMessage,
    onDismiss: () -> Unit,
) {
    val text =
        when (message) {
            OnboardingMessage.NoStorageAvailable -> {
                stringResource(R.string.onboarding_msg_no_storage)
            }

            OnboardingMessage.Offline -> {
                stringResource(R.string.onboarding_msg_offline)
            }

            is OnboardingMessage.StartPartialFailure -> {
                val (s, f, o) = Triple(message.startedCount, message.failedCount, message.offlineCount)
                if (o > 0 && f > 0) {
                    stringResource(R.string.onboarding_msg_partial_failure_and_offline, s, f, o)
                } else if (o > 0) {
                    stringResource(R.string.onboarding_msg_partial_offline, s, o)
                } else {
                    stringResource(R.string.onboarding_msg_partial_failure, s, f)
                }
            }

            OnboardingMessage.StartFailed -> {
                stringResource(R.string.onboarding_msg_start_failed)
            }
        }
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("onboarding_message_banner"),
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
                text = text,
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
private fun DeviceStorageSummaryCard(state: OnboardingUiState) {
    val context = LocalContext.current
    val freeText = Formatter.formatShortFileSize(context, state.freeStorageBytes)
    val headroomText = Formatter.formatShortFileSize(context, state.headroomBytes)
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("onboarding_storage_card"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_device_heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.packs_storage_free, freeText),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            state.totalRamBytes?.let { ramBytes ->
                val ramText = Formatter.formatShortFileSize(context, ramBytes)
                Text(
                    text = stringResource(R.string.onboarding_device_ram, ramText),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.onboarding_headroom_hint, headroomText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnboardingFooterActions(
    state: OnboardingUiState,
    onStart: () -> Unit,
    onSkip: () -> Unit,
) {
    val selected = state.selectedBundle
    val canStart = selected != null && selected.fitsStorage && !state.isStartingDownloads
    val primaryLabelRes =
        when {
            state.isStartingDownloads -> R.string.onboarding_action_starting
            selected?.allInstalled == true -> R.string.onboarding_action_continue
            else -> R.string.onboarding_action_download_bundle
        }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onStart,
            enabled = canStart,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .testTag("onboarding_start_button"),
        ) {
            Text(text = stringResource(primaryLabelRes))
        }
        OutlinedButton(
            onClick = onSkip,
            enabled = !state.isStartingDownloads,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .testTag("onboarding_skip_button"),
        ) {
            Text(text = stringResource(R.string.onboarding_action_skip))
        }
    }
}

@Composable
private fun OnboardingLoadingCard() {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("onboarding_loading"),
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
                text = stringResource(R.string.onboarding_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun OnboardingErrorCard(onRetry: () -> Unit) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("onboarding_error"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_error_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.onboarding_error_body),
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
