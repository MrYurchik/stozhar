# Graph Report - /home/yurii/Projects/stozhar/.worktrees/t_4bc4f800  (2026-12-23)

## Corpus Check
- cluster-only mode - file stats not available

## Summary
- 240 nodes · 252 edges · 68 communities (33 shown, 35 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 2 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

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
- [[_COMMUNITY_Docs Index and References|Docs Index and References]]
- [[_COMMUNITY_deploy-local.sh Smoke Script|deploy-local.sh Smoke Script]]
- [[_COMMUNITY_Agent Manual Roles and Process|Agent Manual: Roles and Process]]
- [[_COMMUNITY_APP-201 Data Sources Verification|APP-201 Data Sources Verification]]
- [[_COMMUNITY_App Skeleton and Main Activity|App Skeleton and Main Activity]]
- [[_COMMUNITY_Development Workflow|Development Workflow]]
- [[_COMMUNITY_Architecture Overview|Architecture Overview]]
- [[_COMMUNITY_Graphify Knowledge Graph Docs|Graphify Knowledge Graph Docs]]
- [[_COMMUNITY_Emergency Guide Policy|Emergency Guide Policy]]
- [[_COMMUNITY_ADR Template Sections|ADR Template Sections]]
- [[_COMMUNITY_Data Sources Wiki|Data Sources Wiki]]
- [[_COMMUNITY_Pull Request Template|Pull Request Template]]
- [[_COMMUNITY_Fixed Decisions and ADR Process|Fixed Decisions and ADR Process]]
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

## God Nodes (most connected - your core abstractions)
1. `main()` - 15 edges
2. `Stozhar Data Sources — Verification Report (APP-201)` - 13 edges
3. `info()` - 12 edges
4. `die()` - 12 edges
5. `AGENTS.md — Stozhar Agent Manual` - 11 edges
6. `Task statuses` - 10 edges
7. `Development Workflow` - 10 edges
8. `deploy-local.sh script` - 9 edges
9. `Stozhar` - 7 edges
10. `Graphify and the Knowledge Graph` - 7 edges

## Surprising Connections (you probably didn't know these)
- None detected - all connections are within the same source files.

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Stozhar Feature Modules** — docs_wiki_architecture_feature_map, docs_wiki_architecture_feature_library, docs_wiki_architecture_feature_guides, docs_wiki_architecture_feature_tools, docs_wiki_architecture_feature_assistant, docs_wiki_architecture_feature_packs [EXTRACTED 0.95]
- **Stozhar Core Modules** — docs_wiki_architecture_core_model, docs_wiki_architecture_core_database, docs_wiki_architecture_core_download, docs_wiki_architecture_core_llm, docs_wiki_architecture_core_rag [EXTRACTED 0.95]
- **Agent Operating Rules** — agents_agent_manual, docs_wiki_workflow_workflow_doc, docs_wiki_guides_policy_guides_policy_doc, docs_wiki_graphify_graphify_doc [INFERRED 0.75]
- **ADR Governance Process** — docs_adr_readme_adr_index, docs_adr_template_adr_template, docs_wiki_decisions_decisions_doc [EXTRACTED 0.95]

## Communities (68 total, 35 thin omitted)

### Community 1 - "Status Board and Task Tracking"
Cohesion: 0.14
Nodes (14): Stozhar Status Board, Status legend, Task statuses, E0. Infrastructure, E1. Foundation, E2. Packs and updates, E3. Map, E4. Knowledge (+6 more)

### Community 2 - "README and Project Overview"
Cohesion: 0.15
Nodes (12): Stozhar, Status, Planned features, Tech stack, Building, Development environment, Building the app, Local deploy and smoke test (+4 more)

### Community 11 - "setup.sh Toolchain Script"
Cohesion: 0.23
Nodes (21): setup.sh script, info(), warn(), die(), usage(), download_verified(), set_ini_value(), assert_contains() (+13 more)

### Community 12 - "Docs Index and References"
Cohesion: 0.18
Nodes (8): Architecture Decision Records, Naming and format, Process, Index, Stozhar LLM Wiki — Index, Articles, Graph entry points, Source of truth

### Community 13 - "deploy-local.sh Smoke Script"
Cohesion: 0.20
Nodes (14): deploy-local.sh script, usage(), record_step(), fail(), write_report(), on_exit(), wait_for_process_exit(), activity_is_focused() (+6 more)

### Community 14 - "Agent Manual: Roles and Process"
Cohesion: 0.12
Nodes (17): AGENTS.md — Stozhar Agent Manual, 1. Immutable decisions, Module boundaries, 2. Language policy, 3. Roles, 4. Development process, Parallel work, Licensing and dependencies (+9 more)

### Community 15 - "APP-201 Data Sources Verification"
Cohesion: 0.14
Nodes (13): Stozhar Data Sources — Verification Report (APP-201), Summary, 1. Map — Mapsforge `ukraine.map`, 2. POI — Mapsforge `ukraine.poi`, 3. Additional POI — Overpass API (per oblast), 4. Settlements — GeoNames `UA.zip`, 5. Routes — BRouter segments, 6. Wikipedia — Kiwix catalogue and ZIM files (+5 more)

### Community 16 - "App Skeleton and Main Activity"
Cohesion: 0.20
Nodes (6): MainActivity, ComponentActivity, Bundle, SkeletonScreen(), Modifier, StozharTheme()

### Community 17 - "Development Workflow"
Cohesion: 0.20
Nodes (10): Development Workflow, Roles, Task lifecycle, Branch and commit rules, Pull request flow, Parallel work constraints, Definition of Done, Forbidden (+2 more)

### Community 18 - "Architecture Overview"
Cohesion: 0.29
Nodes (7): Architecture, Module layout, Dependency rules, Technology stack, Offline and data model, Repository state, See also

### Community 19 - "Graphify Knowledge Graph Docs"
Cohesion: 0.29
Nodes (7): Graphify and the Knowledge Graph, Artifacts, Before coding, After changing code or docs, How the wiki export works, Troubleshooting, See also

### Community 20 - "Emergency Guide Policy"
Cohesion: 0.29
Nodes (7): Emergency Guide Policy, Allowed sources, Verbatim requirement, Guide metadata and statuses, Topics in scope, AI behavior, See also

### Community 21 - "ADR Template Sections"
Cohesion: 0.33
Nodes (6): NNNN. Short decision title, Context, Decision, Alternatives considered, Consequences, Links

### Community 22 - "Data Sources Wiki"
Cohesion: 0.33
Nodes (6): Data Sources, Verified sources, Corrections and caveats found by APP-201, Rules, Device and packs, See also

### Community 23 - "Pull Request Template"
Cohesion: 0.33
Nodes (5): What changed, Related task, How to verify, Screenshots / screen recording, Checklist

### Community 24 - "Fixed Decisions and ADR Process"
Cohesion: 0.40
Nodes (5): Fixed Decisions and ADR Process, Product and platform, Technology, Safety and content, ADR process

## Knowledge Gaps
- **129 isolated node(s):** `check.sh script`, `env.sh script`, `What changed`, `Related task`, `How to verify` (+124 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **35 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AGENTS.md — Stozhar Agent Manual` connect `Agent Manual: Roles and Process` to `Docs Index and References`?**
  _High betweenness centrality (0.057) - this node is a cross-community bridge._
- **Why does `Stozhar Status Board` connect `Status Board and Task Tracking` to `Docs Index and References`?**
  _High betweenness centrality (0.046) - this node is a cross-community bridge._
- **What connects `check.sh script`, `env.sh script`, `What changed` to the rest of the system?**
  _132 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Status Board and Task Tracking` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._
- **Should `Agent Manual: Roles and Process` be split into smaller, more focused modules?**
  _Cohesion score 0.11764705882352941 - nodes in this community are weakly interconnected._
- **Should `APP-201 Data Sources Verification` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._