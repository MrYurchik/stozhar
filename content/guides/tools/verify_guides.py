#!/usr/bin/env python3
"""Verify Stozhar emergency guides: frontmatter, stored originals and verbatim text.

The tool is the single implementation of the guide format gate (APP-403). It is
run by ``scripts/check.sh`` (CI), by the ``:feature:guides`` Gradle tasks that
generate the in-APK guide assets, and directly by contributors:

    python3 content/guides/tools/verify_guides.py --mode ci
    python3 content/guides/tools/verify_guides.py --mode alpha --emit <dir>
    python3 content/guides/tools/verify_guides.py --mode release --emit <dir>

Modes:
    ci       Validate metadata, original checksums and verbatim text for every
             guide. Unverified statuses (draft, blocked) are reported as
             warnings and do not fail the check.
    debug    Same validation as ``ci``; emit every guide to ``--emit``.
    alpha    Same validation as ``ci``; emit only ``source_verified`` guides so
             unverified guides are hidden from alpha builds.
    release  Same validation plus every guide must have status
             ``source_verified``; emit all guides.

A guide is a Markdown file ``guides/<id>.md`` with YAML frontmatter and a body
that is a verbatim copy of ``originals/<id>.txt``. Only formatting differences
(whitespace, line wrapping and the Markdown syntax listed in ``README.md``) are
allowed; any word, number, punctuation or case difference fails the check.
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import re
import shutil
import sys
from dataclasses import dataclass, field
from pathlib import Path
from urllib.parse import urlsplit

REQUIRED_FIELDS = (
    "id",
    "title",
    "domain",
    "critical",
    "source_url",
    "source_date",
    "retrieved_at",
    "source_sha256",
    "status",
)
ALLOWED_FIELDS = frozenset(REQUIRED_FIELDS)

# Must match the keys of ua.stozhar.core.model.GuideDomain (:core:model).
DOMAINS = ("medicine", "survival", "safety", "general")
STATUSES = ("draft", "source_verified", "blocked")
EMITTABLE_STATUSES = ("source_verified",)

ID_RE = re.compile(r"^[a-z0-9]+(?:-[a-z0-9]+)*$")
SHA256_RE = re.compile(r"^[0-9a-f]{64}$")
DATE_RE = re.compile(r"^\d{4}-\d{2}-\d{2}$")
TIMESTAMP_RE = re.compile(
    r"^\d{4}-\d{2}-\d{2}(?:[T ]\d{2}:\d{2}(?::\d{2}(?:\.\d+)?)?(?:Z|[+-]\d{2}:\d{2})?)?$",
)
FIELD_LINE_RE = re.compile(r"^([A-Za-z_][A-Za-z0-9_]*):(?:[ \t]*(.*))?$")

# Markdown formatting that is allowed to differ from the stored original.
_HEADING_RE = re.compile(r"^#{1,6}[ \t]+")
_BLOCKQUOTE_RE = re.compile(r"^>[ \t]?")
_BULLET_RE = re.compile(r"^[-*+][ \t]+")
_ORDERED_RE = re.compile(r"^(\d{1,9})[.)][ \t]+")
_BLOCK_PREFIX_RES = (
    _HEADING_RE,
    _BLOCKQUOTE_RE,
    _BULLET_RE,
    _ORDERED_RE,
)
# Block markers allowed before an ordered list marker (e.g. "> 1. Step").
_OUTER_PREFIX_RES = (_HEADING_RE, _BLOCKQUOTE_RE, _BULLET_RE)
_HORIZONTAL_RULE_RE = re.compile(r"^[ \t]*([-*_])(?:[ \t]*\1){2,}[ \t]*$")
# Only a bare fence delimiter is formatting. Any info string after the
# delimiter (for example "```text ...") is compared as guide text so it cannot
# smuggle instructions or prose past the verbatim check.
_FENCE_RE = re.compile(r"^[ \t]*(?:```+|~~~+)[ \t]*$")
_ESCAPE_RE = re.compile(r"\\([!\"#$%&'()*+,\-./:;<=>?@\[\\\]^_`{|}~])")
_ESCAPE_PLACEHOLDER_RE = re.compile("\ue000(\\d+)\ue001")
_LINK_RE = re.compile(r"!?\[([^\]\n]+)\]\(([^)\n]*)\)")
_INLINE_RES = (
    _LINK_RE,
    re.compile(r"`([^`\n]+)`"),
    re.compile(r"\*\*(?=\S)(.+?)(?<=\S)\*\*", re.DOTALL),
    re.compile(r"__(?=\S)(.+?)(?<=\S)__", re.DOTALL),
    re.compile(r"(?<!\*)\*(?=\S)(.+?)(?<=\S)\*(?!\*)", re.DOTALL),
    re.compile(r"(?<!_)_(?=\S)(.+?)(?<=\S)_(?!_)", re.DOTALL),
)


@dataclass
class Guide:
    """A parsed guide file and its metadata."""

    guide_id: str
    path: Path
    raw_text: str
    meta: dict[str, str]
    body: str


@dataclass
class Report:
    """Result of a verification run."""

    guides: list[Guide] = field(default_factory=list)
    errors: list[str] = field(default_factory=list)
    warnings: list[str] = field(default_factory=list)


def normalize_newlines(text: str) -> str:
    """Normalize CRLF and CR line endings to LF."""
    return text.replace("\r\n", "\n").replace("\r", "\n")


def collapse_whitespace(text: str) -> str:
    """Collapse every whitespace run to one space and trim the ends."""
    return " ".join(text.split())


def _protect_escapes(text: str) -> tuple[str, list[str]]:
    saved: list[str] = []

    def replace(match: re.Match[str]) -> str:
        saved.append(match.group(1))
        return f"\ue000{len(saved) - 1}\ue001"

    return _ESCAPE_RE.sub(replace, text), saved


def _restore_escapes(text: str, saved: list[str]) -> str:
    return _ESCAPE_PLACEHOLDER_RE.sub(lambda m: saved[int(m.group(1))], text)


def _strip_block_prefixes(line: str) -> str:
    """Strip allowed Markdown block markers (headings, quotes, lists) from a line."""
    stripped = line.lstrip(" \t")
    previous = None
    while stripped != previous:
        previous = stripped
        for prefix_re in _BLOCK_PREFIX_RES:
            stripped = prefix_re.sub("", stripped, count=1)
    return stripped


def ordered_list_numbers(text: str) -> list[int]:
    """Return ordered-list marker numbers found at line starts.

    Outer block markers (heading, blockquote, bullet) are skipped before the
    ``\\d+[.)]`` marker is matched. Used to keep original step numbers part of
    the verbatim comparison instead of stripping them as pure formatting.
    """
    numbers: list[int] = []
    for raw_line in normalize_newlines(text).split("\n"):
        line = raw_line.lstrip(" \t")
        previous = None
        while line != previous:
            previous = line
            for prefix_re in _OUTER_PREFIX_RES:
                line = prefix_re.sub("", line, count=1)
        match = _ORDERED_RE.match(line)
        if match is not None:
            numbers.append(int(match.group(1)))
    return numbers


def normalize_markdown(text: str) -> str:
    """Strip allowed Markdown formatting and collapse whitespace.

    Only structural Markdown markers are stripped, never words or punctuation.
    A leading UTF-8 BOM is ignored. The result is the exact word sequence of
    the guide body with block prefixes removed (the same removal is applied to
    the stored original so verbatim numbered and bulleted lists compare equal).
    """
    text = normalize_newlines(text)
    if text.startswith("\ufeff"):
        text = text[1:]
    protected, saved = _protect_escapes(text)

    lines: list[str] = []
    for line in protected.split("\n"):
        if _HORIZONTAL_RULE_RE.match(line) or _FENCE_RE.match(line):
            continue
        lines.append(_strip_block_prefixes(line))
    protected = "\n".join(lines)

    for _ in range(8):
        updated = protected
        for inline_re in _INLINE_RES:
            updated = inline_re.sub(r"\1", updated)
        if updated == protected:
            break
        protected = updated

    protected = _restore_escapes(protected, saved)
    return collapse_whitespace(protected)


def normalize_original(text: str) -> str:
    """Normalize line endings, whitespace and allowed block markers.

    Block markers are stripped symmetrically with ``normalize_markdown`` so an
    exact verbatim copy of a numbered or bulleted original compares equal to
    its Markdown form. Ordered-list numbering is checked separately by
    ``ordered_list_numbers`` so changed step numbers still fail.
    """
    text = normalize_newlines(text)
    if text.startswith("\ufeff"):
        text = text[1:]
    lines = [_strip_block_prefixes(line) for line in text.split("\n")]
    return collapse_whitespace("\n".join(lines))


def _parse_frontmatter_value(raw: str) -> tuple[str | None, str | None]:
    """Parse one scalar YAML value; return (value, error)."""
    value = raw.strip()
    if value == "":
        return None, "value is empty"
    if value.startswith('"'):
        if len(value) < 2 or not value.endswith('"'):
            return None, "unterminated double-quoted value"
        body = value[1:-1]
        result: list[str] = []
        index = 0
        escapes = {'"': '"', "\\": "\\", "n": "\n", "t": "\t"}
        while index < len(body):
            char = body[index]
            if char == "\\":
                if index + 1 >= len(body) or body[index + 1] not in escapes:
                    return None, "unsupported escape in double-quoted value"
                result.append(escapes[body[index + 1]])
                index += 2
                continue
            if char == '"':
                return None, "unescaped quote in double-quoted value"
            result.append(char)
            index += 1
        return "".join(result), None
    if value.startswith("'"):
        if len(value) < 2 or not value.endswith("'"):
            return None, "unterminated single-quoted value"
        body = value[1:-1]
        result = []
        index = 0
        while index < len(body):
            if body[index] == "'":
                if index + 1 < len(body) and body[index + 1] == "'":
                    result.append("'")
                    index += 2
                    continue
                return None, "unescaped quote in single-quoted value"
            result.append(body[index])
            index += 1
        return "".join(result), None
    return value, None


def parse_guide_text(text: str) -> tuple[dict[str, str] | None, str | None, str | None]:
    """Split a guide into frontmatter metadata and body.

    Returns (metadata, body, error).
    """
    if text.startswith("\ufeff"):
        text = text[1:]
    normalized = normalize_newlines(text)
    lines = normalized.split("\n")
    if not lines or lines[0].strip() != "---":
        return None, None, "missing opening frontmatter delimiter '---'"
    closing = None
    for index in range(1, len(lines)):
        if lines[index].strip() == "---":
            closing = index
            break
    if closing is None:
        return None, None, "missing closing frontmatter delimiter '---'"

    meta: dict[str, str] = {}
    for offset, line in enumerate(lines[1:closing], start=2):
        if line.strip() == "":
            continue
        match = FIELD_LINE_RE.match(line)
        if match is None:
            return None, None, f"frontmatter line {offset}: expected 'key: value'"
        key = match.group(1)
        if key in meta:
            return None, None, f"frontmatter line {offset}: duplicate field '{key}'"
        value, error = _parse_frontmatter_value(match.group(2) or "")
        if error is not None or value is None:
            return None, None, f"frontmatter line {offset} ({key}): {error or 'invalid value'}"
        meta[key] = value
    body = "\n".join(lines[closing + 1 :])
    return meta, body, None


def _validate_date(value: str, *, allow_timestamp: bool) -> str | None:
    if DATE_RE.match(value):
        try:
            dt.date.fromisoformat(value)
        except ValueError:
            return "is not a valid calendar date"
        return None
    if allow_timestamp and TIMESTAMP_RE.match(value):
        candidate = value.replace("Z", "+00:00") if value.endswith("Z") else value
        try:
            dt.datetime.fromisoformat(candidate)
        except ValueError:
            return "is not a valid ISO 8601 timestamp"
        return None
    expected = "YYYY-MM-DD or an ISO 8601 timestamp" if allow_timestamp else "YYYY-MM-DD"
    return f"must be {expected}"


def validate_metadata(
    meta: dict[str, str],
    guide_id: str,
    source: str,
) -> list[str]:
    """Validate frontmatter fields; return a list of error messages."""
    errors: list[str] = []
    prefix = f"{source}: "

    for key in REQUIRED_FIELDS:
        if key not in meta:
            errors.append(prefix + f"missing required frontmatter field '{key}'")
    for key in sorted(meta):
        if key not in ALLOWED_FIELDS:
            errors.append(prefix + f"unknown frontmatter field '{key}'")

    if "id" in meta:
        if not ID_RE.match(meta["id"]):
            errors.append(
                prefix + "field 'id' must be lowercase letters and digits separated by single hyphens",
            )
        elif meta["id"] != guide_id:
            errors.append(prefix + f"field 'id' ('{meta['id']}') does not match file name ('{guide_id}')")
    if "title" in meta and meta["title"].strip() == "":
        errors.append(prefix + "field 'title' must not be empty")
    if "title" in meta and "\n" in meta["title"]:
        errors.append(prefix + "field 'title' must be a single line")
    if "domain" in meta and meta["domain"] not in DOMAINS:
        errors.append(prefix + f"field 'domain' must be one of: {', '.join(DOMAINS)}")
    if "critical" in meta and meta["critical"] not in ("true", "false"):
        errors.append(prefix + "field 'critical' must be 'true' or 'false'")
    if "source_url" in meta:
        parts = urlsplit(meta["source_url"])
        if parts.scheme not in ("http", "https") or not parts.netloc or any(c.isspace() for c in meta["source_url"]):
            errors.append(prefix + "field 'source_url' must be an http(s) URL")
    if "source_date" in meta:
        error = _validate_date(meta["source_date"], allow_timestamp=False)
        if error is not None:
            errors.append(prefix + f"field 'source_date' {error}")
    if "retrieved_at" in meta:
        error = _validate_date(meta["retrieved_at"], allow_timestamp=True)
        if error is not None:
            errors.append(prefix + f"field 'retrieved_at' {error}")
    if "source_sha256" in meta and not SHA256_RE.match(meta["source_sha256"]):
        errors.append(prefix + "field 'source_sha256' must be 64 lowercase hexadecimal characters")
    if "status" in meta and meta["status"] not in STATUSES:
        errors.append(prefix + f"field 'status' must be one of: {', '.join(STATUSES)}")
    return errors


def describe_difference(expected: str, actual: str) -> str:
    """Return a short description of the first word that differs."""
    expected_words = expected.split(" ")
    actual_words = actual.split(" ")
    for index in range(max(len(expected_words), len(actual_words))):
        expected_word = expected_words[index] if index < len(expected_words) else "<end>"
        actual_word = actual_words[index] if index < len(actual_words) else "<end>"
        if expected_word != actual_word:
            return (
                f"first difference at word {index + 1}: "
                f"original {expected_word!r} != guide {actual_word!r}"
            )
    return "texts differ in whitespace"


def validate_links(body: str, source: str) -> tuple[list[str], list[str]]:
    """Validate Markdown link destinations and flag them for content review.

    Link text is compared with the original, but a link destination URL is not
    part of the plain-text original. Non-http(s) destinations are rejected and
    every link emits a warning so the APP-404 dual-agent review checks it.
    """
    errors: list[str] = []
    warnings: list[str] = []
    for match in _LINK_RE.finditer(normalize_newlines(body)):
        destination = match.group(2).strip()
        if destination == "":
            errors.append(f"{source}: Markdown link has an empty destination")
            continue
        parts = urlsplit(destination)
        if parts.scheme not in ("http", "https") or not parts.netloc:
            errors.append(
                f"{source}: Markdown link destination {destination!r} must be an http(s) URL",
            )
            continue
        warnings.append(
            f"{source}: Markdown link destination {destination!r} is not compared with the "
            "original; verify it in the APP-404 dual-agent review",
        )
    return errors, warnings


def verify_guides_directory(guides_root: Path) -> Report:
    """Verify every guide under ``guides_root`` and return a report."""
    report = Report()
    guides_dir = guides_root / "guides"
    originals_dir = guides_root / "originals"
    if not guides_dir.is_dir():
        report.errors.append(f"{guides_dir}: guides directory is missing")
        return report
    if not originals_dir.is_dir():
        report.errors.append(f"{originals_dir}: originals directory is missing")
        return report

    seen_ids: set[str] = set()
    guide_entries = sorted(guides_dir.iterdir(), key=lambda p: p.name)
    for entry in guide_entries:
        if entry.name.startswith("."):
            continue
        if not entry.is_file() or entry.suffix != ".md":
            report.errors.append(f"{entry}: unexpected entry in guides/ (only <id>.md files are allowed)")
            continue
        source = str(entry.relative_to(guides_root))
        guide_id = entry.stem
        if not ID_RE.match(guide_id):
            report.errors.append(f"{source}: file name must be a lowercase kebab-case id")
            continue
        seen_ids.add(guide_id)
        try:
            raw_text = entry.read_bytes().decode("utf-8")
        except (OSError, UnicodeDecodeError) as error:
            report.errors.append(f"{source}: cannot read UTF-8 text ({error})")
            continue
        meta, body, parse_error = parse_guide_text(raw_text)
        if parse_error is not None or meta is None or body is None:
            report.errors.append(f"{source}: {parse_error}")
            continue
        errors = validate_metadata(meta, guide_id, source)
        if body.strip() == "":
            errors.append(f"{source}: guide body is empty")
        link_errors, link_warnings = validate_links(body, source)
        errors.extend(link_errors)
        report.warnings.extend(link_warnings)
        report.errors.extend(errors)
        if errors:
            # Continue with other guides; metadata may be incomplete.
            continue

        original_path = originals_dir / f"{guide_id}.txt"
        if not original_path.is_file():
            report.errors.append(f"{source}: stored original '{original_path.name}' is missing from originals/")
            report.guides.append(Guide(guide_id, entry, raw_text, meta, body))
            continue
        try:
            original_bytes = original_path.read_bytes()
        except OSError as error:
            report.errors.append(f"{source}: cannot read stored original {original_path.name} ({error})")
            continue
        actual_sha256 = hashlib.sha256(original_bytes).hexdigest()
        if actual_sha256 != meta["source_sha256"]:
            report.errors.append(
                f"{source}: source_sha256 does not match originals/{guide_id}.txt "
                f"(frontmatter {meta['source_sha256']}, actual {actual_sha256})",
            )
        try:
            original_text = original_bytes.decode("utf-8")
        except UnicodeDecodeError as error:
            report.errors.append(f"{source}: stored original is not valid UTF-8 ({error})")
            continue
        if original_text.strip() == "":
            report.errors.append(f"{source}: stored original originals/{guide_id}.txt is empty")
            continue
        expected = normalize_original(original_text)
        actual = normalize_markdown(body)
        if expected != actual:
            report.errors.append(
                f"{source}: guide text differs from originals/{guide_id}.txt; "
                f"{describe_difference(expected, actual)}",
            )
        original_numbers = ordered_list_numbers(original_text)
        if original_numbers:
            guide_numbers = ordered_list_numbers(body)
            if guide_numbers != original_numbers:
                report.errors.append(
                    f"{source}: ordered list numbering differs from originals/{guide_id}.txt "
                    f"(original {original_numbers}, guide {guide_numbers})",
                )
        if meta["status"] != "source_verified":
            report.warnings.append(
                f"{source}: status is '{meta['status']}' (not 'source_verified')",
            )
        report.guides.append(Guide(guide_id, entry, raw_text, meta, body))

    for entry in sorted(originals_dir.iterdir(), key=lambda p: p.name):
        if entry.name.startswith("."):
            continue
        if not entry.is_file() or entry.suffix != ".txt":
            report.errors.append(
                f"{entry}: unexpected entry in originals/ (only <id>.txt files are allowed)",
            )
            continue
        guide_id = entry.stem
        if guide_id not in seen_ids:
            report.errors.append(f"{entry}: stored original has no matching guides/{guide_id}.md")
    return report


def emit_assets(emit_dir: Path, guides: list[Guide]) -> None:
    """Write generated assets: guides/index.json and guides/<id>.md files."""
    if emit_dir.exists():
        shutil.rmtree(emit_dir)
    assets_dir = emit_dir / "guides"
    assets_dir.mkdir(parents=True)
    index_entries = []
    for guide in sorted(guides, key=lambda g: g.guide_id):
        target = assets_dir / f"{guide.guide_id}.md"
        target.write_text(normalize_newlines(guide.raw_text), encoding="utf-8")
        entry = {"file": f"guides/{guide.guide_id}.md"}
        for key in REQUIRED_FIELDS:
            entry[key] = guide.meta[key]
        entry["critical"] = guide.meta["critical"] == "true"
        index_entries.append(entry)
    index = {"schema": 1, "guides": index_entries}
    (assets_dir / "index.json").write_text(
        json.dumps(index, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )


def run_mode(guides_root: Path, mode: str, emit_dir: Path | None) -> int:
    """Verify guides for a mode, optionally emit assets, and return an exit code."""
    if mode == "ci" and emit_dir is not None:
        print("error: --emit is not used with --mode ci", file=sys.stderr)
        return 2
    if mode in ("debug", "alpha", "release") and emit_dir is None:
        print(f"error: --mode {mode} requires --emit <dir>", file=sys.stderr)
        return 2

    report = verify_guides_directory(guides_root)
    errors = list(report.errors)

    if mode == "release":
        for guide in report.guides:
            status = guide.meta.get("status", "unknown")
            if status != "source_verified":
                errors.append(
                    f"guides/{guide.guide_id}.md: release requires status 'source_verified', found '{status}'",
                )

    for warning in report.warnings:
        print(f"warning: {warning}", file=sys.stderr)
    for error in errors:
        print(f"error: {error}", file=sys.stderr)

    if errors:
        print(
            f"Guides check failed (mode={mode}): {len(errors)} error(s), {len(report.guides)} guide(s) inspected",
            file=sys.stderr,
        )
        return 1

    verified = [g for g in report.guides if g.meta["status"] in EMITTABLE_STATUSES]
    if len(report.guides) == 0:
        print(f"warning: no guides found in {guides_root / 'guides'}", file=sys.stderr)

    if mode == "release":
        print(f"Guides release check passed: {len(report.guides)} guide(s), all source_verified")
    elif mode == "alpha":
        print(
            f"Guides alpha check passed: {len(report.guides)} guide(s) inspected, "
            f"{len(verified)} source_verified emitted, "
            f"{len(report.guides) - len(verified)} hidden",
        )
    elif mode == "debug":
        print(f"Guides debug check passed: {len(report.guides)} guide(s) emitted")
    else:
        print(
            f"Guides check passed: {len(report.guides)} guide(s), "
            f"{len(verified)} source_verified, {len(report.guides) - len(verified)} unverified",
        )

    if emit_dir is not None:
        to_emit = report.guides if mode in ("debug", "release") else verified
        emit_assets(emit_dir, to_emit)
    return 0


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    default_root = Path(__file__).resolve().parent.parent
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument(
        "--guides-root",
        type=Path,
        default=default_root,
        help="directory containing guides/ and originals/ (default: content/guides)",
    )
    parser.add_argument(
        "--mode",
        choices=("ci", "debug", "alpha", "release"),
        default="ci",
        help="verification mode (default: ci)",
    )
    parser.add_argument(
        "--emit",
        type=Path,
        default=None,
        help="output directory for generated guide assets (debug, alpha, release)",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    return run_mode(args.guides_root.resolve(), args.mode, args.emit.resolve() if args.emit else None)


if __name__ == "__main__":
    sys.exit(main())
