# Tools: Battery Saver Mode (`:core:model`, `:core:ui`, `:feature:tools`, `:feature:map`, `:core:llm`, `:app`)

APP-504 adds an app-wide battery saver switch: GPS fixes arrive less often,
in-app animations are disabled and local AI is turned off. The switch lives as
the fourth tab (**Економія**) inside `ToolsScreen` in `:feature:tools`; every
effect takes effect immediately, without restarting the app or leaving the
screen.

## Components

| File | Responsibility |
|---|---|
| `core/model/.../PowerSavePolicy.kt` | Shared policy values: normal GPS cadence (2 s / 5 m), battery-saver cadence (10 s / 20 m), the local-AI block message and display helpers (`gpsIntervalSeconds`) |
| `core/ui/.../power/PowerSaveSettings.kt` | `PowerSaveSettings` contract (`enabled: StateFlow<Boolean>`, `setEnabled`), in-memory `MutablePowerSaveSettings`, and the process-wide `SharedPreferencesPowerSaveSettings` singleton (`PowerSaveSettings.create(context)`) |
| `core/ui/.../motion/LocalAnimationsEnabled.kt` | Compose `CompositionLocal` provided as `false` while battery saver is on |
| `feature/tools/.../battery/BatterySaverScreen.kt` | Lifecycle-aware `BatterySaverScreen` plus stateless `BatterySaverContent`: toggle card, live status card and the three effect cards |
| `feature/tools/.../battery/BatterySaverUiState.kt` | `BatterySaverUiState`: derives `gpsIntervalSeconds`, `animationsEnabled` and `localAiEnabled` from the single toggle value |
| `feature/map/.../LocationModels.kt` | `GpsUpdateInterval` and `PositionDefaults.updateInterval(powerSaveEnabled)` |
| `feature/map/.../AndroidGpsLocationSource.kt` | Reads the cadence from `powerSaveEnabled`; `refreshCadence()` re-registers the live `LocationManager` listener when the cadence changes |
| `core/llm/.../LlmEngine.kt`, `LlmPowerSaveController.kt` | `LlmEngine` refuses `load`/`generate` with `LlmException(PowerSavePolicy.LOCAL_AI_DISABLED_MESSAGE)` while battery saver is on; `LlmPowerSaveController.apply()` cancels a generation and unloads a resident model immediately |
| `app/.../navigation/NavTransitions.kt` | Navigation enter/exit transitions: cross-fade (700 ms) when enabled, `EnterTransition.None`/`ExitTransition.None` in battery saver |
| `app/.../navigation/StozharApp.kt` | Collects the mode once, provides `LocalAnimationsEnabled`, passes it to the `NavHost` transitions and switches the Assistant tab to `LocalAiDisabledScreen` |

## Where the state lives and why

- The state store is in `:core:ui` because every feature module and `:app`
  already depend on it; keeping the switch there avoids feature-to-feature
  dependencies. The numeric policy lives in the pure-Kotlin `:core:model` so the
  map, the tools UI, `:core:llm` and `:app` agree on one source of truth.
- `PowerSaveSettings.create(context)` returns one process-wide instance backed
  by `SharedPreferences` (`stozhar_power_save` / `battery_saver_enabled`,
  default off). `setEnabled` updates the `StateFlow` before persisting, so
  observers react in the same frame as the toggle.
- `MutablePowerSaveSettings(initialEnabled, persist)` is the unit-testable
  core; the `SharedPreferences` wrapper only supplies load/persist lambdas.

## Effects and immediate application

1. **Lower GPS frequency** — `PositionDefaults.updateInterval(true)` returns
   `GpsUpdateInterval(10_000 ms, 20 m)` instead of `(2_000 ms, 5 m)`.
   `AndroidGpsLocationSource` records the cadence it registered and, when
   `MapScreen`'s `LaunchedEffect(powerSaveEnabled)` calls `refreshCadence()`,
   drops and re-creates the `requestLocationUpdates` registration at the new
   cadence without losing tracking state. The predicate is read through
   `rememberUpdatedState`, so `start()` on the next resume also uses the
   current mode. `dumpsys location` shows the app listener switching between
   `minTime=2000`/`minDistance=5` and `minTime=10000`/`minDistance=20`.
