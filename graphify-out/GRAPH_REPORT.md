# Graph Report - .  (2026-12-23)

## Corpus Check
- Corpus is ~7,037 words - fits in a single context window. You may not need a graph.

## Summary
- 38 nodes · 56 edges · 11 communities (6 shown, 5 thin omitted)
- Extraction: 82% EXTRACTED · 18% INFERRED · 0% AMBIGUOUS · INFERRED: 10 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c1eccbc4`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- [[_COMMUNITY_Project Docs, Decisions and ADRs|Project Docs, Decisions and ADRs]]
- [[_COMMUNITY_Agent Manual and Delivery Workflow|Agent Manual and Delivery Workflow]]
- [[_COMMUNITY_Project Standards and Onboarding|Project Standards and Onboarding]]
- [[_COMMUNITY_AI Assistant Core Modules|AI Assistant Core Modules]]
- [[_COMMUNITY_Content Pack Download System|Content Pack Download System]]
- [[_COMMUNITY_Emergency Guides and Content Policy|Emergency Guides and Content Policy]]
- [[_COMMUNITY_Map Feature and Engine|Map Feature and Engine]]
- [[_COMMUNITY_Core Data Models|Core Data Models]]
- [[_COMMUNITY_Library Feature Module|Library Feature Module]]
- [[_COMMUNITY_Tools Feature Module|Tools Feature Module]]
- [[_COMMUNITY_Bug Reporting Template|Bug Reporting Template]]

## God Nodes (most connected - your core abstractions)
1. `Stozhar Agent Manual` - 14 edges
2. `Development Workflow` - 10 edges
3. `Stozhar LLM Wiki Index` - 9 edges
4. `Fixed Decisions and ADR Process` - 7 edges
5. `Emergency Guide Policy` - 6 edges
6. `Architecture Documentation` - 5 edges
7. `Graphify Knowledge Graph Documentation` - 5 edges
8. `Stozhar` - 4 edges
9. `ADR Index` - 4 edges
10. `scripts/check.sh` - 4 edges

## Surprising Connections (you probably didn't know these)
- `English-Only Repository Documentation Policy` --conceptually_related_to--> `Emergency Guide Policy`  [INFERRED]
  AGENTS.md → docs/wiki/guides-policy.md
- `Stozhar Agent Manual` --references--> `Stozhar`  [EXTRACTED]
  AGENTS.md → README.md
- `Stozhar Agent Manual` --references--> `ADR Index`  [EXTRACTED]
  AGENTS.md → docs/adr/README.md
- `Stozhar Agent Manual` --references--> `Fixed Decisions and ADR Process`  [EXTRACTED]
  AGENTS.md → docs/wiki/decisions.md
- `Stozhar Agent Manual` --references--> `Stozhar LLM Wiki Index`  [EXTRACTED]
  AGENTS.md → docs/wiki/index.md

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Stozhar Feature Modules** — docs_wiki_architecture_feature_map, docs_wiki_architecture_feature_library, docs_wiki_architecture_feature_guides, docs_wiki_architecture_feature_tools, docs_wiki_architecture_feature_assistant, docs_wiki_architecture_feature_packs [EXTRACTED 0.95]
- **Stozhar Core Modules** — docs_wiki_architecture_core_model, docs_wiki_architecture_core_database, docs_wiki_architecture_core_download, docs_wiki_architecture_core_llm, docs_wiki_architecture_core_rag [EXTRACTED 0.95]
- **Agent Operating Rules** — agents_agent_manual, docs_wiki_workflow_workflow_doc, docs_wiki_guides_policy_guides_policy_doc, docs_wiki_graphify_graphify_doc [INFERRED 0.75]
- **ADR Governance Process** — docs_adr_readme_adr_index, docs_adr_template_adr_template, docs_wiki_decisions_decisions_doc [EXTRACTED 0.95]

## Communities (11 total, 5 thin omitted)

### Community 0 - "Project Docs, Decisions and ADRs"
Cohesion: 0.67
Nodes (6): ADR Index, ADR Template, Architecture Documentation, Data Sources Documentation, Fixed Decisions and ADR Process, Stozhar LLM Wiki Index

### Community 1 - "Agent Manual and Delivery Workflow"
Cohesion: 0.57
Nodes (7): Stozhar Agent Manual, Task Pickup Checklist, Owner Checkpoints (CP-0 to CP-6), Stozhar Status Board, Graphify Knowledge Graph Documentation, scripts/deploy-local.sh, Development Workflow

### Community 2 - "Project Standards and Onboarding"
Cohesion: 0.40
Nodes (6): Definition of Done, GPLv3 License Requirement, scripts/check.sh, Pull Request Template, Offline-First Architecture, Stozhar

### Community 3 - "AI Assistant Core Modules"
Cohesion: 0.50
Nodes (4): :core:database Module, :core:llm Module, :core:rag Module, :feature:assistant Module

### Community 4 - "Content Pack Download System"
Cohesion: 0.50
Nodes (4): :core:download Module, :feature:packs Module, Atomic Pack Download (.part + SHA-256), Pack Sets (Minimal, Recommended, Full)

### Community 5 - "Emergency Guides and Content Policy"
Cohesion: 0.40
Nodes (5): Emergency Guide Content Rules, English-Only Repository Documentation Policy, :feature:guides Module, Emergency Guide Policy, source_verified Guide Status

## Knowledge Gaps
- **13 isolated node(s):** `Offline-First Architecture`, `Bug Report Template`, `Atomic Pack Download (.part + SHA-256)`, `Pack Sets (Minimal, Recommended, Full)`, `scripts/deploy-local.sh` (+8 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **5 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Stozhar Agent Manual` connect `Agent Manual and Delivery Workflow` to `Project Docs, Decisions and ADRs`, `Project Standards and Onboarding`, `Emergency Guides and Content Policy`?**
  _High betweenness centrality (0.199) - this node is a cross-community bridge._
- **Why does `Development Workflow` connect `Agent Manual and Delivery Workflow` to `Project Docs, Decisions and ADRs`, `Project Standards and Onboarding`, `Emergency Guides and Content Policy`?**
  _High betweenness centrality (0.079) - this node is a cross-community bridge._
- **Why does `Stozhar` connect `Project Standards and Onboarding` to `Agent Manual and Delivery Workflow`?**
  _High betweenness centrality (0.068) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `Emergency Guide Policy` (e.g. with `Emergency Guide Content Rules` and `English-Only Repository Documentation Policy`) actually correct?**
  _`Emergency Guide Policy` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Offline-First Architecture`, `Bug Report Template`, `Atomic Pack Download (.part + SHA-256)` to the rest of the system?**
  _13 weakly-connected nodes found - possible documentation gaps or missing edges._