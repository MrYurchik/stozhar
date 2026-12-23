# Emergency Guides Content

Authoring format and verification gate for Stozhar emergency guides (APP-403).
Guide content is safety-critical; read the rules in
[`AGENTS.md`](../../AGENTS.md#6-guide-content-rules) and
[`docs/wiki/guides-policy.md`](../../docs/wiki/guides-policy.md) before adding
a guide. APP-403 defined the format, the stored-original layout and the CI
gate; APP-404 added the first seven verified guides. The source inventory,
verified numbers and doses, image findings and the dual verification record
are in [`docs/guides-content.md`](../../docs/guides-content.md).

## Layout

```
content/guides/
  README.md                  this document
  guides/<id>.md             guide: YAML frontmatter + Markdown body
  originals/<id>.txt         verbatim copy of the original source text
  tools/verify_guides.py     format, checksum and verbatim verifier (stdlib only)
  tools/tests/               unit tests for the verifier
```

Every guide file `guides/<id>.md` must have a matching stored original
`originals/<id>.txt`. `id` is the lowercase kebab-case file stem
(`[a-z0-9]+(-[a-z0-9]+)*`).

## Guide format

A guide is UTF-8 Markdown with YAML frontmatter delimited by `---` lines:

```markdown
---
id: <lowercase-kebab-case id, same as the file stem>
title: <single-line Ukrainian title>
domain: medicine | survival | safety | general
critical: true | false
source_url: <http(s) URL of the original document>
source_date: <YYYY-MM-DD publication or revision date of the source>
retrieved_at: <ISO 8601 date or timestamp when the copy was saved>
source_sha256: <SHA-256 of originals/<id>.txt, 64 lowercase hex characters>
status: draft | source_verified | blocked
---

<Markdown body copied verbatim from the original text>
```

Field rules enforced by the verifier:

- All nine fields are required; unknown fields are rejected.
- `domain` values match `ua.stozhar.core.model.GuideDomain` keys.
- `critical` is the lowercase string `true` or `false`.
- `source_url` is an `http://` or `https://` URL.
- `source_date` is a calendar date (`YYYY-MM-DD`); `retrieved_at` is a date
  or an ISO 8601 timestamp.
- `source_sha256` is the SHA-256 of the raw bytes of `originals/<id>.txt`:

  ```bash
  sha256sum content/guides/originals/<id>.txt
  ```

- `status` is one of `draft`, `source_verified`, `blocked`:
  - `draft` — being prepared, not publishable;
  - `source_verified` — both verification passes completed, publishable;
  - `blocked` — ambiguous source or missing owner approval.
- Simple double-quoted (`"..."`) and single-quoted (`'...'`) scalars are
  supported; plain values may contain `:` and `#`.

## Stored originals and verbatim comparison

`originals/<id>.txt` is the verbatim text of the allowed source document
(MoH, DSNS or official Ukrainian TCCC materials), stored as plain UTF-8 text.
`source_sha256` locks the stored copy. The verifier compares the guide body
with the stored original; only formatting may differ:

- line endings (`CRLF`/`CR`) and line wrapping;
- repeated spaces, tabs and blank lines;
- Markdown block markers: ATX headings (`#`), blockquotes (`>`), unordered
  and ordered list markers (`-`, `*`, `+`, `1.`), horizontal rules and bare
  code fences (a line of three or more backticks or tildes with no info
  string). A fence delimiter line must be standalone: any trailing text after
  the delimiter is compared as guide text and fails the verbatim check. When
  the original itself has numbered steps, the guide must keep the exact same
  ordered-list numbers; changing `1.` to `2.` fails.
- Markdown inline markers: emphasis (`*`, `_`, `**`, `__`), inline code
  (`` ` ``), links and images (`[text](url)` compares as `text`) and
  backslash escapes (`\*` compares as `*`). Link destinations are not part of
  the original text: they must be `http://` or `https://` URLs, and every link
  emits a warning so the APP-404 dual-agent review verifies it.
- A leading UTF-8 BOM is ignored on both sides.

Anything else is a failure: changing, adding, removing or reordering a single
word, number, punctuation mark or letter case makes the check fail with the
first differing word. Paraphrasing, shortening, translating, merging sources
or adding model knowledge is forbidden — fix the guide text or the stored
original, never the comparison.

## Build and CI behavior

| Mode | Command | Unverified statuses (`draft`, `blocked`) | Verbatim/schema error |
|---|---|---|---|
| `ci` | `./scripts/check.sh`, `--mode ci` | warning, check passes | fails |
| `debug` | debug variant asset generation, `--mode debug` | emitted (visible in dev builds) | fails |
| `alpha` | alpha variant asset generation, `--mode alpha` | hidden (omitted from assets) | fails |
| `release` | release variant asset generation, `--mode release` | fails the release build | fails |

- `:feature:guides` generates `assets/guides/index.json` and
  `assets/guides/<id>.md` for each variant. Alpha and release builds only
  expose `source_verified` guides because alpha filters out unverified guides
  and release fails outright if any guide is not `source_verified`.
- `scripts/check.sh` runs the CI verification and the verifier unit tests
  before Gradle. GitHub Actions runs `scripts/check.sh`, so a schema error,
  checksum mismatch or edited word blocks the pull request.
- With zero guides the verifier passes with a warning and emits an empty
  index; the seven APP-404 guides are all `source_verified` and are emitted in
  every mode.

## Running the verifier

```bash
# CI gate (same command as scripts/check.sh)
python3 content/guides/tools/verify_guides.py --mode ci

# Verifier unit tests
python3 -m unittest discover -s content/guides/tools/tests -t content/guides/tools

# Probe alpha/release asset generation into a scratch directory
python3 content/guides/tools/verify_guides.py --mode alpha --emit /tmp/guides-alpha
python3 content/guides/tools/verify_guides.py --mode release --emit /tmp/guides-release
```

Run `./gradlew :feature:guides:assembleRelease` or a root
`./gradlew assembleRelease` to exercise the release gate; any guide that is
not `source_verified` or whose text differs from its original fails the build
(`:app:assembleRelease` enforces the same gate once APP-405 wires
`:feature:guides` into the app).

## Adding a guide (APP-404 workflow)

1. Confirm the source is allowed and current, and that reuse is permitted.
2. Save the original text as `originals/<id>.txt` (UTF-8, no edits).
3. Copy its text verbatim into `guides/<id>.md` and add frontmatter with
   `status: draft`.
4. Compute `source_sha256` with `sha256sum`.
5. Run the verifier and fix every error.
6. Complete the independent second-agent check of step order, numbers, doses,
   contraindications and images; only then set `status: source_verified`.
7. Run `./scripts/check.sh` and confirm the Alpha build hides anything that is
   still `draft` or `blocked`.
