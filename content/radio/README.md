# Regional Radio Frequencies Content

Curated FM frequency directory for the offline radio tool (APP-505). The data
is bundled into the APK, synchronized into Room and shown with its source and
dates in airplane mode. See
[`docs/wiki/tools-radio-directory.md`](../../docs/wiki/tools-radio-directory.md)
for the full design.

## Layout

```
content/radio/
  README.md                  this document
  frequencies.json           curated directory used to build the APK asset
  source-snapshot.txt        stored source text, locked by SHA-256
  tools/verify_radio.py      metadata, checksum, schema and coverage gate (stdlib only)
  tools/tests/               unit tests for the verifier
```

## Source

`frequencies.json` is derived from the Suspilne (Суспільне Мовлення) article
"Залишаймося на зв’язку: частоти Українського Радіо та соцмережі Суспільного в
регіонах":

- URL: https://corp.suspilne.media/novyny/54406-zalyshajmosya-na-zvyazku-chastoty-ukrayinskogo-radio-ta-sotsmerezhi-suspilnogo-v-regionakh
- Published: 2025-10-22 · Modified: 2026-02-03 · Retrieved: 2026-12-25
- Snapshot SHA-256: `cff33099d8d27a045b861eea2c0721e9de4905225d4b437a0e4fe97318e652ae`

The current dataset has 23 oblasts and 318 FM frequencies for Українське Радіо,
Радіо Промінь and Радіо Культура. Luhansk oblast and Crimea are not listed in
the source article. One malformed source line (`Кривий Ріг — 90, FM`) is
omitted and recorded under `source.omitted` with a reason instead of guessing.

## Dataset format

```json
{
  "schema_version": 1,
  "source": {
    "publisher": "Суспільне Мовлення",
    "title": "…",
    "url": "https://…",
    "published_at": "YYYY-MM-DD",
    "modified_at": "YYYY-MM-DD",
    "retrieved_at": "YYYY-MM-DD",
    "snapshot_file": "source-snapshot.txt",
    "snapshot_sha256": "<64 lowercase hex>",
    "omitted": [{"line": "…", "reason": "…"}]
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
          "oblast_center": true,
          "note": "optional source note"
        }
      ]
    }
  ]
}
```

Rules enforced by `verify_radio.py`:

- metadata fields present; `source.url` is https; dates are ordered
  `published_at <= modified_at <= retrieved_at`;
- `source-snapshot.txt` exists and its bytes match `snapshot_sha256`;
- channel/oblast ids are lowercase `[a-z0-9_-]+` and unique; settlement names
  are non-empty; frequencies are in 64–108 MHz; keys are unique;
- every oblast has at least one `ukrainske_radio` frequency;
- every dataset row appears in the snapshot, and every frequency-like line in
  the snapshot is either represented in the dataset or listed in
  `source.omitted` with a non-empty reason.

Only formatting may differ between the snapshot and the source page
(non-breaking spaces, repeated whitespace, `МГц`/`FM`, decimal comma/dot).
Frequencies are never guessed or edited without updating the snapshot.

## Build and CI behavior

- `scripts/check.sh` runs the verifier and its unit tests.
- `:feature:tools` runs the verifier with `--emit` for every variant and packages
  the result as `assets/radio/frequencies.json`; a verifier error fails the build.

## Running the verifier

```bash
# CI gate
python3 content/radio/tools/verify_radio.py

# Verifier unit tests
python3 -m unittest discover -s content/radio/tools/tests -t content/radio/tools

# Emit into a scratch directory
python3 content/radio/tools/verify_radio.py --emit /tmp/radio-assets
```

## Updating the directory

1. Save the current source text verbatim to `source-snapshot.txt`.
2. Run `sha256sum content/radio/source-snapshot.txt` and update
   `source.snapshot_sha256`.
3. Update `frequencies.json` entries and dates; record any unusable source line
   in `source.omitted`.
4. Run the verifier and its tests, then `./scripts/check.sh`.
