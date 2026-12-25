# Stozhar Status Board

Single place for task statuses and owner checkpoints. Update this file in the
same PR whenever a task or checkpoint changes stage. Keep it in English.

## Status legend

`TODO` · `IN_PROGRESS` · `REVIEW` · `MERGED` · `TESTING` · `DONE` ·
`CHANGES_REQUESTED` · `BLOCKED` · `WAITING_OWNER`

- `REVIEW` — PR open, waiting for reviewer.
- `MERGED` — squash-merged into `main`, awaiting deploy/smoke test.
- `TESTING` — tester or owner is verifying the build.
- `WAITING_OWNER` — owner decision or phone test required (checkpoints).

## Task statuses

Last updated: 2026-12-25 (APP-505 radio directory in review).

### E0. Infrastructure

| Task | Title | Depends on | Status | Notes |
|---|---|---|---|---|
| APP-001 | Repository bootstrap | — | DONE | Public repo, branch protection, PR #1 merged (`0e8d44a`) |
| APP-002 | Development environment | APP-001 | IN_PROGRESS | Branch `feat/APP-002-setup-script` (`scripts/setup.sh`) |
| APP-003 | Project skeleton | APP-002 | TODO | Modules, version catalog, Hilt, empty Compose screen |
| APP-004 | Checks and CI | APP-003 | TODO | ktlint, detekt, Android Lint, unit tests, `scripts/check.sh`, GitHub Actions |
| APP-005 | Local deploy | APP-003 | TODO | `scripts/deploy-local.sh <serial>` |
| APP-006 | Agent rules, Graphify and LLM Wiki | APP-001 | REVIEW | Branch `feat/APP-006-agents-graphify-wiki`; `AGENTS.md`, `docs/wiki/`, ADRs and `graphify-out/` complete, PR open |
| APP-007 | Owner build | APP-004 | REVIEW | Branch `feat/APP-007-owner-build`; `alpha` build type, external signing, `scripts/owner-build.sh`, export report, PR open |

### E1. Foundation

| Task | Title | Depends on | Status | Notes |
|---|---|---|---|---|
| APP-101 | Theme and navigation | APP-003 | REVIEW | Branch `feat/APP-101-theme-navigation`; OLED theme, five-tab navigation, About screen, PR open |
| APP-102 | Shared contracts | APP-003 | DONE | `:core:model` contracts and unit tests; PR #10 merged (`a39e826`), verified by reviewer |
| APP-103 | Database | APP-102 | REVIEW | Branch `feat/APP-103-database-fts5`; Room + BundledSQLiteDriver, FTS5 search, migrations and instrumented tests, PR open |
| APP-104 | Device profile | APP-102 | REVIEW | `:core:device` profiler for RAM, ABI, CPU features, storage, Android version; PR open |

### E2. Packs and updates

| Task | Title | Depends on | Status | Notes |
|---|---|---|---|---|
| APP-201 | Source research | APP-001 | REVIEW | Report `docs/SOURCES.md`; live verification done, PR open |
| APP-202 | Source registry | APP-102, APP-201 | REVIEW | Branch `feat/APP-202-sources-registry`; `sources.json` registry and HTTP file, Kiwix, Hugging Face, Overpass adapters, PR open |
| APP-203 | Downloader | APP-103, APP-202 | DONE | Resumable WorkManager downloader, `.part`, atomic replace, schema v3; PR #21 merged (`e9404f9`) |
| APP-204 | Update check | APP-203 | REVIEW | Branch `feat/APP-204-update-checker`; periodic and manual update checks via `:core:sources`, date/size formatting, `update_status_available` label/notification, no auto-download, PR #23 open |
| APP-205 | Packs screen | APP-101, APP-203, APP-204 | REVIEW | Branch `feat/APP-205-packs-screen`; `:feature:packs` UI with download, pause, resume, update, delete, used storage, Wi-Fi-only toggle and loading/empty/error/offline states, PR open |
| APP-206 | First-run wizard | APP-104, APP-205 | REVIEW | Branch `feat/APP-206-onboarding-wizard`; preset bundles (Minimal, Recommended, Full) with source-derived sizes and storage-limit blocking in `:feature:packs`, PR open |

### E3. Map

