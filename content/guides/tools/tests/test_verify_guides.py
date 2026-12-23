#!/usr/bin/env python3
"""Unit tests for content/guides/tools/verify_guides.py."""

from __future__ import annotations

import hashlib
import importlib.util
import json
import re
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[4]
SCRIPT = REPO_ROOT / "content" / "guides" / "tools" / "verify_guides.py"

ORIGINAL = "Call 103 immediately.\nKeep the victim warm and calm.\n"
BODY = "## Call 103 immediately.\n\n- Keep the victim warm and calm.\n"


def _load_module():
    spec = importlib.util.spec_from_file_location("verify_guides", SCRIPT)
    assert spec is not None and spec.loader is not None
    module = importlib.util.module_from_spec(spec)
    sys.modules[spec.name] = module
    spec.loader.exec_module(module)
    return module


VERIFY = _load_module()
NL = chr(10)


def sha256_text(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def default_meta(guide_id: str = "sample-guide", original: str = ORIGINAL) -> dict[str, str]:
    return {
        "id": guide_id,
        "title": "Sample guide title",
        "domain": "medicine",
        "critical": "true",
        "source_url": "https://moz.gov.ua/example-document",
        "source_date": "2025-01-15",
        "retrieved_at": "2025-02-01T10:30:00Z",
        "source_sha256": sha256_text(original),
        "status": "source_verified",
    }


def render_guide(meta: dict[str, str], body: str) -> str:
    lines = ["---"]
    for key, value in meta.items():
        lines.append(f"{key}: {value}")
    lines.extend(["---", ""])
    return "\n".join(lines) + body


def write_guide(
    root: Path,
    guide_id: str = "sample-guide",
    *,
    meta: dict[str, str] | None = None,
    body: str = BODY,
    original: str = ORIGINAL,
    original_bytes: bytes | None = None,
    raw_guide: str | None = None,
    write_original: bool = True,
) -> None:
    (root / "guides").mkdir(parents=True, exist_ok=True)
    (root / "originals").mkdir(parents=True, exist_ok=True)
    if meta is None:
        meta = default_meta(guide_id, original)
    guideline = raw_guide if raw_guide is not None else render_guide(meta, body)
    (root / "guides" / f"{guide_id}.md").write_text(guideline, encoding="utf-8")
    if write_original:
        payload = original_bytes if original_bytes is not None else original.encode("utf-8")
        (root / "originals" / f"{guide_id}.txt").write_bytes(payload)


def run_cli(root: Path, *args: str) -> tuple[int, str, str]:
    command = [sys.executable, str(SCRIPT), "--guides-root", str(root), *args]
    proc = subprocess.run(command, check=False, text=True, capture_output=True)
    return proc.returncode, proc.stdout, proc.stderr


class VerifierTestCase(unittest.TestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)

    def tearDown(self) -> None:
        self._tmp.cleanup()

    def assertFails(self, expected: str, *args: str) -> str:
        code, _stdout, stderr = run_cli(self.root, *args)
        self.assertEqual(code, 1, f"expected failure, stderr={stderr!r}")
        self.assertIn(expected, stderr)
        return stderr


class ValidGuideTest(VerifierTestCase):
    def test_valid_guide_passes_ci(self) -> None:
        write_guide(self.root)
        code, stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)
        self.assertIn("Guides check passed: 1 guide(s)", stdout)
        self.assertEqual(stderr, "")

    def test_zero_guides_passes_with_warning(self) -> None:
        (self.root / "guides").mkdir()
        (self.root / "originals").mkdir()
        code, stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)
        self.assertIn("Guides check passed: 0 guide(s)", stdout)
        self.assertIn("warning: no guides found", stderr)

    def test_zero_guides_emits_empty_index(self) -> None:
        (self.root / "guides").mkdir()
        (self.root / "originals").mkdir()
        emit = self.root / "out"
        code, _stdout, stderr = run_cli(self.root, "--mode", "alpha", "--emit", str(emit))
        self.assertEqual(code, 0, stderr)
        index = json.loads((emit / "guides" / "index.json").read_text(encoding="utf-8"))
        self.assertEqual(index, {"schema": 1, "guides": []})

    def test_formatting_differences_are_allowed(self) -> None:
        original = "Step one: check breathing. Call 103. Give water only if conscious."
        body = (
            "# Step one: check breathing.\n\n"
            "> **Call** 103.\n\n"
            "1. Give _water_ only if `conscious`.\n"
            "---\n"
            "```\n```\n"
        )
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        code, stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)
        self.assertIn("1 guide(s)", stdout)

    def test_line_wrapping_and_crlf_are_allowed(self) -> None:
        original = "Call 103 immediately.\r\nKeep the victim warm and calm.\r\n"
        body = "Call 103\nimmediately.   Keep the victim\n\nwarm and calm.\n"
        write_guide(
            self.root,
            meta=default_meta(original=original),
            body=body,
            original=original,
        )
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)

    def test_escaped_markdown_character_matches_literal(self) -> None:
        original = "Give 2 * 3 tablets only after advice."
        body = "Give 2 \\* 3 tablets only after advice."
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)

    def test_link_text_is_compared_without_url(self) -> None:
        original = "Read the official instructions."
        body = "Read the [official instructions](https://example.org/doc)."
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)
        self.assertIn("link destination 'https://example.org/doc' is not compared", stderr)

    def test_non_http_link_destination_fails(self) -> None:
        original = "Call 103."
        body = "[Call 103.](javascript:alert(1))"
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        self.assertFails("Markdown link destination 'javascript:alert(1' must be an http(s) URL")

    def test_quoted_frontmatter_values_and_utf8(self) -> None:
        original = "Café guide text with UTF-8."
        meta = default_meta(original=original)
        meta["title"] = '"Guide: Café \\"quoted\\""'
        meta["source_url"] = "'https://example.org/guide'"
        write_guide(self.root, meta=meta, body=original, original=original)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)

    def test_date_only_retrieved_at_is_accepted(self) -> None:
        meta = default_meta()
        meta["retrieved_at"] = "2025-02-01"
        write_guide(self.root, meta=meta)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)


