# Graph Report - .  (2026-12-23)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 389 nodes · 469 edges · 78 communities (40 shown, 38 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 25 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `a39e8269`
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
- [[_COMMUNITY_Stozhar Data Sources — Verification Report (APP-201)|Stozhar Data Sources — Verification Report (APP-201)]]
- [[_COMMUNITY_App Skeleton and Main Activity|App Skeleton and Main Activity]]
- [[_COMMUNITY_Development Workflow|Development Workflow]]
- [[_COMMUNITY_Architecture Overview|Architecture Overview]]
- [[_COMMUNITY_Graphify Knowledge Graph Docs|Graphify Knowledge Graph Docs]]
- [[_COMMUNITY_Emergency Guide Policy|Emergency Guide Policy]]
- [[_COMMUNITY_ADR Template Sections|ADR Template Sections]]
- [[_COMMUNITY_Data Sources Wiki|Data Sources Wiki]]
- [[_COMMUNITY_Pull Request Template|Pull Request Template]]
- [[_COMMUNITY_DeviceCapabilityProfilerTest|DeviceCapabilityProfilerTest]]
- [[_COMMUNITY_Application Entry Point|Application Entry Point]]
- [[_COMMUNITY_check.sh Quality Gate|check.sh Quality Gate]]
- [[_COMMUNITY_env.sh Toolchain Environment|env.sh Toolchain Environment]]
- [[_COMMUNITY_Agent Manual Node|Agent Manual Node]]
- [[_COMMUNITY_Definition of Done|Definition of Done]]
- [[_COMMUNITY_English-Only Documentation Policy|English-Only Documentation Policy]]
- [[_COMMUNITY_Task Pickup Checklist|Task Pickup Checklist]]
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
- [[_COMMUNITY_DeviceProfile|DeviceProfile]]
- [[_COMMUNITY_DataSourceTest|DataSourceTest]]
- [[_COMMUNITY_GuideDomainTest|GuideDomainTest]]
- [[_COMMUNITY_GuideDomain.kt|GuideDomain.kt]]
- [[_COMMUNITY_AndroidDeviceProbe|AndroidDeviceProbe]]
- [[_COMMUNITY_Device Capability Profiler|Device Capability Profiler]]
- [[_COMMUNITY_CpuInfoParser|CpuInfoParser]]
- [[_COMMUNITY_CpuInfoParserTest|CpuInfoParserTest]]

## God Nodes (most connected - your core abstractions)
1. `main()` - 15 edges
2. `PackVersion` - 14 edges
3. `Stozhar Data Sources — Verification Report (APP-201)` - 13 edges
4. `info()` - 12 edges
5. `die()` - 12 edges
6. `DeviceCapabilityProfilerTest` - 11 edges
7. `DataPackTest` - 11 edges
8. `AGENTS.md — Stozhar Agent Manual` - 11 edges
9. `Task statuses` - 10 edges
10. `Development Workflow` - 10 edges

## Surprising Connections (you probably didn't know these)
- `AndroidDeviceProbe` --implements--> `DeviceProbe`  [EXTRACTED]
  core/device/src/main/kotlin/ua/stozhar/core/device/AndroidDeviceProbe.kt → core/device/src/main/kotlin/ua/stozhar/core/device/DeviceProbe.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Stozhar Feature Modules** — docs_wiki_architecture_feature_map, docs_wiki_architecture_feature_library, docs_wiki_architecture_feature_guides, docs_wiki_architecture_feature_tools, docs_wiki_architecture_feature_assistant, docs_wiki_architecture_feature_packs [EXTRACTED 0.95]
- **Stozhar Core Modules** — docs_wiki_architecture_core_model, docs_wiki_architecture_core_database, docs_wiki_architecture_core_download, docs_wiki_architecture_core_llm, docs_wiki_architecture_core_rag [EXTRACTED 0.95]
- **Agent Operating Rules** — agents_agent_manual, docs_wiki_workflow_workflow_doc, docs_wiki_guides_policy_guides_policy_doc, docs_wiki_graphify_graphify_doc [INFERRED 0.75]
- **ADR Governance Process** — docs_adr_readme_adr_index, docs_adr_template_adr_template, docs_wiki_decisions_decisions_doc [EXTRACTED 0.95]

## Communities (78 total, 38 thin omitted)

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
Cohesion: 0.09
Nodes (19): Architecture Decision Records, Index, Naming and format, Process, ADR process, Fixed Decisions and ADR Process, Product and platform, Safety and content (+11 more)

### Community 13 - "deploy-local.sh Smoke Script"
Cohesion: 0.20
Nodes (14): activity_is_focused(), app_has_drawn(), fail(), install_maestro(), launch_metadata_ok(), on_exit(), record_step(), resolve_maestro() (+6 more)

