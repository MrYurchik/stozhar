package ua.stozhar.feature.library.data

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/** Outcome of classifying a link tapped inside the offline ZIM reader. */
sealed interface LibraryLinkAction {
    /** Internal link pointing to another entry in the current ZIM archive. */
    data class InternalArticle(
        val path: String,
    ) : LibraryLinkAction

    /** External link that requires explicit user confirmation before opening. */
    data class ExternalLink(
        val url: String,
    ) : LibraryLinkAction

    /** In-page anchor or unsupported local scheme that is safely ignored. */
    data object Ignored : LibraryLinkAction
}

/**
 * Resolves and classifies URLs for the offline ZIM reader.
 *
 * All archive articles are served under the synthetic origin [SYNTHETIC_ORIGIN]
 * so the reader never resolves URLs against the network or device file system.
 */
@Suppress("TooManyFunctions")
object LibraryUrlResolver {
    const val SYNTHETIC_HOST = "stozhar.zim"
    const val SYNTHETIC_SCHEME = "https"
    const val SYNTHETIC_ORIGIN = "$SYNTHETIC_SCHEME://$SYNTHETIC_HOST"

    private val IGNORED_SCHEMES = setOf("javascript", "data", "about", "blob")
    private val INLINE_LOCAL_SCHEMES = setOf("data", "about", "blob")
    private val DOCTYPE_PREFIX_REGEX = Regex("^\\s*<!doctype\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val HTML_DOCUMENT_REGEX = Regex("<html(\\s[^>]*)?>", RegexOption.IGNORE_CASE)
    private val HEAD_OPEN_REGEX = Regex("<head(\\s[^>]*)?>", RegexOption.IGNORE_CASE)
    private val HEAD_CLOSE_REGEX = Regex("</head>", RegexOption.IGNORE_CASE)
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val OLED_THEME_STYLE_BLOCK =
        """
        <style id="stozhar-oled-theme">
        :root, html, body {
            background-color: #000000 !important;
            color: #FFFFFF !important;
            line-height: 1.55 !important;
        }
        html {
            min-height: 100%;
        }
        body {
            margin: 0 !important;
            padding: 16px !important;
            word-wrap: break-word !important;
            overflow-wrap: break-word !important;
        }
        body.page-list-home #container {
            position: static !important;
            height: auto !important;
            min-height: 100vh !important;
            overflow: visible !important;
        }
        body.page-list-home #content {
            height: auto !important;
            overflow: visible !important;
        }
        a, a:visited {
            color: #FFC857 !important;
        }
        img, svg, video, table, pre {
            max-width: 100% !important;
            height: auto !important;
        }
        table, th, td, pre, code, blockquote {
            background-color: #141414 !important;
            color: #FFFFFF !important;
            border-color: #404040 !important;
        }
        hr {
            border-color: #404040 !important;
        }
        </style>
        """.trimIndent()

    /**
     * Returns `true` when [url] uses a scheme that WebView renders locally
     * without touching the network (`data:`, `about:`, `blob:`).
     *
     * Used by the reader request handler to let inline resources such as
     * `data:image/...` URIs load natively instead of rejecting them. The check is
     * a prefix test on purpose: `data:` URLs can be very large and may fail
     * strict URI parsing, while their scheme prefix is always well-formed.
     */
    fun isInlineLocalUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return INLINE_LOCAL_SCHEMES.any { scheme -> trimmed.startsWith("$scheme:") }
    }

    /** Returns `true` when [url] targets the synthetic offline archive origin. */
    fun isSyntheticOriginUrl(url: String): Boolean {
        val uri = parseUri(url.trim()) ?: return false
        return uri.scheme.equals(SYNTHETIC_SCHEME, ignoreCase = true) &&
            uri.host.equals(SYNTHETIC_HOST, ignoreCase = true)
    }

    /**
     * Normalizes a ZIM entry [zimPath] the same way [extractZimPath] does, so
     * stored article paths can be compared with paths decoded from URLs.
     */
    fun normalizeZimPath(zimPath: String): String = normalizePath(zimPath)

    /** Builds a synthetic HTTPS URL pointing to [zimPath] inside the active archive. */
    fun buildArticleUrl(zimPath: String): String {
        val clean = normalizePath(zimPath)
        if (clean.isEmpty()) return "$SYNTHETIC_ORIGIN/"
        val encoded =
            clean
                .split('/')
                .joinToString("/") { segment ->
                    URLEncoder.encode(segment, Charsets.UTF_8.name()).replace("+", "%20")
                }
        return "$SYNTHETIC_ORIGIN/$encoded"
    }

    /**
     * Extracts the decoded ZIM entry path when [url] targets [SYNTHETIC_HOST],
     * or returns `null` for external/unrecognized URLs.
     */
    fun extractZimPath(url: String): String? {
        val uri = parseUri(url)
        val isSynthetic = uri?.host?.equals(SYNTHETIC_HOST, ignoreCase = true) == true
        val rawPath = uri?.rawPath.orEmpty().trimStart('/')
        return if (isSynthetic && rawPath.isNotEmpty()) {
            normalizePath(decodePath(rawPath))
        } else {
            null
        }
    }

