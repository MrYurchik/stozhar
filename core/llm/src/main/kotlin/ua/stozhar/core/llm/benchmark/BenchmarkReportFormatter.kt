package ua.stozhar.core.llm.benchmark

import java.util.Locale

/**
 * Serializes [BenchmarkReport] into machine-readable JSON and human-readable
 * Markdown for CP-1 owner feedback and `docs/MODELS.md`.
 *
 * Pure Kotlin with no Android `org.json` dependency so JVM unit tests can
 * verify the exact output.
 */
object BenchmarkReportFormatter {
    private const val BYTES_PER_MIB = 1024.0 * 1024.0
    private const val KB_PER_MIB = 1024.0
    private const val ROUND_FACTOR = 100.0
    private const val HEX_CONTROL_LIMIT = 0x20

    /** Formats [report] as indented JSON. */
    fun formatJson(report: BenchmarkReport): String =
        buildString {
            appendLine("{")
            appendField("schemaVersion", report.schemaVersion, indent = 2)
            appendField("generatedAtIso", report.generatedAtIso, indent = 2)
            appendField("appVersion", report.appVersion, indent = 2)
            appendField("llamaCppVersion", report.llamaCppVersion, indent = 2)
            appendDeviceJson(report.device)
            appendConfigJson(report)
            appendLine("  \"models\": [")
            report.models.forEachIndexed { modelIndex, model ->
                appendModelJson(model, isLast = modelIndex == report.models.lastIndex)
            }
            appendLine("  ]")
            append("}")
        }

    /** Formats [report] as a Markdown document suitable for CP-1 review. */
    fun formatMarkdown(report: BenchmarkReport): String =
        buildString {
            appendLine("# Stozhar On-Device LLM Benchmark Report")
            appendLine()
            appendLine("- **Generated:** `${report.generatedAtIso}`")
            appendLine("- **App version:** `${report.appVersion}`")
            appendLine("- **llama.cpp:** `${report.llamaCppVersion}`")
            appendLine(
                "- **Device:** ${report.device.manufacturer} ${report.device.model} " +
                    "(Android ${report.device.androidRelease}, API ${report.device.sdkInt})",
            )
            appendLine(
                "- **CPU / ABIs:** ${report.device.availableCores} cores, " +
                    report.device.supportedAbis.joinToString(", "),
            )
            appendLine("- **Total RAM:** ${formatMiB(report.device.totalRamBytes / BYTES_PER_MIB)} MiB")
            appendLine(
                "- **Config:** ctx=${report.config.contextSize}, " +
                    "batch=${report.config.batchSize}, threads=${report.config.threadCount}, " +
                    "maxTokens=${report.generationParams.maxTokens}, " +
                    "temp=${report.generationParams.temperature}",
            )
            appendLine()
            appendLine("## Summary")
            appendLine()
            appendLine(
                "| Model | File (MiB) | Load (ms) | Avg tok/s | Med tok/s | Avg TTFT (ms) | " +
                    "Peak PSS (MiB) | Max thermal | Max battery C | Done/Fail |",
            )
            appendLine("|---|---:|---:|---:|---:|---:|---:|---|---:|---:|")
            for (model in report.models) {
                val temp = model.maxBatteryTempCelsius?.let { formatOne(it.toDouble()) } ?: "n/a"
                val ttft = model.avgTtftMs?.let { formatOne(it) } ?: "n/a"
                appendLine(
                    "| ${escapeMarkdownCell(model.displayName)} | " +
                        "${formatOne(model.modelFileSizeBytes / BYTES_PER_MIB)} | " +
                        "${model.loadDurationMs} | ${formatTwo(model.avgTokensPerSecond)} | " +
                        "${formatTwo(model.medianTokensPerSecond)} | $ttft | " +
                        "${formatOne(model.peakPssKb / KB_PER_MIB)} | " +
                        "${escapeMarkdownCell(model.maxThermalStatusLabel)} | " +
                        "$temp | ${model.completedPrompts}/${model.failedPrompts} |",
                )
            }
            for (model in report.models) {
                appendLine()
                appendLine("## ${model.displayName} (`${model.modelFileName}`)")
                for (result in model.results) {
                    appendPromptMarkdown(result)
                }
            }
        }

