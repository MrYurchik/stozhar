# Fixed Decisions and ADR Process

These decisions are fixed from day one. Changing any of them requires an ADR
in [`../adr/`](../adr/) and explicit owner approval.

## Product and platform

- Stozhar is an Android app for Ukraine, offline-first: after packs are
  downloaded, everything works in airplane mode.
- No own server, no accounts, no analytics. Data is downloaded from original
  sources.
- Local AI is part of the MVP.
- Public repository with GPLv3 license from day one.
- UI is Ukrainian; strings live only in `strings.xml`.
- Repository docs, code comments, commits, PRs and issues are English.

## Technology

- Kotlin, Jetpack Compose, Material 3, Coroutines/Flow, Hilt,
  Room + BundledSQLiteDriver, OkHttp, WorkManager.
- Maps: Mapsforge. Routes: BRouter. Wikipedia: libkiwix. Local AI: llama.cpp.
- `minSdk` 28; `targetSdk` is the current Google Play requirement.
- Primary ABI `arm64-v8a`; `x86_64` only for emulators.
- Latest stable dependency versions, pinned in `gradle/libs.versions.toml`.
- Each new dependency must have a GPLv3-compatible license.
- Every release has a git tag matching the published APK/AAB.

## Safety and content

- Emergency guides may use only current MoH, DSNS and official Ukrainian TCCC
  sources unless the owner approves otherwise.
- Guides are verbatim; no paraphrase, shortening, translation, source merging
  or model-generated additions. A stored original is compared in CI, and a
  second agent verifies steps, numbers, doses, contraindications and images.
- Only `source_verified` guides can appear in public releases.
- Inventing medical content, URLs or checksums is forbidden.

## ADR process

1. Copy [`../adr/template.md`](../adr/template.md) to
   `docs/adr/NNNN-short-title.md` (next free number, English title).
2. Fill in status (`proposed`), context, decision, alternatives considered and
   consequences.
3. Open a PR. The owner approves or rejects; reviewer ensures the ADR is
   consistent with the existing plan.
4. On approval, set status to `accepted`, update this wiki and any affected
   code or docs in the same PR cycle. Rejected proposals stay on record with
   status `rejected`.

See [`../adr/README.md`](../adr/README.md) for the index.
