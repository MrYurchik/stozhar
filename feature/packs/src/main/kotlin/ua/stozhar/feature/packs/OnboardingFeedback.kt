package ua.stozhar.feature.packs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ua.stozhar.core.ui.theme.StozharDimens

/** Transient feedback banner for the onboarding wizard, dismissible by the user. */
@Composable
internal fun OnboardingMessageBanner(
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
