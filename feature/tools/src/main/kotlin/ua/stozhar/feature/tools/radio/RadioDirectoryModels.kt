package ua.stozhar.feature.tools.radio

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ua.stozhar.core.database.entity.RadioFrequencyEntity

/**
 * Serialized shape of `assets/radio/frequencies.json` produced from
 * `content/radio/frequencies.json` (APP-505).
 *
 * Unknown fields are ignored so the asset can gain metadata without breaking
 * older parsers as long as `schema_version` stays compatible.
 */
@Serializable
internal data class RadioDirectoryPayload(
    @SerialName("schema_version") val schemaVersion: Int,
    val source: RadioSourcePayload,
    val channels: List<RadioChannelPayload>,
    val oblasts: List<RadioOblastPayload>,
)

@Serializable
internal data class RadioSourcePayload(
    val publisher: String,
    val title: String,
    val url: String,
    @SerialName("published_at") val publishedAt: String,
    @SerialName("modified_at") val modifiedAt: String,
    @SerialName("retrieved_at") val retrievedAt: String,
    @SerialName("snapshot_sha256") val snapshotSha256: String,
)

@Serializable
internal data class RadioChannelPayload(
    val id: String,
    val name: String,
)

@Serializable
internal data class RadioOblastPayload(
    val id: String,
    val name: String,
    val center: String,
    val frequencies: List<RadioFrequencyPayload>,
)

@Serializable
internal data class RadioFrequencyPayload(
    val channel: String,
    val settlement: String,
    @SerialName("frequency_mhz") val frequencyMhz: Double,
    @SerialName("oblast_center") val oblastCenter: Boolean = false,
    val note: String? = null,
)

/** Source attribution displayed by the radio directory screen. */
data class RadioSourceInfo(
    val publisher: String,
    val title: String,
    val url: String,
    val publishedAt: String,
    val modifiedAt: String,
    val retrievedAt: String,
    val snapshotSha256: String,
)

/** Parsed asset: the attribution plus every frequency row ready for Room. */
internal data class RadioDirectoryContent(
    val source: RadioSourceInfo,
    val entries: List<RadioFrequencyEntity>,
)
