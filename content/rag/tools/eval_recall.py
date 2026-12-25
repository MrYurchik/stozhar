#!/usr/bin/env python3
"""Evaluate top-5 recall of Stozhar's hybrid RAG index on Ukrainian questions."""

from __future__ import annotations

import argparse
import json
import math
import re
import sys
from pathlib import Path

from build_guide_embeddings import (
    BINARY_FILE_NAME,
    QUERY_PREFIX,
    _compute_onnx_embeddings,
    decode_srag_binary,
    load_guide_chunks,
)

WORD_SPLIT = re.compile(r"[^\w']+", re.UNICODE)


def tokenize(text: str) -> list[str]:
    raw = [t.strip("'’").lower() for t in WORD_SPLIT.split(text)]
    return [t for t in raw if len(t) >= 2]


def bm25_rank(query: str, chunks: list, limit: int = 20) -> list[str]:
    q_tokens = []
    for t in tokenize(query):
        stem = t[:-1] if len(t) >= 5 and t.isalpha() else t
        q_tokens.append(stem)
    q_set = set(q_tokens)
    if not q_set:
        return []

    scored: list[tuple[float, str]] = []
    for chunk in chunks:
        title_toks = set(tokenize(chunk.source_title))
        heading_toks = set(tokenize(chunk.heading + " " + chunk.heading_path))
        body_toks = tokenize(chunk.content)
        score = 0.0
        for q in q_set:
            if any(tok.startswith(q) for tok in heading_toks):
                score += 4.0
            if any(tok.startswith(q) for tok in title_toks):
                score += 2.0
            body_matches = sum(1 for tok in body_toks if tok.startswith(q))
            if body_matches > 0:
                score += 1.0 + math.log1p(body_matches)
        if score > 0.0:
            scored.append((score, chunk.chunk_id))
    scored.sort(key=lambda item: (-item[0], item[1]))
    return [cid for _, cid in scored[:limit]]


def rrf_fuse(fts_ids: list[str], vec_ids: list[str], top_k: int, k: int = 60) -> list[str]:
    scores: dict[str, float] = {}
    for rank, cid in enumerate(fts_ids, start=1):
        scores[cid] = scores.get(cid, 0.0) + 1.0 / (k + rank)
    for rank, cid in enumerate(vec_ids, start=1):
        scores[cid] = scores.get(cid, 0.0) + 1.0 / (k + rank)
    ordered = sorted(scores.items(), key=lambda item: (-item[1], item[0]))
    return [cid for cid, _ in ordered[:top_k]]


def main() -> int:
    repo_root = Path(__file__).resolve().parents[3]
    parser = argparse.ArgumentParser()
    parser.add_argument("--guides-dir", type=Path, default=repo_root / "content/guides/guides")
    parser.add_argument("--rag-dir", type=Path, default=repo_root / "content/rag")
    parser.add_argument("--model", type=Path, required=True)
    parser.add_argument("--tokenizer", type=Path, required=True)
    args = parser.parse_args()

    eval_data = json.loads((args.rag_dir / "eval_questions.json").read_text(encoding="utf-8"))
    questions = eval_data["questions"]
    top_k = int(eval_data.get("topK", 5))

    chunks = load_guide_chunks(args.guides_dir)
    chunk_map = {c.chunk_id: c for c in chunks}
    _, vectors = decode_srag_binary((args.rag_dir / BINARY_FILE_NAME).read_bytes())

    query_texts = [QUERY_PREFIX + q["query"] for q in questions]
    query_vecs = _compute_onnx_embeddings(query_texts, args.model, args.tokenizer)

    fts_hits = 0
    vec_hits = 0
    hyb_hits = 0

    for q, qvec in zip(questions, query_vecs, strict=True):
        expected = q["expectedSourceId"]
        fts_ids = bm25_rank(q["query"], chunks, limit=20)
        vec_scored = sorted(
            (
                sum(a * b for a, b in zip(qvec, vec, strict=True)),
                cid,
            )
            for cid, vec in vectors.items()
        )
        vec_ids = [cid for _, cid in reversed(vec_scored)][:20]
        hyb_ids = rrf_fuse(fts_ids, vec_ids, top_k=top_k)

        fts_ok = any(chunk_map[cid].source_id == expected for cid in fts_ids[:top_k])
        vec_ok = any(chunk_map[cid].source_id == expected for cid in vec_ids[:top_k])
        hyb_ok = any(chunk_map[cid].source_id == expected for cid in hyb_ids[:top_k])

        fts_hits += int(fts_ok)
        vec_hits += int(vec_ok)
        hyb_hits += int(hyb_ok)
        status = "OK" if hyb_ok else "MISS"
        print(f"[{status}] {q['id']} expected={expected} fts={fts_ok} vec={vec_ok} hyb={hyb_ok} top1={chunk_map[hyb_ids[0]].source_id}")

    n = len(questions)
    print(f"\nTop-{top_k} Recall Summary (n={n}):")
    print(f"  Lexical fallback (FTS5-style): {fts_hits}/{n} ({100.0 * fts_hits / n:.1f}%)")
    print(f"  Dense E5 (multilingual-e5-small): {vec_hits}/{n} ({100.0 * vec_hits / n:.1f}%)")
    print(f"  Hybrid RRF (FTS5 + E5): {hyb_hits}/{n} ({100.0 * hyb_hits / n:.1f}%)")
    return 0 if (hyb_hits / n) >= 0.90 else 1


if __name__ == "__main__":
    raise SystemExit(main())
