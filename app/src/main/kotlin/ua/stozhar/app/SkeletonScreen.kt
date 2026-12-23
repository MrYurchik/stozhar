package ua.stozhar.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.stozhar.app.report.ReportExporter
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
 * Placeholder screen proving that Compose, Material 3 and Hilt are wired up.
 * It also provides the owner-facing "Export report" action from APP-007.
 */
@Composable
fun SkeletonScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportState by remember { mutableStateOf<ExportState>(ExportState.Idle) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.skeleton_placeholder),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(24.dp))
            ExportReportSection(
                state = exportState,
                onExport = {
                    exportState = ExportState.InProgress
                    scope.launch {
                        exportState = exportReport(context)
                    }
                },
            )
        }
    }
}

@Composable
private fun ExportReportSection(
    state: ExportState,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Button(
            onClick = onExport,
            enabled = state != ExportState.InProgress,
        ) {
            val labelRes =
                if (state == ExportState.InProgress) {
                    R.string.export_report_in_progress
                } else {
                    R.string.export_report
                }
            Text(text = stringResource(labelRes))
        }
        ExportStatusMessage(state)
    }
}

@Composable
private fun ExportStatusMessage(
    state: ExportState,
    modifier: Modifier = Modifier,
) {
    if (state is ExportState.Saved) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.export_report_saved, state.path),
            modifier = modifier,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
    if (state is ExportState.Failed) {
        Spacer(modifier = Modifier.height(16.dp))
        val message = state.message ?: stringResource(R.string.export_report_unknown_error)
        Text(
            text = stringResource(R.string.export_report_failed, message),
            modifier = modifier,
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
