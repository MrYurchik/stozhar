# Graph Report - .  (2026-12-23)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 312 nodes · 360 edges · 72 communities (35 shown, 37 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 21 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `89570d12`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- [[_COMMUNITY_ADR Index|ADR Index]]
- [[_COMMUNITY_Task statuses|Task statuses]]
- [[_COMMUNITY_Stozhar|Stozhar]]
- [[_COMMUNITY_coredatabase Module|:core:database Module]]
- [[_COMMUNITY_coredownload Module|:core:download Module]]
- [[_COMMUNITY_Emergency Guide Content Rules|Emergency Guide Content Rules]]
- [[_COMMUNITY_featuremap Module|:feature:map Module]]
- [[_COMMUNITY_Core Data Models|Core Data Models]]
- [[_COMMUNITY_Library Feature Module|Library Feature Module]]
- [[_COMMUNITY_Tools Feature Module|Tools Feature Module]]
- [[_COMMUNITY_Bug Reporting Template|Bug Reporting Template]]
- [[_COMMUNITY_PackVersion|PackVersion]]
- [[_COMMUNITY_index|index.md]]
- [[_COMMUNITY_setup.sh|setup.sh]]
- [[_COMMUNITY_GeoPoint|GeoPoint]]
- [[_COMMUNITY_deploy-local.sh|deploy-local.sh]]
- [[_COMMUNITY_AGENTS.md — Stozhar Agent Manual|AGENTS.md — Stozhar Agent Manual]]
- [[_COMMUNITY_NNNN. Short decision title|NNNN. Short decision title]]
- [[_COMMUNITY_DeviceProfileTest|DeviceProfileTest]]
- [[_COMMUNITY_.onCreate|.onCreate]]
- [[_COMMUNITY_DataSourceTest|DataSourceTest]]
- [[_COMMUNITY_Development Workflow|Development Workflow]]
- [[_COMMUNITY_Architecture|Architecture]]
- [[_COMMUNITY_Graphify and the Knowledge Graph|Graphify and the Knowledge Graph]]
- [[_COMMUNITY_Emergency Guide Policy|Emergency Guide Policy]]
- [[_COMMUNITY_PULL_REQUEST_TEMPLATE|PULL_REQUEST_TEMPLATE.md]]
- [[_COMMUNITY_GuideDomainTest|GuideDomainTest]]
- [[_COMMUNITY_Fixed Decisions and ADR Process|Fixed Decisions and ADR Process]]
- [[_COMMUNITY_StozharApplication|StozharApplication]]
- [[_COMMUNITY_GuideDomain.kt|GuideDomain.kt]]
- [[_COMMUNITY_check.sh|check.sh]]
- [[_COMMUNITY_env.sh|env.sh]]
- [[_COMMUNITY_Stozhar Agent Manual|Stozhar Agent Manual]]
- [[_COMMUNITY_Definition of Done|Definition of Done]]
- [[_COMMUNITY_English-Only Repository Documentation Policy|English-Only Repository Documentation Policy]]
- [[_COMMUNITY_Task Pickup Checklist|Task Pickup Checklist]]
- [[_COMMUNITY_ADR Template|ADR Template]]
- [[_COMMUNITY_Architecture Documentation|Architecture Documentation]]
- [[_COMMUNITY_corellm Module|:core:llm Module]]
- [[_COMMUNITY_corerag Module|:core:rag Module]]
- [[_COMMUNITY_featureassistant Module|:feature:assistant Module]]
- [[_COMMUNITY_featureguides Module|:feature:guides Module]]
- [[_COMMUNITY_featurepacks Module|:feature:packs Module]]
- [[_COMMUNITY_MapEngine Interface|MapEngine Interface]]
- [[_COMMUNITY_Atomic Pack Download (.part + SHA-256)|Atomic Pack Download (.part + SHA-256)]]
- [[_COMMUNITY_Data Sources Documentation|Data Sources Documentation]]
- [[_COMMUNITY_Pack Sets (Minimal, Recommended, Full)|Pack Sets (Minimal, Recommended, Full)]]
- [[_COMMUNITY_GPLv3 License Requirement|GPLv3 License Requirement]]
- [[_COMMUNITY_Graphify Knowledge Graph Documentation|Graphify Knowledge Graph Documentation]]
- [[_COMMUNITY_source_verified Guide Status|source_verified Guide Status]]
- [[_COMMUNITY_Stozhar LLM Wiki Index|Stozhar LLM Wiki Index]]
- [[_COMMUNITY_scriptscheck.sh|scripts/check.sh]]
- [[_COMMUNITY_scriptsdeploy-local.sh|scripts/deploy-local.sh]]
- [[_COMMUNITY_Pull Request Template|Pull Request Template]]
- [[_COMMUNITY_Offline-First Architecture|Offline-First Architecture]]

## God Nodes (most connected - your core abstractions)
1. `main()` - 15 edges
2. `PackVersion` - 14 edges
3. `info()` - 12 edges
4. `die()` - 12 edges
5. `DataPackTest` - 11 edges
6. `AGENTS.md — Stozhar Agent Manual` - 11 edges
7. `Task statuses` - 10 edges
8. `Development Workflow` - 10 edges
9. `deploy-local.sh script` - 9 edges
10. `GeoPoint` - 8 edges