### Community 14 - "Agent Manual: Roles and Process"
Cohesion: 0.12
Nodes (17): 10. Repository layout, 1. Immutable decisions, 2. Language policy, 3. Roles, 4. Development process, 5. Definition of Done, 6. Guide content rules, 7. Owner checkpoints (+9 more)

### Community 15 - "Stozhar Data Sources — Verification Report (APP-201)"
Cohesion: 0.15
Nodes (13): 1. Map — Mapsforge `ukraine.map`, 2. POI — Mapsforge `ukraine.poi`, 3. Additional POI — Overpass API (per oblast), 4. Settlements — GeoNames `UA.zip`, 5. Routes — BRouter segments, 6. Wikipedia — Kiwix catalogue and ZIM files, 7. AI models — Hugging Face, 8. Guides — `content/guides/` in the APK (+5 more)

### Community 16 - "App Skeleton and Main Activity"
Cohesion: 0.20
Nodes (6): MainActivity, SkeletonScreen(), Bundle, ComponentActivity, StozharTheme(), Modifier

### Community 17 - "Development Workflow"
Cohesion: 0.20
Nodes (10): Branch and commit rules, Definition of Done, Dependencies and releases, Development Workflow, Forbidden, Parallel work constraints, Pull request flow, Roles (+2 more)

### Community 18 - "Architecture Overview"
Cohesion: 0.29
Nodes (7): Architecture, Dependency rules, Module layout, Offline and data model, Repository state, See also, Technology stack

### Community 19 - "Graphify Knowledge Graph Docs"
Cohesion: 0.29
Nodes (7): After changing code or docs, Artifacts, Before coding, Graphify and the Knowledge Graph, How the wiki export works, See also, Troubleshooting

### Community 20 - "Emergency Guide Policy"
Cohesion: 0.29
Nodes (7): AI behavior, Allowed sources, Emergency Guide Policy, Guide metadata and statuses, See also, Topics in scope, Verbatim requirement

### Community 21 - "ADR Template Sections"
Cohesion: 0.33
Nodes (6): Alternatives considered, Consequences, Context, Decision, Links, NNNN. Short decision title

### Community 22 - "Data Sources Wiki"
Cohesion: 0.33
Nodes (6): Corrections and caveats found by APP-201, Data Sources, Device and packs, Rules, See also, Verified sources

### Community 23 - "Pull Request Template"
Cohesion: 0.33
Nodes (5): Checklist, How to verify, Related task, Screenshots / screen recording, What changed

### Community 24 - "DeviceCapabilityProfilerTest"
Cohesion: 0.20
Nodes (5): DeviceProbe, DeviceReadings, DeviceCapabilityProfilerTest, Long, String

### Community 68 - "PackVersion"
Cohesion: 0.12
Nodes (10): DataPack, Boolean, PackType, PackState, Boolean, PackVersion, DataPackTest, Long (+2 more)

### Community 69 - "GeoPoint"
Cohesion: 0.14
Nodes (10): GeoPoint, isValidLatitude(), isValidLongitude(), Boolean, ofOrNull(), Poi, PoiCategory, GeoPointTest (+2 more)

### Community 70 - "DeviceProfile"
Cohesion: 0.15
Nodes (8): DeviceCapabilityProfiler, List, Set, String, Abi, DeviceProfile, DeviceProfileTest, Long

### Community 71 - "DataSourceTest"
Cohesion: 0.24
Nodes (4): DataSource, SourceType, UpdateSignal, DataSourceTest

### Community 74 - "AndroidDeviceProbe"
Cohesion: 0.24
Nodes (6): ActivityManager, AndroidDeviceProbe, Long, Set, String, Pair

### Community 75 - "Device Capability Profiler"
Cohesion: 0.25
Nodes (8): Components, Detected characteristics, Device Capability Profiler, Module dependencies, Normalization rules, See also, Tests, Usage

### Community 76 - "CpuInfoParser"
Cohesion: 0.43
Nodes (4): CpuInfoParser, List, Set, String

## Knowledge Gaps
- **146 isolated node(s):** `PackType`, `SourceType`, `UpdateSignal`, `GuideDomain`, `PoiCategory` (+141 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **38 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AGENTS.md — Stozhar Agent Manual` connect `Agent Manual: Roles and Process` to `index.md`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Why does `Stozhar Status Board` connect `Status Board and Task Tracking` to `index.md`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **Why does `Stozhar Data Sources — Verification Report (APP-201)` connect `Stozhar Data Sources — Verification Report (APP-201)` to `index.md`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `PackVersion` (e.g. with `.`accepts a full version descriptor`()` and `.`accepts optional fields and uppercase checksum`()`) actually correct?**
  _`PackVersion` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `PackType`, `SourceType`, `UpdateSignal` to the rest of the system?**
  _149 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Status Board and Task Tracking` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._
- **Should `index.md` be split into smaller, more focused modules?**
  _Cohesion score 0.0946969696969697 - nodes in this community are weakly interconnected._