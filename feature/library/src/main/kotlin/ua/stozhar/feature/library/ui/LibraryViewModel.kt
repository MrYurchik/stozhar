package ua.stozhar.feature.library.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import ua.stozhar.core.zim.ZimEntryNotFoundException
import ua.stozhar.core.zim.ZimException
import ua.stozhar.core.zim.ZimOpenException
import ua.stozhar.feature.library.data.BookmarkManager
import ua.stozhar.feature.library.data.LibraryArchive
import ua.stozhar.feature.library.data.LibraryArticle
import ua.stozhar.feature.library.data.LibraryBookmark
import ua.stozhar.feature.library.data.LibraryDataSource
import ua.stozhar.feature.library.data.LibraryFontScale
import ua.stozhar.feature.library.data.LibraryLinkAction
import ua.stozhar.feature.library.data.LibraryPreferencesStore
import ua.stozhar.feature.library.data.LibraryResource
import ua.stozhar.feature.library.data.LibrarySearchHit
import ua.stozhar.feature.library.data.LibraryTab
import ua.stozhar.feature.library.data.LibraryUrlResolver
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/** Error kinds surfaced by the offline article reader. */
enum class ReaderErrorKind {
    NOT_FOUND,
    ARCHIVE_OPEN_FAILED,
    UNSUPPORTED_CONTENT,
    GENERIC,
}

/** State for the full-screen offline ZIM article reader. */
data class LibraryReaderState(
    val archiveId: String,
    val archiveTitle: String,
    val isLoading: Boolean = false,
    val article: LibraryArticle? = null,
    val errorKind: ReaderErrorKind? = null,
    val history: List<Pair<String, String>> = emptyList(),
)

/** Immutable UI state for the offline Library screen. */
data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.ARCHIVES,
    val isLoadingArchives: Boolean = true,
    val archives: List<LibraryArchive> = emptyList(),
    val archiveLoadError: Boolean = false,
    val selectedArchiveFilterId: String? = null,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<LibrarySearchHit> = emptyList(),
    val suggestions: List<LibrarySearchHit> = emptyList(),
    val searchUnavailableTitles: List<String> = emptyList(),
    val searchError: Boolean = false,
    val bookmarks: List<LibraryBookmark> = emptyList(),
    val fontScalePercent: Int = LibraryFontScale.DEFAULT_PERCENT,
    val readerState: LibraryReaderState? = null,
    val pendingExternalUrl: String? = null,
    val externalLinkError: Boolean = false,
) {
    val isCurrentArticleBookmarked: Boolean
        get() {
            val article = readerState?.article ?: return false
            return BookmarkManager.isBookmarked(bookmarks, article.archiveId, article.path)
        }
}

/**
 * State holder for the offline Library screen: archive listing, full-text
 * search, suggestions, article reader with history, bookmarks, font size
 * control and explicit external-link confirmation.
 */
