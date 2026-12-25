# Stozhar LLM Wiki — Index

Curated project knowledge for agents and contributors. This wiki is the
human-and-agent-readable companion to the machine-generated knowledge graph in
`graphify-out/`. Everything here is in English.

**How to use this wiki**

1. Start with the article that matches your task area (table below).
2. Query the knowledge graph for code-level or cross-cutting questions:
   `graphify query "<topic>" --graph graphify-out/graph.json`.
3. Follow the graph-generated community wiki at
   [`graphify-out/wiki/index.md`](../../graphify-out/wiki/index.md) for
   relationship-level detail.
4. Update the relevant article in the same PR that changes behavior or design.

## Articles

| Article | What it covers | Read it when |
|---|---|---|
| [architecture.md](architecture.md) | Module layout, dependencies, stack, storage and AI direction | Planning a change, adding a module or dependency |
| [ui-shell.md](ui-shell.md) | Pure-black OLED theme, five-tab bottom navigation, accessibility and About screen | Working on screens, theme tokens, navigation or APP-101 consumers |
| [map-module.md](map-module.md) | `:feature:map`: `MapEngine` interface, offline Mapsforge engine, dark OLED theme, zoom/pan and OSM attribution | Working on map rendering, geolocation, POI, shelters, search, routes or markers |
| [domain-model.md](domain-model.md) | Shared `:core:model` contracts: packs, versions, sources, POI, device and guide domain | Working on models, storage, downloads, maps, guides or AI routing |
| [database.md](database.md) | Room, BundledSQLiteDriver, FTS5 tables, search queries and migrations | Working on `:core:database` or any stored data |
| [downloads-module.md](downloads-module.md) | `:core:download`: resumable WorkManager downloader, `.part` files, atomic replace, verification, Wi-Fi-only toggle and notifications | Working on downloads, pause/resume, integrity checks or the packs screen |
| [packs-screen.md](packs-screen.md) | `:feature:packs`: packs management UI, used storage, download/pause/update/delete actions and offline/empty/error states | Working on the packs screen or `:app` packs navigation |
| [zim-engine.md](zim-engine.md) | `:core:zim`: offline ZIM archive reader, full-text index search and suggestions backed by `org.kiwix:libkiwix:2.7.0` | Working on Wikipedia/ZIM reading, search, `:feature:library` or `:core:rag` |
| [library-screen.md](library-screen.md) | `:feature:library`: offline ZIM list, search, OLED reader, bookmarks, font size control and external-link confirmation | Working on the Library tab or ZIM reader UX |
| [device-profile.md](device-profile.md) | `:core:device` capability profiler: RAM, ABI, CPU features, storage and Android version detection | Working on device profiling, pack selection or model recommendations |
| [workflow.md](workflow.md) | Roles, branch/PR lifecycle, checks, definition of done, forbidden actions | Starting or handing off any task |
| [owner-build.md](owner-build.md) | Alpha build type, external owner signing, `scripts/owner-build.sh` artifacts, in-app report export | Building an owner checkpoint APK or changing diagnostics |
| [decisions.md](decisions.md) | Immutable project decisions and the ADR process | Proposing a change to the stack, storage, licensing or product shape |
| [data-sources.md](data-sources.md) | Verified external data sources, update signals and licensing checks (full report in `docs/SOURCES.md`) | Working on downloads, maps, Wikipedia, models or packs |
| [sources-module.md](sources-module.md) | `:core:sources`: bundled `sources.json`, entry model and HTTP file, Kiwix, Hugging Face and Overpass adapters | Working on version checks, source registry entries or update detection |
| [shelters.md](shelters.md) | Shelter data source verification, CP-3 options and hard exclusions (full report in `docs/SHELTERS.md`) | Working on APP-303, APP-304, APP-305, CP-3 or shelter/POI layers |
| [guides-policy.md](guides-policy.md) | Verified emergency guide rules, metadata, Markdown format, stored originals, CI/release gate, published guide inventory (full report in `docs/guides-content.md`) | Touching guide content, guide format, AI answers about critical topics |
| [graphify.md](graphify.md) | Graph artifacts, queries, update and export commands | Before coding and after changing code/docs |
| [local-ai.md](local-ai.md) | `:core:llm` llama.cpp pin, JNI bridge, engine API, 16 KB pages and tests | Working on local inference, assistant or model tasks |
| [rag-index.md](rag-index.md) | `:core:rag` hybrid RAG index (heading chunks, Room v6 `rag_chunks` + FTS5, `multilingual-e5-small` `SRAG` v1 bundle, RRF fusion, FTS5 fallback and recall benchmark) | Working on RAG search, topic routing or offline assistant retrieval |
| [tools-compass.md](tools-compass.md) | `:feature:tools` offline compass, sensor accuracy, calibration prompt and missing-magnetometer fallback | Working on the Tools tab, compass or sensor-backed tools |
| [tools-flashlight.md](tools-flashlight.md) | `:feature:tools` offline flashlight, ITU SOS Morse timing, lifecycle-safe torch control and `ToolsScreen` tab host | Working on the Tools tab, flashlight, SOS signaling or CameraManager torch |
| [tools-coordinates.md](tools-coordinates.md) | `:core:model` & `:feature:tools` offline WGS84 <-> MGRS converter with one-tap copy | Working on coordinate conversion, MGRS formatting/parsing or the Tools tab |
| [tools-battery-saver.md](tools-battery-saver.md) | App-wide battery saver switch: rarer GPS cadence, no navigation animations, local AI disabled, immediate effect | Working on battery saving, GPS cadence, animations or the local AI gate |
| [tools-radio-directory.md](tools-radio-directory.md) | Offline Ukrainian Radio frequencies by oblast: bundled validated dataset, Room sync, source and dates shown offline | Working on the radio directory, `content/radio`, or Tools tab additions |

## Graph entry points

| Path | Purpose |
|---|---|
| `graphify-out/graph.json` | Queryable knowledge graph (nodes, edges, communities) |
| `graphify-out/GRAPH_REPORT.md` | Human-readable architecture report |
| `graphify-out/graph.html` | Interactive graph visualization |
| `graphify-out/wiki/index.md` | Graph-generated community and god-node wiki |
| `graphify-out/.graphify_analysis.json` | Community structure, cohesion, god nodes |
| `graphify-out/.graphify_labels.json` | Community display names |
| `graphify-out/manifest.json` | File hashes for incremental updates |

## Source of truth

- Task acceptance criteria and architecture decisions live in the project
  plan (`PLAN.md`) and are summarized here for day-to-day work.
- Task and checkpoint state lives in [`../STATUS.md`](../STATUS.md).
- Agent operating rules live in [`../../AGENTS.md`](../../AGENTS.md).
- Architecture decisions that change a fixed rule are recorded in
  [`../adr/`](../adr/).
