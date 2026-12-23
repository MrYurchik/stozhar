# Development Workflow

The authoritative operating rules are in [`../../AGENTS.md`](../../AGENTS.md).
This article is the quick reference for day-to-day work.

## Roles

- **Orchestrator**: creates tasks with resolved dependencies, tracks conflicts,
  runs owner checkpoints. Does not write code.
- **Coder**: one task, one branch, one worktree.
- **Reviewer**: checks diff and acceptance criteria; does not edit code.
- **Tester**: installs APK on an emulator, runs scenarios, attaches screenshots
  and logcat.
- **Owner**: tests on a real phone at checkpoints and decides product questions.

## Task lifecycle

`TODO → IN_PROGRESS → REVIEW → MERGED → TESTING → DONE`

Exceptions: `CHANGES_REQUESTED`, `BLOCKED`, `WAITING_OWNER`.

Statuses are recorded in [`../STATUS.md`](../STATUS.md).

## Branch and commit rules

- Branch from `main`: `feat/APP-XXX-short-description` or
  `fix/APP-XXX-short-description`. Latin characters only.
- Commits follow Conventional Commits and include the task id, for example
  `feat(map): add POI filter [APP-303]`.
- Commit messages, PR titles/bodies, review comments and all documentation are
  in English. UI strings are Ukrainian and live only in `strings.xml`.

## Pull request flow

1. Run `./scripts/check.sh` once APP-004 introduces it.
2. Open a PR into `main` with: what changed, how to verify, and screenshots
   for UI changes.
3. Address review comments in the same branch.
4. After green CI and reviewer approval, squash-merge and delete the branch.
   Agents never merge their own PRs.
5. After merge, `./scripts/deploy-local.sh` builds `main`, installs the APK and
   runs the smoke test (APP-005).
6. Post-merge bugs become new `BUG` tasks with steps, expected/actual result
   and logcat, followed by a `fix/` branch and the full cycle.
7. After three failed attempts, mark the task `BLOCKED` with a specific question
   for the owner.

## Parallel work constraints

- Two tasks never edit the same module concurrently.
- `gradle/libs.versions.toml`, `settings.gradle.kts`, `:core:model` and the
  database schema are single-writer resources.
- Each tester uses a dedicated emulator and passes `adb -s <serial>`.

## Definition of Done

- Acceptance criteria met; logic covered by tests; CI green.
- UI covers loading, empty, error and no-network states.
- Feature verified in airplane mode unless it is download-only.
- Tester confirmed the APK from `main`.
- `docs/wiki/` updated and `graphify-out/` refreshed.

## Forbidden

- Pushing to `main` or disabling tests to force green CI.
- Committing secrets, signing keys, `keystore.properties`, AI models or maps.
- Inventing medical content, URLs or checksums.

## Dependencies and releases

- Verify GPLv3 compatibility before adding a dependency.
- Every release has a git tag matching the APK/AAB exactly.

## See also

- [guides-policy.md](guides-policy.md) — safety-critical content rules
- [graphify.md](graphify.md) — documented graph/wiki update loop
