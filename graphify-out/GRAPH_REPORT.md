# Graph Report - .  (2026-12-23)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 626 nodes · 802 edges · 91 communities (47 shown, 44 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 39 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d28e7106`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- [[_COMMUNITY_ADR Index|ADR Index]]
- [[_COMMUNITY_Status Board and Task Tracking|Status Board and Task Tracking]]
- [[_COMMUNITY_README and Project Overview|README and Project Overview]]
- [[_COMMUNITY_Architecture coredatabase|Architecture: :core:database]]
- [[_COMMUNITY_Architecture coredownload|Architecture: :core:download]]
- [[_COMMUNITY_Emergency Guide Content Rules|Emergency Guide Content Rules]]
- [[_COMMUNITY_Architecture featuremap|Architecture: :feature:map]]
- [[_COMMUNITY_Architecture coremodel|Architecture: :core:model]]
- [[_COMMUNITY_Architecture featurelibrary|Architecture: :feature:library]]
- [[_COMMUNITY_Architecture featuretools|Architecture: :feature:tools]]
- [[_COMMUNITY_Bug Report Issue Template|Bug Report Issue Template]]
- [[_COMMUNITY_setup.sh Toolchain Script|setup.sh Toolchain Script]]
- [[_COMMUNITY_index|index.md]]
- [[_COMMUNITY_deploy-local.sh Smoke Script|deploy-local.sh Smoke Script]]
- [[_COMMUNITY_Agent Manual Roles and Process|Agent Manual: Roles and Process]]
- [[_COMMUNITY_APP-201 Data Sources Verification|APP-201 Data Sources Verification]]
- [[_COMMUNITY_SkeletonScreen.kt|SkeletonScreen.kt]]
- [[_COMMUNITY_Development Workflow|Development Workflow]]
- [[_COMMUNITY_Architecture Overview|Architecture Overview]]
- [[_COMMUNITY_PoiFts5SearchTest|PoiFts5SearchTest]]
- [[_COMMUNITY_StozharDatabase|StozharDatabase]]
- [[_COMMUNITY_RollingLogFile|RollingLogFile]]
- [[_COMMUNITY_ReportExporter|ReportExporter]]
- [[_COMMUNITY_Pull Request Template|Pull Request Template]]
- [[_COMMUNITY_SensitiveDataFilterTest|SensitiveDataFilterTest]]
- [[_COMMUNITY_StozharApplication|StozharApplication]]
- [[_COMMUNITY_check.sh Quality Gate|check.sh Quality Gate]]
- [[_COMMUNITY_env.sh Toolchain Environment|env.sh Toolchain Environment]]
- [[_COMMUNITY_Agent Manual Node|Agent Manual Node]]
- [[_COMMUNITY_Definition of Done|Definition of Done]]
- [[_COMMUNITY_English-Only Documentation Policy|English-Only Documentation Policy]]
- [[_COMMUNITY_Task Pickup Checklist|Task Pickup Checklist]]
- [[_COMMUNITY_signingValue|signingValue]]
- [[_COMMUNITY_ADR Template Node|ADR Template Node]]
- [[_COMMUNITY_Architecture Documentation Node|Architecture Documentation Node]]
- [[_COMMUNITY_Architecture corellm|Architecture: :core:llm]]
- [[_COMMUNITY_Architecture corerag|Architecture: :core:rag]]
- [[_COMMUNITY_Architecture featureassistant|Architecture: :feature:assistant]]
- [[_COMMUNITY_Architecture featureguides|Architecture: :feature:guides]]
- [[_COMMUNITY_Architecture featurepacks|Architecture: :feature:packs]]
- [[_COMMUNITY_MapEngine Interface|MapEngine Interface]]
- [[_COMMUNITY_Atomic Pack Download|Atomic Pack Download]]
- [[_COMMUNITY_Data Sources Documentation Node|Data Sources Documentation Node]]
- [[_COMMUNITY_Pack Sets Definition|Pack Sets Definition]]
- [[_COMMUNITY_GPLv3 License Requirement|GPLv3 License Requirement]]
- [[_COMMUNITY_Graphify Documentation Node|Graphify Documentation Node]]
- [[_COMMUNITY_source_verified Guide Status|source_verified Guide Status]]
- [[_COMMUNITY_LLM Wiki Index Node|LLM Wiki Index Node]]
- [[_COMMUNITY_Workflow check.sh Reference|Workflow: check.sh Reference]]
- [[_COMMUNITY_Workflow deploy-local.sh Reference|Workflow: deploy-local.sh Reference]]
- [[_COMMUNITY_Pull Request Template Node|Pull Request Template Node]]
- [[_COMMUNITY_Offline-First Architecture|Offline-First Architecture]]
- [[_COMMUNITY_PackVersion|PackVersion]]
- [[_COMMUNITY_GeoPoint|GeoPoint]]
- [[_COMMUNITY_DeviceCapabilityProfilerTest|DeviceCapabilityProfilerTest]]
- [[_COMMUNITY_DataSourceTest|DataSourceTest]]
- [[_COMMUNITY_GuideDomainTest|GuideDomainTest]]
- [[_COMMUNITY_GuideDomain.kt|GuideDomain.kt]]
- [[_COMMUNITY_Stozhar Shelter Data Sources — Verification Report (APP-304)|Stozhar Shelter Data Sources — Verification Report (APP-304)]]
- [[_COMMUNITY_Shared Domain Contracts|Shared Domain Contracts]]
- [[_COMMUNITY_ReportFormatterTest|ReportFormatterTest]]
- [[_COMMUNITY_AndroidDeviceProbe|AndroidDeviceProbe]]
- [[_COMMUNITY_owner-build.sh|owner-build.sh]]
- [[_COMMUNITY_Device Capability Profiler|Device Capability Profiler]]
- [[_COMMUNITY_SensitiveDataFilter|SensitiveDataFilter]]
- [[_COMMUNITY_CpuInfoParser|CpuInfoParser]]
- [[_COMMUNITY_CpuInfoParserTest|CpuInfoParserTest]]
- [[_COMMUNITY_FtsQueryTest|FtsQueryTest]]
- [[_COMMUNITY_Database (`coredatabase`)|Database (`:core:database`)]]
- [[_COMMUNITY_StozharDatabaseMigrationTest|StozharDatabaseMigrationTest]]
- [[_COMMUNITY_Owner Builds and Report Export|Owner Builds and Report Export]]
- [[_COMMUNITY_.query|.query]]
- [[_COMMUNITY_NNNN. Short decision title|NNNN. Short decision title]]
- [[_COMMUNITY_DatabaseMigrations|DatabaseMigrations]]
- [[_COMMUNITY_FtsQuery|FtsQuery]]

