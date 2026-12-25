package ua.stozhar.feature.tools.radio

import kotlinx.serialization.json.Json
import ua.stozhar.core.database.entity.RadioFrequencyEntity

/**
 * Parses and validates the bundled radio directory JSON (APP-505).
 *
 * The content verifier (`content/radio/tools/verify_radio.py`) already gates
 * the asset in CI and in the Gradle build; this parser repeats the structural
 * checks so a corrupted APK asset fails visibly into the error state instead
 * of showing wrong frequencies.
 */
object RadioDirectoryParser {
    /** Only schema version this client understands. */
    const val SUPPORTED_SCHEMA_VERSION = 1

    private const val FM_MIN_MHZ = 64.0
    private const val FM_MAX_MHZ = 108.0

    private val json = Json { ignoreUnknownKeys = true }

    /** Parses [content] into attribution and ordered database rows. */
    internal fun parse(content: String): RadioDirectoryContent {
        val payload = json.decodeFromString(RadioDirectoryPayload.serializer(), content)
        require(payload.schemaVersion == SUPPORTED_SCHEMA_VERSION) {
            "Unsupported radio directory schema version: ${payload.schemaVersion}"
        }
        require(payload.oblasts.isNotEmpty()) { "Radio directory has no oblasts" }
        require(payload.channels.isNotEmpty()) { "Radio directory has no channels" }

        val source = payload.source.toInfo()
        require(source.url.startsWith("https://")) { "Radio source URL must be https: ${source.url}" }

        val collector = EntryCollector(channels = payload.channels, source = source)
        val entries = mutableListOf<RadioFrequencyEntity>()
        payload.oblasts.forEachIndexed { oblastIndex, oblast ->
            entries += collector.collect(oblast = oblast, oblastIndex = oblastIndex)
        }
        return RadioDirectoryContent(source = source, entries = entries)
    }

    /** Deterministic row id used to remove stale rows after content updates. */
    fun buildId(
        oblastId: String,
        channelId: String,
        settlement: String,
        frequencyMhz: Double,
    ): String = "$oblastId|$channelId|$settlement|$frequencyMhz"

    private fun RadioSourcePayload.toInfo(): RadioSourceInfo =
        RadioSourceInfo(
            publisher = publisher,
            title = title,
            url = url,
            publishedAt = publishedAt,
            modifiedAt = modifiedAt,
            retrievedAt = retrievedAt,
            snapshotSha256 = snapshotSha256,
        )

    /** Builds validated entities in source order while tracking ids and indices. */
    private class EntryCollector(
        channels: List<RadioChannelPayload>,
        private val source: RadioSourceInfo,
    ) {
        private val channelNames = channels.associate { it.id to it.name }
        private val seenIds = mutableSetOf<String>()
        private var sortOrder = 0

        fun collect(
            oblast: RadioOblastPayload,
            oblastIndex: Int,
        ): List<RadioFrequencyEntity> {
            require(oblast.frequencies.isNotEmpty()) { "Oblast ${oblast.id} has no frequencies" }
            return oblast.frequencies.map { frequency -> buildEntity(oblast, oblastIndex, frequency) }
        }

        private fun buildEntity(
            oblast: RadioOblastPayload,
            oblastIndex: Int,
            frequency: RadioFrequencyPayload,
        ): RadioFrequencyEntity {
            val channelName =
                channelNames[frequency.channel]
                    ?: throw IllegalArgumentException(
                        "Unknown radio channel '${frequency.channel}' in oblast ${oblast.id}",
                    )
            require(frequency.settlement.isNotBlank()) { "Empty settlement in oblast ${oblast.id}" }
            require(frequency.frequencyMhz in FM_MIN_MHZ..FM_MAX_MHZ) {
                "Frequency ${frequency.frequencyMhz} outside FM band in oblast ${oblast.id}"
            }
            val id = buildId(oblast.id, frequency.channel, frequency.settlement, frequency.frequencyMhz)
            require(seenIds.add(id)) { "Duplicate radio frequency entry: $id" }
            return RadioFrequencyEntity(
                id = id,
                oblastId = oblast.id,
                oblastName = oblast.name,
                oblastOrder = oblastIndex,
                channelId = frequency.channel,
                channelName = channelName,
                settlement = frequency.settlement,
                frequencyMhz = frequency.frequencyMhz,
                isOblastCenter = frequency.oblastCenter,
                note = frequency.note?.takeIf { it.isNotBlank() },
                sortOrder = sortOrder++,
                sourcePublisher = source.publisher,
                sourceUrl = source.url,
                sourcePublishedAt = source.publishedAt,
                sourceModifiedAt = source.modifiedAt,
                retrievedAt = source.retrievedAt,
                sourceSnapshotSha256 = source.snapshotSha256,
            )
        }
    }
}
