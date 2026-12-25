# Precomputed RAG Guide Embeddings

This directory holds the compact build-time vector index for the verified
emergency guides under `content/guides/guides/`, generated with
`intfloat/multilingual-e5-small` (384 dimensions, L2-normalized IEEE 754
float32, little-endian).

## Files

| File | Purpose |
|---|---|
| `guide_embeddings.bin` | `SRAG` v1 binary table mapping chunk IDs (`<guideId>#<ordinal>`) to 384-dim unit vectors |
| `guide_embeddings.json` | Manifest with `modelId`, `dimension`, `binarySha256`, and per-chunk `contentSha256` provenance hashes |
| `eval_questions.json` | Ukrainian evaluation questions mapped to expected guide chunks for top-5 recall verification |
| `tools/build_guide_embeddings.py` | Deterministic build (`--build`) and stdlib-only CI verifier (`--verify`) |

## Rebuild vectors

Model weights are never committed to the repository. To regenerate the
precomputed vectors after editing any verified guide:

```bash
uv venv /tmp/stozhar-e5 && source /tmp/stozhar-e5/bin/activate
uv pip install numpy onnxruntime tokenizers
curl -L -o /tmp/e5-model.onnx \
  https://huggingface.co/intfloat/multilingual-e5-small/resolve/main/onnx/model.onnx
curl -L -o /tmp/e5-tokenizer.json \
  https://huggingface.co/intfloat/multilingual-e5-small/resolve/main/tokenizer.json
python3 content/rag/tools/build_guide_embeddings.py \
  --build --model /tmp/e5-model.onnx --tokenizer /tmp/e5-tokenizer.json
```

## Verify (CI, no ML dependencies)

```bash
python3 content/rag/tools/build_guide_embeddings.py --verify
python3 -m unittest discover -s content/rag/tools/tests -t content/rag/tools
```

## Offline fallback

The downloadable embeddings pack (`model.onnx` + `tokenizer.json`) is
installed separately alongside the local AI model. When that pack is absent,
`:core:rag` automatically runs in `FTS5_ONLY` mode using `rag_chunks_fts`.
