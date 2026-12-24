# ZIM Engine (`:core:zim`)

`:core:zim` wraps `org.kiwix:libkiwix` to open downloaded ZIM archives,
read articles and embedded resources, query metadata, run full-text index
searches and return title-based autocomplete suggestions completely offline.
The module declares no `INTERNET` permission and has no UI dependencies.

## Dependency and licensing

| Item | Value |
|---|---|
| Artifact | `org.kiwix:libkiwix:2.7.0` |
| Underlying libzim | `9.8.2` |
| License | GPLv3 (compatible with Stozhar GPLv3) |
| Native ABIs packaged | `arm64-v8a` (shipping), `x86_64` (emulator) |
| ELF alignment | All `LOAD` segments verified at `0x4000` (16 KB pages) |

Both `gradle/libs.versions.toml` and `settings.gradle.kts` register the module
and dependency. `core/zim/build.gradle.kts` sets
`packaging.jniLibs.useLegacyPackaging = false` so the prebuilt native libraries
stay uncompressed and 16 KB aligned.

## Public API

- `ZimEngine(context)` — entry point. `open(file)` / `open(path)` validates
  the path, loads native libraries once via `JNIKiwix(context)` (ReLinker), and
  returns a `ZimArchive`. `probe(file)` opens, snapshots `ZimArchiveInfo` and
  closes immediately. `isValidZim(file)` returns `false` on `ZimOpenException`
  for post-download verification.
- `ZimArchive` — thread-safe `Closeable` handle serialized with a lock on
  `Dispatchers.IO`. Exposes:
  - `info: ZimArchiveInfo` (UUID, title, description, creator, publisher, date,
    name, flavour, mainLanguage, languages, counts, index/checksum flags,
    mainEntryPath, isMultiPart).
  - `readMainEntry()`, `readByPath(path)`, `readByTitle(title)` returning
    `ZimItem(path, title, mimeType, content, sizeBytes)` with `isHtml` and
    `asUtf8Text()`.
  - `hasPath(path)`, `hasTitle(title)`.
  - `search(query, offset, limit)` returning
    `ZimSearchResult(query, estimatedMatches, hits, hasMore)` backed by
    libzim's embedded full-text index. Blank queries return empty results
    without invoking libzim. Archives without a full-text index throw
    `ZimSearchUnavailableException`.
  - `suggest(query, offset, limit)` returning `List<ZimSuggestion>` for title
    autocomplete.
  - `verifyIntegrity()` running libzim's embedded checksum check.
  - `close()` (idempotent; subsequent calls throw `ZimClosedException`).
- `ZimException` sealed hierarchy: `ZimOpenException`,
  `ZimEntryNotFoundException`, `ZimSearchUnavailableException`,
  `ZimClosedException`.

## Native lifecycle and JNI quirks

- Native handles (`Archive`, `Searcher`, `Search`, `SearchIterator`,
  `SuggestionSearcher`, `SuggestionSearch`, `SuggestionIterator`, `Query`,
  `Blob`) are explicitly disposed in `finally` blocks or `close()`, rather
  than relying on Java finalizers.
- `org.kiwix:libkiwix:2.7.0` JNI methods throw plain `java.lang.Exception` on
  invalid files, missing entries and absent metadata entries even though the
  Java wrappers declare `ZimFileFormatException` or `EntryNotFoundException`.
  `ZimBackend.kt` catches `Exception` at those JNI boundaries and maps them to
  the typed `ZimException` hierarchy.
- All calls on a `ZimArchive` are serialized under a per-archive lock so
  `close()` cannot race with an active read or search.

## Testing

- Unit tests (`core/zim/src/test/`): 14 JVM tests using a fake
  `ZimArchiveHandle` covering open validation, metadata, entry reads, missing
  entry handling, full-text search, missing full-text index, suggestions,
  `probe`/`isValidZim`, idempotent `close()`, pagination validation,
  `computeHasMore` exhaustion handling and `ZimItem` helpers.
- Instrumented tests (`core/zim/src/androidTest/`):
  `ZimEngineInstrumentedTest` exercises the real `libkiwix` native libraries on
  Android. Pass `-e zimPath <device-path>` (and optional `-e searchQuery <term>`)
  to verify opening, checksum verification, entry reading, full-text search and
  suggestions against a real ZIM file offline without committing binary ZIMs
  to git (`.gitignore` excludes `*.zim`).

## Future integration notes

- `libkiwix-2.7.0.aar` declares `android:allowBackup="true"` in its manifest,
  while `app/src/main/AndroidManifest.xml` sets `android:allowBackup="false"`.
  When `:app` integrates `:core:zim`, add `tools:replace="android:allowBackup"`
  on the `<application>` tag so manifest merging preserves `false`.
- `core/zim/consumer-rules.pro` ships R8/ProGuard keep rules for
  `org.kiwix.libkiwix.**` and `org.kiwix.libzim.**` because
  `org.kiwix:libkiwix:2.7.0` does not include a `proguard.txt` and alpha builds
  enable minification.
- `:core:llm` and `:core:zim` both ship `libc++_shared.so`; when `:app`
  eventually depends on both, verify `packaging.jniLibs` deduplication if the
  AGP merger reports a duplicate shared library.
- Consumers: `:feature:library` (APP-402) and `:core:rag` / topic routing
  (APP-605).
