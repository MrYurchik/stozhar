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
  Search. Strips HTML tags/entities from snippets for clean Compose rendering.
- **Offline article reader**: full-screen `WebView` locked down for airplane
  mode (`javaScriptEnabled = false`, `blockNetworkLoads = true`,
  `allowFileAccess = false`, `allowContentAccess = false`,
  `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`,
  `cacheMode = LOAD_NO_CACHE`). Articles and embedded resources are served
  exclusively through the synthetic `https://stozhar.zim/` origin via
  `shouldInterceptRequest`; all other requests receive HTTP 403. Injects a
  pure-black OLED CSS theme.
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
  link classification, ignored schemes, OLED CSS injection and snippet cleanup.
- `BookmarkManagerAndFontScaleTest` (JVM): bookmark toggle/remove and font
  scale clamping/stepping.
- `LibraryViewModelTest` (JVM): external-link confirm/dismiss/error flow,
  clearing stale article state on reader errors and non-HTML entries, back
  history restoration, and search debounce/cancellation.

## See also

- [zim-engine.md](zim-engine.md) — `:core:zim` wrapper around `libkiwix`
- [ui-shell.md](ui-shell.md) — OLED theme and five-tab navigation shell