## God Nodes (most connected - your core abstractions)
1. `PoiFts5SearchTest` - 19 edges
2. `main()` - 15 edges
3. `PackVersion` - 14 edges
4. `Stozhar Shelter Data Sources — Verification Report (APP-304)` - 14 edges
5. `Stozhar Data Sources — Verification Report (APP-201)` - 13 edges
6. `PoiDao` - 12 edges
7. `info()` - 12 edges
8. `die()` - 12 edges
9. `RollingLogFile` - 11 edges
10. `PoiEntity` - 11 edges

## Surprising Connections (you probably didn't know these)
- `exportReport()` --calls--> `ReportExporter`  [INFERRED]
  app/src/main/kotlin/ua/stozhar/app/SkeletonScreen.kt → app/src/main/kotlin/ua/stozhar/app/report/ReportExporter.kt
- `PoiFts5SearchTest` --references--> `StozharDatabase`  [EXTRACTED]
  core/database/src/androidTest/kotlin/ua/stozhar/core/database/PoiFts5SearchTest.kt → core/database/src/main/kotlin/ua/stozhar/core/database/StozharDatabase.kt
- `toModel()` --calls--> `GeoPoint`  [INFERRED]
  core/database/src/main/kotlin/ua/stozhar/core/database/entity/PoiEntity.kt → core/model/src/main/kotlin/ua/stozhar/core/model/GeoPoint.kt
- `AndroidDeviceProbe` --implements--> `DeviceProbe`  [EXTRACTED]
  core/device/src/main/kotlin/ua/stozhar/core/device/AndroidDeviceProbe.kt → core/device/src/main/kotlin/ua/stozhar/core/device/DeviceProbe.kt
- `AppLog` --references--> `RollingLogFile`  [EXTRACTED]
  app/src/main/kotlin/ua/stozhar/app/report/AppLog.kt → app/src/main/kotlin/ua/stozhar/app/report/RollingLogFile.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Stozhar Feature Modules** — docs_wiki_architecture_feature_map, docs_wiki_architecture_feature_library, docs_wiki_architecture_feature_guides, docs_wiki_architecture_feature_tools, docs_wiki_architecture_feature_assistant, docs_wiki_architecture_feature_packs [EXTRACTED 0.95]
