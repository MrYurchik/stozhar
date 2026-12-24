package ua.stozhar.feature.library.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.library.R
import ua.stozhar.feature.library.data.LibraryArchive
import ua.stozhar.feature.library.data.LibraryBookmark
import ua.stozhar.feature.library.data.LibrarySearchHit
import ua.stozhar.feature.library.data.LibraryTab

/** Grouped callbacks for the Library browser screen. */
private data class LibraryBrowserActions(
    val onRefresh: () -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onSubmitSearch: () -> Unit,
    val onClearSearch: () -> Unit,
    val onSelectTab: (LibraryTab) -> Unit,
    val onSelectArchiveFilter: (String?) -> Unit,
    val onOpenArchive: (LibraryArchive) -> Unit,
    val onOpenArticle: (archiveId: String, path: String) -> Unit,
    val onRemoveBookmark: (LibraryBookmark) -> Unit,
)

/**
 * Offline Library screen: local ZIM archive list, full-text search with
 * suggestions, bookmarks, full-screen reader with font size controls and
 * explicit confirmation before opening any external link.
 */
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenExternalLink: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()

    val pendingUrl = state.pendingExternalUrl
    if (pendingUrl != null) {
        ExternalLinkConfirmationDialog(
            url = pendingUrl,
            onConfirm = {
                val confirmedUrl = viewModel.confirmExternalLink()
                if (confirmedUrl != null && !onOpenExternalLink(confirmedUrl)) {
                    viewModel.onExternalLinkOpenFailed()
                }
            },
            onDismiss = viewModel::dismissExternalLink,
        )
    }

    val readerState = state.readerState
    if (readerState != null) {
        LibraryReaderScreen(
            viewState =
                LibraryReaderViewState(
                    readerState = readerState,
                    isBookmarked = state.isCurrentArticleBookmarked,
                    fontScalePercent = state.fontScalePercent,
                    externalLinkError = state.externalLinkError,
                ),
            actions =
                LibraryReaderActions(
                    onBack = { viewModel.navigateReaderBack() },
                    onToggleBookmark = viewModel::toggleCurrentBookmark,
                    onDecreaseFont = viewModel::decreaseFontSize,
                    onIncreaseFont = viewModel::increaseFontSize,
                    onResetFont = viewModel::resetFontSize,
                    onLinkClicked = viewModel::onLinkClicked,
                    onDismissExternalLinkError = viewModel::clearExternalLinkError,
                    loadResourceBlocking = viewModel::loadResourceBlocking,
                ),
            modifier = modifier,
        )
    } else {
        LibraryBrowserContent(
            state = state,
            actions =
                LibraryBrowserActions(
                    onRefresh = viewModel::refreshArchives,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onSubmitSearch = viewModel::submitSearch,
                    onClearSearch = viewModel::clearSearch,
                    onSelectTab = viewModel::selectTab,
                    onSelectArchiveFilter = viewModel::selectArchiveFilter,
                    onOpenArchive = viewModel::openArchiveMain,
                    onOpenArticle = { archiveId, path -> viewModel.openArticle(archiveId, path) },
                    onRemoveBookmark = viewModel::removeBookmark,
                ),
            modifier = modifier,
        )
    }
}

@Composable
private fun LibraryBrowserContent(
    state: LibraryUiState,
    actions: LibraryBrowserActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        LibraryHeader(
            onRefresh = actions.onRefresh,
            modifier = Modifier.padding(horizontal = StozharDimens.ScreenPadding, vertical = 12.dp),
        )
        LibrarySearchField(
            query = state.searchQuery,
            onQueryChange = actions.onSearchQueryChange,
            onSubmit = actions.onSubmitSearch,
            onClear = actions.onClearSearch,
            modifier = Modifier.padding(horizontal = StozharDimens.ScreenPadding),
        )
        LibraryTabBar(
            selectedTab = state.selectedTab,
            bookmarkCount = state.bookmarks.size,
            onSelectTab = actions.onSelectTab,
            modifier = Modifier.padding(top = 12.dp),
        )
        when {
            state.searchQuery.isNotBlank() -> {
                LibrarySearchResultsList(
                    state = state,
                    onSelectArchiveFilter = actions.onSelectArchiveFilter,
                    onSubmitSearch = actions.onSubmitSearch,
                    onOpenArticle = actions.onOpenArticle,
                    modifier = Modifier.weight(1f),
                )
            }

            state.selectedTab == LibraryTab.ARCHIVES -> {
                LibraryArchivesList(
                    state = state,
                    onRefresh = actions.onRefresh,
                    onOpenArchive = actions.onOpenArchive,
                    modifier = Modifier.weight(1f),
                )
            }

            else -> {
                LibraryBookmarksList(
                    state = state,
                    onOpenArticle = actions.onOpenArticle,
                    onRemoveBookmark = actions.onRemoveBookmark,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(text = stringResource(R.string.library_search_placeholder)) },
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_library_search),
                contentDescription = null,
            )
        },
        trailingIcon = {
            if (query.isNotBlank()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(StozharDimens.MinTouchTarget),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_library_clear),
                        contentDescription = stringResource(R.string.library_search_clear),
                    )
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
    )
}