    private fun StringBuilder.appendPromptMarkdown(result: PromptBenchmarkResult) {
        val ttft = result.ttftMs?.toString() ?: "n/a"
        val tempAfter = result.thermalAfter.batteryTempCelsius?.let { formatOne(it.toDouble()) } ?: "n/a"
        appendLine()
        appendLine("### ${result.promptId} (${result.category.label})")
        appendLine("- **Prompt:** ${result.promptText}")
        appendLine(
            "- **Metrics:** ${result.generatedTokens} tok, ${result.durationMs} ms, " +
                "${formatTwo(result.tokensPerSecond)} tok/s, TTFT=$ttft ms, " +
                "stop=${result.stopReason ?: "ERROR"}, " +
                "PSS=${formatOne(result.memoryAfter.totalPssKb / KB_PER_MIB)} MiB, " +
                "thermal=${result.thermalAfter.thermalStatusLabel}, battery=$tempAfter C",
        )
        if (result.errorMessage != null) {
            appendLine("- **Error:** ${result.errorMessage}")
        } else {
            appendLine()
            appendLine(result.answerText.trim())
        }
    }

    private fun StringBuilder.appendDeviceJson(device: DeviceSnapshot) {
        appendLine("  \"device\": {")
        appendField("manufacturer", device.manufacturer, indent = 4)
        appendField("model", device.model, indent = 4)
        appendField("androidRelease", device.androidRelease, indent = 4)
        appendField("sdkInt", device.sdkInt, indent = 4)
        appendLine("    \"supportedAbis\": [${device.supportedAbis.joinToString(", ") { quote(it) }}],")
        appendField("totalRamBytes", device.totalRamBytes, indent = 4)
        appendField("availableCores", device.availableCores, indent = 4, trailingComma = false)
        appendLine("  },")
    }

    private fun StringBuilder.appendConfigJson(report: BenchmarkReport) {
        appendLine("  \"config\": {")
        appendField("contextSize", report.config.contextSize, indent = 4)
        appendField("batchSize", report.config.batchSize, indent = 4)
        appendField("threadCount", report.config.threadCount, indent = 4, trailingComma = false)
        appendLine("  },")
        appendLine("  \"generationParams\": {")
        appendField("maxTokens", report.generationParams.maxTokens, indent = 4)
        appendField("temperature", report.generationParams.temperature.toDouble(), indent = 4)
        appendField("topK", report.generationParams.topK, indent = 4)
        appendField("topP", report.generationParams.topP.toDouble(), indent = 4)
        appendField("repeatPenalty", report.generationParams.repeatPenalty.toDouble(), indent = 4)
        appendField("seed", report.generationParams.seed, indent = 4, trailingComma = false)
        appendLine("  },")
    }

    private fun StringBuilder.appendModelJson(
        model: ModelBenchmarkSummary,
        isLast: Boolean,
    ) {
        appendLine("    {")
        appendField("candidateId", model.candidateId, indent = 6)
        appendField("displayName", model.displayName, indent = 6)
        appendField("modelFileName", model.modelFileName, indent = 6)
        appendField("modelFileSizeBytes", model.modelFileSizeBytes, indent = 6)
        appendField("loadDurationMs", model.loadDurationMs, indent = 6)
        appendField("peakPssKb", model.peakPssKb, indent = 6)
        appendField("peakRssKb", model.peakRssKb, indent = 6)
        appendField("avgTokensPerSecond", roundTwo(model.avgTokensPerSecond), indent = 6)
        appendField("medianTokensPerSecond", roundTwo(model.medianTokensPerSecond), indent = 6)
        appendField("avgTtftMs", model.avgTtftMs?.let(::roundTwo), indent = 6)
        appendField("maxThermalStatusCode", model.maxThermalStatusCode, indent = 6)
        appendField("maxThermalStatusLabel", model.maxThermalStatusLabel, indent = 6)
        appendField("maxBatteryTempCelsius", model.maxBatteryTempCelsius?.toDouble()?.let(::roundTwo), indent = 6)
        appendField("completedPrompts", model.completedPrompts, indent = 6)
        appendField("failedPrompts", model.failedPrompts, indent = 6)
        appendField("totalDurationMs", model.totalDurationMs, indent = 6)
        appendLine("      \"results\": [")
        model.results.forEachIndexed { index, result ->
            appendResultJson(result, isLast = index == model.results.lastIndex)
        }
        appendLine("      ]")
        appendLine(if (isLast) "    }" else "    },")
    }

