# Offline Library Screen (`:feature:library`)

APP-402 implements the offline Wikipedia / ZIM library screen inside
`:feature:library`, wired into the `library` bottom-navigation tab in `:app`.

## Features

- **ZIM archive list**: scans `filesDir/packs` and
  `getExternalFilesDir("packs")` (depth 2) for `*.zim` files using `ZimEngine`
  from `:core:zim`. Shows title, description, article count, size, language,
  date and full-text search availability. Supports pull/manual refresh and
  loading/empty/error states.
- **Full-text search and title suggestions**: queries across all local ZIM
  archives (or filters by one archive via filter chips when more than one is
  present). Uses a 250 ms debounce for typing and immediate execution on IME
  Search. Strips HTML tags/entities from both search result and suggestion
  snippets (`mapSuggestionToHit` reuses `LibraryUrlResolver.stripSnippetHtml`
  for libzim `<b>` highlight markup). Search and suggestion work runs on the
  data source IO dispatcher so the main thread never blocks on the ZIM archive
  lock.
- **Offline article reader**: full-screen `WebView` locked down for airplane
  mode (`javaScriptEnabled = false`, `blockNetworkLoads = true`,
  `allowFileAccess = false`, `allowContentAccess = false`,
  `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`,
  `cacheMode = LOAD_NO_CACHE`). Articles are loaded with
  `loadUrl(LibraryUrlResolver.buildArticleUrl(path))` from the synthetic
  `https://stozhar.zim/` origin; `OfflineReaderRequestHandler` answers
  `shouldInterceptRequest` by serving the themed HTML document for the current
  article path, embedded ZIM resources for any other archive path, and inline
  local schemes (`data:`, `about:`, `blob:`) are passed back to WebView
  (`null` response) so `data:` images render without any network access.
  Missing archive entries return HTTP 404 and every external request returns
  HTTP 403. `LibraryUrlResolver.injectOledThemeCss` ensures full HTML documents
  start with `<!DOCTYPE html>` (standards mode / `CSS1Compat`), injects the
  pure-black OLED stylesheet before `</head>` (after archive stylesheets), and
  resets Kiwix/mwoffliner `body.page-list-home #container` / `#content` from
  `position: absolute; height: 100%; overflow: auto;` to normal document flow
  so mini Wikipedia main pages (`index`) do not collapse to `0px` and render a
  black screen in Android WebView.
- **External link confirmation**: `shouldOverrideUrlLoading` intercepts every
  tap and routes it through `LibraryUrlResolver.classifyLink`. Internal
  relative/synthetic links open inside the same ZIM archive with reader back
  history. External schemes (`http`, `https`, `mailto`, `tel`, etc.) never
  open automatically — they display a Ukrainian confirmation `AlertDialog`
  showing the exact URL and only launch `openExternalLink` after explicit
  user confirmation. Failures (for example no browser installed) show a polite
  live-region error banner.
- **Bookmarks**: toggle bookmark directly from the reader top bar, browse and
  delete saved bookmarks in the Bookmarks (`library_tab_bookmarks`) tab.
- **Font size control**: reader toolbar controls (`A−`, current `%` reset to
  100%, `A+`) adjusting `WebSettings.textZoom` between 75% and 200% in 25%
  steps.

## Persistence

Bookmarks and reader font scale are stored in app-private
`SharedPreferences` (`stozhar_library_prefs`) behind the
`LibraryPreferencesStore` interface, avoiding a Room schema migration in
`:feature:library`.

## Manifest integration

`:app`'s `AndroidManifest.xml` adds `tools:replace="android:allowBackup"` on
`<application>` so merging `org.kiwix:libkiwix:2.7.0` preserves
`android:allowBackup="false"`.

## Tests

- `LibraryUrlResolverTest` (JVM): URL encoding/decoding, external vs internal
  link classification, ignored schemes, inline local scheme detection, OLED CSS
  injection and snippet cleanup.
- `OfflineReaderRequestHandlerTest` (JVM): `data:`/`about:`/`blob:` URLs pass
  through instead of returning HTTP 403, the current article URL returns the
  themed HTML document, embedded archive resources are returned, missing entries
  return 404 and external hosts return 403.
- `LibraryRepositorySuggestionTest` (JVM): suggestion snippet HTML stripping
  and blank title/snippet fallbacks.
- `BookmarkManagerAndFontScaleTest` (JVM): bookmark toggle/remove and font
  scale clamping/stepping.
- `LibraryViewModelTest` (JVM): external-link confirm/dismiss/error flow,
  clearing stale article state on reader errors and non-HTML entries, back
  history restoration, and search debounce/cancellation.

## See also

- [zim-engine.md](zim-engine.md) — `:core:zim` wrapper around `libkiwix`
- [ui-shell.md](ui-shell.md) — OLED theme and five-tab navigation shell
