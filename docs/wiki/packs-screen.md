# Packs Management Screen (`:feature:packs`)

APP-205 implements the offline packs management UI in `:feature:packs` and
wires it as a secondary route (`PACKS_ROUTE = "packs"`) opened from the Home
tab in `:app`.

## What ships in the module

| Path | Purpose |
|---|---|
| `PacksModels.kt` | `PacksUiState`, `PackItemUiModel`, `PacksMessage`, `PackActionResult`, `PacksGateway`, `PacksStateMapper` |
| `PackStorageCalculator.kt` | Recursive directory sizing, per-pack byte totals and volume free-space lookup |
| `PackLabels.kt` | Ukrainian string resource mapping for pack categories, known pack IDs and failure codes |
| `AndroidPacksGateway.kt` | Production gateway connecting `:core:sources` and `:core:download` |
| `PacksViewModel.kt` | StateFlow controller handling loading, storage refresh, update checks and download lifecycle actions |
| `PacksScreen.kt` | Pure-black OLED Compose screen with loading, empty, error, offline, progress and delete-confirmation states |
| `res/values/strings.xml` | All user-visible UI text in Ukrainian |

## Controls and states

- **Storage summary**: shows total bytes used under `filesDir/packs`,
  available volume space, a persistent Wi-Fi-only toggle, and a manual
  "Check for updates" button.
- **Download / Update**: resolves live source metadata via
  `PackUpdateChecker.checkPack()` via `PackUpdateResolver` when no usable
  snapshot is cached (`FAILED` or incomplete snapshots are re-checked for
  downloads; cached updates must satisfy `updateAvailable` and have a valid
  `DownloadSpec`), and enqueues work via `DownloadCoordinator.enqueue()`.
  Query-only sources such as `OverpassEntry` (`poi-overpass`) are flagged
  with `isQueryOnly`, hide download/update actions, and display an online
  query status label. Start failures propagate `errorCode` through
  `PacksMessage` for localized formatting via `PackLabels.errorMessage()`.
  Large packs are never auto-downloaded.
- **Pause / Resume / Retry / Cancel**: delegates directly to
  `DownloadCoordinator` while keeping any previously installed version intact.
- **Delete**: asks for confirmation in an `AlertDialog`, cancels any active
  work, deletes the pack directory recursively and clears its update snapshot.
- **States**: loading spinner, empty state, source-registry load error with
  retry, persistent offline banner when `NetworkStatus.NONE`, and polite
  `liveRegion` banners for feedback messages.

## Navigation and accessibility

- `PACKS_ROUTE` lives outside the five bottom-navigation tabs and is opened
  from the Home screen button (`home_packs_action`).
- Touch targets are at least `56.dp` (`StozharDimens.MinTouchTarget`) and the
  list scrolls vertically via `LazyColumn` so labels stay usable at 200% font
  scale.

## First-run onboarding wizard (APP-206)

`:feature:packs` also provides `OnboardingScreen` (`ONBOARDING_ROUTE = "onboarding"`),
reachable from the Home screen and from the Packs management screen without
blocking the Home start destination. Automatic first-run launch based on
`OnboardingPrefs.isCompleted()` is intentionally deferred and is not yet wired
into `:app`'s `startDestination`.

| Path | Purpose |
|---|---|
| `OnboardingBundle.kt` | Preset bundles (`MINIMAL`, `RECOMMENDED`, `FULL`) and `OnboardingBundleCalculator` deriving sizes from `:core:sources` and live `PackUpdateInfo` |
| `OnboardingModels.kt` | `OnboardingUiState`, `OnboardingMessage`, `OnboardingStartResult`, `OnboardingGateway` |
| `AndroidOnboardingGateway.kt` | Connects `:core:device` (`DeviceCapabilityProfiler`), `:core:sources`, `:core:download` and `OnboardingPrefs` |
| `OnboardingViewModel.kt` | Auto-selects the best fitting bundle, blocks oversized bundles and handles offline/error/skip flows |
| `OnboardingScreen.kt` | Pure-black OLED Compose wizard with storage summary, three preset bundle cards and blocked-state feedback |
| `OnboardingFeedback.kt` | Dismissible `OnboardingMessageBanner` used for transient wizard feedback |

Bundles apply `DownloadPolicy.DEFAULT_HEADROOM_BYTES` (32 MiB) when checking
available space. Kiwix ZIM entries without a fixed size in `sources.json` are
reported with `unknownSizeCount` rather than hardcoded bytes. AI model presets
use Apache-2.0 Qwen3 models.

Transient feedback placement follows the action that produced it
(`OnboardingMessage.placement`): `NoStorageAvailable` from the initial snapshot
is rendered under the header, while start-button feedback (`Offline`,
`StartFailed`, `StartPartialFailure`) is rendered inside the footer actions item
next to the primary CTA, and the list scrolls to that item when it appears so
the message is visible without manual scrolling.

## Tests

- `PackStorageCalculatorTest`: recursive size, missing dir, free-space lookup.
- `PackUpdateResolverTest`: cached `FAILED`/incomplete recovery on download and
  `updateAvailable` gating on update.
- `PacksStateMapperTest`: update/installed merging, bundled and query-only
  (`OverpassEntry`) packs, lifecycle action flags and failure code mapping.
- `PacksViewModelTest`: initial load, empty state, error recovery, offline
  download, action error code propagation, delete confirmation, Wi-Fi-only
  toggle and update checks.
- `OnboardingBundleCalculatorTest`: preset sizes from sources, live update
  size overrides, unknown Kiwix size tracking, exact storage boundary blocking
  and all-installed behavior.
- `OnboardingViewModelTest`: default bundle selection, blocked selection
  rejection, no-storage recovery, offline guard, skip flow and retry recovery,
  plus `refreshed device profile survives subsequent flow emissions`,
  `partial start failure stays on screen without completing onboarding`,
  `mid-loop offline start reports skipped offline packs without completing`,
  and `illegal state during start reports start failed`.
- `OnboardingMessagePlacementTest`: placement of top vs footer feedback messages
  and footer item index calculation for the onboarding list.
- `OnboardingFeedbackVisibilityTest` (`:feature:packs` instrumented Compose test):
  offline and start-failure feedback stays displayed after scrolling to the
  footer CTA, «Закрити» dismisses it, and `NoStorageAvailable` stays visible at
  the top of the list.

## See also

- [downloads-module.md](downloads-module.md) — downloader and update checker contracts
- [ui-shell.md](ui-shell.md) — OLED theme and navigation shell
- [sources-module.md](sources-module.md) — bundled `sources.json` registry