    /** Classifies a link tapped on [currentPath] as internal, external or ignored. */
    fun classifyLink(
        url: String,
        currentPath: String,
    ): LibraryLinkAction {
        val trimmed = url.trim()
        val ignored = trimmed.isEmpty() || trimmed.startsWith("#")
        if (ignored) return LibraryLinkAction.Ignored

        val uri = parseUri(trimmed)
        val scheme = uri?.scheme?.lowercase()
        val rawAction =
            when {
                scheme != null && scheme in IGNORED_SCHEMES -> LibraryLinkAction.Ignored
                scheme != null -> classifyAbsoluteLink(trimmed, uri)
                uri != null && !uri.host.isNullOrBlank() -> LibraryLinkAction.ExternalLink("$SYNTHETIC_SCHEME:$trimmed")
                trimmed.startsWith("//") -> LibraryLinkAction.ExternalLink("$SYNTHETIC_SCHEME:$trimmed")
                else -> LibraryLinkAction.InternalArticle(resolveRelativePath(currentPath, trimmed))
            }
        val hasFragment = uri?.rawFragment != null || trimmed.contains('#')
        val isSamePageAnchor =
            rawAction is LibraryLinkAction.InternalArticle &&
                hasFragment &&
                rawAction.path == normalizePath(currentPath)
        return if (isSamePageAnchor) LibraryLinkAction.Ignored else rawAction
    }

    /** Resolves a relative href against [currentPath] inside the same ZIM archive. */
    fun resolveRelativePath(
        currentPath: String,
        relativeHref: String,
    ): String {
        val withoutFragment = relativeHref.substringBefore('#').substringBefore('?')
        val decoded = decodePath(withoutFragment)
        if (decoded.startsWith("/")) {
            return normalizePath(decoded)
        }
        val parentSegments =
            normalizePath(currentPath)
                .split('/')
                .dropLast(1)
        return normalizePath((parentSegments + decoded.split('/')).joinToString("/"))
    }

    /**
     * Injects a high-contrast pure-black OLED stylesheet into ZIM HTML.
     *
     * Also ensures full HTML documents declare `<!DOCTYPE html>` (standards mode)
     * and resets Kiwix/mwoffliner's `page-list-home` `#container` wrapper from
     * `position: absolute; height: 100%; overflow: auto;` to normal document flow.
     * In Android WebView with `useWideViewPort`/`loadWithOverviewMode`, percentage
     * heights on that out-of-flow wrapper collapse to `0px` and display a completely
     * black screen even though all articles and images loaded.
     */
    fun injectOledThemeCss(html: String): String {
        val normalizedHtml = ensureStandardsModeDoctype(html)
        val headCloseMatch = HEAD_CLOSE_REGEX.find(normalizedHtml)
        val headOpenMatch = HEAD_OPEN_REGEX.find(normalizedHtml)
        return when {
            headCloseMatch != null -> {
                insertStyleAt(normalizedHtml, headCloseMatch.range.first, OLED_THEME_STYLE_BLOCK)
            }

            headOpenMatch != null -> {
                insertStyleAt(normalizedHtml, headOpenMatch.range.last + 1, OLED_THEME_STYLE_BLOCK)
            }

            else -> {
                val doctypeMatch = DOCTYPE_PREFIX_REGEX.find(normalizedHtml)
                if (doctypeMatch != null) {
                    insertStyleAt(normalizedHtml, doctypeMatch.range.last + 1, OLED_THEME_STYLE_BLOCK)
                } else {
                    "$OLED_THEME_STYLE_BLOCK\n$normalizedHtml"
                }
            }
        }
    }

    private fun ensureStandardsModeDoctype(html: String): String {
        if (DOCTYPE_PREFIX_REGEX.containsMatchIn(html)) return html
        val isFullDocument =
            HTML_DOCUMENT_REGEX.containsMatchIn(html) || HEAD_OPEN_REGEX.containsMatchIn(html)
        return if (isFullDocument) "<!DOCTYPE html>\n$html" else html
    }

    private fun insertStyleAt(
        html: String,
        index: Int,
        styleBlock: String,
    ): String =
        buildString(html.length + styleBlock.length + 2) {
            append(html, 0, index)
            append("\n")
            append(styleBlock)
            append("\n")
            append(html, index, html.length)
        }

    /** Strips simple HTML tags and common entities from search snippets. */
    fun stripSnippetHtml(snippet: String): String {
        if (snippet.isBlank()) return ""
        val withoutTags = HTML_TAG_REGEX.replace(snippet, "")
        val decoded =
            withoutTags
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ")
        return WHITESPACE_REGEX.replace(decoded, " ").trim()
    }

    private fun classifyAbsoluteLink(
        rawUrl: String,
        uri: URI,
    ): LibraryLinkAction {
        val internalPath = extractZimPath(rawUrl)
        return if (internalPath != null) {
            LibraryLinkAction.InternalArticle(internalPath)
        } else if (uri.scheme.equals(SYNTHETIC_SCHEME, ignoreCase = true) &&
            uri.host.equals(SYNTHETIC_HOST, ignoreCase = true)
        ) {
            LibraryLinkAction.Ignored
        } else {
            LibraryLinkAction.ExternalLink(rawUrl)
        }
    }

    private fun normalizePath(rawPath: String): String {
        val resolved = ArrayDeque<String>()
        rawPath
            .replace('\\', '/')
            .split('/')
            .forEach { segment ->
                when (segment) {
                    "", "." -> Unit
                    ".." -> if (resolved.isNotEmpty()) resolved.removeLast()
                    else -> resolved.addLast(segment)
                }
            }
        return resolved.joinToString("/")
    }

    private fun decodePath(encoded: String): String =
        runCatching {
            URLDecoder.decode(encoded.replace("+", "%2B"), Charsets.UTF_8.name())
        }.getOrDefault(encoded)

    private fun parseUri(rawUrl: String): URI? = runCatching { URI(rawUrl) }.getOrNull()
}
