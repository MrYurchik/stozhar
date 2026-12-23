# Graphify and the Knowledge Graph

Graphify turns the repository into a persistent knowledge graph and an
agent-crawlable wiki. The graph is committed under `graphify-out/` so a fresh
clone (or a context-free agent) can query it immediately.

## Artifacts

| Path | Contents |
|---|---|
| `graphify-out/graph.json` | Nodes, edges, confidence, communities |
| `graphify-out/GRAPH_REPORT.md` | Human-readable audit report: god nodes, communities, questions |
| `graphify-out/graph.html` | Interactive visualization in a browser; loads vis-network from the unpkg CDN, so the first load needs network access |
| `graphify-out/wiki/index.md` | Graph-generated wiki: links to community and god-node articles |
| `graphify-out/.graphify_analysis.json` | Communities, cohesion scores, god nodes, surprising connections |
| `graphify-out/.graphify_labels.json` | Human-readable community labels |
| `graphify-out/manifest.json` | File hashes used for incremental updates |
| `graphify-out/cache/` | Extraction cache speeding up updates |

## Before coding

```bash
graphify query "<topic>" --graph graphify-out/graph.json
```

Useful variants:

```bash
graphify path "<NodeA>" "<NodeB>" --graph graphify-out/graph.json
graphify explain "<Node>" --graph graphify-out/graph.json
graphify affected "<Node>" --graph graphify-out/graph.json
```

If `graphify` is not on `PATH`, the local installation is at
`~/graphify-venv/bin/graphify`; on a new machine install it with
`uv tool install graphifyy`.

Read `docs/wiki/index.md` for curated articles and
`graphify-out/wiki/index.md` for community-level navigation before reading raw
files.

## After changing code or docs

1. Update the affected `docs/wiki/` article(s) and `docs/STATUS.md`.
2. Refresh the graph:
   - full build: `graphify extract .` (code-only corpora need no LLM key;
     documentation extraction requires a configured LLM backend)
   - incremental: `graphify update .`
3. Re-cluster and regenerate report and labels:
   `graphify cluster-only .`
4. Regenerate exports:
   - `graphify export wiki` → `graphify-out/wiki/` (index + community and god-node articles)
   - `graphify export html` → `graphify-out/graph.html`
5. Commit `graphify-out/` together with the change.

Do not hand-edit `graphify-out/graph.json`; regenerate it. Never commit local
interpreter paths or temporary detection files (`.graphify_python`,
`.graphify_root`, `.graphify_detect.json`, `.graphify_extract.json`,
`.graphify_chunk_*.json`).

## How the wiki export works

`graphify export wiki` writes one article per detected community plus articles
for god nodes, all linked from `graphify-out/wiki/index.md`. Community labels
come from `.graphify_labels.json`; if labels are missing, placeholders are
used until `graphify cluster-only` (or `graphify label`) names them.

## Troubleshooting

- **`graphify: command not found`** — use `~/graphify-venv/bin/graphify` or
  install with `uv tool install graphifyy`.
- **Wiki export refused / empty analysis** — run `graphify cluster-only .`
  first; the wiki export requires community data in
  `.graphify_analysis.json`.
- **`graph.json` not updated after a refactor that deleted code** — rerun with
  `--force` (`graphify extract . --force`) to accept a smaller graph.
- **Docs extraction fails without a key** — code corpora are extracted
  structurally (AST) with no key; documentation extraction needs an LLM
  backend. Set an OpenAI-compatible endpoint with `OPENAI_BASE_URL`,
  `OPENAI_API_KEY` and `OPENAI_MODEL` and pass `--backend openai`.

## See also

- [index.md](index.md) — wiki entry point
- [`../../AGENTS.md`](../../AGENTS.md) — full operating rules
