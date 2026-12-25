import hashlib
import json
import tempfile
import unittest
from pathlib import Path

import build_guide_embeddings as mod


class BuildGuideEmbeddingsTest(unittest.TestCase):
    def test_chunking_tracks_nested_heading_paths(self) -> None:
        md = """---
id: test-guide
title: Тестовий гайд
domain: safety
critical: true
---
Вступний текст.

## Основний розділ

### Підрозділ А
Текст А.

### Підрозділ Б
Текст Б.
"""
        chunks = mod.chunk_guide("test-guide", "Тестовий гайд", "safety", True, md)
        self.assertEqual(len(chunks), 3)
        self.assertEqual(chunks[0].heading, "")
        self.assertEqual(chunks[0].heading_path, "")
        self.assertEqual(chunks[1].heading, "Підрозділ А")
        self.assertEqual(chunks[1].heading_path, "Основний розділ > Підрозділ А")
        self.assertEqual(chunks[2].heading, "Підрозділ Б")
        self.assertEqual(chunks[2].heading_path, "Основний розділ > Підрозділ Б")
        self.assertEqual([c.chunk_id for c in chunks], ["test-guide#0", "test-guide#1", "test-guide#2"])

    def test_srag_binary_round_trip(self) -> None:
        vec_a = mod.l2_normalize([1.0, 2.0, 3.0, 4.0])
        vec_b = mod.l2_normalize([-1.0, 0.5, 0.0, 2.0])
        raw = mod.encode_srag_binary(4, [("a#0", vec_a), ("b#1", vec_b)])
        dim, decoded = mod.decode_srag_binary(raw)
        self.assertEqual(dim, 4)
        self.assertEqual(list(decoded.keys()), ["a#0", "b#1"])
        for expected, actual in zip(vec_a, decoded["a#0"], strict=True):
            self.assertAlmostEqual(expected, actual, places=6)

    def test_verify_bundle_detects_modified_guide_text(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            guides_dir = tmp_path / "guides"
            rag_dir = tmp_path / "rag"
            guides_dir.mkdir()
            rag_dir.mkdir()

            guide_file = guides_dir / "sample.md"
            guide_file.write_text(
                "---\nid: sample\ntitle: Sample\ndomain: medicine\ncritical: true\n---\n\n## Step 1\nOriginal text.\n",
                encoding="utf-8",
            )
            chunks = mod.load_guide_chunks(guides_dir)
            vec = mod.l2_normalize([1.0] * mod.EMBEDDING_DIM)
            binary_bytes = mod.encode_srag_binary(mod.EMBEDDING_DIM, [(c.chunk_id, vec) for c in chunks])
            (rag_dir / mod.BINARY_FILE_NAME).write_bytes(binary_bytes)
            manifest = {
                "formatVersion": mod.FORMAT_VERSION,
                "modelId": mod.MODEL_ID,
                "dimension": mod.EMBEDDING_DIM,
                "queryPrefix": mod.QUERY_PREFIX,
                "passagePrefix": mod.PASSAGE_PREFIX,
                "binaryFile": mod.BINARY_FILE_NAME,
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
            (rag_dir / mod.MANIFEST_FILE_NAME).write_text(json.dumps(manifest), encoding="utf-8")

            self.assertEqual(mod.verify_bundle(guides_dir, rag_dir), [])

            # Modify a single word and confirm verification catches the stale vector.
            guide_file.write_text(
                "---\nid: sample\ntitle: Sample\ndomain: medicine\ncritical: true\n---\n\n## Step 1\nChanged text.\n",
                encoding="utf-8",
            )
            errors = mod.verify_bundle(guides_dir, rag_dir)
            self.assertTrue(any("contentSha256 mismatch" in err for err in errors))


if __name__ == "__main__":
    unittest.main()