| Task | Title | Depends on | Status | Notes |
|---|---|---|---|---|
| APP-301 | Map rendering | APP-101, APP-203 | REVIEW | Branch `feat/APP-301-map-rendering`; `:feature:map` Mapsforge `0.25.0` behind `MapEngine`, OLED dark theme, zoom/pan, OSM attribution, wired into Map tab |
| APP-302 | Geolocation | APP-301 | REVIEW | Branch `feat/APP-302-geolocation`; platform `LocationManager` GPS without Play Services, accuracy indicator & circle, manual position pin for GPS jamming, clean permission-denied handling |
| APP-303 | POI | APP-103, APP-301 | REVIEW | Branch `feat/APP-303-poi-layer`; offline POI layer from the `ukraine.poi` pack, 6 category filters (hospitals, pharmacies, drinking water, fuel, police, DSNS), clustering, detail card and nearest-POI search verified on Kyiv test coordinates |
| APP-304 | Shelter research | APP-201 | REVIEW | Report `docs/SHELTERS.md`; live source verification done, CP-3 options ready, PR open |
| APP-305 | Shelter layer | APP-303, APP-304, CP-3 | REVIEW | Approved CP-3 Variant A allowlist, deduplication, Room v7, source/date + warning |
| APP-306 | Place search | APP-103, APP-301 | REVIEW | Branch `feat/APP-306-place-search`; offline GeoNames UA settlements (Room v8 + `settlements_fts`), POI name-only search (no address search in MVP), WGS84/MGRS coordinate parsing, Ukrainian apostrophe normalization |
| APP-307 | Routes | APP-302 | REVIEW | Branch `feat/APP-307-brouter-routing`; embedded BRouter v1.7.11 (MIT, offline-only), foot/car profiles, 15 Ukraine `.rd5` tiles, missing-segment errors, route overlay & panel |
| APP-308 | Markers | APP-103, APP-301 | REVIEW | Branch `feat/APP-308-gpx-bookmarks`; Room v10 `bookmarks`, pure Kotlin GPX 1.1 round-trip codec, offline repository, map overlay, Ukrainian CRUD & SAF import/export UI |

### E4. Knowledge

| Task | Title | Depends on | Status | Notes |
|---|---|---|---|---|
| APP-401 | ZIM engine | APP-203 | REVIEW | Branch `feat/APP-401-zim-engine`; `:core:zim` integrating `org.kiwix:libkiwix:2.7.0`, article reading, full-text search and suggestions, PR open |
| APP-402 | Library screen | APP-101, APP-401 | REVIEW | Branch `fix/APP-402-reader-and-suggestion-html`; `:feature:library` ZIM list, search, OLED offline reader, bookmarks, font size control, explicit external-link confirmation; reader served from the synthetic archive origin and search snippets stripped of HTML; PR #36 open |
| APP-403 | Guides format | APP-004, APP-102 | REVIEW | Branch `feat/APP-403-guides-format`; `content/guides/` format, verbatim verifier and alpha/release asset gate, PR open |
| APP-404 | Guide content | APP-403 | REVIEW | Branch `feat/APP-404-guides-content`; 7 verbatim MoH/DSNS guides, dual verification recorded in `docs/guides-content.md`, PR open |
| APP-405 | Guides screen | APP-101, APP-103, APP-403 | REVIEW | Branch `feat/APP-405-guides-screen`; Room schema v4 `guides` + `guides_fts`, `:feature:guides` UI wired into `:app` (topics, FTS5 search, step-by-step cards, emergency numbers, source/date display, <= 2 taps to critical guide), PR open |

### E5. Tools

| Task | Title | Depends on | Status | Notes |
|---|---|---|---|---|
| APP-501 | Compass | APP-101 | REVIEW | Branch `feat/APP-501-compass`; `:feature:tools` offline compass with azimuth, accuracy, calibration prompt and missing-magnetometer explanation, PR open |
| APP-502 | Flashlight and SOS | APP-101 | REVIEW | Branch `feat/APP-502-flashlight-sos`; `:feature:tools` steady torch, ITU SOS Morse signal, `ToolsScreen` tab host, unit tests for timing and off-on-stop, PR open |
| APP-503 | Coordinates | APP-101, APP-102 | REVIEW | Branch `feat/APP-503-coordinates`; `:core:model` `MgrsConverter` + `:feature:tools` offline converter UI with one-tap copy, PR open; QA fix `fix/APP-503-coordinates-copy-banner-state` pins the copy confirmation in the viewport and keeps entered state across Activity recreation |
| APP-504 | Battery saving | APP-101, APP-302 | REVIEW | Branch `feat/APP-504-battery-saver`; app-wide switch in `:feature:tools` (Економія tab) backed by `PowerSaveSettings` in `:core:ui`: GPS cadence 10 s / 20 m with live re-registration, navigation transitions off, local AI gate + Assistant notice, immediate effect |
| APP-505 | Radio directory | APP-101, APP-103, APP-201 | REVIEW | Branch `feat/APP-505-radio-directory`; offline Ukrainian Radio frequencies by oblast (`content/radio` + validated APK asset + Room schema v5), Tools → Радіо tab displays frequencies with source and dates offline |

