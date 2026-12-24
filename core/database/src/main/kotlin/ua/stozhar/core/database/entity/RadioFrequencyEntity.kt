package ua.stozhar.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One FM frequency of the offline Ukrainian Radio directory (APP-505).
 *
 * Populated from the validated `assets/radio/frequencies.json` bundle built
 * from `content/radio/`, so the directory is readable without a network. The
 * source attribution columns repeat on every row so any filtered list can show
 * the publisher and dates it came from.
 *
 * [sortOrder] preserves the curator order of the source list (oblast centre
 * entries come first inside each oblast), [oblastOrder] groups oblasts in the
 * official order.
 */
@Entity(tableName = "radio_frequencies")
data class RadioFrequencyEntity(
    @PrimaryKey val id: String,
    val oblastId: String,
    val oblastName: String,
    val oblastOrder: Int,
    val channelId: String,
    val channelName: String,
    val settlement: String,
    val frequencyMhz: Double,
    val isOblastCenter: Boolean,
    val note: String?,
    val sortOrder: Int,
    val sourcePublisher: String,
    val sourceUrl: String,
    val sourcePublishedAt: String,
    val sourceModifiedAt: String,
    val retrievedAt: String,
    val sourceSnapshotSha256: String,
)
