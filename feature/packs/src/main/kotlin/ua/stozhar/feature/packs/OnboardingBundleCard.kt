package ua.stozhar.feature.packs

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ua.stozhar.core.ui.theme.StozharDimens

@Composable
internal fun BundleCard(
    bundle: OnboardingBundleUiModel,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    val borderColor = bundleBorderColor(bundle = bundle, isSelected = isSelected)
    val borderWidth = if (isSelected && bundle.fitsStorage) 2.dp else 1.dp
    val selected = isSelected && bundle.fitsStorage

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(
                    selected = selected,
                    enabled = bundle.fitsStorage,
                    role = Role.RadioButton,
                    onClick = onSelect,
                ).testTag("onboarding_bundle_${bundle.id.name.lowercase()}"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BundleCardHeader(bundle = bundle, isSelected = isSelected)
            Text(
                text = stringResource(bundleDescriptionRes(bundle.id)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BundleSizeDetails(bundle = bundle)
        }
    }
}

@Composable
private fun BundleCardHeader(
    bundle: OnboardingBundleUiModel,
    isSelected: Boolean,
) {
    val titleColor =
        if (bundle.fitsStorage) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = isSelected && bundle.fitsStorage,
            onClick = null,
            enabled = bundle.fitsStorage,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(bundleTitleRes(bundle.id)),
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
            )
            Text(
                text = stringResource(R.string.onboarding_bundle_pack_count, bundle.packIds.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BundleSizeDetails(bundle: OnboardingBundleUiModel) {
    val context = LocalContext.current
    val totalSizeText = Formatter.formatShortFileSize(context, bundle.totalKnownBytes)
    val totalLabelRes =
        if (bundle.unknownSizeCount > 0) {
            R.string.onboarding_bundle_size_plus_catalog
        } else {
            R.string.onboarding_bundle_size_known
        }
    Text(
        text = stringResource(totalLabelRes, totalSizeText),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    if (bundle.allInstalled) {
        Text(
            text = stringResource(R.string.onboarding_bundle_all_installed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    } else if (bundle.remainingDownloadBytes != bundle.totalKnownBytes) {
        val remainingSizeText = Formatter.formatShortFileSize(context, bundle.remainingDownloadBytes)
        Text(
            text = stringResource(R.string.onboarding_bundle_remaining, remainingSizeText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    if (!bundle.fitsStorage) {
        val shortfallText = Formatter.formatShortFileSize(context, bundle.shortfallBytes)
        Text(
            text = stringResource(R.string.onboarding_bundle_insufficient_storage, shortfallText),
            modifier = Modifier.testTag("onboarding_bundle_blocked_${bundle.id.name.lowercase()}"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun bundleBorderColor(
    bundle: OnboardingBundleUiModel,
    isSelected: Boolean,
) = when {
    !bundle.fitsStorage -> MaterialTheme.colorScheme.error
    isSelected -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.outlineVariant
}

private fun bundleTitleRes(id: OnboardingBundleId): Int =
    when (id) {
        OnboardingBundleId.MINIMAL -> R.string.onboarding_bundle_minimal_title
        OnboardingBundleId.RECOMMENDED -> R.string.onboarding_bundle_recommended_title
        OnboardingBundleId.FULL -> R.string.onboarding_bundle_full_title
    }

private fun bundleDescriptionRes(id: OnboardingBundleId): Int =
    when (id) {
        OnboardingBundleId.MINIMAL -> R.string.onboarding_bundle_minimal_desc
        OnboardingBundleId.RECOMMENDED -> R.string.onboarding_bundle_recommended_desc
        OnboardingBundleId.FULL -> R.string.onboarding_bundle_full_desc
    }