    private fun StringBuilder.appendResultJson(
        result: PromptBenchmarkResult,
        isLast: Boolean,
    ) {
        appendLine("        {")
        appendField("promptId", result.promptId, indent = 10)
        appendField("category", result.category.id, indent = 10)
        appendField("promptText", result.promptText, indent = 10)
        appendField("answerText", result.answerText, indent = 10)
        appendField("stopReason", result.stopReason?.name, indent = 10)
        appendField("generatedTokens", result.generatedTokens, indent = 10)
        appendField("durationMs", result.durationMs, indent = 10)
        appendField("ttftMs", result.ttftMs, indent = 10)
        appendField("tokensPerSecond", roundTwo(result.tokensPerSecond), indent = 10)
        appendField("pssBeforeKb", result.memoryBefore.totalPssKb, indent = 10)
        appendField("pssAfterKb", result.memoryAfter.totalPssKb, indent = 10)
        appendField("rssAfterKb", result.memoryAfter.totalRssKb, indent = 10)
        appendField("availMemBytes", result.memoryAfter.availMemBytes, indent = 10)
        appendField("lowMemory", result.memoryAfter.lowMemory, indent = 10)
        appendField("thermalBefore", result.thermalBefore.thermalStatusLabel, indent = 10)
        appendField("thermalAfter", result.thermalAfter.thermalStatusLabel, indent = 10)
        appendField(
            "batteryTempAfterCelsius",
            result.thermalAfter.batteryTempCelsius
                ?.toDouble()
                ?.let(::roundTwo),
            indent = 10,
        )
        appendField("errorMessage", result.errorMessage, indent = 10, trailingComma = false)
        appendLine(if (isLast) "        }" else "        },")
    }

    private fun StringBuilder.appendField(
        key: String,
        value: Any?,
        indent: Int,
        trailingComma: Boolean = true,
    ) {
        append(" ".repeat(indent))
        append(quote(key))
        append(": ")
        when (value) {
            null -> append("null")
            is String -> append(quote(value))
            is Boolean, is Int, is Long, is Double -> append(value.toString())
            else -> append(quote(value.toString()))
        }
        if (trailingComma) append(',')
        appendLine()
    }

    internal fun quote(raw: String): String =
        buildString(raw.length + 2) {
            append('\"')
            for (ch in raw) {
                when (ch) {
                    '\\' -> {
                        append("\\\\")
                    }

                    '\"' -> {
                        append("\\\"")
                    }

                    '\b' -> {
                        append("\\b")
                    }

                    '\u000C' -> {
                        append("\\f")
                    }

                    '\n' -> {
                        append("\\n")
                    }

                    '\r' -> {
                        append("\\r")
                    }

                    '\t' -> {
                        append("\\t")
                    }

                    else -> {
                        if (ch.code < HEX_CONTROL_LIMIT) {
                            append(String.format(Locale.US, "\\u%04x", ch.code))
                        } else {
                            append(ch)
                        }
                    }
                }
            }
            append('\"')
        }

    private fun roundTwo(value: Double): Double = Math.round(value * ROUND_FACTOR) / ROUND_FACTOR
}

private fun formatOne(value: Double): String = String.format(Locale.US, "%.1f", value)

private fun formatTwo(value: Double): String = String.format(Locale.US, "%.2f", value)

private fun formatMiB(value: Double): String = formatOne(value)

private fun escapeMarkdownCell(raw: String): String = raw.replace("|", "\\|").replace("\n", " ")
