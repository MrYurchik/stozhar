# Graph Report - .  (2026-12-23)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 33 nodes · 36 edges · 11 communities (5 shown, 6 thin omitted)
- Extraction: 78% EXTRACTED · 22% INFERRED · 0% AMBIGUOUS · INFERRED: 8 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `0e8d44ae`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- [[_COMMUNITY_Architecture and ADR Documentation|Architecture and ADR Documentation]]
- [[_COMMUNITY_Development Workflow and Checkpoints|Development Workflow and Checkpoints]]
- [[_COMMUNITY_Project Standards and Offline Architecture|Project Standards and Offline Architecture]]
- [[_COMMUNITY_AI Assistant Core Modules|AI Assistant Core Modules]]
- [[_COMMUNITY_Content Pack Download System|Content Pack Download System]]
- [[_COMMUNITY_Verified Guides Feature Module|Verified Guides Feature Module]]
- [[_COMMUNITY_Map Feature and Engine|Map Feature and Engine]]
- [[_COMMUNITY_Core Data Models|Core Data Models]]
- [[_COMMUNITY_Library Feature Module|Library Feature Module]]
- [[_COMMUNITY_Tools Feature Module|Tools Feature Module]]
- [[_COMMUNITY_Bug Reporting Template|Bug Reporting Template]]

## God Nodes (most connected - your core abstractions)
1. `Stozhar LLM Wiki Index` - 8 edges
2. `Development Workflow` - 8 edges
3. `Fixed Decisions and ADR Process` - 6 edges
4. `Architecture Documentation` - 4 edges
5. `Stozhar` - 3 edges
6. `Stozhar Status Board` - 3 edges
7. `ADR Index` - 3 edges
8. `Data Sources Documentation` - 3 edges
9. `Graphify Knowledge Graph Documentation` - 3 edges
10. `Emergency Guide Policy` - 3 edges

## Surprising Connections (you probably didn't know these)
- `GPLv3 License Requirement` --conceptually_related_to--> `Stozhar`  [EXTRACTED]
  docs/wiki/decisions.md → README.md
- `Stozhar` --references--> `scripts/check.sh`  [EXTRACTED]
  README.md → docs/wiki/workflow.md
- `GPLv3 License Requirement` --conceptually_related_to--> `Pull Request Template`  [EXTRACTED]
  docs/wiki/decisions.md → .github/PULL_REQUEST_TEMPLATE.md
- `Pull Request Template` --references--> `scripts/check.sh`  [EXTRACTED]
  .github/PULL_REQUEST_TEMPLATE.md → docs/wiki/workflow.md
- `Stozhar LLM Wiki Index` --references--> `Stozhar Status Board`  [EXTRACTED]
  docs/wiki/index.md → docs/STATUS.md

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Stozhar Feature Modules** — docs_wiki_architecture_feature_map, docs_wiki_architecture_feature_library, docs_wiki_architecture_feature_guides, docs_wiki_architecture_feature_tools, docs_wiki_architecture_feature_assistant, docs_wiki_architecture_feature_packs [EXTRACTED 0.95]
- **Stozhar Core Modules** — docs_wiki_architecture_core_model, docs_wiki_architecture_core_database, docs_wiki_architecture_core_download, docs_wiki_architecture_core_llm, docs_wiki_architecture_core_rag [EXTRACTED 0.95]
- **ADR Governance Process** — docs_adr_readme_adr_index, docs_adr_template_adr_template, docs_wiki_decisions_decisions_doc [EXTRACTED 0.95]

## Communities (11 total, 6 thin omitted)

### Community 0 - "Architecture and ADR Documentation"
Cohesion: 0.57
Nodes (7): ADR Index, ADR Template, Architecture Documentation, Data Sources Documentation, Fixed Decisions and ADR Process, Emergency Guide Policy, Stozhar LLM Wiki Index

### Community 1 - "Development Workflow and Checkpoints"
Cohesion: 0.50
Nodes (5): Owner Checkpoints (CP-0 to CP-6), Stozhar Status Board, Graphify Knowledge Graph Documentation, scripts/deploy-local.sh, Development Workflow

### Community 2 - "Project Standards and Offline Architecture"
Cohesion: 0.50
Nodes (5): GPLv3 License Requirement, scripts/check.sh, Pull Request Template, Offline-First Architecture, Stozhar

### Community 3 - "AI Assistant Core Modules"
Cohesion: 0.50
Nodes (4): :core:database Module, :core:llm Module, :core:rag Module, :feature:assistant Module

### Community 4 - "Content Pack Download System"
Cohesion: 0.50
Nodes (4): :core:download Module, :feature:packs Module, Atomic Pack Download (.part + SHA-256), Pack Sets (Minimal, Recommended, Full)

## Knowledge Gaps
- **15 isolated node(s):** `Offline-First Architecture`, `Bug Report Template`, `Owner Checkpoints (CP-0 to CP-6)`, `:core:model Module`, `:core:database Module` (+10 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **6 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Development Workflow` connect `Development Workflow and Checkpoints` to `Architecture and ADR Documentation`, `Project Standards and Offline Architecture`?**
  _High betweenness centrality (0.154) - this node is a cross-community bridge._
- **Why does `scripts/check.sh` connect `Project Standards and Offline Architecture` to `Development Workflow and Checkpoints`?**
  _High betweenness centrality (0.099) - this node is a cross-community bridge._
- **Why does `Stozhar LLM Wiki Index` connect `Architecture and ADR Documentation` to `Development Workflow and Checkpoints`?**
  _High betweenness centrality (0.063) - this node is a cross-community bridge._
- **What connects `Offline-First Architecture`, `Bug Report Template`, `Owner Checkpoints (CP-0 to CP-6)` to the rest of the system?**
  _15 weakly-connected nodes found - possible documentation gaps or missing edges._