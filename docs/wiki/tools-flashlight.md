# Tools: Flashlight & SOS Morse (`:feature:tools`)

APP-502 implements the offline Flashlight and SOS Morse signal tool in
`:feature:tools` and introduces `ToolsScreen` to host both Compass (APP-501)
and Flashlight & SOS inside the **Інструменти** (`tools`) bottom-navigation
tab in `:app`.

## Components

| File | Responsibility |
|---|---|
| `ToolsScreen.kt` | Tabbed host inside `:feature:tools` switching between Compass (default), Flashlight & SOS, Coordinates and Battery saver |
| `flashlight/MorseSignal.kt` | `MorsePulse` and `MorseSignal` pure Kotlin ITU Morse timing generator (`SOS_LETTERS`, `sosSequence()`, `buildSequence()`, `cycleDurationMs()`) |
| `flashlight/TorchController.kt` | `TorchController` interface and `AndroidTorchController` backed by `CameraManager.setTorchMode` |
| `flashlight/FlashlightState.kt` | `FlashlightMode` (`OFF`, `STEADY`, `SOS`), `FlashlightUiState` (`Unavailable`, `Ready`), and `runSosLoop()` |
| `flashlight/FlashlightScreen.kt` | Lifecycle-aware `FlashlightScreen` entry point and stateless `FlashlightContent` UI |

## Morse timing

`MorseSignal.sosSequence(unitMs)` follows standard ITU International Morse
timing ratios (default `unitMs = 200 ms`):

- Dot (`.`): `1 unit` ON
- Dash (`-`): `3 units` ON
- Intra-character gap: `1 unit` OFF
- Inter-character gap: `3 units` OFF
- Trailing word gap before repeat: `7 units` OFF

For `S O S` (`... --- ...`), one complete cycle has 18 pulses totaling
**34 units** (`6,800 ms` at `200 ms/unit`).

## Safety & lifecycle behavior

- **Turns off on stop/exit**: `FlashlightScreen` registers a
  `LifecycleEventObserver` for `Lifecycle.Event.ON_STOP` and cleans up in
  `DisposableEffect.onDispose`, calling `setTorch(false)` and resetting mode to
  `OFF` whenever the screen is stopped, backgrounded, disposed, or when the user
  switches to another tool tab.
- **Cancellation-safe SOS loop**: `runSosLoop()` wraps its pulse loop in
  `try { ... } finally { onLightChange(false) }` so coroutine cancellation or
  hardware failure always turns the torch off.
- **Hardware fallback**: `AndroidTorchController` selects the back-facing
  camera with `FLASH_INFO_AVAILABLE == true` (or any flash-capable camera if
  none is back-facing). Devices without a flash show an explicit Ukrainian
  `Unavailable` card.
- **No runtime permission required**: uses `CameraManager.setTorchMode` (API 23+,
  `minSdk` is 28), so `CAMERA` permission is not requested.

## Accessibility & UI

- All user-visible strings live in `feature/tools/src/main/res/values/strings.xml`
  in Ukrainian.
- Uses pure-black OLED surfaces and glove-friendly `56 dp` minimum touch targets
  from `:core:ui` (`StozharTheme`, `StozharDimens`).
- Exposes `heading()` semantics on titles, polite `liveRegion` on status, error,
  and unavailable notices, and stable `testTag`s for QA.

## Tests

- `MorseSignalTest` (`:feature:tools`): ITU SOS timing ratios, default 34-unit
  cycle duration, empty input handling, invalid argument validation,
  cancellation turns torch off, and hardware error stops loop and turns torch
  off.

## See also

- [tools-compass.md](tools-compass.md) — Compass tool in `:feature:tools`
- [architecture.md](architecture.md) — module layout and dependency rules
- [ui-shell.md](ui-shell.md) — OLED theme and bottom navigation
- [workflow.md](workflow.md) — checks and definition of done
