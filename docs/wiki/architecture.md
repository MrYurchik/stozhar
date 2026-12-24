# Architecture

Stozhar is a single Android app composed of feature modules over shared core
modules. All user-facing functionality works offline after the required data
packs are downloaded.

## Module layout

| Module | Responsibility |
|---|---|
| `:app` | Navigation, dependency injection, application entry point |
| `:core:model` | Shared types and interfaces (`DataPack`, `PackVersion`, `PackState`, `DataSource`, `GeoPoint`, `Poi`, `DeviceProfile`, `GuideDomain`, `PowerSavePolicy`) |
| `:core:ui` | Theme, reusable components and the app-wide `PowerSaveSettings` switch |
| `:core:database` | Room database, BundledSQLiteDriver, FTS5 search, migrations |
| `:core:sources` | Source registry and version checks |
| `:core:download` | Download engine and integrity verification |
| `:core:device` | Device characteristics and model recommendations |
| `:core:llm` | llama.cpp integration and JNI bridge (see [local-ai.md](local-ai.md)) |
| `:core:rag` | Retrieval index, search and topic routing |
| `:core:zim` | Offline ZIM reader and full-text search backed by libkiwix (see [zim-engine.md](zim-engine.md)) |
| `:feature:map` | Offline map, geolocation, POI, routes, markers |
| `:feature:library` | Offline Wikipedia (Kiwix ZIM) reader |
| `:feature:guides` | Verified emergency guides |
| `:feature:tools` | Compass, flashlight/SOS, coordinates, battery saving, radio directory |
| `:feature:assistant` | Local AI chat |
| `:feature:packs` | Download and pack management, first-run wizard |

### Dependency rules

- Feature modules **must not depend on each other**. Shared behavior belongs in
  `:core:*` modules.
- `:core:model` must contain no Android UI dependencies.
- `:app` wires navigation and dependency injection; it does not hold feature
  business logic.
- Only one task at a time may change `gradle/libs.versions.toml`,
  `settings.gradle.kts`, `:core:model` or the database schema.

## Technology stack

- **Language/UI**: Kotlin, Jetpack Compose, Material 3.
- **Concurrency/DI**: Coroutines and Flow, Hilt.
- **Storage**: Room with `BundledSQLiteDriver`, FTS5 full-text search.
- **Networking**: OkHttp; background work with WorkManager.
- **Map**: Mapsforge, hidden behind a `MapEngine` interface.
- **Routing**: BRouter segments bundled for Ukraine, walking and driving profiles.
- **Wikipedia**: libkiwix with ZIM files.
- **Local AI**: llama.cpp (pinned commit, JNI, streaming), with an embeddings
  bundle (`multilingual-e5-small` planned) and an FTS5 fallback when the
  embedding model is not installed.
- **SDK**: `minSdk` 28; `targetSdk` follows the current Google Play
  requirement; `arm64-v8a` primary ABI, `x86_64` for emulators only.

## Offline and data model

- No own server, no accounts, no analytics. Packs are fetched directly from
  original sources and stored on device.
- Packs are written to a `.part` file, verified (SHA-256 when the source
  provides it; otherwise size and test opening), then atomically moved into
  place. A failed update leaves the previous version intact.
- Download and version metadata are kept per source (HTTP file, Kiwix
  catalog, Hugging Face, Overpass).
- One AI model and one knowledge base serve all topics; the `domain` field
  separates medicine, survival, safety and general content. Topic routing
  decides which domain to search first.
- A first-run wizard offers Minimal, Recommended and Full pack sets based on
  free storage and the device profile.

## Repository state

The multi-module Gradle skeleton, static checks and CI are in place
(APP-003, APP-004). `:core:ui` provides the pure-black OLED theme and large
touch targets, and `:app` provides the five-tab bottom navigation and About
screen (see [ui-shell.md](ui-shell.md)). `:core:model` defines the shared
domain contracts described in [domain-model.md](domain-model.md),
`:core:database` provides Room + BundledSQLiteDriver with FTS5 search and
migrations (see [database.md](database.md)), `:core:device` detects device
capabilities for pack and model selection (see
[device-profile.md](device-profile.md)), `:core:sources` bundles the verified
`sources.json` registry plus the version-check adapters described in
[sources-module.md](sources-module.md), `:core:download` provides the
resumable WorkManager downloader with `.part` staging, atomic replacement and
integrity verification described in [downloads-module.md](downloads-module.md),
and `:core:llm` adds the llama.cpp JNI engine described in
[local-ai.md](local-ai.md). `:feature:map` implements offline Mapsforge
rendering behind `MapEngine` (see [map-module.md](map-module.md)). `:feature:tools`
implements the offline compass tool wired into the Tools tab (see
[tools-compass.md](tools-compass.md)), and battery saver mode shares one
app-wide switch across GPS cadence, animations and local AI (see
[tools-battery-saver.md](tools-battery-saver.md)). `content/guides/` defines the emergency guide
format and the verbatim verification gate; `:feature:guides` generates variant
guide assets (alpha hides unverified guides, release fails on unverified or
edited text). `:app` also provides the minified `alpha` owner build type,
external owner signing and the diagnostic report export described in
[owner-build.md](owner-build.md). This wiki is updated alongside each module
as it lands.

## See also

- [decisions.md](decisions.md) — fixed decisions and ADR process
- [ui-shell.md](ui-shell.md) — OLED theme, bottom navigation and About screen
- [domain-model.md](domain-model.md) — shared `:core:model` contracts
- [database.md](database.md) — Room, FTS5 search and migrations
- [device-profile.md](device-profile.md) — device capability profiler
- [sources-module.md](sources-module.md) — bundled source registry and version-check adapters
- [downloads-module.md](downloads-module.md) — resumable downloader, atomic replace and verification
- [zim-engine.md](zim-engine.md) — offline ZIM engine backed by libkiwix
- [owner-build.md](owner-build.md) — alpha owner builds, signing and report export
- [data-sources.md](data-sources.md) — planned sources and update signals
- [local-ai.md](local-ai.md) — llama.cpp engine details
- [workflow.md](workflow.md) — how changes are built, reviewed and merged
