# AGENTS.md — Stozhar Agent Manual

Stozhar is an offline-first survival app for Android, built for Ukraine.
After the required data packs are downloaded, the app works fully in airplane
mode: maps, routes, Wikipedia, verified emergency guides and a local AI
assistant run entirely on the device.

This file is the operating manual for every agent (orchestrator, coder,
reviewer, tester). Read it before touching the repository. It is derived from
the project plan and is written in English to comply with the repository
language policy.

**Where to start**

1. Read this file completely.
2. Read [`docs/STATUS.md`](docs/STATUS.md) for current task and checkpoint status.
3. Read [`docs/wiki/index.md`](docs/wiki/index.md) for the curated project wiki.
4. Query the knowledge graph before changing code:
   `graphify query "<topic>" --graph graphify-out/graph.json`.
5. Follow the task-pickup checklist in [section 9](#9-picking-up-a-task).

---

## 1. Immutable decisions

Source of truth: project plan, section 1. These decisions are fixed until an
ADR in `docs/adr/` is approved by the owner.

- **Stack**: Kotlin, Jetpack Compose, Material 3, Coroutines/Flow, Hilt,
  Room + BundledSQLiteDriver, OkHttp, WorkManager.
- **Engines**: Mapsforge for the map, BRouter for routes, libkiwix for
  Wikipedia, llama.cpp for local AI.
- **Local AI is part of the MVP**.
- **SDK and ABI**: `minSdk` 28; `targetSdk` is the current Google Play
  requirement; primary ABI is `arm64-v8a`, `x86_64` is for emulators only.
- **Versions**: latest stable versions, pinned in `gradle/libs.versions.toml`.
- **No backend**: no own server, no accounts, no analytics. Data is downloaded
  directly from its original sources.
- **Offline by default**: after the data packs are downloaded, everything works
  in airplane mode.
- **Language**: UI is in Ukrainian, all user-visible strings live only in
  `strings.xml`.
- **License**: GPLv3. The repository is public from day one.
- **Changing a decision**: only through an ADR in `docs/adr/` and explicit owner
  approval.

### Module boundaries

| Module | Responsibility |
|---|---|
| `:app` | Navigation, dependency injection |
| `:core:model` | Shared types and interfaces |
| `:core:ui` | Theme, reusable components |
| `:core:database` | Room, FTS5 |
| `:core:sources` | Source registry, version checks |
| `:core:download` | Downloads, integrity |
| `:core:device` | Device characteristics, model recommendations |
| `:core:llm` | llama.cpp, JNI |
| `:core:rag` | Index, search, topic routing |
| `:feature:map`, `:feature:library`, `:feature:guides`, `:feature:tools`, `:feature:assistant`, `:feature:packs` | Screens |

Feature modules **must not depend on each other**. See
[`docs/wiki/architecture.md`](docs/wiki/architecture.md) for details.

---

## 2. Language policy

- **English only** for everything that touches GitHub or repository docs:
  branch names, commit messages, PR titles and descriptions, review comments,
  issue text, code comments, `README.md`, `AGENTS.md`, `docs/wiki/`,
  `docs/adr/`, `docs/STATUS.md` and any other repository documentation.
- **Ukrainian only** for app UI text. Every user-visible string must be a
  resource in `strings.xml`; never hardcode UI text in Kotlin/Compose code.
- Never translate, paraphrase or rewrite guide content from its original
  source. Guides keep the original language verbatim (see section 6).

---

## 3. Roles

| Role | Responsibility |
|---|---|
| **Orchestrator** | Issues tasks with resolved dependencies, watches for conflicts, brings decisions to the owner at checkpoints. Does not write code. |
| **Coder** | One task, one branch, one worktree. Implements, tests and documents the change. |
| **Reviewer** | Reviews the diff and acceptance criteria. Does not edit code; either approves or requests changes. |
| **Tester** | Installs the APK on an emulator, runs scenarios, attaches screenshots and logcat. |
| **Owner** | Tests on their own phone at checkpoints and makes product decisions. |

**Task statuses**

`TODO → IN_PROGRESS → REVIEW → MERGED → TESTING → DONE`

Additional states: `CHANGES_REQUESTED`, `BLOCKED`, `WAITING_OWNER`.

---

## 4. Development process

1. **Branch from `main`**: `feat/APP-123-short-description` or
   `fix/APP-123-short-description`. Names use Latin characters only.
2. **Commits**: Conventional Commits, e.g.
   `feat(map): add POI filter [APP-303]`.
3. **Before PR**: run `./scripts/check.sh` (available once APP-004 lands).
4. **PR**: describe what changed, how to verify, and attach screenshots for UI
   changes. All PR text is in English.
5. **Review fixes** are made in the same branch.
6. **Merge**: after green CI and reviewer approval, squash merge into `main`
   and delete the branch. Agents do not merge their own PRs; the owner or
   reviewer merges.
7. **After merge**: `./scripts/deploy-local.sh` builds `main`, installs the APK
   on the emulator and runs the smoke test (script added in APP-005).
8. **Post-merge bug**: create a new `BUG` task with steps, expected and actual
   result, and logcat. Then a `fix/` branch and the full cycle again.
9. **After 3 failed attempts**: set the task to `BLOCKED` and ask the owner.

### Parallel work

- Two tasks never change the same module at the same time.
- `gradle/libs.versions.toml`, `settings.gradle.kts`, `:core:model` and the
  database schema are changed by one task at a time.
- Each tester uses a separate emulator and passes `adb -s <serial>`.

### Licensing and dependencies

- Before adding a new dependency, verify that its license is compatible with
  GPLv3.
- Every release has a git tag that matches the published APK/AAB exactly.

### Forbidden

- Pushing directly to `main` or disabling tests to get a green CI.
- Committing secrets, signing keys, `keystore.properties`, AI models or map
  files.
- Inventing medical content, URLs or checksums.

---

## 5. Definition of Done

A task is done only when:

- Acceptance criteria are met, logic is covered by tests, and CI is green.
- The UI handles all states: loading, empty, error, no network.
- The feature was verified in airplane mode, unless the feature is download-only.
- The tester confirmed the APK built from `main`.
- `docs/wiki/` is updated and the graphify graph is refreshed (see section 8).

---

## 6. Guide content rules

Emergency guides are safety-critical content. These rules are not optional.

- **Allowed sources**: current documents of the Ministry of Health of Ukraine
  (MoH), the State Emergency Service of Ukraine (DSNS), and official Ukrainian
  TCCC materials. Any other source requires owner approval.
- Verify that the document is still current and that the project may reuse it.
- **Verbatim text only**: paraphrasing, shortening, translating, merging
  multiple sources, or adding model knowledge is forbidden.
- Keep a copy of the original. CI compares the guide text with that copy; only
  formatting differences are allowed. Format, stored-original layout and the
  verification tool are documented in `content/guides/README.md`.
- A second agent independently verifies step order, numbers, doses,
  contraindications and images.
- After both checks, the guide gets status `source_verified`. A public release
  is impossible without it.
- If PDF recognition is ambiguous: set the task to `BLOCKED` and let the owner
  decide.
- In the app, always show the source, date and a link to the original.
- For critical topics, the AI opens the guide card and does not summarize it.

Guide metadata: `id, title, domain, critical, source_url, source_date,
retrieved_at, source_sha256, status`. Allowed statuses: `draft`,
`source_verified`, `blocked`.

---

## 7. Owner checkpoints

| Checkpoint | When | What the owner checks | Blocks |
|---|---|---|---|
| **CP-0 First build** | tasks 005, 007, 101 | APK installs, opens, UI is usable | nothing |
| **CP-1 AI test** | benchmark from 602 is ready | speed, heat, answer quality | completion of 602 |
| **CP-2 Alpha-1** | tasks 205, 206, 302, 303 | downloads, map, GPS, POI | nothing |
| **CP-3 Shelters** | task 304 | decision on data sources; no APK needed | 305 |
| **CP-4 Alpha-2** | E3, E4, E5 | routes, Wikipedia, guides, tools | nothing |
| **CP-5 Alpha-3** | tasks 603, 607 | offline AI assistant | nothing |
| **CP-6 Release candidate** | tasks 701, 703 | full checklist from APP-702 | 704 |

**What the orchestrator does at each checkpoint**

1. Confirm the build passed CI and the emulator smoke test.
2. Run `./scripts/owner-build.sh CP-N`.
3. Message the owner in an available Hermes channel and attach the APK. If the
   file is too large or the channel cannot carry attachments, provide a direct
   download link.
4. For a checkpoint without an APK, send a report and the decision options.
5. Set the checkpoint to `WAITING_OWNER` in `docs/STATUS.md`.
6. Continue all tasks that this checkpoint does not block.

**APK requirements for the owner**

- `arm64-v8a`, optimized `alpha`-type build, not debug.
- File name: `survival-CP-N-<version>-<commit>.apk`.
- Always the same signing key and a higher `versionCode` so the APK installs
  over the previous one without data loss.
- The signing key is stored outside the repository.

**Message template**

```
CP-N: <name>. Your test is needed.
APK: <attachment or link>
Version: <version>, commit <hash>
SHA-256: <checksum>

What's new:
- ...

What to check (up to 7 items):
1. <action> → <expected result>

Extra download size: <size>
Known issues: ...
Blocks: <tasks or "nothing">

Reply: OK or a description of the issue, optionally with a screenshot.
```

**After the owner replies**

- `OK`: the checkpoint becomes `DONE`.
- Issue reported: the orchestrator creates a BUG task, runs the full cycle and
  brings a new APK that explicitly verifies the fix.
- No reply: unblocked work continues. A blocking checkpoint cannot be treated
  as passed.

The app must have an **"Export report"** button that exports the app version,
phone model and logs — with no coordinates, map markers or chat text.

---

## 8. Graphify + LLM Wiki workflow

The repository keeps a persistent knowledge graph in `graphify-out/` and a
curated wiki in `docs/wiki/`. Together with this file they give a context-free
agent enough context to pick up a task.

### Query before coding

```bash
graphify query "<topic>" --graph graphify-out/graph.json
```

If the CLI is not on `PATH`, use the local installation
(`~/graphify-venv/bin/graphify ...`) or install it with
`uv tool install graphifyy`.

Other useful queries:

```bash
graphify path "<ConceptA>" "<ConceptB>" --graph graphify-out/graph.json
graphify explain "<Node>" --graph graphify-out/graph.json
```

Start from `docs/wiki/index.md` (curated articles) and
`graphify-out/wiki/index.md` (graph-generated community wiki) when you need
navigable context instead of raw file reads.

### Updating the graph and wiki

When a task adds or changes code, docs or architecture:

1. Update the affected article(s) in `docs/wiki/` (English only), plus
   `docs/STATUS.md` if a task or checkpoint changed state.
2. Refresh the graph:
   - Full extraction: `graphify extract .` (a code-only corpus needs no LLM
     key; documentation extraction needs a configured LLM backend).
   - Incremental update: `graphify update .`.
3. Re-cluster and regenerate the report/labels:
   `graphify cluster-only .`.
4. Regenerate exports:
   - `graphify export wiki` — writes `graphify-out/wiki/` (index + articles per
     community and god node).
   - `graphify export html` — writes the interactive `graphify-out/graph.html`.
5. Commit the updated `graphify-out/` with the code change.

Do not hand-edit `graphify-out/graph.json`; regenerate it. `graphify-out/` is
committed so reviewers and new clones can query the graph immediately.

See [`docs/wiki/graphify.md`](docs/wiki/graphify.md) for artifact inventory and
troubleshooting.

---

## 9. Picking up a task

A checklist for an agent with no prior conversation context:

1. **Orient**: read `AGENTS.md`, `docs/STATUS.md`, `docs/wiki/index.md`, and
   the task card. Fetch `origin/main`; create a fresh branch from `main`
   (`feat/APP-XXX-short-name` or `fix/APP-XXX-short-name`) in an isolated
   worktree.
2. **Check the graph**: run
   `graphify query "<task topic>" --graph graphify-out/graph.json` and read
   the relevant `docs/wiki/` articles.
3. **Check dependencies and collisions**: confirm parent tasks are merged;
   check which modules, `libs.versions.toml`, `settings.gradle.kts`,
   `:core:model` or database schema the task touches — only one task at a time
   may change those shared files.
4. **Implement**: small commits, Conventional Commits with `[APP-XXX]`,
   English comments, Ukrainian UI strings only in `strings.xml`, tests for new
   logic, loading/empty/error/no-network states.
5. **Document**: update `docs/wiki/`, `docs/STATUS.md` if applicable, and
   refresh `graphify-out/` with the `--wiki` export as described in section 8.
6. **Verify**: run `./scripts/check.sh` once available; verify airplane-mode
   behavior where applicable; add screenshots for UI changes.
7. **Deliver**: push the branch, open a PR into `main` in English (what changed,
   how to verify, screenshots), do not merge it yourself, and hand off to
   review with a structured summary.
8. **If blocked** (missing decision, credentials, ambiguous source): stop,
   write the context in a comment and set the task to `BLOCKED` with a clear
   question. Do not guess safety-critical content.

---

## 10. Repository layout

```
AGENTS.md                 Agent manual (this file)
README.md                 Public project overview
LICENSE                   GPLv3
docs/STATUS.md            Task and checkpoint status board
docs/wiki/                Curated LLM wiki for agents (English)
docs/adr/                 Architecture Decision Records (one decision per file)
graphify-out/             Knowledge graph, report, HTML view and generated wiki
.github/                  PR template and issue forms
scripts/                  setup.sh, check.sh, deploy-local.sh, owner-build.sh (added by infra tasks)
```

Code modules (`:app`, `:core:*`, `:feature:*`) and build files are added by
the infrastructure tasks (APP-002, APP-003, APP-004).
