package ua.stozhar.benchmark.llm

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.stozhar.core.llm.GenerationParams
import ua.stozhar.core.llm.LlmConfig
import ua.stozhar.core.llm.LlmEngine
import ua.stozhar.core.llm.LlmException
import ua.stozhar.core.llm.benchmark.AndroidBenchmarkMetricsSampler
import ua.stozhar.core.llm.benchmark.BenchmarkProgress
import ua.stozhar.core.llm.benchmark.BenchmarkPrompt
import ua.stozhar.core.llm.benchmark.BenchmarkPrompts
import ua.stozhar.core.llm.benchmark.BenchmarkReport
import ua.stozhar.core.llm.benchmark.BenchmarkReportExporter
import ua.stozhar.core.llm.benchmark.BenchmarkRunOptions
import ua.stozhar.core.llm.benchmark.BenchmarkRunner
import ua.stozhar.core.llm.benchmark.ModelBenchmarkSummary
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.Locale

/**
 * Standalone offline benchmark activity delivered to CP-1 so the owner can
 * run the 50 Ukrainian prompts on a real phone and export JSON + Markdown
 * reports without needing adb or a computer.
 */
class BenchmarkActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val engine = LlmEngine()
    private val completedSummaries = mutableListOf<ModelBenchmarkSummary>()
    private lateinit var sampler: AndroidBenchmarkMetricsSampler
    private lateinit var exporter: BenchmarkReportExporter
    private lateinit var runner: BenchmarkRunner
    private lateinit var views: BenchmarkViews

    private var selectedModelFile: File? = null
    private var activeJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_benchmark)

        sampler = AndroidBenchmarkMetricsSampler(applicationContext)
        exporter = BenchmarkReportExporter(applicationContext)
        runner = BenchmarkRunner(engine, sampler)
        views = BenchmarkViews.bind(this)

        views.pickModelButton.setOnClickListener {
            val intent =
                Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_PICK_MODEL)
        }
        views.runQuickButton.setOnClickListener { startBenchmark(BenchmarkPrompts.quickSubset) }
        views.runFullButton.setOnClickListener { startBenchmark(BenchmarkPrompts.all) }
        views.cancelButton.setOnClickListener {
            activeJob?.cancel()
            engine.cancel()
        }
        views.exportButton.setOnClickListener { exportReports() }

        discoverLocalModels()
        updateButtons(running = false)
    }

    override fun onDestroy() {
        activeJob?.cancel()
        engine.cancel()
        scope.cancel()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_PICK_MODEL && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            copySelectedModel(uri)
        }
    }

    private fun discoverLocalModels() {
        val files = listGgufModels(modelsDirectory(this))
        views.discoveredText.text = getString(R.string.models_discovered, files.size)
        if (selectedModelFile == null && files.isNotEmpty()) {
            selectedModelFile = files.first()
            views.selectedModelText.text = files.first().name
        }
    }

    private fun copySelectedModel(uri: Uri) {
        views.statusText.text = getString(R.string.status_copying)
        updateButtons(running = true)
        scope.launch {
            try {
                val copied =
                    withContext(Dispatchers.IO) {
                        val fileName = resolveDisplayName(applicationContext, uri) ?: DEFAULT_MODEL_NAME
                        val target = File(modelsDirectory(applicationContext), fileName)
                        contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        } ?: throw IOException("Cannot open selected file")
                        target
                    }
                selectedModelFile = copied
                views.selectedModelText.text = copied.name
                views.statusText.text = getString(R.string.status_idle)
                discoverLocalModels()
            } catch (error: IOException) {
                views.statusText.text =
                    getString(R.string.status_failed, error.message ?: error::class.java.simpleName)
            } finally {
                updateButtons(running = false)
            }
        }
    }

    private fun startBenchmark(prompts: List<BenchmarkPrompt>) {
        val modelFile = selectedModelFile ?: return
        views.progressBar.max = prompts.size
        views.progressBar.progress = 0
        views.progressBar.visibility = View.VISIBLE
        views.detailText.text = ""
        updateButtons(running = true)

        activeJob =
            scope.launch {
                try {
                    val summary =
                        runner.runModel(
                            modelFile = modelFile,
                            options = BenchmarkRunOptions(prompts = prompts),
                            onProgress = { progress -> runOnUiThread { renderProgress(progress) } },
                        )
                    completedSummaries.add(summary)
                    views.statusText.text =
                        getString(
                            R.string.status_done,
                            summary.completedPrompts,
                            summary.failedPrompts,
                            summary.avgTokensPerSecond,
                            summary.peakPssKb / KB_PER_MIB,
                            summary.maxThermalStatusLabel,
                        )
                } catch (_: CancellationException) {
                    views.statusText.text = getString(R.string.status_cancelled)
                } catch (error: LlmException) {
                    views.statusText.text =
                        getString(R.string.status_failed, error.message ?: error::class.java.simpleName)
                } catch (error: IllegalStateException) {
                    views.statusText.text =
                        getString(R.string.status_failed, error.message ?: error::class.java.simpleName)
                } finally {
                    views.progressBar.visibility = View.INVISIBLE
                    updateButtons(running = false)
                }
            }
    }

    private fun renderProgress(progress: BenchmarkProgress) {
        views.progressBar.progress = progress.promptIndex
        views.statusText.text =
            getString(
                R.string.status_running,
                progress.promptIndex,
                progress.totalPrompts,
                progress.currentPromptId,
            )
        val tps =
            progress.lastTokensPerSecond?.let { String.format(Locale.US, "%.2f", it) }
                ?: getString(R.string.value_na)
        val temp =
            progress.currentBatteryTempCelsius?.let { String.format(Locale.US, "%.1f", it) }
                ?: getString(R.string.value_na)
        views.detailText.text =
            getString(
                R.string.status_progress_detail,
                tps,
                progress.currentPssKb / KB_PER_MIB,
                progress.currentThermalLabel,
                temp,
            )
    }

    private fun exportReports() {
        if (completedSummaries.isEmpty()) {
            views.statusText.text = getString(R.string.status_export_empty)
            return
        }
        val report =
            BenchmarkReport(
                schemaVersion = BenchmarkReport.SCHEMA_VERSION,
                generatedAtIso = Instant.now().toString(),
                appVersion = appVersionLabel(applicationContext),
                llamaCppVersion = engine.nativeVersion,
                device = sampler.sampleDevice(),
                config = LlmConfig(),
                generationParams = GenerationParams(),
                models = completedSummaries.toList(),
            )
        scope.launch {
            try {
                val saved = withContext(Dispatchers.IO) { exporter.export(report) }
                views.statusText.text =
                    getString(R.string.status_exported, saved.jsonDisplayPath, saved.markdownDisplayPath)
            } catch (error: IOException) {
                views.statusText.text =
                    getString(R.string.status_failed, error.message ?: error::class.java.simpleName)
            }
        }
    }

    private fun updateButtons(running: Boolean) {
        val hasModel = selectedModelFile != null
        views.pickModelButton.isEnabled = !running
        views.runQuickButton.isEnabled = !running && hasModel
        views.runFullButton.isEnabled = !running && hasModel
        views.cancelButton.isEnabled = running
        views.exportButton.isEnabled = !running && completedSummaries.isNotEmpty()
    }

    private data class BenchmarkViews(
        val selectedModelText: TextView,
        val discoveredText: TextView,
        val statusText: TextView,
        val detailText: TextView,
        val progressBar: ProgressBar,
        val pickModelButton: Button,
        val runQuickButton: Button,
        val runFullButton: Button,
        val cancelButton: Button,
        val exportButton: Button,
    ) {
        companion object {
            fun bind(activity: Activity): BenchmarkViews =
                BenchmarkViews(
                    selectedModelText = activity.findViewById(R.id.selectedModelText),
                    discoveredText = activity.findViewById(R.id.discoveredText),
                    statusText = activity.findViewById(R.id.statusText),
                    detailText = activity.findViewById(R.id.detailText),
                    progressBar = activity.findViewById(R.id.progressBar),
                    pickModelButton = activity.findViewById(R.id.pickModelButton),
                    runQuickButton = activity.findViewById(R.id.runQuickButton),
                    runFullButton = activity.findViewById(R.id.runFullButton),
                    cancelButton = activity.findViewById(R.id.cancelButton),
                    exportButton = activity.findViewById(R.id.exportButton),
                )
        }
    }

    private companion object {
        const val REQUEST_PICK_MODEL = 1001
        const val DEFAULT_MODEL_NAME = "model.gguf"
        const val KB_PER_MIB = 1024.0
    }
}

private const val MODELS_DIR = "models"
private const val GGUF_EXT = "gguf"
private const val UNKNOWN = "unknown"

private fun modelsDirectory(context: Context): File =
    (context.getExternalFilesDir(MODELS_DIR) ?: File(context.filesDir, MODELS_DIR)).apply { mkdirs() }

private fun listGgufModels(dir: File): List<File> =
    dir.listFiles { file -> file.isFile && file.name.endsWith(GGUF_EXT, ignoreCase = true) }?.toList().orEmpty()

private fun resolveDisplayName(
    context: Context,
    uri: Uri,
): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            return cursor.getString(0)?.takeIf { it.isNotBlank() }
        }
    }
    return uri.lastPathSegment
}

private fun appVersionLabel(context: Context): String =
    try {
        val info =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        val code = PackageInfoCompat.getLongVersionCode(info)
        "${info.versionName ?: UNKNOWN} ($code)"
    } catch (_: PackageManager.NameNotFoundException) {
        UNKNOWN
    }
