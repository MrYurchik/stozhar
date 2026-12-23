package ua.stozhar.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ua.stozhar.app.R
import ua.stozhar.app.links.openExternalLink
import ua.stozhar.app.version.AppVersion
import ua.stozhar.app.version.formatAppVersion
import ua.stozhar.app.version.readAppVersion
import ua.stozhar.core.ui.theme.StozharDimens

/**
 * About screen: installed app version, GPLv3 license and a link to the public
 * source repository. All links open in the user's browser; when no browser is
 * available the screen explains the failure instead of crashing.
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val version = rememberAppVersion()
    val repositoryUrl = stringResource(R.string.source_repository_url)
    val licenseUrl = stringResource(R.string.license_url)
    val versionText =
        if (version != null) {
            stringResource(R.string.about_version_format, formatAppVersion(version))
        } else {
            stringResource(R.string.about_version_unknown)
        }

    StozharScreenColumn(modifier = modifier) {
        AboutHeader(onBack = onBack)
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = versionText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        LicenseCard(
            licenseUrl = licenseUrl,
            openLink = { url -> openExternalLink(context, url) },
        )
        SourceCard(
            repositoryUrl = repositoryUrl,
            openLink = { url -> openExternalLink(context, url) },
        )
    }
}

@Composable
private fun AboutHeader(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(StozharDimens.MinTouchTarget),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_back),
                contentDescription = stringResource(R.string.action_back),
            )
        }
        ScreenHeading(text = stringResource(R.string.about_title))
    }
}

@Composable
private fun LicenseCard(
    licenseUrl: String,
    openLink: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    var linkFailed by remember { mutableStateOf(false) }
    AboutSection(
        title = stringResource(R.string.about_license_heading),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.about_license_name),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.about_license_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { linkFailed = !openLink(licenseUrl) },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = StozharDimens.MinTouchTarget),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        ) {
            Text(text = stringResource(R.string.about_open_license))
        }
        if (linkFailed) {
            LinkErrorMessage()
        }
    }
}

@Composable
private fun SourceCard(
    repositoryUrl: String,
    openLink: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    var linkFailed by remember { mutableStateOf(false) }
    AboutSection(
        title = stringResource(R.string.about_source_heading),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.about_source_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = repositoryUrl,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Button(
            onClick = { linkFailed = !openLink(repositoryUrl) },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = StozharDimens.MinTouchTarget),
        ) {
            Text(text = stringResource(R.string.about_open_source))
        }
        if (linkFailed) {
            LinkErrorMessage()
        }
    }
}

@Composable
private fun AboutSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun LinkErrorMessage(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.about_link_error),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun rememberAppVersion(): AppVersion? {
    val context = LocalContext.current
    return remember(context) { readAppVersion(context) }
}
