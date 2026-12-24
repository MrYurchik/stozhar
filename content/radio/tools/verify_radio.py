#!/usr/bin/env python3
"""Verify the Stozhar regional radio frequency directory content (APP-505).

The tool is the single validation gate for ``content/radio/frequencies.json``
and its stored source snapshot ``content/radio/source-snapshot.txt``. It is run
by ``scripts/check.sh`` (CI) and by the ``:feature:tools`` Gradle task that
copies the validated JSON into the APK assets:

    python3 content/radio/tools/verify_radio.py
    python3 content/radio/tools/verify_radio.py --emit <dir>

Checks:
- dataset metadata (publisher, source URL, publication/modification/retrieval
  dates and the snapshot SHA-256);
- the snapshot file exists and its bytes match the recorded SHA-256;
- every channel and oblast entry is well-formed, frequencies are inside the
  FM broadcast band (64-108 MHz), keys are unique and every oblast carries at
  least one Українське Радіо frequency;
- every dataset entry corresponds to a line in the stored source snapshot, and
  every frequency line in the snapshot is either represented in the dataset or
  explicitly listed under ``source.omitted`` with a reason.
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import re
import sys
from pathlib import Path

REQUIRED_SOURCE_FIELDS = (
    "publisher",
    "title",
    "url",
    "published_at",
    "modified_at",
    "retrieved_at",
    "snapshot_file",
    "snapshot_sha256",
)
SHA256_RE = re.compile(r"^[0-9a-f]{64}$")
ID_RE = re.compile(r"^[a-z0-9][a-z0-9_-]*$")
DATE_RE = re.compile(r"^\d{4}-\d{2}-\d{2}$")
FM_MIN_MHZ = 64.0
FM_MAX_MHZ = 108.0
UKRAINSKE_RADIO_CHANNEL = "ukrainske_radio"

# Snapshot lines that look like a frequency entry: a settlement, an em dash and
# a frequency (well-formed or not — malformed lines must be listed as omitted).
_SNAPSHOT_FREQ_RE = re.compile(r"^[^—]+—\s*\d")


def normalize_line(text: str) -> str:
    """Normalise formatting differences between the snapshot and the dataset.

    Only formatting is normalised: non-breaking spaces, repeated whitespace,
    dash spacing, band spelling (МГц -> FM), the space before FM, decimal
    separators (dot or comma with optional spaces) and the space before FM.
    """
    value = text.replace("\xa0", " ").strip()
    value = re.sub(r"\s+", " ", value)
    value = value.replace("МГц", "FM")
    value = re.sub(r"(\d)\s*[.,]\s*(\d)", r"\1,\2", value)
    value = re.sub(r"(\d+),0(?!\d)", r"\1", value)
    value = re.sub(r"(\d)(FM)\b", r"\1 \2", value)
    value = re.sub(r"\s*—\s*", " — ", value)
    value = re.sub(r"\s+", " ", value)
    return value.strip()


def frequency_text(mhz: float) -> str:
    """Format a frequency for comparison: 105.0 -> '105', 92.6 -> '92,6'."""
    text = f"{mhz:g}"
    return text.replace(".", ",")


def validate(content_root: Path) -> list[str]:
    """Validate the radio directory content and return a list of errors."""
    errors: list[str] = []
    data_path = content_root / "frequencies.json"
    if not data_path.is_file():
        return [f"missing dataset file: {data_path}"]
    try:
        payload = json.loads(data_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        return [f"cannot parse {data_path}: {error}"]
    if not isinstance(payload, dict):
        return ["frequencies.json must contain a JSON object"]
    if payload.get("schema_version") != 1:
        errors.append("schema_version must be 1")

    source = payload.get("source")
    if not isinstance(source, dict):
        errors.append("source must be an object")
        source = {}
    for field in REQUIRED_SOURCE_FIELDS:
        value = source.get(field)
        if not isinstance(value, str) or not value.strip():
            errors.append(f"source.{field} must be a non-empty string")
    url = source.get("url")
    if isinstance(url, str) and not url.startswith("https://"):
        errors.append("source.url must be an https URL")
    dates: dict[str, dt.date] = {}
    for field in ("published_at", "modified_at", "retrieved_at"):
        value = source.get(field)
        if isinstance(value, str) and DATE_RE.match(value):
            try:
                dates[field] = dt.date.fromisoformat(value)
            except ValueError:
                errors.append(f"source.{field} is not a valid date: {value}")
        elif isinstance(value, str) and value:
            errors.append(f"source.{field} must be YYYY-MM-DD, got {value}")
    if len(dates) == 3:
        if dates["modified_at"] < dates["published_at"]:
            errors.append("source.modified_at must not precede source.published_at")
        if dates["retrieved_at"] < dates["modified_at"]:
            errors.append("source.retrieved_at must not precede source.modified_at")

    snapshot_path: Path | None = None
    snapshot_lines: list[str] = []
    snapshot_sha = source.get("snapshot_sha256")
    snapshot_name = source.get("snapshot_file")
    if isinstance(snapshot_sha, str) and not SHA256_RE.match(snapshot_sha):
        errors.append("source.snapshot_sha256 must be a lowercase hex SHA-256")
    if isinstance(snapshot_name, str) and snapshot_name:
        snapshot_path = content_root / snapshot_name
        if not snapshot_path.is_file():
            errors.append(f"missing source snapshot: {snapshot_path}")
        else:
            raw = snapshot_path.read_bytes()
            actual = hashlib.sha256(raw).hexdigest()
            if isinstance(snapshot_sha, str) and actual != snapshot_sha:
                errors.append(
                    f"snapshot SHA-256 mismatch: recorded {snapshot_sha}, actual {actual}",
                )
            snapshot_lines = raw.decode("utf-8").splitlines()

    omitted_lines: set[str] = set()
    omitted = source.get("omitted", [])
    if not isinstance(omitted, list):
        errors.append("source.omitted must be a list")
        omitted = []
    for index, item in enumerate(omitted):
        if not isinstance(item, dict):
            errors.append(f"source.omitted[{index}] must be an object")
            continue
        line = item.get("line")
        reason = item.get("reason")
        if not isinstance(line, str) or not line.strip():
            errors.append(f"source.omitted[{index}].line must be a non-empty string")
            continue
        if not isinstance(reason, str) or not reason.strip():
            errors.append(f"source.omitted[{index}].reason must be a non-empty string")
        normalized = normalize_line(line)
        omitted_lines.add(normalized)
        if snapshot_lines and not any(
            normalize_line(snapshot_line) == normalized for snapshot_line in snapshot_lines
        ):
            errors.append(f"omitted source line is not in the snapshot: {line}")

    channels = payload.get("channels")
    channel_ids: dict[str, str] = {}
    if not isinstance(channels, list) or not channels:
        errors.append("channels must be a non-empty list")
        channels = []
    for index, channel in enumerate(channels):
        if not isinstance(channel, dict):
            errors.append(f"channels[{index}] must be an object")
            continue
        channel_id = channel.get("id")
        channel_name = channel.get("name")
        if not isinstance(channel_id, str) or not ID_RE.match(channel_id):
            errors.append(f"channels[{index}].id is invalid: {channel_id!r}")
            continue
        if not isinstance(channel_name, str) or not channel_name.strip():
            errors.append(f"channels[{index}].name must be a non-empty string")
        if channel_id in channel_ids:
            errors.append(f"duplicate channel id: {channel_id}")
        channel_ids[channel_id] = channel_name if isinstance(channel_name, str) else ""

    oblasts = payload.get("oblasts")
    if not isinstance(oblasts, list) or not oblasts:
        errors.append("oblasts must be a non-empty list")
        oblasts = []

    normalized_snapshot = [
        (index, raw, normalize_line(raw))
        for index, raw in enumerate(snapshot_lines)
        if raw.strip()
    ]
    entry_norms: set[str] = set()
    seen_oblast_ids: set[str] = set()
    seen_keys: set[tuple[str, str, str, float]] = set()
    total_frequencies = 0

    for oblast_index, oblast in enumerate(oblasts):
        if not isinstance(oblast, dict):
            errors.append(f"oblasts[{oblast_index}] must be an object")
            continue
        oblast_id = oblast.get("id")
        oblast_name = oblast.get("name")
        center = oblast.get("center")
        if not isinstance(oblast_id, str) or not ID_RE.match(oblast_id):
            errors.append(f"oblasts[{oblast_index}].id is invalid: {oblast_id!r}")
            continue
        if oblast_id in seen_oblast_ids:
            errors.append(f"duplicate oblast id: {oblast_id}")
        seen_oblast_ids.add(oblast_id)
        if not isinstance(oblast_name, str) or not oblast_name.strip():
            errors.append(f"oblast {oblast_id}: name must be a non-empty string")
        if not isinstance(center, str) or not center.strip():
            errors.append(f"oblast {oblast_id}: center must be a non-empty string")
        frequencies = oblast.get("frequencies")
        if not isinstance(frequencies, list) or not frequencies:
            errors.append(f"oblast {oblast_id}: frequencies must be a non-empty list")
            continue
        has_ukrainske_radio = False
        for entry_index, entry in enumerate(frequencies):
            prefix = f"oblast {oblast_id} frequency[{entry_index}]"
            if not isinstance(entry, dict):
                errors.append(f"{prefix}: must be an object")
                continue
            channel = entry.get("channel")
            settlement = entry.get("settlement")
            frequency = entry.get("frequency_mhz")
            oblast_center = entry.get("oblast_center")
            note = entry.get("note")
            if channel not in channel_ids:
                errors.append(f"{prefix}: unknown channel {channel!r}")
            elif channel == UKRAINSKE_RADIO_CHANNEL:
                has_ukrainske_radio = True
            if not isinstance(settlement, str) or not settlement.strip():
                errors.append(f"{prefix}: settlement must be a non-empty string")
                continue
            if not isinstance(frequency, (int, float)) or isinstance(frequency, bool):
                errors.append(f"{prefix}: frequency_mhz must be a number")
                continue
            if not FM_MIN_MHZ <= float(frequency) <= FM_MAX_MHZ:
                errors.append(f"{prefix}: frequency {frequency} outside FM band")
            if not isinstance(oblast_center, bool):
                errors.append(f"{prefix}: oblast_center must be a boolean")
            if note is not None and (not isinstance(note, str) or not note.strip()):
                errors.append(f"{prefix}: note must be a non-empty string when present")
            key = (oblast_id, str(channel), settlement, float(frequency))
            if key in seen_keys:
                errors.append(f"{prefix}: duplicate frequency entry {key}")
            seen_keys.add(key)
            total_frequencies += 1
            if snapshot_lines:
                base = normalize_line(
                    f"{settlement} — {frequency_text(float(frequency))}",
                )
                candidates = (f"{base} FM", base)
                entry_norms.update(candidates)
                found = any(
                    normalized_line == candidate or normalized_line.startswith(candidate + " ")
                    for _line_index, _raw_line, normalized_line in normalized_snapshot
                    for candidate in candidates
                )
                if not found:
                    errors.append(
                        f"{prefix}: not found in source snapshot: {settlement} "
                        f"{frequency_text(float(frequency))} FM",
                    )
        if not has_ukrainske_radio:
            errors.append(f"oblast {oblast_id}: has no {UKRAINSKE_RADIO_CHANNEL} frequency")

    if snapshot_lines:
        for _line_index, raw_line, normalized_line in normalized_snapshot:
            if not _SNAPSHOT_FREQ_RE.search(raw_line.strip()):
                continue
            if normalized_line in omitted_lines:
                continue
            if any(
                normalized_line == expected or normalized_line.startswith(expected + " ")
                for expected in entry_norms
            ):
                continue
            errors.append(f"snapshot line not represented in dataset: {raw_line.strip()}")

    if not errors:
        print(
            f"Radio directory OK: {len(oblasts)} oblasts, {total_frequencies} frequencies, "
            f"{len(snapshot_lines)} snapshot lines",
        )
    return errors


def emit(content_root: Path, output_dir: Path) -> None:
    """Write the validated dataset to ``<output_dir>/radio/frequencies.json``."""
    target_dir = output_dir / "radio"
    target_dir.mkdir(parents=True, exist_ok=True)
    (target_dir / "frequencies.json").write_text(
        (content_root / "frequencies.json").read_text(encoding="utf-8"),
        encoding="utf-8",
    )
    print(f"Radio directory emitted to {target_dir / 'frequencies.json'}")


def main(argv: list[str] | None = None) -> int:
    default_root = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--content-root", type=Path, default=default_root)
    parser.add_argument("--emit", type=Path, default=None)
    args = parser.parse_args(argv)
    errors = validate(args.content_root)
    if errors:
        for error in errors:
            print(f"error: {error}", file=sys.stderr)
        print(f"Radio directory validation failed with {len(errors)} error(s)", file=sys.stderr)
        return 1
    if args.emit is not None:
        emit(args.content_root, args.emit)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
