package ua.stozhar.feature.library.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.feature.library.data.LibraryResource
import ua.stozhar.feature.library.data.LibraryUrlResolver

class OfflineReaderRequestHandlerTest {
    private val resources =
        mapOf(
            "I/css/app.css" to LibraryResource("text/css; charset=utf-8", "body{}".toByteArray()),
            "I/img/logo.png" to LibraryResource("image/png", byteArrayOf(1, 2, 3)),
        )

    private fun newHandler(
        articlePath: String = "A/Київ.html",
        articleHtml: String = "<html><body>Київ</body></html>",
    ): OfflineReaderRequestHandler =
        OfflineReaderRequestHandler(
            archiveId = ARCHIVE_ID,
            articlePath = articlePath,
            articleHtml = articleHtml,
            loadResourceBlocking = { _, path -> resources[path] },
        )

    @Test
    fun `inline data uri is passed through instead of returning http 403`() {
        val handler = newHandler()
        val dataUrl = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUg=="

        assertEquals(OfflineReaderResponse.PassThrough, handler.handle(dataUrl))
        assertEquals(OfflineReaderResponse.PassThrough, handler.handle("DATA:image/gif;base64,R0lGODlh"))
        assertEquals(OfflineReaderResponse.PassThrough, handler.handle("about:blank"))
        assertEquals(OfflineReaderResponse.PassThrough, handler.handle("blob:https://stozhar.zim/1234"))
    }

    @Test
    fun `main document url returns themed article html instead of a 403 or 404`() {
        val html = "<html><head><style id=\"stozhar-oled-theme\"></style></head><body>Київ</body></html>"
        val handler = newHandler(articleHtml = html)
        val url = LibraryUrlResolver.buildArticleUrl("A/Київ.html")

        assertEquals(OfflineReaderResponse.Document(html), handler.handle(url))
        assertEquals(OfflineReaderResponse.Document(html), handler.handle("$url#section-1"))
    }

    @Test
    fun `relative embedded resources are served from the local archive`() {
        val handler = newHandler()
        val documentUrl = LibraryUrlResolver.buildArticleUrl("A/Київ.html")

        assertEquals(
            OfflineReaderResponse.Resource(resources.getValue("I/css/app.css")),
            handler.handle("https://stozhar.zim/I/css/app.css"),
        )
        assertEquals(
            OfflineReaderResponse.Resource(resources.getValue("I/img/logo.png")),
            handler.handle("https://stozhar.zim/I/img/logo.png?v=2"),
        )
        assertTrue(documentUrl.startsWith("https://stozhar.zim/"))
    }

    @Test
    fun `missing archive entry returns 404`() {
        val handler = newHandler()

        assertEquals(
            OfflineReaderResponse.HttpError(404, "Not Found"),
            handler.handle("https://stozhar.zim/I/missing.css"),
        )
        assertEquals(
            OfflineReaderResponse.HttpError(404, "Not Found"),
            handler.handle("https://stozhar.zim/"),
        )
    }

    @Test
    fun `external network requests remain forbidden`() {
        val handler = newHandler()

        assertEquals(
            OfflineReaderResponse.HttpError(403, "Forbidden"),
            handler.handle("https://example.org/tracker.png"),
        )
        assertEquals(
            OfflineReaderResponse.HttpError(403, "Forbidden"),
            handler.handle("http://stozhar.zim.evil.example/A/x.html"),
        )
        assertEquals(
            OfflineReaderResponse.HttpError(403, "Forbidden"),
            handler.handle("http://stozhar.zim/I/css/app.css"),
        )
    }

    @Test
    fun `article path is normalized before matching the document url`() {
        val handler = newHandler(articlePath = "A/./Київ.html")
        val url = LibraryUrlResolver.buildArticleUrl("A/Київ.html")

        assertEquals(
            OfflineReaderResponse.Document("<html><body>Київ</body></html>"),
            handler.handle(url),
        )
    }

    private companion object {
        const val ARCHIVE_ID = "/tmp/test.zim"
    }
}