## Surprising Connections (you probably didn't know these)
- None detected - all connections are within the same source files.

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Stozhar Feature Modules** — docs_wiki_architecture_feature_map, docs_wiki_architecture_feature_library, docs_wiki_architecture_feature_guides, docs_wiki_architecture_feature_tools, docs_wiki_architecture_feature_assistant, docs_wiki_architecture_feature_packs [EXTRACTED 0.95]
- **Stozhar Core Modules** — docs_wiki_architecture_core_model, docs_wiki_architecture_core_database, docs_wiki_architecture_core_download, docs_wiki_architecture_core_llm, docs_wiki_architecture_core_rag [EXTRACTED 0.95]
- **Agent Operating Rules** — agents_agent_manual, docs_wiki_workflow_workflow_doc, docs_wiki_guides_policy_guides_policy_doc, docs_wiki_graphify_graphify_doc [INFERRED 0.75]
- **ADR Governance Process** — docs_adr_readme_adr_index, docs_adr_template_adr_template, docs_wiki_decisions_decisions_doc [EXTRACTED 0.95]

## Communities (72 total, 37 thin omitted)

### Community 1 - "Task statuses"
Cohesion: 0.14
Nodes (14): E0. Infrastructure, E1. Foundation, E2. Packs and updates, E3. Map, E4. Knowledge, E5. Tools, E6. Local AI, E7. Release (+6 more)

### Community 2 - "Stozhar"
Cohesion: 0.15
Nodes (12): Building, Building the app, Checks and CI, Contributing, Development environment, License, Local deploy and smoke test, Planned features (+4 more)

### Community 11 - "PackVersion"
Cohesion: 0.12
Nodes (10): DataPack, Boolean, PackType, PackState, Boolean, PackVersion, DataPackTest, Long (+2 more)

### Community 12 - "index.md"
Cohesion: 0.13
Nodes (15): Data Sources, Device and packs, Planned sources, Rules, See also, Device and guides, Packs and versions, See also (+7 more)

### Community 13 - "setup.sh"
Cohesion: 0.23
Nodes (21): android_sdk_install(), assert_contains(), create_avd(), die(), download_verified(), info(), install_android_sdk_packages(), install_cmdline_tools() (+13 more)

### Community 14 - "GeoPoint"
Cohesion: 0.14
Nodes (10): GeoPoint, isValidLatitude(), isValidLongitude(), Boolean, ofOrNull(), Poi, PoiCategory, GeoPointTest (+2 more)

### Community 15 - "deploy-local.sh"
Cohesion: 0.20
Nodes (14): activity_is_focused(), app_has_drawn(), fail(), install_maestro(), launch_metadata_ok(), on_exit(), record_step(), resolve_maestro() (+6 more)

### Community 16 - "AGENTS.md — Stozhar Agent Manual"
Cohesion: 0.12
Nodes (17): 10. Repository layout, 1. Immutable decisions, 2. Language policy, 3. Roles, 4. Development process, 5. Definition of Done, 6. Guide content rules, 7. Owner checkpoints (+9 more)

### Community 17 - "NNNN. Short decision title"
Cohesion: 0.17
Nodes (10): Architecture Decision Records, Index, Naming and format, Process, Alternatives considered, Consequences, Context, Decision (+2 more)

### Community 18 - "DeviceProfileTest"
Cohesion: 0.24
Nodes (4): Abi, DeviceProfile, DeviceProfileTest, Long

### Community 19 - ".onCreate"
Cohesion: 0.20
Nodes (6): MainActivity, SkeletonScreen(), Bundle, ComponentActivity, StozharTheme(), Modifier

### Community 20 - "DataSourceTest"
Cohesion: 0.24
Nodes (4): DataSource, SourceType, UpdateSignal, DataSourceTest

### Community 21 - "Development Workflow"
Cohesion: 0.20
Nodes (10): Branch and commit rules, Definition of Done, Dependencies and releases, Development Workflow, Forbidden, Parallel work constraints, Pull request flow, Roles (+2 more)

### Community 22 - "Architecture"
Cohesion: 0.29
Nodes (7): Architecture, Dependency rules, Module layout, Offline and data model, Repository state, See also, Technology stack

### Community 23 - "Graphify and the Knowledge Graph"
Cohesion: 0.29
Nodes (7): After changing code or docs, Artifacts, Before coding, Graphify and the Knowledge Graph, How the wiki export works, See also, Troubleshooting

### Community 24 - "Emergency Guide Policy"
Cohesion: 0.29
Nodes (7): AI behavior, Allowed sources, Emergency Guide Policy, Guide metadata and statuses, See also, Topics in scope, Verbatim requirement

### Community 25 - "PULL_REQUEST_TEMPLATE.md"
Cohesion: 0.33
Nodes (5): Checklist, How to verify, Related task, Screenshots / screen recording, What changed

### Community 27 - "Fixed Decisions and ADR Process"
Cohesion: 0.40
Nodes (5): ADR process, Fixed Decisions and ADR Process, Product and platform, Safety and content, Technology

## Knowledge Gaps
- **127 isolated node(s):** `PackType`, `SourceType`, `UpdateSignal`, `Abi`, `GuideDomain` (+122 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **37 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AGENTS.md — Stozhar Agent Manual` connect `AGENTS.md — Stozhar Agent Manual` to `index.md`?**
  _High betweenness centrality (0.031) - this node is a cross-community bridge._
- **Why does `Stozhar Status Board` connect `Task statuses` to `index.md`?**
  _High betweenness centrality (0.025) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `PackVersion` (e.g. with `.`accepts a full version descriptor`()` and `.`accepts optional fields and uppercase checksum`()`) actually correct?**
  _`PackVersion` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `PackType`, `SourceType`, `UpdateSignal` to the rest of the system?**
  _130 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Task statuses` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._
- **Should `PackVersion` be split into smaller, more focused modules?**
  _Cohesion score 0.11724137931034483 - nodes in this community are weakly interconnected._
- **Should `index.md` be split into smaller, more focused modules?**
  _Cohesion score 0.13 - nodes in this community are weakly interconnected._