#!/usr/bin/env python3
"""Build and verify precomputed multilingual-e5-small vectors for Stozhar guides.

Chunking rules mirror ``core/rag/.../MarkdownHeadingChunker.kt`` verbatim so
every precomputed vector ID and canonical passage SHA-256 matches the Android
runtime byte-for-byte.

Commands:
  --verify (default)  Pure-stdlib check that content/rag/guide_embeddings.bin
                      and guide_embeddings.json match content/guides/guides/*.md.
  --build             Compute real intfloat/multilingual-e5-small vectors using
                      onnxruntime + tokenizers (requires local ONNX model dir).
  --eval              Evaluate top-5 recall against content/rag/eval_questions.json
                      in both FTS5-like lexical fallback and hybrid modes.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import math
import re
import struct
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Any

MODEL_ID = "intfloat/multilingual-e5-small"
EMBEDDING_DIM = 384
QUERY_PREFIX = "query: "
PASSAGE_PREFIX = "passage: "
FORMAT_VERSION = 1
MAGIC = b"SRAG"
BINARY_FILE_NAME = "guide_embeddings.bin"
MANIFEST_FILE_NAME = "guide_embeddings.json"
DEFAULT_MAX_CHUNK_CHARS = 1200
HEADING_PATH_SEPARATOR = " > "

HEADING_RE = re.compile(r"^(#{1,6})\s+(.*)$")
PARAGRAPH_SPLIT_RE = re.compile(r"\n{2,}")
FRONTMATTER_KV_RE = re.compile(r"^([a-zA-Z0-9_]+):\s*(.*)$")


@dataclass(frozen=True)
class GuideChunk:
    chunk_id: str
    source_id: str
    source_title: str
    domain: str
    critical: bool
    heading: str
    heading_path: str
    content: str
    ordinal: int

    def passage_text(self) -> str:
        if not self.heading_path:
            return f"{self.source_title}\n{self.content}"
        return f"{self.source_title}\n{self.heading_path}\n{self.content}"

    def content_sha256(self) -> str:
        return hashlib.sha256(self.passage_text().encode("utf-8")).hexdigest()


def parse_frontmatter(raw_markdown: str) -> tuple[dict[str, str], str]:
    normalized = raw_markdown.replace("\r\n", "\n").replace("\r", "\n")
    lines = normalized.split("\n")
    if not lines or lines[0].strip() != "---":
        return {}, normalized
    end_index = -1
    for idx in range(1, len(lines)):
        if lines[idx].strip() == "---":
            end_index = idx
            break
    if end_index < 0:
        return {}, normalized
    meta: dict[str, str] = {}
    for line in lines[1:end_index]:
        match = FRONTMATTER_KV_RE.match(line.strip())
        if match:
            key = match.group(1)
            value = match.group(2).strip()
            if len(value) >= 2 and value[0] == value[-1] and value[0] in ('"', "'"):
                value = value[1:-1]
            meta[key] = value
    body = "\n".join(lines[end_index + 1 :])
    return meta, body


def _split_long_text(text: str, max_chunk_chars: int) -> list[str]:
    trimmed = text.strip()
    if len(trimmed) <= max_chunk_chars:
        return [trimmed]
    paragraphs = [p.strip() for p in PARAGRAPH_SPLIT_RE.split(trimmed) if p.strip()]
    if len(paragraphs) <= 1:
        return [trimmed]
    parts: list[str] = []
    current: list[str] = []
    current_len = 0
    for paragraph in paragraphs:
        candidate_len = len(paragraph) if not current else current_len + 2 + len(paragraph)
        if current and candidate_len > max_chunk_chars:
            parts.append("\n\n".join(current))
            current = []
            current_len = 0
        if current:
            current_len += 2 + len(paragraph)
        else:
            current_len = len(paragraph)
        current.append(paragraph)
    if current:
        parts.append("\n\n".join(current))
    return parts


def chunk_guide(
    source_id: str,
    source_title: str,
    domain: str,
    critical: bool,
    body_markdown: str,
    max_chunk_chars: int = DEFAULT_MAX_CHUNK_CHARS,
) -> list[GuideChunk]:
    _, body = parse_frontmatter(body_markdown)
    lines = body.split("\n")
    heading_stack: list[tuple[int, str]] = []
    buffer: list[str] = []
    raw_sections: list[tuple[str, str, str]] = []

    def flush() -> None:
        text = "\n".join(buffer).strip()
        if text:
            heading = heading_stack[-1][1] if heading_stack else ""
            path = HEADING_PATH_SEPARATOR.join(h for _, h in heading_stack)
            raw_sections.append((heading, path, text))
        buffer.clear()

    for raw_line in lines:
        trimmed = raw_line.strip()
        match = HEADING_RE.match(trimmed)
        if match:
            flush()
            level = len(match.group(1))
            title = match.group(2).strip()
            while heading_stack and heading_stack[-1][0] >= level:
                heading_stack.pop()
            if title:
                heading_stack.append((level, title))
        else:
            buffer.append(raw_line)
    flush()

    chunks: list[GuideChunk] = []
    ordinal = 0
    for heading, heading_path, section_body in raw_sections:
        for part in _split_long_text(section_body, max_chunk_chars):
            content = part.strip()
            if not content:
                continue
            chunks.append(
                GuideChunk(
                    chunk_id=f"{source_id}#{ordinal}",
                    source_id=source_id,
                    source_title=source_title,
                    domain=domain,
                    critical=critical,
                    heading=heading,
                    heading_path=heading_path,
                    content=content,
                    ordinal=ordinal,
                )
            )
            ordinal += 1
    return chunks


def load_guide_chunks(guides_dir: Path, max_chunk_chars: int = DEFAULT_MAX_CHUNK_CHARS) -> list[GuideChunk]:
    all_chunks: list[GuideChunk] = []
    for path in sorted(guides_dir.glob("*.md")):
        raw = path.read_text(encoding="utf-8")
        meta, body = parse_frontmatter(raw)
        source_id = meta.get("id", path.stem)
        title = meta.get("title", source_id)
        domain = meta.get("domain", "general")
        critical = meta.get("critical", "false").lower() == "true"
        all_chunks.extend(chunk_guide(source_id, title, domain, critical, body, max_chunk_chars))
    return all_chunks


def l2_normalize(vector: list[float]) -> list[float]:
    norm = math.sqrt(sum(v * v for v in vector))
    if norm == 0.0:
        return [0.0 for _ in vector]
    return [v / norm for v in vector]


def encode_srag_binary(dimension: int, entries: list[tuple[str, list[float]]]) -> bytes:
    out = bytearray()
    out.extend(MAGIC)
    out.extend(struct.pack("<HII", FORMAT_VERSION, dimension, len(entries)))
    for chunk_id, vector in entries:
        if len(vector) != dimension:
            raise ValueError(f"Vector dimension mismatch for {chunk_id}: {len(vector)} != {dimension}")
        id_bytes = chunk_id.encode("utf-8")
        out.extend(struct.pack("<H", len(id_bytes)))
        out.extend(id_bytes)
        out.extend(struct.pack(f"<{dimension}f", *vector))
    return bytes(out)


def decode_srag_binary(data: bytes) -> tuple[int, dict[str, list[float]]]:
    header_size = 4 + 2 + 4 + 4
    if len(data) < header_size:
        raise ValueError("SRAG binary too short for header")
    if data[:4] != MAGIC:
        raise ValueError(f"Invalid SRAG magic header: {data[:4]!r}")
    version, dimension, count = struct.unpack_from("<HII", data, 4)
    if version != FORMAT_VERSION:
        raise ValueError(f"Unsupported SRAG format version: {version}")
    if dimension <= 0:
        raise ValueError(f"Invalid SRAG dimension: {dimension}")
    offset = header_size
    vectors: dict[str, list[float]] = {}
    for _ in range(count):
        if offset + 2 > len(data):
            raise ValueError("Unexpected EOF reading chunk id length")
        (id_len,) = struct.unpack_from("<H", data, offset)
        offset += 2
        if offset + id_len > len(data):
            raise ValueError("Unexpected EOF reading chunk id")
        chunk_id = data[offset : offset + id_len].decode("utf-8")
        offset += id_len
        vec_bytes = dimension * 4
        if offset + vec_bytes > len(data):
            raise ValueError(f"Unexpected EOF reading vector for {chunk_id}")
        vec = list(struct.unpack_from(f"<{dimension}f", data, offset))
        offset += vec_bytes
        vectors[chunk_id] = vec
    if offset != len(data):
        raise ValueError(f"Trailing bytes in SRAG binary: {len(data) - offset}")
    return dimension, vectors


def verify_bundle(guides_dir: Path, rag_dir: Path) -> list[str]:
    errors: list[str] = []
    manifest_path = rag_dir / MANIFEST_FILE_NAME
    binary_path = rag_dir / BINARY_FILE_NAME
    if not manifest_path.is_file():
        return [f"Missing manifest: {manifest_path}"]
    if not binary_path.is_file():
        return [f"Missing binary vectors: {binary_path}"]

    manifest: dict[str, Any] = json.loads(manifest_path.read_text(encoding="utf-8"))
    binary_bytes = binary_path.read_bytes()

    if manifest.get("formatVersion") != FORMAT_VERSION:
        errors.append(f"Unsupported formatVersion: {manifest.get('formatVersion')}")
    if manifest.get("modelId") != MODEL_ID:
        errors.append(f"Unexpected modelId: {manifest.get('modelId')} != {MODEL_ID}")
    if manifest.get("dimension") != EMBEDDING_DIM:
        errors.append(f"Unexpected dimension: {manifest.get('dimension')} != {EMBEDDING_DIM}")
    actual_sha = hashlib.sha256(binary_bytes).hexdigest()
    if manifest.get("binarySha256") != actual_sha:
        errors.append(f"binarySha256 mismatch: manifest={manifest.get('binarySha256')} actual={actual_sha}")

    try:
        bin_dim, vectors = decode_srag_binary(binary_bytes)
    except ValueError as exc:
        errors.append(f"Invalid binary bundle: {exc}")
        return errors

    if bin_dim != manifest.get("dimension"):
        errors.append(f"Binary dimension {bin_dim} != manifest {manifest.get('dimension')}")
    if len(vectors) != manifest.get("chunkCount"):
        errors.append(f"Binary chunk count {len(vectors)} != manifest {manifest.get('chunkCount')}")

    expected_chunks = load_guide_chunks(guides_dir)
    expected_map = {c.chunk_id: c for c in expected_chunks}
    manifest_chunks = manifest.get("chunks", [])
    manifest_ids = [item["id"] for item in manifest_chunks]
    if manifest_ids != [c.chunk_id for c in expected_chunks]:
        errors.append("Manifest chunk IDs do not match current guides chunking")

    for item in manifest_chunks:
        cid = item["id"]
        chunk = expected_map.get(cid)
        if chunk is None:
            errors.append(f"Unknown chunk in manifest: {cid}")
            continue
        expected_hash = chunk.content_sha256()
        if item.get("contentSha256") != expected_hash:
            errors.append(f"contentSha256 mismatch for {cid}: guide text changed without rebuilding vectors")
        vec = vectors.get(cid)
        if vec is None:
            errors.append(f"Missing vector in binary for {cid}")
            continue
        norm = math.sqrt(sum(v * v for v in vec))
        if not (0.99 <= norm <= 1.01):
            errors.append(f"Vector for {cid} is not L2-normalized (norm={norm:.5f})")
        if any(not math.isfinite(v) for v in vec):
            errors.append(f"Vector for {cid} contains NaN or Inf")

    return errors


def _compute_onnx_embeddings(
    texts: list[str],
    model_path: Path,
    tokenizer_path: Path,
    max_length: int = 512,
    batch_size: int = 16,
) -> list[list[float]]:
    import numpy as np  # type: ignore[import-not-found]
    import onnxruntime as ort  # type: ignore[import-not-found]
    from tokenizers import Tokenizer  # type: ignore[import-not-found]

    tokenizer = Tokenizer.from_file(str(tokenizer_path))
    pad_id = 1

    session = ort.InferenceSession(str(model_path), providers=["CPUExecutionProvider"])
    input_names = {inp.name for inp in session.get_inputs()}

    results: list[list[float]] = []
    for start in range(0, len(texts), batch_size):
        batch = texts[start : start + batch_size]
        if hasattr(tokenizer, "encode_batch"):
            raw_encodings = tokenizer.encode_batch(batch)
        else:
            raw_encodings = [tokenizer.encode(t) for t in batch]
        trimmed_ids = [list(e.ids)[:max_length] for e in raw_encodings]
        trimmed_masks = [list(e.attention_mask)[:max_length] for e in raw_encodings]
        seq_len = max(len(ids) for ids in trimmed_ids)
        input_ids = np.full((len(batch), seq_len), pad_id, dtype=np.int64)
        attention_mask = np.zeros((len(batch), seq_len), dtype=np.int64)
        for row_idx, (ids, mask) in enumerate(zip(trimmed_ids, trimmed_masks, strict=True)):
            input_ids[row_idx, : len(ids)] = ids
            attention_mask[row_idx, : len(mask)] = mask
        feeds: dict[str, Any] = {
            "input_ids": input_ids,
            "attention_mask": attention_mask,
        }
        if "token_type_ids" in input_names:
            feeds["token_type_ids"] = np.zeros_like(input_ids)
        outputs = session.run(None, feeds)
        token_embeddings = outputs[0]
        mask_expanded = np.expand_dims(attention_mask, axis=-1).astype(np.float32)
        summed = np.sum(token_embeddings * mask_expanded, axis=1)
        counts = np.clip(mask_expanded.sum(axis=1), a_min=1e-9, a_max=None)
        pooled = summed / counts
        norms = np.linalg.norm(pooled, axis=1, keepdims=True)
        norms = np.clip(norms, a_min=1e-12, a_max=None)
        normalized = pooled / norms
        for row in normalized:
            results.append([float(x) for x in row.tolist()])
    return results


def build_bundle(
    guides_dir: Path,
    rag_dir: Path,
    model_path: Path,
    tokenizer_path: Path,
) -> None:
    chunks = load_guide_chunks(guides_dir)
    passage_texts = [PASSAGE_PREFIX + c.passage_text() for c in chunks]
    vectors = _compute_onnx_embeddings(passage_texts, model_path, tokenizer_path)
    if not vectors or len(vectors[0]) != EMBEDDING_DIM:
        raise RuntimeError(f"Expected {EMBEDDING_DIM}-dim embeddings from {MODEL_ID}")

    rag_dir.mkdir(parents=True, exist_ok=True)
    entries = [(c.chunk_id, v) for c, v in zip(chunks, vectors, strict=True)]
    binary_bytes = encode_srag_binary(EMBEDDING_DIM, entries)
    binary_path = rag_dir / BINARY_FILE_NAME
    binary_path.write_bytes(binary_bytes)

    manifest = {
        "formatVersion": FORMAT_VERSION,
        "modelId": MODEL_ID,
        "dimension": EMBEDDING_DIM,
        "queryPrefix": QUERY_PREFIX,
        "passagePrefix": PASSAGE_PREFIX,
        "binaryFile": BINARY_FILE_NAME,
        "binarySha256": hashlib.sha256(binary_bytes).hexdigest(),
        "chunkCount": len(chunks),
        "chunks": [
            {
                "id": c.chunk_id,
                "sourceId": c.source_id,
                "ordinal": c.ordinal,
                "contentSha256": c.content_sha256(),
            }
            for c in chunks
        ],
    }
    manifest_path = rag_dir / MANIFEST_FILE_NAME
    manifest_path.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    print(
        f"Built {len(chunks)} guide chunk vectors ({len(binary_bytes)} bytes) -> {binary_path}"
    )


def main() -> int:
    repo_root = Path(__file__).resolve().parents[3]
    parser = argparse.ArgumentParser(description="Build or verify precomputed RAG guide embeddings.")
    parser.add_argument(
        "--guides-dir",
        type=Path,
        default=repo_root / "content" / "guides" / "guides",
    )
    parser.add_argument(
        "--rag-dir",
        type=Path,
        default=repo_root / "content" / "rag",
    )
    parser.add_argument("--build", action="store_true", help="Recompute vectors using ONNX model")
    parser.add_argument("--model", type=Path, help="Path to multilingual-e5-small ONNX model file")
    parser.add_argument("--tokenizer", type=Path, help="Path to Hugging Face tokenizer.json")
    parser.add_argument("--verify", action="store_true", help="Verify committed bundle against guides")
    args = parser.parse_args()

    if args.build:
        if not args.model or not args.tokenizer:
            parser.error("--build requires --model and --tokenizer")
        build_bundle(args.guides_dir, args.rag_dir, args.model, args.tokenizer)
        return 0

    errors = verify_bundle(args.guides_dir, args.rag_dir)
    if errors:
        for err in errors:
            print(f"ERROR: {err}", file=sys.stderr)
        return 1
    print(f"OK: RAG embeddings bundle verified ({args.rag_dir / MANIFEST_FILE_NAME})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
