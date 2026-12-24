package ua.stozhar.feature.tools.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.database.entity.RadioFrequencyEntity

class RadioDirectoryUiStateTest {
    @Suppress("LongParameterList")
    private fun entry(
        oblastId: String,
        oblastName: String,
        oblastOrder: Int,
        channelId: String,
        channelName: String,
        settlement: String,
        frequencyMhz: Double,
        sortOrder: Int,
        oblastCenter: Boolean = false,
        note: String? = null,
    ): RadioFrequencyEntity =
        RadioFrequencyEntity(
            id = "$oblastId|$channelId|$settlement|$frequencyMhz",
            oblastId = oblastId,
            oblastName = oblastName,
            oblastOrder = oblastOrder,
            channelId = channelId,
            channelName = channelName,
            settlement = settlement,
            frequencyMhz = frequencyMhz,
            isOblastCenter = oblastCenter,
            note = note,
            sortOrder = sortOrder,
            sourcePublisher = "Суспільне Мовлення",
            sourceUrl = "https://corp.suspilne.media/novyny/54406",
            sourcePublishedAt = "2025-10-22",
            sourceModifiedAt = "2026-02-03",
            retrievedAt = "2026-12-25",
            sourceSnapshotSha256 = "abc123",
        )

    private val kyiv105 =
        entry(
            oblastId = "kyiv",
            oblastName = "Київ та область",
            oblastOrder = 0,
            channelId = "ukrainske_radio",
            channelName = "Українське Радіо",
            settlement = "Київ",
            frequencyMhz = 105.0,
            sortOrder = 0,
            oblastCenter = true,
        )

    private val kyivPromin =
        entry(
            oblastId = "kyiv",
            oblastName = "Київ та область",
            oblastOrder = 0,
            channelId = "promin",
            channelName = "Радіо Промінь",
            settlement = "Біла Церква",
            frequencyMhz = 91.9,
            sortOrder = 1,
        )

    private val lviv103 =
        entry(
            oblastId = "lvivska",
            oblastName = "Львівська область",
            oblastOrder = 1,
            channelId = "ukrainske_radio",
            channelName = "Українське Радіо",
            settlement = "Львів",
            frequencyMhz = 103.3,
            sortOrder = 2,
            oblastCenter = true,
            note = "станом на листопад",
        )

    private val allEntries = listOf(kyiv105, kyivPromin, lviv103)

    private val source =
        RadioSourceInfo(
            publisher = "Суспільне Мовлення",
            title = "Залишаймося на звʼязку",
            url = "https://corp.suspilne.media/novyny/54406",
            publishedAt = "2025-10-22",
            modifiedAt = "2026-02-03",
            retrievedAt = "2026-12-25",
            snapshotSha256 = "abc123",
        )

    @Test
    fun `formats frequencies the Ukrainian way`() {
        assertEquals("105 FM", formatFrequency(105.0))
        assertEquals("92,6 FM", formatFrequency(92.6))
        assertEquals("106,8 FM", formatFrequency(106.8))
        assertEquals("90,4 FM", formatFrequency(90.4))
    }

    @Test
    fun `formats iso source dates as day month year`() {
        assertEquals("22.10.2025", formatSourceDate("2025-10-22"))
        assertEquals("03.02.2026", formatSourceDate("2026-02-03"))
        assertEquals("not-a-date", formatSourceDate("not-a-date"))
    }

    @Test
    fun `filters by settlement oblast channel and frequency`() {
        assertEquals(3, filterRadioEntries(allEntries, "", null).size)
        assertEquals(listOf(kyivPromin), filterRadioEntries(allEntries, "біла", null))
        assertEquals(listOf(lviv103), filterRadioEntries(allEntries, "львівська", null))
        assertEquals(listOf(kyiv105, lviv103), filterRadioEntries(allEntries, "українське", null))
        assertEquals(listOf(lviv103), filterRadioEntries(allEntries, "103,3", null))
        assertEquals(listOf(kyiv105), filterRadioEntries(allEntries, "105", null))
        assertEquals(listOf(kyiv105, lviv103), filterRadioEntries(allEntries, "", "ukrainske_radio"))
        assertEquals(
            listOf(kyivPromin),
            filterRadioEntries(allEntries, "", "promin"),
        )
        assertTrue(filterRadioEntries(allEntries, "невідоме місто", null).isEmpty())
    }

    @Test
    fun `groups rows by oblast in source order`() {
        val groups = groupRadioEntries(allEntries.reversed())

        assertEquals(listOf("kyiv", "lvivska"), groups.map { it.oblastId })
        assertEquals(listOf("Київ та область", "Львівська область"), groups.map { it.oblastName })
        assertEquals(listOf(kyiv105, kyivPromin), groups.first().entries)
        assertEquals(listOf(lviv103), groups.last().entries)
    }

    @Test
    fun `builds channel options in first seen order`() {
        val options = buildRadioChannelOptions(allEntries)

        assertEquals(listOf("ukrainske_radio", "promin"), options.map { it.id })
        assertEquals("Українське Радіо", options.first().name)
    }

    @Test
    fun `builds loaded state with source attribution and counts`() {
        val state =
            buildRadioDirectoryUiState(
                allEntries = allEntries,
                source = source,
                isLoading = false,
                hasError = false,
                filters = RadioDirectoryFilters(query = "", selectedChannelId = null),
            )

        assertFalse(state.isLoading)
        assertFalse(state.hasError)
        assertEquals(3, state.totalCount)
        assertEquals(3, state.visibleCount)
        assertEquals(source, state.source)
        assertFalse(state.isEmpty)
        assertFalse(state.isNoMatches)
        assertEquals(2, state.groups.size)
    }

    @Test
    fun `reports no matches when filters exclude everything`() {
        val state =
            buildRadioDirectoryUiState(
                allEntries = allEntries,
                source = source,
                isLoading = false,
                hasError = false,
                filters = RadioDirectoryFilters(query = "немає такого міста", selectedChannelId = null),
            )

        assertEquals(3, state.totalCount)
        assertEquals(0, state.visibleCount)
        assertTrue(state.groups.isEmpty())
        assertTrue(state.isNoMatches)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `reports empty directory separately from no matches`() {
        val state =
            buildRadioDirectoryUiState(
                allEntries = emptyList(),
                source = null,
                isLoading = false,
                hasError = false,
                filters = RadioDirectoryFilters(query = "", selectedChannelId = null),
            )

        assertTrue(state.isEmpty)
        assertFalse(state.isNoMatches)
        assertNull(state.source)
    }

    @Test
    fun `loading and error flags are not masked by empty list`() {
        val loading =
            buildRadioDirectoryUiState(
                allEntries = emptyList(),
                source = null,
                isLoading = true,
                hasError = false,
                filters = RadioDirectoryFilters(query = "", selectedChannelId = null),
            )
        val failed =
            buildRadioDirectoryUiState(
                allEntries = emptyList(),
                source = null,
                isLoading = false,
                hasError = true,
                filters = RadioDirectoryFilters(query = "", selectedChannelId = null),
            )

        assertFalse(loading.isEmpty)
        assertTrue(loading.isLoading)
        assertFalse(failed.isEmpty)
        assertTrue(failed.hasError)
    }
}
