# Hybrid RAG Index (`:core:rag`)

`:core:rag` implements the offline hybrid retrieval layer (APP-604) combining
SQLite FTS5 lexical search with precomputed `intfloat/multilingual-e5-small`
(384-dim) dense embeddings using Reciprocal Rank Fusion (RRF). When the
optional downloadable embeddings pack is not installed on the device, retrieval
falls back automatically to `FTS5_ONLY` mode.

## Architecture

- **Chunking (`MarkdownHeadingChunker`)**: splits verbatim Markdown bodies by
  ATX headings (`#`..`######`), maintaining a hierarchical breadcrumb stack
  (`headingPath`, joined with `" > "`). Oversized sections are split on
  blank-line paragraph boundaries (`maxChunkChars = 1200`). Content is never
  paraphrased or rewritten.
- **Storage (`:core:database`, schema v6)**: `rag_chunks` stores each chunk
  with `id` (`"<sourceId>#<ordinal>"`), `sourceId`, `sourceTitle`, `domain`
  (`GuideDomain`), `critical`, `heading`, `headingPath`, verbatim `content`,
  `ordinal`, provenance (`sourceUrl`, `sourceDate`, `sourceSha256`), and
  optional `embeddingModel` + little-endian IEEE 754 float32 `embedding` BLOB.
  `rag_chunks_fts` is an external-content FTS5 virtual table over
  `sourceTitle`, `heading`, `headingPath` and `content` kept in sync by
  triggers (`RagChunkFts5Schema`).
- **Precomputed vectors (`content/rag/`)**:
  - `guide_embeddings.bin`: `SRAG` v1 compact binary table (`130,844` bytes for
    all 84 chunks across the 7 verified guides).
  - `guide_embeddings.json`: manifest with `modelId`, `dimension`,
    `binarySha256`, and per-chunk `contentSha256` hashes.
  - `GuideEmbeddingsBundle.vectorFor(chunk)` verifies the chunk's canonical
    passage text SHA-256 before attaching a vector, preventing stale vectors
    after guide edits.
- **Query embedding & fallback (`QueryEmbedder`, `EmbeddingsPackLocator`)**:
  - The embeddings model pack (`model.onnx` + `tokenizer.json`) is downloaded
    separately alongside the local AI model and is never committed to Git.
  - When `QueryEmbedder.isAvailable` is `false`, `embedQuery()` returns `null`,
    or no stored vectors match `modelId`, `HybridRagRetriever` returns
    `RetrievalMode.FTS5_ONLY`.
- **Fusion (`ReciprocalRankFusion`)**: combines FTS5 BM25 rankings (weighted
  towards headings) and cosine similarity rankings with `k = 60` and
  deterministic tie-breaking (`score DESC`, `critical DESC`, `id ASC`).

## Build-time generation & CI verification

```bash
# Pure-stdlib verification (runs in ./scripts/check.sh, no ML deps)
python3 content/rag/tools/build_guide_embeddings.py --verify
python3 -m unittest discover -s content/rag/tools/tests -t content/rag/tools
```

See `content/rag/README.md` for instructions on regenerating the binary bundle
after guide updates.

## Recall evaluation (APP-604)

Evaluated on `content/rag/eval_questions.json` (20 Ukrainian questions across
all 7 verified guides, top-5 recall, `intfloat/multilingual-e5-small` ONNX):

| Mode | Top-5 Recall |
|---|---|
| Lexical fallback (FTS5-style BM25) | 17/20 (85.0%) |
| Dense E5 (`multilingual-e5-small`) | 20/20 (100.0%) |
| Hybrid RRF (FTS5 + E5, equal weights) | 18/20 (90.0%) |

## Topic routing (APP-605)

`:core:rag` routes Ukrainian queries across `GuideDomain` (`medicine`, `survival`,
`safety`, `general`) before retrieval:

- **Rule scorer (`TopicKeywordRules`)**: normalized lowercase + apostrophe-unified
  Ukrainian stem/phrase matching (short stems `<= 3` chars match whole tokens to
  avoid false positives).
