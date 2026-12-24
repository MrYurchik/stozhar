# Tools: Regional Radio Frequencies Directory (`:feature:tools`, `:core:database`, `content/radio`)

APP-505 adds an offline directory of Ukrainian Radio FM frequencies grouped by
oblast. It covers the three Suspilne channels — Українське Радіо, Радіо Промінь
and Радіо Культура — and appears as the fifth tab (**Радіо**) inside
`ToolsScreen` in `:feature:tools`. The dataset ships in the APK assets, is
synchronized into Room on first open, and shows its source, publication dates
and retrieval date with no network connection.

## Components

| File | Responsibility |
|---|---|
| `content/radio/frequencies.json` | Curated directory: metadata, channels, 23 oblasts and 318 frequency rows |
| `content/radio/source-snapshot.txt` | Stored verbatim text of the Suspilne source page (SHA-256 locked) |
| `content/radio/tools/verify_radio.py` | Stdlib-only gate: metadata, snapshot checksum, FM band, uniqueness, snapshot-to-dataset coverage, `--emit` for APK assets |
| `content/radio/tools/tests/test_verify_radio.py` | Unit tests for every verifier rule |
| `core/database/.../entity/RadioFrequencyEntity.kt` | Room entity for `radio_frequencies` (frequency row plus repeated source attribution columns) |
| `core/database/.../dao/RadioFrequencyDao.kt` | `upsertAll`, `getAll`, `observeAll`, `count`, `deleteNotIn`, `deleteAll` |
| `core/database/.../migration/DatabaseMigrations.kt` | `MIGRATION_4_5` creating `radio_frequencies`; schema version 5 |
| `core/database/schemas/.../5.json` | Exported schema v5 used by the migration test |
| `feature/tools/.../radio/RadioDirectoryModels.kt` | Serializable asset payload models and `RadioSourceInfo` |
| `feature/tools/.../radio/RadioDirectoryParser.kt` | Maps the asset JSON into ordered entities and repeats the structural checks |
| `feature/tools/.../radio/RadioDirectoryRepository.kt` | Reads the bundled asset, syncs Room, removes stale rows, exposes the ordered Flow |
| `feature/tools/.../radio/RadioDirectoryUiState.kt` | Immutable state, filters, grouping, frequency/date formatting |
| `feature/tools/.../radio/RadioDirectoryViewModel.kt` | Loads the asset into Room, observes rows, applies filters, exposes loading/error/retry |
| `feature/tools/.../radio/RadioDirectoryScreen.kt` | Stateful and stateless screen, header, source card, search field, channel chips |
| `feature/tools/.../radio/RadioDirectoryStateViews.kt` | List sections, oblast headers, frequency rows, loading/error/empty/no-match views |
| `feature/tools/.../radio/RadioSourceLink.kt` | Opens the https source URL in a browser and reports when no handler exists |
| `feature/tools/build.gradle.kts` | `GenerateRadioAssetsTask` verifies `content/radio` and emits `assets/radio/frequencies.json` per variant; `verifyRadio` Gradle task |
| `app/.../navigation/StozharDatabaseProvider.kt` | Process-wide single `StozharDatabase` shared by guides and the radio directory |
| `app/.../navigation/RadioRepositoryProvider.kt` | Process-wide `RadioDirectoryRepository` wired to the shared database |
| `app/.../navigation/StozharApp.kt` | Passes the repository to `ToolsScreen` |
| `feature/tools/.../ToolsScreen.kt` | Hosts the fifth **Радіо** tab; wraps the chip bar with `FlowRow` so all five labels stay readable |

## Data source and attribution

- Source: Суспільне Мовлення (Suspilne) corporate article
  `https://corp.suspilne.media/novyny/54406-zalyshajmosya-na-zvyazku-chastoty-ukrayinskogo-radio-ta-sotsmerezhi-suspilnogo-v-regionakh`.
- Dates recorded in `frequencies.json`: published `2025-10-22`, modified
  `2026-02-03`, retrieved `2026-12-25`. The HTML metadata
  (`article:published_time` / `article:modified_time`) matches both dates.
- Coverage: all 23 oblasts listed in the article (Luhansk oblast and Crimea are
  not in the source) and 318 FM frequencies across the three channels.
- The article contains one malformed line, `Кривий Ріг — 90, FM` (missing the
  fractional digit). It is omitted from the dataset and recorded explicitly in
  `source.omitted` with a reason instead of guessing a frequency.
- The stored snapshot differs from the live page only by normalized
  non-breaking spaces and spacing; its SHA-256 is recorded in
  `source.snapshot_sha256` and checked by the verifier.
- Every database row repeats the publisher, source URL, published/modified/
  retrieved dates and snapshot checksum, so any filtered view can attribute its
  data.

## Verification and asset generation

- `python3 content/radio/tools/verify_radio.py` validates metadata, https URL,
  date ordering, snapshot SHA-256, FM band 64–108 MHz, unique channel/oblast
  ids and frequency keys, at least one Українське Радіо row per oblast, and
  two-way coverage: every dataset row must exist in the snapshot, and every
  frequency-like snapshot line must be represented or listed under
  `source.omitted`.
