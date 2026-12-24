package ua.stozhar.feature.library.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.library.R
import ua.stozhar.feature.library.data.LibraryArticle
import ua.stozhar.feature.library.data.LibraryFontScale
import ua.stozhar.feature.library.data.LibraryResource
import ua.stozhar.feature.library.data.LibraryUrlResolver
import java.io.ByteArrayInputStream

private const val UTF_8 = "UTF-8"
private const val HTML_MIME_TYPE = "text/html"
private const val OCTET_STREAM_MIME_TYPE = "application/octet-stream"

/** Grouped display state for [LibraryReaderScreen]. */
internal data class LibraryReaderViewState(
    val readerState: LibraryReaderState,
    val isBookmarked: Boolean,
    val fontScalePercent: Int,
    val externalLinkError: Boolean,
)

/** Grouped callbacks for [LibraryReaderScreen]. */
internal data class LibraryReaderActions(
    val onBack: () -> Unit,
    val onToggleBookmark: () -> Unit,
    val onDecreaseFont: () -> Unit,
    val onIncreaseFont: () -> Unit,
    val onResetFont: () -> Unit,
    val onLinkClicked: (String) -> Unit,
    val onDismissExternalLinkError: () -> Unit,
    val loadResourceBlocking: (archiveId: String, path: String) -> LibraryResource?,
)

/**
 * Full-screen offline ZIM article reader.
 *
 * The embedded WebView is locked down for airplane-mode safety: network loads,
 * file/content access and JavaScript are disabled, every link tap is routed
 * through [LibraryReaderActions.onLinkClicked], and articles are loaded from
 * the synthetic `https://stozhar.zim` origin where
 * [OfflineReaderRequestHandler] serves the themed article document and its
 * embedded resources from the local archive. Inline `data:` URIs are left to
 * WebView so embedded images render without any network access.
 */
@Composable
internal fun LibraryReaderScreen(
    viewState: LibraryReaderViewState,
    actions: LibraryReaderActions,
    modifier: Modifier = Modifier,
) {
    val readerState = viewState.readerState
    BackHandler(onBack = actions.onBack)

    Column(modifier = modifier.fillMaxSize()) {
        ReaderTopBar(
            title = readerState.article?.title ?: readerState.archiveTitle,
            isBookmarked = viewState.isBookmarked,
            hasArticle = readerState.article != null,
            onBack = actions.onBack,
            onToggleBookmark = actions.onToggleBookmark,
        )
        FontSizeControlBar(
            fontScalePercent = viewState.fontScalePercent,
            onDecrease = actions.onDecreaseFont,
            onIncrease = actions.onIncreaseFont,
            onReset = actions.onResetFont,
        )
        if (viewState.externalLinkError) {
            ExternalLinkErrorBanner(
                onDismiss = actions.onDismissExternalLinkError,
                modifier = Modifier.padding(horizontal = StozharDimens.ScreenPadding, vertical = 8.dp),
            )
        }
        ReaderContentArea(
            readerState = readerState,
            fontScalePercent = viewState.fontScalePercent,
            onLinkClicked = actions.onLinkClicked,
            loadResourceBlocking = actions.loadResourceBlocking,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

@Composable
private fun ReaderContentArea(
    readerState: LibraryReaderState,
    fontScalePercent: Int,
    onLinkClicked: (String) -> Unit,
    loadResourceBlocking: (archiveId: String, path: String) -> LibraryResource?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        val article = readerState.article
        when {
            readerState.isLoading && article == null -> {
                ReaderLoadingIndicator(modifier = Modifier.align(Alignment.Center))
            }

            readerState.errorKind != null -> {
                ReaderErrorContent(
                    errorKind = readerState.errorKind,
                    modifier = Modifier.padding(StozharDimens.ScreenPadding),
                )
            }

            article != null -> {
                OfflineArticleWebView(
                    article = article,
                    fontScalePercent = fontScalePercent,
                    onLinkClicked = onLinkClicked,
                    loadResourceBlocking = loadResourceBlocking,
                    modifier = Modifier.fillMaxSize(),
                )
                if (readerState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    isBookmarked: Boolean,
    hasArticle: Boolean,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(StozharDimens.MinTouchTarget),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_library_back),
                    contentDescription = stringResource(R.string.library_reader_back),
                )
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (hasArticle) {
                BookmarkToggleButton(isBookmarked = isBookmarked, onClick = onToggleBookmark)
            }
        }
    }
}

@Composable
private fun BookmarkToggleButton(
    isBookmarked: Boolean,
    onClick: () -> Unit,
) {
    val iconRes =
        if (isBookmarked) {
            R.drawable.ic_library_bookmark_filled
        } else {
            R.drawable.ic_library_bookmark_outline
        }
    val descRes =
        if (isBookmarked) {
            R.string.library_bookmark_remove
        } else {
            R.string.library_bookmark_add
        }
    val tint =
        if (isBookmarked) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(StozharDimens.MinTouchTarget).testTag("library_bookmark_toggle"),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = stringResource(descRes),
            tint = tint,
        )
    }
}

