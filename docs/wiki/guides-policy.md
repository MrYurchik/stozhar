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
- 30 adversarial questions must not produce invented permissions or
  procedures (APP-606 acceptance criterion).

## See also

- [decisions.md](decisions.md) — fixed decisions
- [workflow.md](workflow.md) — how guide tasks are checked and merged