### E6. Local AI

| Task | Title | Depends on | Status | Notes |
|---|---|---|---|---|
| APP-601 | llama.cpp integration | APP-003 | REVIEW | Pinned commit `b13666`, JNI bridge, streaming, cancellation, unload, 16 KB pages; branch `feat/APP-601-llamacpp-jni` |
| APP-602 | Model benchmark | APP-007, APP-601 | MERGED | PR #22 merged (`125f16a`); 50 Ukrainian prompts, `:benchmark-llm` APK, JSON/MD exporter, `docs/MODELS.md` (CP-1 report pending) |
| APP-603 | Model recommendation | APP-104, APP-202, APP-601 | TODO | RAM thresholds, post-download test |
| APP-604 | RAG index | APP-103, APP-403, APP-601 | MERGED | PR #45 merged (`3a32bca`); Room schema v6 `rag_chunks` + `rag_chunks_fts`, `:core:rag` heading chunker, real precomputed `multilingual-e5-small` vectors (84 chunks, 128 KB `SRAG` v1), RRF hybrid fusion + FTS5 fallback; QA passed |
| APP-605 | Topic routing | APP-401, APP-604 | MERGED | PR #46 merged (`fa6496b`); `:core:rag` rules + centroid-similarity `TopicRouter` across `medicine`/`survival`/`safety`/`general`, low-confidence all-domain fallback, `:core:zim` Wikipedia ZIM search for `general`, 48-query Ukrainian eval set (`47/48`, `97.92%`); QA passed |
| APP-606 | Safe answers | APP-404, APP-405, APP-605 | REVIEW | Branch `feat/APP-606-safe-responses`; `:core:rag` `SafeAiGuardrail`, `CriticalTopicPolicy`, `GroundingVerifier`, `RoomVerifiedGuideLookup`, `source_verified`-only card redirect, strict citations/honest refusal, 30 adversarial prompts passing with zero LLM calls |
| APP-607 | Assistant chat | APP-101, APP-603, APP-606 | TODO | Streaming, stop, sources, topic picker |

### E7. Release

| Task | Title | Depends on | Status | Notes |
|---|---|---|---|---|
| APP-701 | Offline regression | E2, E3, E4, E5, E6 | TODO | Maestro scenarios in airplane mode |
| APP-702 | Phone test | APP-701, APP-703 | TODO | Release candidate checklist for CP-6 |
| APP-703 | Licenses and privacy | APP-201, APP-602 | TODO | Attributions screen, privacy policy |
| APP-704 | Public beta (MVP) | APP-404, APP-702 | TODO | Signed APK, AAB, git tag |

### E8. Post-MVP

| Task | Title | Depends on | Status | Notes |
|---|---|---|---|---|
| APP-801 | Satellite imagery | APP-201, APP-301 | TODO | Sentinel-2 research and ADR |
| APP-802 | Address search | APP-306 | TODO | Address source research and ADR |

## Owner checkpoints

| Checkpoint | When | Owner checks | Blocks | Status |
|---|---|---|---|---|
| CP-0 First build | APP-005, APP-007, APP-101 | APK installs, opens, UI is usable | nothing | PENDING |
| CP-1 AI test | Benchmark from APP-602 | Speed, heat, answer quality | APP-602 completion | PENDING |
| CP-2 Alpha-1 | APP-205, APP-206, APP-302, APP-303 | Downloads, map, GPS, POI | nothing | PENDING |
| CP-3 Shelters | APP-304 | Source decision (no APK) | APP-305 | DONE |
| CP-4 Alpha-2 | E3, E4, E5 | Routes, Wikipedia, guides, tools | nothing | PENDING |
| CP-5 Alpha-3 | APP-603, APP-607 | Offline AI assistant | nothing | PENDING |
| CP-6 Release candidate | APP-701, APP-703 | Full checklist from APP-702 | APP-704 | PENDING |

Checkpoint states: `PENDING`, `WAITING_OWNER`, `DONE` (owner replied `OK`).
The orchestrator sets `WAITING_OWNER` when the checkpoint artifact is sent and
updates it after the owner's reply.

## Notes

- APP-004 will add `scripts/check.sh`; until then PR checklist marks it as not
  yet available.
- `docs/wiki/` and `graphify-out/` are updated together with repository
  changes; see `docs/wiki/graphify.md`.