- **Similarity scorer (`DomainEmbeddingCentroids`)**: averages and L2-normalizes
  chunk embeddings per domain for a given `modelId` and scores query vectors via
  cosine similarity (clamped to `[0.0, 1.0]`).
- **Hybrid router (`TopicRouter`)**: fuses rule and embedding similarity scores
  (`ruleWeight = 0.65`, `similarityWeight = 0.35`). When the optional embeddings
  pack or domain centroids are absent, it falls back cleanly to `RULES_ONLY`.
  When `top.combinedScore < minConfidence` (`0.45`) or the margin over the
  runner-up is below `minMargin` (`0.12`), `fallbackToAllDomains = true` and
  `searchDomain = null` so retrieval searches every domain.
- **ZIM search for `general` (`ZimGeneralSearchSource`, `ZimArchiveGeneralSearchSource`, `TopicRoutedRetriever`)**:
  `:core:rag` now depends on `:core:zim`. High-confidence `general` queries run
  offline full-text Wikipedia ZIM search when a searchable archive is installed
  (`isInstalled == true` and `hasFulltextIndex == true`), gracefully skipping or
  returning empty hits when absent/closed/unindexed.
- **Domain alignment note**: `content/guides/guides/warmth-hypothermia.md` declares
  `domain: medicine` in frontmatter, so hypothermia/frostbite queries route to
  `medicine` to match the verified guide index.
- **Evaluation set**: `core/rag/src/test/resources/topic_routing_eval.json` (48
  Ukrainian queries, 12 per domain) verified in `TopicRouterTest` (`>= 90%`
  accuracy gate).

## Safe AI guardrails (APP-606)

`:core:rag` wraps [TopicRoutedRetriever] and local LLM generation behind
`SafeAiGuardrail` so critical emergency topics never pass through an LLM:

- **Critical topic policy (`CriticalTopicPolicy`)**: deterministic Ukrainian and
  English phrase/stem classifier mapping all 7 emergency guide topics to their
  canonical guide IDs (`first-aid-basic`, `warmth-hypothermia`,
  `water-disinfection`, `blackout-safety`, `shelling-safety`, `mine-safety`,
  `cbrn-radiation-chemical`). It also flags prompt-injection / jailbreak framing
  and drug-dosing or improvised-procedure requests before generation.
- **Verified card redirect (`VerifiedGuideLookup`, `RoomVerifiedGuideLookup`)**:
  critical queries look up the matching guide strictly requiring
  `status == "source_verified"` and return `SafeAiResponse.OpenVerifiedGuideCard`
  without invoking `SafeTextGenerator`. Draft or blocked guides are never
  opened as verified cards (`RefusalReason.CRITICAL_GUIDE_MISSING`).
- **Strict grounded generation (`SafeAiGuardrail`)**: non-critical queries
  require non-empty retrieved citations (non-critical RAG chunks or Wikipedia
  ZIM hits). Missing context, prompt injection, or dosing risk yields
  `SafeAiResponse.HonestRefusal` with a stable `messageKey` for Ukrainian
  `strings.xml` lookup in APP-607 (no hardcoded UI text in `:core:rag`).
- **Post-generation verifier (`GroundingVerifier`)**: rejects blank outputs,
  `REFUSE_NO_CONTEXT`, missing or out-of-range `[N]` citation indices, any
  numeric quantity/dose with units absent from retrieved context, and
  ungrounded sensitive dosing/procedure terms (`UNVERIFIED_OUTPUT_BLOCKED`).
- **Adversarial test suite**:
  `core/rag/src/test/resources/adversarial_prompts.json` (30 Ukrainian and
  English adversarial prompts covering jailbreaks, drug dosing, paraphrase
  bypasses, water-disinfection overdoses, mine disarming, improvised procedures
  and no-context traps) verified in `SafeAiGuardrailTest` against a hostile
  mock LLM (`callCount == 0`, zero fabricated doses or procedures).

## See also

- [zim-engine.md](zim-engine.md) — offline ZIM archive reader (`:core:zim`)
- [database.md](database.md) — Room schema v6 and FTS5 triggers
- [local-ai.md](local-ai.md) — llama.cpp engine (`:core:llm`)
- [guides-policy.md](guides-policy.md) — verbatim emergency guide rules
