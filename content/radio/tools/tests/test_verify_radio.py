#!/usr/bin/env python3
"""Unit tests for content/radio/tools/verify_radio.py."""

from __future__ import annotations

import copy
import hashlib
import importlib.util
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[4]
SCRIPT = REPO_ROOT / "content" / "radio" / "tools" / "verify_radio.py"
CONTENT_ROOT = REPO_ROOT / "content" / "radio"

SNAPSHOT = "Київ та область\nУкраїнське Радіо\nКиїв — 105 FM\nБровари — 92,6 FM\n"


def _load_module():
    spec = importlib.util.spec_from_file_location("verify_radio", SCRIPT)
    assert spec is not None and spec.loader is not None
    module = importlib.util.module_from_spec(spec)
    sys.modules[spec.name] = module
    spec.loader.exec_module(module)
    return module


VERIFY = _load_module()


def sha256_text(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def valid_payload(snapshot: str = SNAPSHOT) -> dict:
    return {
        "schema_version": 1,
        "source": {
            "publisher": "Sample publisher",
            "title": "Sample radio frequencies",
            "url": "https://example.org/frequencies",
            "published_at": "2025-10-22",
            "modified_at": "2026-02-03",
            "retrieved_at": "2026-12-25",
            "snapshot_file": "source-snapshot.txt",
            "snapshot_sha256": sha256_text(snapshot),
            "omitted": [],
        },
        "channels": [{"id": "ukrainske_radio", "name": "Українське Радіо"}],
        "oblasts": [
            {
                "id": "kyiv",
                "name": "Київ та область",
                "center": "Київ",
                "frequencies": [
                    {
                        "channel": "ukrainske_radio",
                        "settlement": "Київ",
                        "frequency_mhz": 105.0,
                        "oblast_center": True,
                    },
                    {
                        "channel": "ukrainske_radio",
                        "settlement": "Бровари",
                        "frequency_mhz": 92.6,
                        "oblast_center": False,
                    },
                ],
            },
        ],
    }


def write_content(root: Path, payload: dict, snapshot: str = SNAPSHOT) -> None:
    root.mkdir(parents=True, exist_ok=True)
    (root / "frequencies.json").write_text(json.dumps(payload, ensure_ascii=False), encoding="utf-8")
    (root / "source-snapshot.txt").write_text(snapshot, encoding="utf-8")


class VerifyRadioTest(unittest.TestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name) / "radio"
        self.addCleanup(self._tmp.cleanup)

    def test_valid_dataset_passes(self) -> None:
        write_content(self.root, valid_payload())
        self.assertEqual([], VERIFY.validate(self.root))

    def test_bundled_content_is_valid(self) -> None:
        self.assertEqual([], VERIFY.validate(CONTENT_ROOT))

    def test_snapshot_checksum_mismatch_fails(self) -> None:
        payload = valid_payload()
        payload["source"]["snapshot_sha256"] = "0" * 64
        write_content(self.root, payload)
        errors = VERIFY.validate(self.root)
        self.assertTrue(any("SHA-256 mismatch" in error for error in errors), errors)

    def test_entry_missing_from_snapshot_fails(self) -> None:
        payload = valid_payload()
        payload["oblasts"][0]["frequencies"].append(
            {
                "channel": "ukrainske_radio",
                "settlement": "Ірпінь",
                "frequency_mhz": 93.8,
                "oblast_center": False,
            },
        )
        write_content(self.root, payload)
        errors = VERIFY.validate(self.root)
        self.assertTrue(any("not found in source snapshot" in error for error in errors), errors)

    def test_unrepresented_snapshot_line_fails_unless_omitted(self) -> None:
        snapshot = SNAPSHOT + "Кривий Ріг — 90, FM\n"
        payload = valid_payload(snapshot)
        write_content(self.root, payload, snapshot)
        errors = VERIFY.validate(self.root)
        self.assertTrue(any("not represented in dataset" in error for error in errors), errors)

        payload["source"]["omitted"] = [
            {"line": "Кривий Ріг — 90, FM", "reason": "Incomplete frequency in the source."},
        ]
        write_content(self.root, payload, snapshot)
        self.assertEqual([], VERIFY.validate(self.root))

    def test_omitted_line_must_exist_in_snapshot(self) -> None:
        payload = valid_payload()
        payload["source"]["omitted"] = [{"line": "Ізюм — 102,5 FM", "reason": "Test."}]
        write_content(self.root, payload)
        errors = VERIFY.validate(self.root)
        self.assertTrue(any("omitted source line is not in the snapshot" in error for error in errors), errors)

    def test_frequency_outside_fm_band_fails(self) -> None:
        payload = valid_payload()
        payload["oblasts"][0]["frequencies"][0]["frequency_mhz"] = 500.5
        write_content(self.root, payload)
        errors = VERIFY.validate(self.root)
        self.assertTrue(any("outside FM band" in error for error in errors), errors)

    def test_oblast_without_ukrainske_radio_fails(self) -> None:
        payload = valid_payload()
        payload["channels"].append({"id": "promin", "name": "Радіо Промінь"})
        for entry in payload["oblasts"][0]["frequencies"]:
            entry["channel"] = "promin"
        write_content(self.root, payload)
        errors = VERIFY.validate(self.root)
        self.assertTrue(any("has no ukrainske_radio frequency" in error for error in errors), errors)

    def test_duplicate_frequency_entry_fails(self) -> None:
        payload = valid_payload()
        duplicate = copy.deepcopy(payload["oblasts"][0]["frequencies"][0])
        payload["oblasts"][0]["frequencies"].append(duplicate)
        write_content(self.root, payload)
        errors = VERIFY.validate(self.root)
        self.assertTrue(any("duplicate frequency entry" in error for error in errors), errors)

    def test_unknown_channel_fails(self) -> None:
        payload = valid_payload()
        payload["oblasts"][0]["frequencies"][1]["channel"] = "unknown"
        write_content(self.root, payload)
        errors = VERIFY.validate(self.root)
        self.assertTrue(any("unknown channel" in error for error in errors), errors)

    def test_dates_must_be_ordered(self) -> None:
        payload = valid_payload()
        payload["source"]["retrieved_at"] = "2025-01-01"
        write_content(self.root, payload)
        errors = VERIFY.validate(self.root)
        self.assertTrue(any("retrieved_at" in error for error in errors), errors)

    def test_emit_copies_dataset_into_radio_asset_dir(self) -> None:
        write_content(self.root, valid_payload())
        out = Path(self._tmp.name) / "assets"
        result = subprocess.run(
            [
                sys.executable,
                str(SCRIPT),
                "--content-root",
                str(self.root),
                "--emit",
                str(out),
            ],
            capture_output=True,
            text=True,
            check=False,
        )
        self.assertEqual(0, result.returncode, result.stderr)
        emitted = json.loads((out / "radio" / "frequencies.json").read_text(encoding="utf-8"))
        self.assertEqual(1, emitted["schema_version"])


if __name__ == "__main__":
    unittest.main()
