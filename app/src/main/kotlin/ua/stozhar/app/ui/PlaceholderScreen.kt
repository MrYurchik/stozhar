package ua.stozhar.app.ui

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ua.stozhar.app.R

/**
 * Placeholder for tabs whose feature modules land in later tasks. It keeps the
 * navigation shell usable for owner builds from the first checkpoint.
 */
@Composable
fun SectionPlaceholderScreen(
    @StringRes titleRes: Int,
    @StringRes bodyRes: Int,
    modifier: Modifier = Modifier,
) {
    StozharScreenColumn(modifier = modifier) {
        ScreenHeading(text = stringResource(titleRes))
        Text(
            text = stringResource(R.string.section_in_development),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(bodyRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}
