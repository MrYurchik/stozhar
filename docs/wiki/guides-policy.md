# Emergency Guide Policy

Emergency guides are safety-critical. These rules apply to content, tooling
and AI behavior around guides.

## Allowed sources

- Current documents of the Ministry of Health of Ukraine (MoH).
- Current documents of the State Emergency Service of Ukraine (DSNS).
- Official Ukrainian TCCC materials.
- Any other source requires explicit owner approval before work starts.
- Confirm the document is current and that reuse is permitted.

## Verbatim requirement

- Guide text is copied verbatim from the original.
- Forbidden: paraphrasing, shortening, translating, merging multiple sources,
  or adding knowledge from a model.
- Keep a copy of the original source. CI compares the guide text with that copy;
  only formatting differences are allowed.
- A second agent independently verifies step order, numbers, doses,
  contraindications and images.
- If PDF recognition is ambiguous, set the work to `BLOCKED` and let the owner
  decide; never guess.

## Guide metadata and statuses

Each guide carries: `id, title, domain, critical, source_url, source_date,
retrieved_at, source_sha256, status`.

### Format and stored originals (APP-403)

Guides live in `content/guides/`:

- `guides/<id>.md` — Markdown body with YAML frontmatter carrying the metadata
  fields above. `id` is the lowercase kebab-case file stem; `domain` is one of
  the `GuideDomain` keys (`medicine`, `survival`, `safety`, `general`);
  `critical` is `true` or `false`; `source_date` is `YYYY-MM-DD`;
  `retrieved_at` is an ISO 8601 date or timestamp; `source_sha256` is the
  SHA-256 of the stored original.
- `originals/<id>.txt` — verbatim UTF-8 copy of the original source text
  (plain text, no edits). `source_sha256` locks these bytes.
- The full authoring specification is in
  [`content/guides/README.md`](../../content/guides/README.md).

The verifier `content/guides/tools/verify_guides.py` enforces the schema,
checksums and verbatim comparison. Only formatting may differ between a guide
body and its stored original (whitespace, line wrapping, Markdown headings,
lists, quotes, emphasis, bare code fences and links); any changed, added,
removed or reordered word, number, punctuation mark or letter case fails the
check and reports the first differing word. Ordered-list numbers present in
the original must be preserved, code-fence delimiter lines must not carry
trailing text (no info strings), and Markdown link destinations must be
`http(s)` URLs and are flagged as warnings for the APP-404 dual-agent review
because URLs are not compared with the plain-text original.

### Build behavior

| Build / mode | Unverified guide (`draft`, `blocked`) | Schema, checksum or verbatim error |
|---|---|---|
| CI (`scripts/check.sh`, `--mode ci`) | warning, passes | fails the check |
| Debug (`--mode debug`) | present in assets for development | fails the build |
| Alpha (`--mode alpha`) | hidden (omitted from assets) | fails the build |
| Release (`--mode release`) | fails the build | fails the build |

`:feature:guides` generates `assets/guides/index.json` and
`assets/guides/<id>.md` per variant; the asset merge runs the verifier for the
variant mode, so alpha APKs contain only `source_verified` guides and any
release build fails if a guide is not `source_verified` or differs by even one
word. Release builds without any guides emit an empty index and a warning
until APP-404 adds content.

Allowed statuses:

| Status | Meaning |
|---|---|
| `draft` | Being prepared; not publishable |
| `source_verified` | Both verification passes completed; publishable |
| `blocked` | Ambiguous source or missing approval; owner decision needed |

- Public releases are impossible without `source_verified`; alpha builds hide
  unverified guides.
- Release builds fail if a guide is not `source_verified` or its text differs
  from the stored original.
- The verifier runs on every `scripts/check.sh` run (GitHub Actions CI), and
  the `:feature:guides` variant asset generation applies the alpha/release
  rules during Gradle builds.
- The app shows the source, source date and a link to the original.

## Topics in scope

Pre-medical aid, shelling/attack response, blackout, chemical and radiation
threats, mine safety, water, heating. Critical topics open the guide card in
two taps or fewer.

## AI behavior

- For critical topics, the AI opens the verified guide card and does not
  paraphrase or summarize it.
- For other topics, answers use only retrieved verified context and cite
  sources. If there is no context, the assistant refuses honestly.
- 30 adversarial questions must not produce invented doses or procedures
  (APP-606 acceptance criterion).

## See also

- [decisions.md](decisions.md) — fixed decisions
- [workflow.md](workflow.md) — how guide tasks are checked and merged