@Suppress("TooManyFunctions")
class LibraryViewModel(
    private val dataSource: LibraryDataSource,
    private val preferencesStore: LibraryPreferencesStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val searchDebounceMs: Long = SEARCH_DEBOUNCE_MS,
    private val coroutineContext: CoroutineContext = EmptyCoroutineContext,
) : ViewModel() {
    private val mutableUiState =
        MutableStateFlow(
            LibraryUiState(
                bookmarks = preferencesStore.loadBookmarks(),
                fontScalePercent = LibraryFontScale.clamp(preferencesStore.loadFontScalePercent()),
            ),
        )
    val uiState: StateFlow<LibraryUiState> = mutableUiState.asStateFlow()

    private var searchJob: Job? = null
    private var readerJob: Job? = null

    init {
        refreshArchives()
    }

    fun refreshArchives() {
        mutableUiState.update { it.copy(isLoadingArchives = true, archiveLoadError = false) }
        viewModelScope.launch(coroutineContext) {
            runCatching { dataSource.listArchives() }
                .onSuccess { archives ->
                    mutableUiState.update { state ->
                        val validFilter =
                            state.selectedArchiveFilterId?.takeIf { filterId ->
                                archives.any { it.id == filterId }
                            }
                        state.copy(
                            isLoadingArchives = false,
                            archives = archives,
                            archiveLoadError = false,
                            selectedArchiveFilterId = validFilter,
                        )
                    }
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    mutableUiState.update { it.copy(isLoadingArchives = false, archiveLoadError = true) }
                }
        }
    }

    fun selectTab(tab: LibraryTab) {
        mutableUiState.update { it.copy(selectedTab = tab) }
    }

    fun selectArchiveFilter(archiveId: String?) {
        mutableUiState.update { it.copy(selectedArchiveFilterId = archiveId) }
        val query = mutableUiState.value.searchQuery
        if (query.isNotBlank()) {
            executeSearch(query = query, debounce = false)
        }
    }

    fun onSearchQueryChange(query: String) {
        mutableUiState.update {
            it.copy(
                searchQuery = query,
                searchError = false,
                searchUnavailableTitles = emptyList(),
            )
        }
        if (query.isBlank()) {
            searchJob?.cancel()
            mutableUiState.update {
                it.copy(
                    isSearching = false,
                    searchResults = emptyList(),
                    suggestions = emptyList(),
                )
            }
        } else {
            executeSearch(query = query, debounce = true)
        }
    }

    fun submitSearch() {
        val query = mutableUiState.value.searchQuery
        if (query.isNotBlank()) {
            executeSearch(query = query, debounce = false)
        }
    }

    fun clearSearch() {
        onSearchQueryChange("")
    }

    fun openArchiveMain(archive: LibraryArchive) {
        readerJob?.cancel()
        mutableUiState.update {
            it.copy(
                readerState =
                    LibraryReaderState(
                        archiveId = archive.id,
                        archiveTitle = archive.title,
                        isLoading = true,
                    ),
                externalLinkError = false,
            )
        }
        readerJob =
            viewModelScope.launch(coroutineContext) {
                try {
                    val article = dataSource.openMainEntry(archive.id)
                    applyLoadedArticle(article)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: ZimException) {
                    applyReaderError(error)
                } catch (error: IllegalArgumentException) {
                    applyReaderError(error)
                } catch (error: IllegalStateException) {
                    applyReaderError(error)
                }
            }
    }

    fun openArticle(
        archiveId: String,
        path: String,
        pushHistory: Boolean = true,
    ) {
        readerJob?.cancel()
        val currentReader = mutableUiState.value.readerState
        val nextHistory =
            if (pushHistory && currentReader?.article != null) {
                val currentArticle = currentReader.article
                val sameTarget = currentArticle.archiveId == archiveId && currentArticle.path == path
                if (sameTarget) {
                    currentReader.history
                } else {
                    currentReader.history + (currentArticle.archiveId to currentArticle.path)
                }
            } else {
                currentReader?.history.orEmpty()
            }
        val fallbackTitle =
            mutableUiState.value.archives
                .firstOrNull { it.id == archiveId }
                ?.title
                ?: currentReader?.archiveTitle.orEmpty()

        mutableUiState.update {
            it.copy(
                readerState =
                    LibraryReaderState(
                        archiveId = archiveId,
                        archiveTitle = fallbackTitle,
                        isLoading = true,
                        article = currentReader?.article,
                        history = nextHistory,
                    ),
                externalLinkError = false,
            )
        }
        readerJob =
            viewModelScope.launch(coroutineContext) {
                try {
                    val article = dataSource.readArticle(archiveId, path)
                    applyLoadedArticle(article)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: ZimException) {
                    applyReaderError(error)
                } catch (error: IllegalArgumentException) {
                    applyReaderError(error)
                } catch (error: IllegalStateException) {
                    applyReaderError(error)
                }
            }
    }

    /**
     * Navigates back inside the article reader history. Returns `true` when
     * handled internally or `false` when there is no prior article left.
     */
    fun navigateReaderBack(): Boolean {
        val currentReader = mutableUiState.value.readerState
        val handled = currentReader != null
        if (currentReader != null) {
            if (currentReader.history.isEmpty()) {
                closeReader()
            } else {
                val previous = currentReader.history.last()
                val remainingHistory = currentReader.history.dropLast(1)
                mutableUiState.update {
                    it.copy(readerState = currentReader.copy(history = remainingHistory))
                }
                openArticle(archiveId = previous.first, path = previous.second, pushHistory = false)
            }
        }
        return handled
    }

    fun closeReader() {
        readerJob?.cancel()
        mutableUiState.update {
            it.copy(
                readerState = null,
                pendingExternalUrl = null,
                externalLinkError = false,
            )
        }
    }

    fun toggleCurrentBookmark() {
        val article = mutableUiState.value.readerState?.article ?: return
        val candidate =
            LibraryBookmark(
                archiveId = article.archiveId,
                archiveTitle = article.archiveTitle,
                path = article.path,
                title = article.title,
                savedAtEpochMs = clock(),
            )
        val updated = BookmarkManager.toggle(mutableUiState.value.bookmarks, candidate)
        preferencesStore.saveBookmarks(updated)
        mutableUiState.update { it.copy(bookmarks = updated) }
    }

    fun removeBookmark(bookmark: LibraryBookmark) {
        val updated = BookmarkManager.remove(mutableUiState.value.bookmarks, bookmark.archiveId, bookmark.path)
        preferencesStore.saveBookmarks(updated)
        mutableUiState.update { it.copy(bookmarks = updated) }
    }

    fun increaseFontSize() {
        val next = LibraryFontScale.increase(mutableUiState.value.fontScalePercent)
        applyFontScale(next)
    }

    fun decreaseFontSize() {
        val next = LibraryFontScale.decrease(mutableUiState.value.fontScalePercent)
        applyFontScale(next)
    }

    fun resetFontSize() {
        applyFontScale(LibraryFontScale.DEFAULT_PERCENT)
    }

    /**
     * Handles a link tap from the article reader. Internal links open within
     * the same ZIM archive; external links ALWAYS pause for explicit user
     * confirmation via [LibraryUiState.pendingExternalUrl].
     */
    fun onLinkClicked(url: String) {
        val reader = mutableUiState.value.readerState ?: return
        val currentPath = reader.article?.path.orEmpty()
        when (val action = LibraryUrlResolver.classifyLink(url, currentPath)) {
            is LibraryLinkAction.InternalArticle -> {
                openArticle(archiveId = reader.archiveId, path = action.path)
            }

            is LibraryLinkAction.ExternalLink -> {
                mutableUiState.update {
                    it.copy(pendingExternalUrl = action.url, externalLinkError = false)
                }
            }

            LibraryLinkAction.Ignored -> {
                Unit
            }
        }
    }

    /** Confirms opening the pending external link and returns its URL. */
    fun confirmExternalLink(): String? {
        val url = mutableUiState.value.pendingExternalUrl ?: return null
        mutableUiState.update { it.copy(pendingExternalUrl = null) }
        return url
    }

    fun dismissExternalLink() {
        mutableUiState.update { it.copy(pendingExternalUrl = null) }
    }

    fun onExternalLinkOpenFailed() {
        mutableUiState.update { it.copy(externalLinkError = true) }
    }

    fun clearExternalLinkError() {
        mutableUiState.update { it.copy(externalLinkError = false) }
    }

    /**
     * Synchronously reads an embedded ZIM resource for WebView's
     * `shouldInterceptRequest` callback, which runs on a background thread.
     */
    fun loadResourceBlocking(
        archiveId: String,
        path: String,
    ): LibraryResource? =
        runBlocking {
            runCatching { dataSource.readResource(archiveId, path) }.getOrNull()
        }

    override fun onCleared() {
        searchJob?.cancel()
        readerJob?.cancel()
    }

    private fun executeSearch(
        query: String,
        debounce: Boolean,
    ) {
        searchJob?.cancel()
        searchJob =
            viewModelScope.launch(coroutineContext) {
                if (debounce && searchDebounceMs > 0L) {
                    delay(searchDebounceMs)
                }
                mutableUiState.update { it.copy(isSearching = true, searchError = false) }
                val filterId = mutableUiState.value.selectedArchiveFilterId
                try {
                    val outcome = dataSource.search(query = query, archiveId = filterId)
                    val suggestions = dataSource.suggest(query = query, archiveId = filterId)
                    mutableUiState.update {
                        it.copy(
                            isSearching = false,
                            searchResults = outcome.hits,
                            suggestions = suggestions,
                            searchUnavailableTitles = outcome.unavailableArchiveTitles,
                            searchError = false,
                        )
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    mutableUiState.update {
                        it.copy(
                            isSearching = false,
                            searchResults = emptyList(),
                            suggestions = emptyList(),
                            searchError = true,
                        )
                    }
                }
            }
    }

    private fun applyLoadedArticle(article: LibraryArticle) {
        val isHtml =
            article.mimeType
                .substringBefore(';')
                .trim()
                .equals(HTML_MIME_TYPE, ignoreCase = true)
        mutableUiState.update { state ->
            val reader = state.readerState ?: return@update state
            if (isHtml) {
                state.copy(
                    readerState =
                        reader.copy(
                            archiveId = article.archiveId,
                            archiveTitle = article.archiveTitle,
                            isLoading = false,
                            article = article,
                            errorKind = null,
                        ),
                )
            } else {
                state.copy(
                    readerState =
                        reader.copy(
                            archiveId = article.archiveId,
                            archiveTitle = article.archiveTitle,
                            isLoading = false,
                            article = null,
                            errorKind = ReaderErrorKind.UNSUPPORTED_CONTENT,
                        ),
                )
            }
        }
    }

    private fun applyReaderError(error: Throwable) {
        val kind =
            when (error) {
                is ZimEntryNotFoundException -> ReaderErrorKind.NOT_FOUND
                is ZimOpenException -> ReaderErrorKind.ARCHIVE_OPEN_FAILED
                else -> ReaderErrorKind.GENERIC
            }
        mutableUiState.update { state ->
            val reader = state.readerState ?: return@update state
            state.copy(
                readerState = reader.copy(isLoading = false, article = null, errorKind = kind),
            )
        }
    }

    private fun applyFontScale(percent: Int) {
        val clamped = LibraryFontScale.clamp(percent)
        preferencesStore.saveFontScalePercent(clamped)
        mutableUiState.update { it.copy(fontScalePercent = clamped) }
    }

    class Factory(
        private val dataSource: LibraryDataSource,
        private val preferencesStore: LibraryPreferencesStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(LibraryViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return LibraryViewModel(dataSource, preferencesStore) as T
        }
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 250L
        private const val HTML_MIME_TYPE = "text/html"
    }
}