- `scripts/check.sh` runs the verifier and its unit tests before Gradle.
- For each Android variant, `GenerateRadioAssetsTask` runs the verifier with
  `--emit` into `build/generated/radioAssets/<variant>/radio/frequencies.json`
  and registers that directory as generated assets, so a broken dataset fails
  the build and the APK always carries a validated copy.

## Runtime flow

1. `RadioDirectoryRepository.syncFromAssets()` opens
   `assets/radio/frequencies.json`, parses it through `RadioDirectoryParser`
   (schema version 1, https source URL, known channels, non-empty settlements,
   FM range, unique ids), upserts all rows into Room in one transaction and
   deletes rows whose ids are no longer present. The parsed source attribution
   is cached in memory; the retry action forces a fresh sync.
2. `RadioDirectoryViewModel` observes `RadioFrequencyDao.observeAll()` ordered
   by `sortOrder`, then derives channels, oblast groups and counts from the
   active query and channel filter. Asset, parse and database failures land in
   the explicit error state with retry instead of an empty list.
3. `RadioDirectoryScreen` renders header, source card (publisher, published and
   modified dates, retrieval date, offline note, "Відкрити джерело" button),
   search field, channel chips and the grouped frequency list.

## Database

Schema version 5 adds `radio_frequencies` (`RadioFrequencyEntity`), created by
`DatabaseMigrations.MIGRATION_4_5` on upgrade and by Room on a fresh install;
the exported schema is `core/database/schemas/ua.stozhar.core.database.StozharDatabase/5.json`.
Existing tables are untouched. Rows are re-synchronized from the bundled asset
whenever the directory is opened, so a content update ships a new asset and
stale rows are removed automatically.

## UI and accessibility

- All user-visible strings are Ukrainian in
  `feature/tools/src/main/res/values/strings.xml`.
- The tab bar uses `FlowRow`, keeping all five tool labels readable on narrow
  screens and at large font scales.
- States handled: loading (`radio_loading`), error with retry (`radio_error`,
  `radio_retry`), empty directory (`radio_empty`), no matches with filter reset
  (`radio_no_matches`, `radio_clear_filters`) and the grouped list.
- Grouped rows show settlement, channel name, optional source note (e.g. the
  Dnipro November 2025 note), an "обласний центр" badge and the frequency
  formatted as `105 FM` / `92,6 FM`. Oblast headers show a row count.
- The source URL opens through an `ACTION_VIEW` https intent; when no browser is
  available the screen shows an inline error message instead of crashing.
- Stable test tags: `screen_radio`, `radio_source_card`, `radio_open_source`,
  `radio_search_field`, `radio_search_clear`, `radio_channel_all`,
  `radio_channel_<id>`, `radio_loading`, `radio_error`, `radio_retry`,
  `radio_empty`, `radio_no_matches`, `radio_clear_filters`,
  `radio_oblast_<id>`, `radio_entry_<id>`.
- Works fully offline: the dataset is an APK asset and all reads go through the
  local Room database; no network permission or runtime permission is needed.

## Tests

- `content/radio/tools/tests/test_verify_radio.py`: valid dataset, bundled
  content, checksum mismatch, entry missing from snapshot, unrepresented
  snapshot line unless omitted, omitted line absent from snapshot, frequency
  outside the FM band, oblast without Українське Радіо, duplicate entry,
  unknown channel, date ordering, `--emit`.
- `RadioDirectoryParserTest`: fixture parsing and ordering, source attribution,
  schema/FM-band/channel/duplicate/https rejections, and parsing the real
  bundled `content/radio/frequencies.json`.
- `RadioDirectoryUiStateTest`: Ukrainian frequency/date formatting, query and
  channel filtering, oblast grouping order, channel options, loaded/no-match/
  empty/loading/error states.
- `StozharDatabaseMigrationTest.migration4To5CreatesRadioFrequenciesTable`:
  upgrades an exported v4 database, preserves a guide row and inserts/reads a
  radio frequency row in the new table (instrumented).

## Updating the directory

1. Save the current source text into `content/radio/source-snapshot.txt` and
   update `snapshot_sha256` (`sha256sum content/radio/source-snapshot.txt`).
2. Edit `content/radio/frequencies.json`; record any unparseable source line
   under `source.omitted` with a reason — never guess a frequency.
3. Update `published_at` / `modified_at` / `retrieved_at` from the source page
   metadata and the retrieval date.
4. Run `python3 content/radio/tools/verify_radio.py`,
   `python3 -m unittest discover -s content/radio/tools/tests -t content/radio/tools`
   and `./scripts/check.sh`.
5. Refresh `graphify-out/` and the wiki as described in
   [graphify.md](graphify.md).

## See also

- [database.md](database.md) — Room schema, migrations and tests
- [tools-compass.md](tools-compass.md), [tools-flashlight.md](tools-flashlight.md),
  [tools-coordinates.md](tools-coordinates.md), [tools-battery-saver.md](tools-battery-saver.md) — other Tools tabs
- [architecture.md](architecture.md) — module layout and dependency rules