2. **Disable animations** — `:app` provides `LocalAnimationsEnabled = false`
   and configures the `NavHost` with `EnterTransition.None` /
   `ExitTransition.None` for enter, exit, pop-enter and pop-exit, read through
   `rememberUpdatedState` so a toggle made after the graph was composed is
   honoured by the next navigation. Indeterminate progress indicators
   (`CircularProgressIndicator`) and the `Switch` thumb keep animating: they
   communicate loading and control state rather than decorative transitions.
   `LocalAnimationsEnabled` is the shared hook for future animated components.
3. **Disable local AI** — `LlmEngine` accepts `isPowerSaveEnabled: () -> Boolean`
   (default `{ false }`). While it reports `true`, `load` throws
   `LlmException(PowerSavePolicy.LOCAL_AI_DISABLED_MESSAGE)` before touching
   the native bridge, a load that completes after the toggle is released
   immediately, and `generate` fails the flow with the same exception.
   `LlmPowerSaveController(engine, isPowerSaveEnabled).apply()` performs the
   immediate stop: it cancels an active generation, waits for it and unloads a
   resident model; a load already in flight releases itself. The Assistant tab
   (`:feature:assistant` chat is APP-607) explains the state instead of the
   development placeholder while the mode is on, so the switch is visible in
   the current shell too. APP-607 wires the engine with
   `isPowerSaveEnabled = { powerSave.enabled.value }` and calls the controller's
   `apply()` when `enabled` turns `true`.

## UI and accessibility

- All strings are Ukrainian in `feature/tools/src/main/res/values/strings.xml`
  and `app/src/main/res/values/strings.xml`; numbers in the copy come from
  `PowerSavePolicy` (`%1$d с`, `%2$d с`, `%3$d м`).
- The toggle card uses `Modifier.toggleable` with `Role.Switch` and a `Switch`
  indicator, a 56 dp minimum touch target, OLED surfaces and stable test tags:
  `tools_tab_battery`, `battery_saver_toggle`, `battery_saver_status`,
  `battery_saver_effect_gps`, `battery_saver_effect_animations`,
  `battery_saver_effect_ai`.
- The status card announces changes with a polite `liveRegion`; the toggle
  state survives Activity recreation and process death via the persisted
  setting.
- Works fully offline; no permissions or network access are required.

## Tests

- `PowerSavePolicyTest` (`:core:model`): normal cadence equals the geolocation
  defaults, battery saver strictly lowers the fix rate, block message present.
- `PowerSaveSettingsTest` (`:core:ui`): default off, synchronous publish and
  persist, duplicate set is a no-op, restored state, observer flow emission.
- `GpsUpdateIntervalTest` (`:feature:map`): 2 s / 5 m normal, 10 s / 20 m in
  battery saver, saver strictly rarer.
- `BatterySaverStateTest` (`:feature:tools`): off keeps 2 s, animations and
  local AI; on yields 10 s, no animations and local AI off.
- `NavTransitionsTest` (`:app`): battery saver disables navigation animations,
  disabled transitions are `None`, enabled transitions are cross-fades.
- `LlmEngineTest` (`:core:llm`): load/generate rejected while the gate is on, a
  mid-load toggle releases the native handle, `applyPowerSave()` unloads a
  resident model and cancels an active generation, and it is a no-op when the
  mode is off.

## See also

- [architecture.md](architecture.md) — module layout and dependency rules
- [domain-model.md](domain-model.md) — `:core:model` contracts
- [ui-shell.md](ui-shell.md) — theme, navigation and animation policy
- [map-module.md](map-module.md) — geolocation and manual position
- [local-ai.md](local-ai.md) — llama.cpp engine API
- [tools-compass.md](tools-compass.md), [tools-flashlight.md](tools-flashlight.md), [tools-coordinates.md](tools-coordinates.md) — other Tools tabs
