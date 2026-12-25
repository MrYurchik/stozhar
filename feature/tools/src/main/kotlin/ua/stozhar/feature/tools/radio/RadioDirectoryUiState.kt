package ua.stozhar.feature.tools.radio

import ua.stozhar.core.database.entity.RadioFrequencyEntity
import java.util.Locale

/** Actions dispatched by the radio directory screen. */
data class RadioDirectoryActions(
    val onQueryChange: (String) -> Unit,
    val onSelectChannel: (String?) -> Unit,
    val onClearFilters: () -> Unit,
    val onRetry: () -> Unit,
    val onOpenSource: (String) -> Unit,
)

/** Active search query and channel selection of the radio directory. */
data class RadioDirectoryFilters(
    val query: String = "",
    val selectedChannelId: String? = null,
)

/** Channel filter chip option derived from the loaded directory rows. */
data class RadioChannelOption(
    val id: String,
    val name: String,
)

/** One oblast section with its frequency rows in curator order. */
data class RadioOblastGroup(
    val oblastId: String,
    val oblastName: String,
    val entries: List<RadioFrequencyEntity>,
)

/** Immutable UI state of the offline regional radio directory screen (APP-505). */
data class RadioDirectoryUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val query: String = "",
    val selectedChannelId: String? = null,
    val channels: List<RadioChannelOption> = emptyList(),
    val groups: List<RadioOblastGroup> = emptyList(),
    val totalCount: Int = 0,
    val visibleCount: Int = 0,
    val source: RadioSourceInfo? = null,
) {
    val isEmpty: Boolean
        get() = !isLoading && !hasError && totalCount == 0

    val isNoMatches: Boolean
        get() = !isLoading && totalCount > 0 && visibleCount == 0
}

/** Formats a frequency the Ukrainian way: `105 FM`, `92,6 FM`. */
fun formatFrequency(frequencyMhz: Double): String {
    val number =
        if (frequencyMhz == frequencyMhz.toLong().toDouble()) {
            frequencyMhz.toLong().toString()
        } else {
            String.format(Locale.ROOT, "%.1f", frequencyMhz).replace('.', ',')
        }
    return "$number FM"
}

/** Formats an ISO `YYYY-MM-DD` date as `DD.MM.YYYY`; returns the input otherwise. */
fun formatSourceDate(isoDate: String): String {
    val parts = isoDate.split("-")
    val valid =
        parts.size == ISO_DATE_PARTS &&
            parts[0].length == ISO_YEAR_LENGTH &&
            parts[1].length == ISO_MONTH_DAY_LENGTH &&
            parts[2].length == ISO_MONTH_DAY_LENGTH &&
            parts.all { part -> part.all { it.isDigit() } }
    return if (valid) "${parts[2]}.${parts[1]}.${parts[0]}" else isoDate
}

/** Channel chips in the order the channels first appear in the directory. */
fun buildRadioChannelOptions(entries: List<RadioFrequencyEntity>): List<RadioChannelOption> =
    entries
        .map { RadioChannelOption(id = it.channelId, name = it.channelName) }
        .distinctBy { it.id }

/**
 * Filters rows by channel and a free-text query matched against the settlement,
 * oblast, channel name and formatted frequency. Blank query keeps everything.
 */
fun filterRadioEntries(
    entries: List<RadioFrequencyEntity>,
    query: String,
    channelId: String?,
): List<RadioFrequencyEntity> {
    val needle = query.trim().lowercase(Locale.ROOT)
    return entries.filter { entry ->
        val matchesChannel = channelId == null || entry.channelId == channelId
        if (!matchesChannel) {
            return@filter false
        }
        if (needle.isEmpty()) {
            return@filter true
        }
        entry.settlement.lowercase(Locale.ROOT).contains(needle) ||
            entry.oblastName.lowercase(Locale.ROOT).contains(needle) ||
            entry.channelName.lowercase(Locale.ROOT).contains(needle) ||
            formatFrequency(entry.frequencyMhz).lowercase(Locale.ROOT).contains(needle)
    }
}

/** Groups filtered rows into oblast sections preserving source order. */
fun groupRadioEntries(entries: List<RadioFrequencyEntity>): List<RadioOblastGroup> =
    entries
        .groupBy { it.oblastId }
        .values
        .map { rows ->
            val ordered = rows.sortedBy { it.sortOrder }
            RadioOblastGroup(
                oblastId = ordered.first().oblastId,
                oblastName = ordered.first().oblastName,
                entries = ordered,
            )
        }.sortedBy { it.entries.first().oblastOrder }

/** Builds the full UI state from raw rows and the current filters. */
fun buildRadioDirectoryUiState(
    allEntries: List<RadioFrequencyEntity>,
    source: RadioSourceInfo?,
    isLoading: Boolean,
    hasError: Boolean,
    filters: RadioDirectoryFilters,
): RadioDirectoryUiState {
    val filtered =
        filterRadioEntries(
            entries = allEntries,
            query = filters.query,
            channelId = filters.selectedChannelId,
        )
    return RadioDirectoryUiState(
        isLoading = isLoading,
        hasError = hasError,
        query = filters.query,
        selectedChannelId = filters.selectedChannelId,
        channels = buildRadioChannelOptions(allEntries),
        groups = groupRadioEntries(filtered),
        totalCount = allEntries.size,
        visibleCount = filtered.size,
        source = source,
    )
}

private const val ISO_DATE_PARTS = 3
private const val ISO_YEAR_LENGTH = 4
private const val ISO_MONTH_DAY_LENGTH = 2