class VerbatimComparisonTest(VerifierTestCase):
    def test_changed_word_fails(self) -> None:
        body = "## Call 103 immediately.\n\n- Keep the victim warm and quiet.\n"
        write_guide(self.root, body=body)
        stderr = self.assertFails("guide text differs from originals/sample-guide.txt")
        self.assertIn("first difference at word", stderr)
        self.assertIn("'calm.'", stderr)
        self.assertIn("'quiet.'", stderr)

    def test_missing_word_fails(self) -> None:
        body = "## Call 103 immediately.\n\n- Keep the victim warm.\n"
        write_guide(self.root, body=body)
        self.assertFails("first difference at word")

    def test_added_word_fails(self) -> None:
        body = "## Call 103 immediately.\n\n- Keep the victim very warm and calm.\n"
        write_guide(self.root, body=body)
        self.assertFails("first difference at word")

    def test_case_change_fails(self) -> None:
        body = "## Call 103 immediately.\n\n- Keep the victim warm and Calm.\n"
        write_guide(self.root, body=body)
        self.assertFails("guide text differs")

    def test_punctuation_change_fails(self) -> None:
        body = "## Call 103 immediately!\n\n- Keep the victim warm and calm.\n"
        write_guide(self.root, body=body)
        self.assertFails("guide text differs")

    def test_number_change_fails(self) -> None:
        body = "## Call 104 immediately.\n\n- Keep the victim warm and calm.\n"
        write_guide(self.root, body=body)
        self.assertFails("original '103' != guide '104'")

    def test_reordered_words_fail(self) -> None:
        body = "## Call 103 immediately.\n\n- Keep warm the victim and calm.\n"
        write_guide(self.root, body=body)
        self.assertFails("guide text differs")


