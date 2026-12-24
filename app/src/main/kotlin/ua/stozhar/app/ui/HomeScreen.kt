package ua.stozhar.app.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.stozhar.app.R
import ua.stozhar.app.report.ReportExporter
import ua.stozhar.core.ui.theme.StozharDimens
import java.io.IOException

private sealed interface ExportState {
    data object Idle : ExportState

    data object InProgress : ExportState

    data class Saved(
        val path: String,
    ) : ExportState

    data class Failed(
        val message: String?,
    ) : ExportState
}

/**
 * Home tab: short offline-survival overview, the owner-facing diagnostic
 * report export (APP-007) and the entry point to the About screen.
 */
@Composable
fun HomeScreen(
    onGuidesClick: () -> Unit,
    onPacksClick: () -> Unit,
    onOnboardingClick: () -> Unit,
    onAboutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportState by remember { mutableStateOf<ExportState>(ExportState.Idle) }

    StozharScreenColumn(modifier = modifier) {
        ScreenHeading(text = stringResource(R.string.tab_home))
        Text(
            text = stringResource(R.string.home_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Button(
            onClick = onGuidesClick,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = StozharDimens.MinTouchTarget)
                    .testTag("home_guides_button"),
        ) {
            Text(text = stringResource(R.string.home_guides_action))
        }
        HomeActionButton(
            labelRes = R.string.home_packs_action,
            onClick = onPacksClick,
            modifier = Modifier.testTag("home_packs_button"),
        )
        HomeActionButton(
            labelRes = R.string.home_onboarding_action,
            onClick = onOnboardingClick,
            modifier = Modifier.testTag("home_onboarding_button"),
        )
        ExportReportCard(
            state = exportState,
            onExport = {
                exportState = ExportState.InProgress
                scope.launch {
                    exportState = exportReport(context)
                }
            },
        )
        HomeActionButton(
            labelRes = R.string.home_about_action,
            onClick = onAboutClick,
        )
    }
}

@Composable
private fun HomeActionButton(
    labelRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = StozharDimens.MinTouchTarget),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    ) {
        Text(text = stringResource(labelRes))
    }
}

@Composable
private fun ExportReportCard(
    state: ExportState,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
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
                text = stringResource(R.string.home_export_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ExportReportButton(
                state = state,
                onExport = onExport,
            )
            ExportStatusMessage(state = state)
        }
    }
}

@Composable
private fun ExportReportButton(
    state: ExportState,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onExport,
        enabled = state != ExportState.InProgress,
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = StozharDimens.MinTouchTarget),
    ) {
        val labelRes =
            if (state == ExportState.InProgress) {
                R.string.export_report_in_progress
            } else {
                R.string.export_report
            }
        Text(text = stringResource(labelRes))
    }
}

@Composable
private fun ExportStatusMessage(
    state: ExportState,
    modifier: Modifier = Modifier,
) {
    if (state is ExportState.Saved) {
        Text(
            text = stringResource(R.string.export_report_saved, state.path),
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
    if (state is ExportState.Failed) {
        val message = state.message ?: stringResource(R.string.export_report_unknown_error)
        Text(
            text = stringResource(R.string.export_report_failed, message),
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
    }
}

private suspend fun exportReport(context: Context): ExportState =
    try {
        val report =
            withContext(Dispatchers.IO) {
                ReportExporter(context.applicationContext).export()
            }
        ExportState.Saved(report.displayPath)
    } catch (e: IOException) {
        ExportState.Failed(e.message)
    }