- **Stozhar Core Modules** — docs_wiki_architecture_core_model, docs_wiki_architecture_core_database, docs_wiki_architecture_core_download, docs_wiki_architecture_core_llm, docs_wiki_architecture_core_rag [EXTRACTED 0.95]
- **Agent Operating Rules** — agents_agent_manual, docs_wiki_workflow_workflow_doc, docs_wiki_guides_policy_guides_policy_doc, docs_wiki_graphify_graphify_doc [INFERRED 0.75]
- **ADR Governance Process** — docs_adr_readme_adr_index, docs_adr_template_adr_template, docs_wiki_decisions_decisions_doc [EXTRACTED 0.95]

## Communities (91 total, 44 thin omitted)

### Community 1 - "Status Board and Task Tracking"
Cohesion: 0.14
Nodes (14): E0. Infrastructure, E1. Foundation, E2. Packs and updates, E3. Map, E4. Knowledge, E5. Tools, E6. Local AI, E7. Release (+6 more)

### Community 2 - "README and Project Overview"
Cohesion: 0.15
Nodes (12): Building, Building the app, Checks and CI, Contributing, Development environment, License, Local deploy and smoke test, Planned features (+4 more)

### Community 11 - "setup.sh Toolchain Script"
Cohesion: 0.23
Nodes (21): android_sdk_install(), assert_contains(), create_avd(), die(), download_verified(), info(), install_android_sdk_packages(), install_cmdline_tools() (+13 more)

### Community 12 - "index.md"
Cohesion: 0.05
Nodes (39): Architecture Decision Records, Index, Naming and format, Process, Corrections and caveats found by APP-201, Data Sources, Device and packs, Rules (+31 more)

### Community 13 - "deploy-local.sh Smoke Script"
Cohesion: 0.20
Nodes (14): activity_is_focused(), app_has_drawn(), fail(), install_maestro(), launch_metadata_ok(), on_exit(), record_step(), resolve_maestro() (+6 more)

### Community 14 - "Agent Manual: Roles and Process"
Cohesion: 0.12
Nodes (17): 10. Repository layout, 1. Immutable decisions, 2. Language policy, 3. Roles, 4. Development process, 5. Definition of Done, 6. Guide content rules, 7. Owner checkpoints (+9 more)

### Community 15 - "APP-201 Data Sources Verification"
Cohesion: 0.14
Nodes (13): 1. Map — Mapsforge `ukraine.map`, 2. POI — Mapsforge `ukraine.poi`, 3. Additional POI — Overpass API (per oblast), 4. Settlements — GeoNames `UA.zip`, 5. Routes — BRouter segments, 6. Wikipedia — Kiwix catalogue and ZIM files, 7. AI models — Hugging Face, 8. Guides — `content/guides/` in the APK (+5 more)

### Community 16 - "SkeletonScreen.kt"
Cohesion: 0.19
Nodes (15): MainActivity, exportReport(), ExportReportSection(), ExportState, ExportStatusMessage(), Failed, Idle, InProgress (+7 more)

### Community 17 - "Development Workflow"
Cohesion: 0.20
Nodes (10): Branch and commit rules, Definition of Done, Dependencies and releases, Development Workflow, Forbidden, Parallel work constraints, Pull request flow, Roles (+2 more)

### Community 18 - "Architecture Overview"
Cohesion: 0.29
Nodes (7): Architecture, Dependency rules, Module layout, Offline and data model, Repository state, See also, Technology stack

### Community 19 - "PoiFts5SearchTest"
Cohesion: 0.11
Nodes (12): Context, List, String, SupportSQLiteQuery, PoiFts5SearchTest, Int, List, String (+4 more)

### Community 20 - "StozharDatabase"
Cohesion: 0.18
Nodes (12): List, String, PoiFts5Callback, PoiFts5Schema, builder(), create(), Context, String (+4 more)

### Community 21 - "RollingLogFile"
Cohesion: 0.10
Nodes (11): AppLog, Context, Int, List, String, Int, List, String (+3 more)

### Community 22 - "ReportExporter"
Cohesion: 0.15
Nodes (10): AppVersion, ExportedReport, String, ReportExporter, String, ReportFormatter, ReportSnapshot, OutputStream (+2 more)

### Community 23 - "Pull Request Template"
Cohesion: 0.33
Nodes (5): Checklist, How to verify, Related task, Screenshots / screen recording, What changed