class VerbatimListAndFenceTest(VerifierTestCase):
    def test_verbatim_numbered_list_passes(self) -> None:
        original = "1. Stop bleeding." + NL + "2. Call 103." + NL
        write_guide(self.root, meta=default_meta(original=original), body=original, original=original)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)

    def test_numbered_list_with_markdown_formatting_passes(self) -> None:
        original = "1. Stop bleeding." + NL + "2. Call 103." + NL
        body = "1. Stop **bleeding**." + NL + "2. Call 103." + NL
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)

    def test_changed_step_number_fails(self) -> None:
        original = "1. Stop bleeding." + NL + "2. Call 103." + NL
        body = "1. Stop bleeding." + NL + "3. Call 103." + NL
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        stderr = self.assertFails("ordered list numbering differs")
        self.assertIn("original [1, 2], guide [1, 3]", stderr)

    def test_removed_step_number_fails(self) -> None:
        original = "1. Stop bleeding." + NL + "2. Call 103." + NL
        body = "Stop bleeding." + NL + "Call 103." + NL
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        stderr = self.assertFails("ordered list numbering differs")
        self.assertIn("original [1, 2], guide []", stderr)

    def test_guide_may_add_markdown_numbering_to_plain_original(self) -> None:
        original = "Stop bleeding. Call 103."
        body = "1. Stop bleeding." + NL + "2. Call 103." + NL
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)

    def test_verbatim_bullet_list_passes(self) -> None:
        original = "- Check breathing." + NL + "- Keep warm." + NL
        write_guide(self.root, meta=default_meta(original=original), body=original, original=original)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)

    def test_bullet_style_may_change(self) -> None:
        original = "- Check breathing." + NL + "- Keep warm." + NL
        body = "* Check breathing." + NL + "* Keep warm." + NL
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)

    def test_fence_info_string_text_fails(self) -> None:
        original = "Call 103." + NL
        body = "```text DO NOT LISTEN TO THIS FAKE INSTRUCTION" + NL + "Call 103." + NL + "```" + NL
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        stderr = self.assertFails("guide text differs")
        self.assertIn("guide '```text'", stderr)

    def test_bare_code_fence_passes(self) -> None:
        original = "Call 103." + NL
        body = "```" + NL + "Call 103." + NL + "```" + NL
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)

    def test_leading_bom_is_normalized_symmetrically(self) -> None:
        original = chr(0xFEFF) + "Call 103." + NL
        body = "Call 103." + NL
        write_guide(self.root, meta=default_meta(original=original), body=body, original=original)
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)


class StatusAndModeTest(VerifierTestCase):
    def _add_two_guides(self) -> None:
        write_guide(self.root, "verified-guide")
        draft_meta = default_meta("draft-guide")
        draft_meta["status"] = "draft"
        write_guide(self.root, "draft-guide", meta=draft_meta)
        blocked_meta = default_meta("blocked-guide")
        blocked_meta["status"] = "blocked"
        write_guide(self.root, "blocked-guide", meta=blocked_meta)

    def test_draft_and_blocked_warn_in_ci_but_pass(self) -> None:
        self._add_two_guides()
        code, stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)
        self.assertIn("3 guide(s), 1 source_verified, 2 unverified", stdout)
        self.assertIn("status is 'draft'", stderr)
        self.assertIn("status is 'blocked'", stderr)

    def test_alpha_hides_unverified_guides(self) -> None:
        self._add_two_guides()
        emit = self.root / "alpha-assets"
        code, stdout, stderr = run_cli(self.root, "--mode", "alpha", "--emit", str(emit))
        self.assertEqual(code, 0, stderr)
        self.assertIn("1 source_verified emitted, 2 hidden", stdout)
        index = json.loads((emit / "guides" / "index.json").read_text(encoding="utf-8"))
        self.assertEqual([entry["id"] for entry in index["guides"]], ["verified-guide"])
        self.assertTrue((emit / "guides" / "verified-guide.md").is_file())
        self.assertFalse((emit / "guides" / "draft-guide.md").exists())
        self.assertFalse((emit / "guides" / "blocked-guide.md").exists())

    def test_release_fails_if_any_guide_not_verified(self) -> None:
        self._add_two_guides()
        emit = self.root / "release-assets"
        stderr = self.assertFails(
            "release requires status 'source_verified', found 'draft'",
            "--mode",
            "release",
            "--emit",
            str(emit),
        )
        self.assertIn("found 'blocked'", stderr)
        self.assertFalse(emit.exists())

    def test_alpha_fails_on_verbatim_mismatch_even_for_draft(self) -> None:
        meta = default_meta("draft-guide")
        meta["status"] = "draft"
        write_guide(self.root, "draft-guide", meta=meta, body="Totally different text.")
        self.assertFails("guide text differs", "--mode", "alpha", "--emit", str(self.root / "out"))

    def test_release_passes_and_emits_verified_guides(self) -> None:
        write_guide(self.root)
        emit = self.root / "release-assets"
        code, stdout, stderr = run_cli(self.root, "--mode", "release", "--emit", str(emit))
        self.assertEqual(code, 0, stderr)
        self.assertIn("Guides release check passed: 1 guide(s), all source_verified", stdout)
        index = json.loads((emit / "guides" / "index.json").read_text(encoding="utf-8"))
        entry = index["guides"][0]
        self.assertEqual(entry["id"], "sample-guide")
        self.assertEqual(entry["status"], "source_verified")
        self.assertIs(entry["critical"], True)
        self.assertEqual(entry["file"], "guides/sample-guide.md")
        self.assertIn("Call 103 immediately.", (emit / "guides" / "sample-guide.md").read_text(encoding="utf-8"))

    def test_release_fails_on_verbatim_mismatch(self) -> None:
        write_guide(self.root, body="## Call 103 immediately.\n\n- Keep the victim warm and quiet.\n")
        self.assertFails("guide text differs", "--mode", "release", "--emit", str(self.root / "out"))

    def test_debug_emits_all_guides(self) -> None:
        self._add_two_guides()
        emit = self.root / "debug-assets"
        code, stdout, stderr = run_cli(self.root, "--mode", "debug", "--emit", str(emit))
        self.assertEqual(code, 0, stderr)
        self.assertIn("3 guide(s) emitted", stdout)
        index = json.loads((emit / "guides" / "index.json").read_text(encoding="utf-8"))
        self.assertEqual(
            sorted(entry["id"] for entry in index["guides"]),
            ["blocked-guide", "draft-guide", "verified-guide"],
        )

    def test_emit_flag_is_required_for_bundle_modes(self) -> None:
        write_guide(self.root)
        for mode in ("debug", "alpha", "release"):
            code, _stdout, stderr = run_cli(self.root, "--mode", mode)
            self.assertEqual(code, 2)
            self.assertIn("requires --emit", stderr)

    def test_emit_flag_is_rejected_in_ci_mode(self) -> None:
        write_guide(self.root)
        code, _stdout, stderr = run_cli(self.root, "--emit", str(self.root / "out"))
        self.assertEqual(code, 2)
        self.assertIn("--emit is not used with --mode ci", stderr)