@Composable
private fun FontSizeControlBar(
    fontScalePercent: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onReset: () -> Unit,
) {
    val decreaseDescription = stringResource(R.string.library_font_decrease)
    val increaseDescription = stringResource(R.string.library_font_increase)
    val resetDescription = stringResource(R.string.library_font_reset)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.library_font_size_label),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            OutlinedButton(
                onClick = onDecrease,
                enabled = fontScalePercent > LibraryFontScale.MIN_PERCENT,
                modifier =
                    Modifier
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .semantics { contentDescription = decreaseDescription },
            ) {
                Text(text = stringResource(R.string.library_font_decrease_short))
            }
            TextButton(
                onClick = onReset,
                modifier =
                    Modifier
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .semantics { contentDescription = resetDescription },
            ) {
                Text(
                    text = stringResource(R.string.library_font_percent, fontScalePercent),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            OutlinedButton(
                onClick = onIncrease,
                enabled = fontScalePercent < LibraryFontScale.MAX_PERCENT,
                modifier =
                    Modifier
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .semantics { contentDescription = increaseDescription },
            ) {
                Text(text = stringResource(R.string.library_font_increase_short))
            }
        }
    }
}

@Composable
private fun ReaderLoadingIndicator(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Text(
            text = stringResource(R.string.library_reader_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReaderErrorContent(
    errorKind: ReaderErrorKind,
    modifier: Modifier = Modifier,
) {
    val messageRes =
        when (errorKind) {
            ReaderErrorKind.NOT_FOUND -> R.string.library_reader_error_not_found
            ReaderErrorKind.ARCHIVE_OPEN_FAILED -> R.string.library_reader_error_open
            ReaderErrorKind.UNSUPPORTED_CONTENT -> R.string.library_reader_error_unsupported
            ReaderErrorKind.GENERIC -> R.string.library_reader_error_generic
        }
    LibraryEmptyCard(
        title = stringResource(R.string.library_reader_error_title),
        body = stringResource(messageRes),
        modifier = modifier,
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun OfflineArticleWebView(
    article: LibraryArticle,
    fontScalePercent: Int,
    onLinkClicked: (String) -> Unit,
    loadResourceBlocking: (archiveId: String, path: String) -> LibraryResource?,
    modifier: Modifier = Modifier,
) {
    val baseUrl = remember(article.archiveId, article.path) { LibraryUrlResolver.buildArticleUrl(article.path) }
    val themedHtml =
        remember(article.archiveId, article.path, article.html) {
            LibraryUrlResolver.injectOledThemeCss(article.html)
        }
    key(article.archiveId) {
        val documentHolder = remember { OfflineArticleDocumentHolder() }
        AndroidView(
            modifier = modifier,
            factory = { context ->
                createOfflineWebView(
                    context = context,
                    documentHolder = documentHolder,
                    fontScalePercent = fontScalePercent,
                    onLinkClicked = onLinkClicked,
                )
            },
            update = { webView ->
                webView.settings.textZoom = fontScalePercent
                val key = "${article.archiveId}::${article.path}"
                if (webView.tag != key) {
                    documentHolder.update(
                        OfflineReaderRequestHandler(
                            archiveId = article.archiveId,
                            articlePath = article.path,
                            articleHtml = themedHtml,
                            loadResourceBlocking = loadResourceBlocking,
                        ),
                    )
                    webView.tag = key
                    webView.loadUrl(baseUrl)
                }
            },
            onRelease = { webView ->
                webView.stopLoading()
                webView.tag = null
                webView.destroy()
            },
        )
    }
}

/**
 * Holds the request handler for the article currently shown in one WebView.
 *
 * `shouldInterceptRequest` runs on background WebView threads, so the handler
 * is published through a volatile field before `loadUrl` starts navigation.
 */
private class OfflineArticleDocumentHolder {
    @Volatile private var handler: OfflineReaderRequestHandler? = null

    fun update(handler: OfflineReaderRequestHandler) {
        this.handler = handler
    }

    fun handle(url: String): OfflineReaderResponse =
        handler?.handle(url)
            ?: OfflineReaderResponse.HttpError(
                OfflineReaderRequestHandler.STATUS_FORBIDDEN,
                "Forbidden",
            )
}

private fun createOfflineWebView(
    context: Context,
    documentHolder: OfflineArticleDocumentHolder,
    fontScalePercent: Int,
    onLinkClicked: (String) -> Unit,
): WebView =
    WebView(context).apply {
        setBackgroundColor(Color.BLACK)
        settings.apply {
            javaScriptEnabled = false
            blockNetworkLoads = true
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_NO_CACHE
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            textZoom = fontScalePercent
        }
        webViewClient =
            object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest,
                ): Boolean {
                    onLinkClicked(request.url.toString())
                    return true
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest,
                ): WebResourceResponse? =
                    when (val response = documentHolder.handle(request.url.toString())) {
                        is OfflineReaderResponse.Document -> {
                            WebResourceResponse(
                                HTML_MIME_TYPE,
                                UTF_8,
                                ByteArrayInputStream(response.html.toByteArray(Charsets.UTF_8)),
                            )
                        }

                        is OfflineReaderResponse.Resource -> {
                            val resource = response.resource
                            val mime = resource.mimeType.substringBefore(';').trim()
                            WebResourceResponse(
                                mime.ifBlank { OCTET_STREAM_MIME_TYPE },
                                UTF_8,
                                ByteArrayInputStream(resource.content),
                            )
                        }

                        is OfflineReaderResponse.HttpError -> {
                            emptyResponse(response.statusCode, response.reason)
                        }

                        OfflineReaderResponse.PassThrough -> {
                            null
                        }
                    }
            }
    }

private fun emptyResponse(
    statusCode: Int,
    reason: String,
): WebResourceResponse =
    WebResourceResponse(
        "text/plain",
        UTF_8,
        statusCode,
        reason,
        emptyMap(),
        ByteArrayInputStream(ByteArray(0)),
    )
