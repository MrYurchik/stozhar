package ua.stozhar.feature.library.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryUrlResolverTest {
    @Test
    fun `buildArticleUrl encodes segments and extractZimPath round-trips Cyrillic`() {
        val url = LibraryUrlResolver.buildArticleUrl("A/Київ.html")
        assertTrue(url.startsWith("https://stozhar.zim/A/"))
        assertEquals("A/Київ.html", LibraryUrlResolver.extractZimPath(url))
    }

    @Test
    fun `extractZimPath returns null for external hosts`() {
        assertNull(LibraryUrlResolver.extractZimPath("https://uk.wikipedia.org/wiki/Kyiv"))
        assertNull(LibraryUrlResolver.extractZimPath("http://example.com/a"))
        assertNull(LibraryUrlResolver.extractZimPath("mailto:test@example.com"))
    }

    @Test
    fun `classifyLink routes external schemes to ExternalLink`() {
        assertEquals(
            LibraryLinkAction.ExternalLink("https://uk.wikipedia.org/wiki/Test"),
            LibraryUrlResolver.classifyLink("https://uk.wikipedia.org/wiki/Test", "A/Main.html"),
        )
        assertEquals(
            LibraryLinkAction.ExternalLink("http://example.org/"),
            LibraryUrlResolver.classifyLink("http://example.org/", "A/Main.html"),
        )
        assertEquals(
            LibraryLinkAction.ExternalLink("tel:+380441234567"),
            LibraryUrlResolver.classifyLink("tel:+380441234567", "A/Main.html"),
        )
        assertEquals(
            LibraryLinkAction.ExternalLink("mailto:info@example.org"),
            LibraryUrlResolver.classifyLink("mailto:info@example.org", "A/Main.html"),
        )
    }

    @Test
    fun `classifyLink resolves relative and synthetic internal links`() {
        assertEquals(
            LibraryLinkAction.InternalArticle("A/Sub/Page.html"),
            LibraryUrlResolver.classifyLink("Sub/Page.html", "A/Main.html"),
        )
        assertEquals(
            LibraryLinkAction.InternalArticle("B/Other.html"),
            LibraryUrlResolver.classifyLink("../B/Other.html", "A/Main.html"),
        )
        assertEquals(
            LibraryLinkAction.InternalArticle("A/Target.html"),
            LibraryUrlResolver.classifyLink("https://stozhar.zim/A/Target.html", "A/Main.html"),
        )
    }

    @Test
    fun `classifyLink ignores anchors and unsafe local schemes`() {
        assertEquals(LibraryLinkAction.Ignored, LibraryUrlResolver.classifyLink("", "A/Main.html"))
        assertEquals(LibraryLinkAction.Ignored, LibraryUrlResolver.classifyLink("#section-1", "A/Main.html"))
        assertEquals(LibraryLinkAction.Ignored, LibraryUrlResolver.classifyLink("javascript:alert(1)", "A/Main.html"))
        assertEquals(LibraryLinkAction.Ignored, LibraryUrlResolver.classifyLink("data:text/html,hi", "A/Main.html"))
        assertEquals(LibraryLinkAction.Ignored, LibraryUrlResolver.classifyLink("about:blank", "A/Main.html"))
    }

    @Test
    fun `classifyLink treats protocol-relative URLs as external https links`() {
        assertEquals(
            LibraryLinkAction.ExternalLink("https://uk.wikipedia.org/wiki/Kyiv"),
            LibraryUrlResolver.classifyLink("//uk.wikipedia.org/wiki/Kyiv", "A/Main.html"),
        )
    }

    @Test
    fun `classifyLink ignores same-page fragment anchors and keeps cross-page anchors`() {
        assertEquals(
            LibraryLinkAction.Ignored,
            LibraryUrlResolver.classifyLink("Main.html#section-2", "A/Main.html"),
        )
        assertEquals(
            LibraryLinkAction.Ignored,
            LibraryUrlResolver.classifyLink("https://stozhar.zim/A/Main.html#section-2", "A/Main.html"),
        )
        assertEquals(
            LibraryLinkAction.InternalArticle("A/Other.html"),
            LibraryUrlResolver.classifyLink("Other.html#section-1", "A/Main.html"),
        )
    }

    @Test
    fun `injectOledThemeCss inserts style inside head when present`() {
        val html =
            "<html><head><title>T</title>" +
                "<link rel=\"stylesheet\" href=\"./_res_/style.css\"></head>" +
                "<body><p>Hello</p></body></html>"
        val result = LibraryUrlResolver.injectOledThemeCss(html)
        val styleIndex = result.indexOf("stozhar-oled-theme")
        val linkIndex = result.indexOf("style.css")
        val headEndIndex = result.indexOf("</head>")
        assertTrue(styleIndex in (linkIndex + 1) until headEndIndex)
        assertTrue(result.contains("#000000"))
        assertTrue(result.startsWith("<!DOCTYPE html>\n"))
    }

    @Test
    fun `injectOledThemeCss preserves existing doctype and inserts style after it when head is missing`() {
        val html = "<!DOCTYPE html><html><body><p>No head</p></body></html>"
        val result = LibraryUrlResolver.injectOledThemeCss(html)
        assertTrue(result.startsWith("<!DOCTYPE html>\n<style id=\"stozhar-oled-theme\">"))
        assertEquals(1, Regex("<!doctype", RegexOption.IGNORE_CASE).findAll(result).count())
    }

    @Test
    fun `injectOledThemeCss prepends doctype for mwoffliner main page without doctype`() {
        val html =
            "<html><head><link href=\"./_res_/mobile_main_page.css\" rel=\"stylesheet\"></head>" +
                "<body class=\"page-list-home nojs\">" +
                "<div id=\"container\"><div id=\"content\"></div></div></body></html>"
        val result = LibraryUrlResolver.injectOledThemeCss(html)
        assertTrue(result.startsWith("<!DOCTYPE html>\n<html>"))
        assertTrue(result.contains("min-height: 100%;"))
        assertTrue(result.contains("body.page-list-home #container"))
        assertTrue(result.contains("position: static !important;"))
        assertTrue(result.indexOf("stozhar-oled-theme") > result.indexOf("mobile_main_page.css"))
    }

    @Test
    fun `injectOledThemeCss prepends style for HTML fragments`() {
        val html = "<p>Fragment</p>"
        val result = LibraryUrlResolver.injectOledThemeCss(html)
        assertTrue(result.startsWith("<style id=\"stozhar-oled-theme\">"))
        assertTrue(result.endsWith("<p>Fragment</p>"))
    }

    @Test
    fun `stripSnippetHtml removes tags and decodes common entities`() {
        val raw = "  <b>First</b> &amp; &lt;second&gt; &quot;quoted&quot;&nbsp;&#39;end&#39;  "
        assertEquals("First & <second> \"quoted\" 'end'", LibraryUrlResolver.stripSnippetHtml(raw))
    }

    @Test
    fun `isInlineLocalUrl matches local schemes and rejects network urls`() {
        assertTrue(LibraryUrlResolver.isInlineLocalUrl("data:text/html;charset=utf-8;base64,PHN2Zz4="))
        assertTrue(LibraryUrlResolver.isInlineLocalUrl("data:image/png;base64,iVBORw0KGgo="))
        assertTrue(LibraryUrlResolver.isInlineLocalUrl("DATA:image/gif;base64,R0lGODlh"))
        assertTrue(LibraryUrlResolver.isInlineLocalUrl("about:blank"))
        assertTrue(LibraryUrlResolver.isInlineLocalUrl("blob:https://stozhar.zim/1"))
        assertFalse(LibraryUrlResolver.isInlineLocalUrl("https://stozhar.zim/A/Main.html"))
        assertFalse(LibraryUrlResolver.isInlineLocalUrl("https://example.org/data:foo"))
        assertFalse(LibraryUrlResolver.isInlineLocalUrl(""))
    }

    @Test
    fun `isSyntheticOriginUrl only accepts the offline archive origin`() {
        assertTrue(LibraryUrlResolver.isSyntheticOriginUrl("https://stozhar.zim/A/Main.html"))
        assertTrue(LibraryUrlResolver.isSyntheticOriginUrl("https://STOZHAR.ZIM/"))
        assertFalse(LibraryUrlResolver.isSyntheticOriginUrl("http://stozhar.zim/A/Main.html"))
        assertFalse(LibraryUrlResolver.isSyntheticOriginUrl("https://stozhar.zim.evil.example/A/Main.html"))
        assertFalse(LibraryUrlResolver.isSyntheticOriginUrl("data:text/html,hi"))
    }

    @Test
    fun `normalizeZimPath collapses dot segments and slashes`() {
        assertEquals("A/Київ.html", LibraryUrlResolver.normalizeZimPath("/A/./Kyiv/../Київ.html"))
        assertEquals("A/B.html", LibraryUrlResolver.normalizeZimPath("A\\B.html"))
    }
}