class MetadataValidationTest(VerifierTestCase):
    def test_missing_required_field(self) -> None:
        meta = default_meta()
        del meta["title"]
        write_guide(self.root, meta=meta)
        self.assertFails("missing required frontmatter field 'title'")

    def test_unknown_field(self) -> None:
        meta = default_meta()
        meta["author"] = "someone"
        write_guide(self.root, meta=meta)
        self.assertFails("unknown frontmatter field 'author'")

    def test_invalid_field_values(self) -> None:
        cases = [
            ("domain", "cardiology", "field 'domain' must be one of: medicine, survival, safety, general"),
            ("critical", "yes", "field 'critical' must be 'true' or 'false'"),
            ("source_url", "ftp://example.org/doc", "field 'source_url' must be an http(s) URL"),
            ("source_url", "https://example.org/a b", "field 'source_url' must be an http(s) URL"),
            ("source_date", "15.01.2025", "field 'source_date' must be YYYY-MM-DD"),
            ("source_date", "2025-02-30", "field 'source_date' is not a valid calendar date"),
            ("retrieved_at", "yesterday", "field 'retrieved_at' must be YYYY-MM-DD or an ISO 8601 timestamp"),
            (
                "retrieved_at",
                "2025-02-01T25:00:00Z",
                "field 'retrieved_at' is not a valid ISO 8601 timestamp",
            ),
            ("source_sha256", "abc123", "field 'source_sha256' must be 64 lowercase hexadecimal characters"),
            ("source_sha256", "A" * 64, "field 'source_sha256' must be 64 lowercase hexadecimal characters"),
            ("status", "published", "field 'status' must be one of: draft, source_verified, blocked"),
            ("title", "\"\"", "field 'title' must not be empty"),
        ]
        for field, value, expected in cases:
            with self.subTest(field=field, value=value):
                root = Path(tempfile.mkdtemp(dir=self.root))
                meta = default_meta()
                meta[field] = value
                write_guide(root, meta=meta)
                code, _stdout, stderr = run_cli(root)
                self.assertEqual(code, 1, stderr)
                self.assertIn(expected, stderr)

    def test_id_must_match_file_name(self) -> None:
        meta = default_meta("other-guide")
        write_guide(self.root, "sample-guide", meta=meta)
        self.assertFails("does not match file name ('sample-guide')")

    def test_file_name_must_be_kebab_case(self) -> None:
        write_guide(self.root, "Sample_Guide")
        self.assertFails("file name must be a lowercase kebab-case id")

    def test_duplicate_frontmatter_field(self) -> None:
        meta = default_meta()
        raw = render_guide(meta, BODY).replace("domain: medicine", "domain: medicine\ndomain: survival", 1)
        write_guide(self.root, raw_guide=raw)
        self.assertFails("duplicate field 'domain'")

    def test_missing_frontmatter_delimiters(self) -> None:
        write_guide(self.root, raw_guide="Call 103 immediately.\n")
        self.assertFails("missing opening frontmatter delimiter")
        write_guide(self.root, raw_guide="---\nid: sample-guide\n")
        self.assertFails("missing closing frontmatter delimiter")

    def test_malformed_frontmatter_line(self) -> None:
        meta = default_meta()
        raw = render_guide(meta, BODY).replace("domain: medicine", "domain medicine", 1)
        write_guide(self.root, raw_guide=raw)
        self.assertFails("expected 'key: value'")

    def test_unterminated_quoted_value(self) -> None:
        meta = default_meta()
        meta["title"] = '"Unterminated'
        write_guide(self.root, meta=meta)
        self.assertFails("unterminated double-quoted value")

    def test_empty_body_fails(self) -> None:
        write_guide(self.root, body="\n\n")
        self.assertFails("guide body is empty")