### Community 68 - "PackVersion"
Cohesion: 0.12
Nodes (10): DataPack, Boolean, PackType, PackState, Boolean, PackVersion, DataPackTest, Long (+2 more)

### Community 69 - "GeoPoint"
Cohesion: 0.09
Nodes (15): toEntity(), toModel(), String, StozharTypeConverters, PoiEntityTest, GeoPoint, isValidLatitude(), isValidLongitude() (+7 more)

### Community 70 - "DeviceCapabilityProfilerTest"
Cohesion: 0.09
Nodes (13): DeviceCapabilityProfiler, List, Set, String, DeviceProbe, DeviceReadings, DeviceCapabilityProfilerTest, Long (+5 more)

### Community 71 - "DataSourceTest"
Cohesion: 0.24
Nodes (4): DataSource, SourceType, UpdateSignal, DataSourceTest

### Community 74 - "Stozhar Shelter Data Sources — Verification Report (APP-304)"
Cohesion: 0.08
Nodes (24): 1. OSM tags, 2. Official DSNS protective-structures registry, 3. National open data portal data.gov.ua, 4.1 Kyiv city, 4.2 Lviv city (municipal territorial community), 4.3 Zakarpattia oblast (Carpathia open data portal), 4.4 Ternopil oblast, 4.5 Other municipal portals checked (2026-12-23) (+16 more)

### Community 75 - "Shared Domain Contracts"
Cohesion: 0.33
Nodes (6): Device and guides, Packs and versions, See also, Shared Domain Contracts, Sources and POI, Tests and boundaries

### Community 77 - "AndroidDeviceProbe"
Cohesion: 0.24
Nodes (6): ActivityManager, AndroidDeviceProbe, Long, Set, String, Pair

### Community 78 - "owner-build.sh"
Cohesion: 0.43
Nodes (5): ensure_parent_dir(), fail(), owner-build.sh script, STOZHAR_SIGNING_PROPERTIES, usage()

### Community 79 - "Device Capability Profiler"
Cohesion: 0.25
Nodes (8): Components, Detected characteristics, Device Capability Profiler, Module dependencies, Normalization rules, See also, Tests, Usage

### Community 81 - "CpuInfoParser"
Cohesion: 0.43
Nodes (4): CpuInfoParser, List, Set, String

### Community 84 - "Database (`:core:database`)"
Cohesion: 0.22
Nodes (9): Consumers, Database (`:core:database`), FTS5 table and triggers, Migrations, Schema, Search, Stack, Tests (+1 more)

### Community 85 - "StozharDatabaseMigrationTest"
Cohesion: 0.33
Nodes (3): String, StozharDatabaseMigrationTest, MigrationTestHelper

### Community 86 - "Owner Builds and Report Export"
Cohesion: 0.29
Nodes (7): Alpha build type, Export report, Owner build script, Owner Builds and Report Export, Persistent external signing, See also, Verification

### Community 87 - ".query"
Cohesion: 0.33
Nodes (4): Int, String, SupportSQLiteQuery, PoiSearch

### Community 88 - "NNNN. Short decision title"
Cohesion: 0.33
Nodes (6): Alternatives considered, Consequences, Context, Decision, Links, NNNN. Short decision title

### Community 89 - "DatabaseMigrations"
Cohesion: 0.50
Nodes (3): Array, DatabaseMigrations, Migration

## Knowledge Gaps
- **184 isolated node(s):** `PackType`, `SourceType`, `UpdateSignal`, `GuideDomain`, `check.sh script` (+179 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **44 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Stozhar Shelter Data Sources — Verification Report (APP-304)` connect `Stozhar Shelter Data Sources — Verification Report (APP-304)` to `index.md`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._
- **Why does `AGENTS.md — Stozhar Agent Manual` connect `Agent Manual: Roles and Process` to `index.md`?**
  _High betweenness centrality (0.014) - this node is a cross-community bridge._
- **Why does `Stozhar Status Board` connect `Status Board and Task Tracking` to `index.md`?**
  _High betweenness centrality (0.011) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `PackVersion` (e.g. with `.`accepts a full version descriptor`()` and `.`accepts optional fields and uppercase checksum`()`) actually correct?**
  _`PackVersion` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `PackType`, `SourceType`, `UpdateSignal` to the rest of the system?**
  _187 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Status Board and Task Tracking` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._
- **Should `index.md` be split into smaller, more focused modules?**
  _Cohesion score 0.05194805194805195 - nodes in this community are weakly interconnected._