@Composable
private fun LibraryHeader(
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.library_title),
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        IconButton(
            onClick = onRefresh,
            modifier = Modifier.size(StozharDimens.MinTouchTarget),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_library_refresh),
                contentDescription = stringResource(R.string.library_refresh),
            )
        }
    }
}

@Composable
private fun LibraryTabBar(
    selectedTab: LibraryTab,
    bookmarkCount: Int,
    onSelectTab: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bookmarksLabel =
        if (bookmarkCount > 0) {
            stringResource(R.string.library_tab_bookmarks_count, bookmarkCount)
        } else {
            stringResource(R.string.library_tab_bookmarks)
        }
    TabRow(
        selectedTabIndex = selectedTab.ordinal,
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Tab(
            selected = selectedTab == LibraryTab.ARCHIVES,
            onClick = { onSelectTab(LibraryTab.ARCHIVES) },
            modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget).semantics { role = Role.Tab },
            text = { Text(text = stringResource(R.string.library_tab_archives)) },
        )
        Tab(
            selected = selectedTab == LibraryTab.BOOKMARKS,
            onClick = { onSelectTab(LibraryTab.BOOKMARKS) },
            modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget).semantics { role = Role.Tab },
            text = { Text(text = bookmarksLabel) },
        )
    }
}

@Composable
private fun LibraryArchivesList(
    state: LibraryUiState,
    onRefresh: () -> Unit,
    onOpenArchive: (LibraryArchive) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(StozharDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            state.isLoadingArchives -> {
                item {
                    LibraryLoadingRow(label = stringResource(R.string.library_loading_archives))
                }
            }

            state.archiveLoadError -> {
                item {
                    LibraryErrorCard(
                        message = stringResource(R.string.library_error_archives),
                        onRetry = onRefresh,
                    )
                }
            }

            state.archives.isEmpty() -> {
                item {
                    LibraryEmptyCard(
                        title = stringResource(R.string.library_empty_archives_title),
                        body = stringResource(R.string.library_empty_archives_body),
                    )
                }
            }

            else -> {
                items(state.archives, key = { it.id }) { archive ->
                    ArchiveCard(archive = archive, onClick = { onOpenArchive(archive) })
                }
            }
        }
    }
}

@Composable
private fun LibraryBookmarksList(
    state: LibraryUiState,
    onOpenArticle: (archiveId: String, path: String) -> Unit,
    onRemoveBookmark: (LibraryBookmark) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(StozharDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.bookmarks.isEmpty()) {
            item {
                LibraryEmptyCard(
                    title = stringResource(R.string.library_bookmarks_empty_title),
                    body = stringResource(R.string.library_bookmarks_empty_body),
                )
            }
        } else {
            items(state.bookmarks, key = { "${it.archiveId}::${it.path}" }) { bookmark ->
                BookmarkCard(
                    bookmark = bookmark,
                    onOpen = { onOpenArticle(bookmark.archiveId, bookmark.path) },
                    onDelete = { onRemoveBookmark(bookmark) },
                )
            }
        }
    }
}

@Composable
private fun LibrarySearchResultsList(
    state: LibraryUiState,
    onSelectArchiveFilter: (String?) -> Unit,
    onSubmitSearch: () -> Unit,
    onOpenArticle: (archiveId: String, path: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(StozharDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.archives.size > 1) {
            item { ArchiveFilterChips(state.archives, state.selectedArchiveFilterId, onSelectArchiveFilter) }
        }
        if (state.searchUnavailableTitles.isNotEmpty()) {
            item {
                val titles = state.searchUnavailableTitles.joinToString(", ")
                Text(
                    text = stringResource(R.string.library_search_unavailable, titles),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        addSearchContent(state, onSubmitSearch, onOpenArticle)
    }
}

private fun LazyListScope.addSearchContent(
    state: LibraryUiState,
    onSubmitSearch: () -> Unit,
    onOpenArticle: (archiveId: String, path: String) -> Unit,
) {
    when {
        state.isSearching -> {
            item { LibraryLoadingRow(label = stringResource(R.string.library_searching)) }
        }

        state.searchError -> {
            item { LibraryErrorCard(stringResource(R.string.library_search_error), onRetry = onSubmitSearch) }
        }

        state.searchResults.isEmpty() && state.suggestions.isEmpty() -> {
            item {
                LibraryEmptyCard(
                    title = stringResource(R.string.library_search_empty, state.searchQuery),
                    body = stringResource(R.string.library_empty_archives_body),
                )
            }
        }

        else -> {
            addSearchHitGroup("suggestion", R.string.library_suggestions_heading, state.suggestions, onOpenArticle)
            addSearchHitGroup("result", R.string.library_results_heading, state.searchResults, onOpenArticle)
        }
    }
}

private fun LazyListScope.addSearchHitGroup(
    keyPrefix: String,
    headingRes: Int,
    hits: List<LibrarySearchHit>,
    onOpenArticle: (archiveId: String, path: String) -> Unit,
) {
    if (hits.isNotEmpty()) {
        item {
            Text(
                text = stringResource(headingRes),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        items(items = hits, key = { "$keyPrefix::${it.archiveId}::${it.path}" }) { hit ->
            SearchHitCard(hit = hit, onClick = { onOpenArticle(hit.archiveId, hit.path) })
        }
    }
}