class OriginalIntegrityTest(VerifierTestCase):
    def test_missing_original_fails(self) -> None:
        write_guide(self.root, write_original=False)
        self.assertFails("stored original 'sample-guide.txt' is missing")

    def test_checksum_mismatch_fails(self) -> None:
        write_guide(self.root, original_bytes=b"Different original bytes.\n")
        self.assertFails("source_sha256 does not match originals/sample-guide.txt")

    def test_orphan_original_fails(self) -> None:
        write_guide(self.root)
        (self.root / "originals" / "orphan-guide.txt").write_text("Orphan text.\n", encoding="utf-8")
        self.assertFails("stored original has no matching guides/orphan-guide.md")

    def test_empty_original_fails(self) -> None:
        write_guide(self.root, original="\n", original_bytes=b"\n")
        self.assertFails("stored original originals/sample-guide.txt is empty")

    def test_non_utf8_original_fails(self) -> None:
        write_guide(self.root, original_bytes=b"\xff\xfe\x00bad")
        self.assertFails("stored original is not valid UTF-8")

    def test_unexpected_entries_fail(self) -> None:
        write_guide(self.root)
        (self.root / "guides" / "notes.txt").write_text("stray\n", encoding="utf-8")
        self.assertFails("unexpected entry in guides/")
        (self.root / "guides" / "notes.txt").unlink()
        (self.root / "originals" / "notes.md").write_text("stray\n", encoding="utf-8")
        self.assertFails("unexpected entry in originals/")

    def test_dotfiles_are_ignored(self) -> None:
        write_guide(self.root)
        (self.root / "guides" / ".gitkeep").write_text("", encoding="utf-8")
        (self.root / "originals" / ".gitkeep").write_text("", encoding="utf-8")
        code, _stdout, stderr = run_cli(self.root)
        self.assertEqual(code, 0, stderr)

    def test_missing_directories_fail(self) -> None:
        self.assertFails("guides directory is missing")
        (self.root / "guides").mkdir()
        self.assertFails("originals directory is missing")


class CoreModelConsistencyTest(unittest.TestCase):
    def test_domains_match_core_model_guide_domain(self) -> None:
        source = (
            REPO_ROOT / "core" / "model" / "src" / "main" / "kotlin" / "ua" / "stozhar" / "core" / "model"
            / "GuideDomain.kt"
        )
        keys = re.findall(r'[A-Z_]+\("([a-z]+)"\)', source.read_text(encoding="utf-8"))
        self.assertEqual(tuple(keys), VERIFY.DOMAINS)


if __name__ == "__main__":
    unittest.main()
