package ua.stozhar.feature.tools.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class RadioDirectoryParserTest {
    private val fixture =
        """
        {
          "schema_version": 1,
          "source": {
            "publisher": "Суспільне Мовлення",
            "title": "Залишаймося на звʼязку",
            "url": "https://corp.suspilne.media/novyny/54406",
            "published_at": "2025-10-22",
            "modified_at": "2026-02-03",
            "retrieved_at": "2026-12-25",
            "snapshot_file": "source-snapshot.txt",
            "snapshot_sha256": "abc123"
          },
          "channels": [
            { "id": "ukrainske_radio", "name": "Українське Радіо" },
            { "id": "promin", "name": "Радіо Промінь" }
          ],
          "oblasts": [
            {
              "id": "kyiv",
              "name": "Київ та область",
              "center": "Київ",
              "frequencies": [
                {
                  "channel": "ukrainske_radio",
                  "settlement": "Київ",
                  "frequency_mhz": 105.0,
                  "oblast_center": true
                },
                {
                  "channel": "promin",
                  "settlement": "Біла Церква",
                  "frequency_mhz": 91.9,
                  "oblast_center": false
                }
              ]
            },
            {
              "id": "vinnytska",
              "name": "Вінницька область",
              "center": "Вінниця",
              "frequencies": [
                {
                  "channel": "ukrainske_radio",
                  "settlement": "Вінниця",
                  "frequency_mhz": 88.6,
                  "oblast_center": true,
                  "note": "станом на кінець листопада 2025 р."
                }
              ]
            }
          ]
        }
        """.trimIndent()

    @Test
    fun `parses attribution and maps rows in source order`() {
        val content = RadioDirectoryParser.parse(fixture)

        assertEquals("Суспільне Мовлення", content.source.publisher)
        assertEquals("2025-10-22", content.source.publishedAt)
        assertEquals("2026-02-03", content.source.modifiedAt)
        assertEquals("2026-12-25", content.source.retrievedAt)
        assertEquals("abc123", content.source.snapshotSha256)

        assertEquals(3, content.entries.size)

        val kyiv = content.entries[0]
        assertEquals("kyiv|ukrainske_radio|Київ|105.0", kyiv.id)
        assertEquals("kyiv", kyiv.oblastId)
        assertEquals("Київ та область", kyiv.oblastName)
        assertEquals(0, kyiv.oblastOrder)
        assertEquals("ukrainske_radio", kyiv.channelId)
        assertEquals("Українське Радіо", kyiv.channelName)
        assertEquals("Київ", kyiv.settlement)
        assertEquals(105.0, kyiv.frequencyMhz, 0.0001)
        assertTrue(kyiv.isOblastCenter)
        assertNull(kyiv.note)
        assertEquals(0, kyiv.sortOrder)
        assertEquals("https://corp.suspilne.media/novyny/54406", kyiv.sourceUrl)
        assertEquals("Суспільне Мовлення", kyiv.sourcePublisher)

        val bilaTserkva = content.entries[1]
        assertEquals("promin", bilaTserkva.channelId)
        assertEquals("Радіо Промінь", bilaTserkva.channelName)
        assertFalse(bilaTserkva.isOblastCenter)
        assertEquals(1, bilaTserkva.sortOrder)

        val vinnytsia = content.entries[2]
        assertEquals(1, vinnytsia.oblastOrder)
        assertEquals("станом на кінець листопада 2025 р.", vinnytsia.note)
        assertEquals(2, vinnytsia.sortOrder)
    }

    @Test
    fun `rejects unsupported schema version`() {
        val json = fixture.replace("\"schema_version\": 1", "\"schema_version\": 2")

        assertThrows(IllegalArgumentException::class.java) { RadioDirectoryParser.parse(json) }
    }

    @Test
    fun `rejects frequency outside the FM band`() {
        val json = fixture.replace("\"frequency_mhz\": 105.0", "\"frequency_mhz\": 500.5")

        assertThrows(IllegalArgumentException::class.java) { RadioDirectoryParser.parse(json) }
    }

    @Test
    fun `rejects unknown channel id`() {
        val json = fixture.replace("\"channel\": \"promin\"", "\"channel\": \"unknown\"")

        assertThrows(IllegalArgumentException::class.java) { RadioDirectoryParser.parse(json) }
    }

    @Test
    fun `rejects duplicate frequency entry`() {
        val duplicate =
            """
            {
              "channel": "ukrainske_radio",
              "settlement": "Київ",
              "frequency_mhz": 105.0,
              "oblast_center": true
            }
            """.trimIndent()
        val json =
            fixture.replace(
                "\"frequencies\": [",
                "\"frequencies\": [$duplicate,",
            )

        assertThrows(IllegalArgumentException::class.java) { RadioDirectoryParser.parse(json) }
    }

    @Test
    fun `rejects non https source url`() {
        val json = fixture.replace("https://corp.suspilne.media", "http://corp.suspilne.media")

        assertThrows(IllegalArgumentException::class.java) { RadioDirectoryParser.parse(json) }
    }

    @Test
    fun `parses the bundled regional radio directory content`() {
        val contentFile = findBundledContent()
        assumeTrue("content/radio/frequencies.json not found from test working dir", contentFile != null)

        val content = RadioDirectoryParser.parse(contentFile!!.readText(Charsets.UTF_8))

        assertEquals("Суспільне Мовлення", content.source.publisher)
        val oblastIds = content.entries.map { it.oblastId }.distinct()
        assertTrue("Expected every oblast to be present", oblastIds.size >= 20)
        val uniqueIds = content.entries.map { it.id }.distinct()
        assertEquals(content.entries.size, uniqueIds.size)
        assertTrue(content.entries.any { it.settlement.startsWith("Київ") && it.frequencyMhz == 105.0 })
        assertTrue(content.entries.any { it.channelId == "kultura" })
        assertTrue(content.entries.any { it.channelId == "promin" })
    }

    private fun findBundledContent(): File? {
        var dir: File? = File(".").absoluteFile
        while (dir != null) {
            val candidate = File(dir, "content/radio/frequencies.json")
            if (candidate.isFile) return candidate
            dir = dir.parentFile
        }
        return null
    }
}
