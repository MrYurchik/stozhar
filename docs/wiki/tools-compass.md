# Tools: Compass (`:feature:tools`)

APP-501 implements the offline Compass tool in `:feature:tools` and wires it to
the **Інструменти** (`tools`) bottom-navigation tab in `:app`.

## Components

| File | Responsibility |
|---|---|
| `CompassMath.kt` | `CardinalDirection`, `CompassAccuracy`, azimuth normalization, circular shortest-delta smoothing, degree rounding |
| `CompassState.kt` | `CompassReading`, `CompassUiState` (`Loading`, `Unavailable`, `Active`) and `toUiState()` mapper |
| `CompassSensorSource.kt` | `CompassSensorSource` interface and `AndroidCompassSensorSource` backed by `SensorManager` |
| `CompassDial.kt` | Pure-black OLED rotating compass rose with fixed top lubber line and TalkBack description |
| `CompassScreen.kt` | Lifecycle-aware `CompassScreen` entry point and stateless `CompassContent` UI |

## Sensor behavior

- **Magnetometer required**: `AndroidCompassSensorSource.isAvailable` checks for
  `Sensor.TYPE_MAGNETIC_FIELD` plus either `Sensor.TYPE_ROTATION_VECTOR`
  (preferred) or `Sensor.TYPE_ACCELEROMETER`. When absent, `CompassScreen`
  immediately shows the `Unavailable` state explaining that the magnetometer is
  missing and offering offline orientation tips (sun, Polaris, landmarks) rather
  than displaying fabricated angles.
- **Battery friendly**: sensor listeners are registered inside
  `repeatOnLifecycle(Lifecycle.State.STARTED)` and unregistered automatically
  when the screen stops.
- **Display rotation**: azimuth matrices are remapped for `Surface.ROTATION_90`,
  `ROTATION_180` and `ROTATION_270` using `DisplayManager`.
- **Smoothing**: exponential circular smoothing (`alpha = 0.2f`) wraps across
  the `359° / 0°` north boundary without jumping the wrong way around the dial.
- **Field strength**: magnetic field magnitude in `µT` is displayed alongside
  sensor accuracy so users can spot nearby metal or magnetic interference.
- **Calibration prompt**: shown automatically whenever accuracy is `LOW`,
  `UNRELIABLE` or `UNKNOWN`, and toggleable on demand when accuracy is `MEDIUM`
  or `HIGH`.
- **Permissions & network**: requires no Android runtime permissions and works
  completely offline in airplane mode.

## Accessibility & UI

- All user-visible strings live in `feature/tools/src/main/res/values/strings.xml`
  in Ukrainian.
- Uses pure-black OLED surfaces from `:core:ui` (`StozharTheme`, `StozharDimens`).
- Vertically scrollable layout so all text and controls remain reachable at a
  200% font scale.
- Exposes `heading()` semantics on titles, polite `liveRegion` on loading,
  accuracy, calibration and unavailable notices, and a full azimuth + direction
  `contentDescription` on the compass dial.

## Tests

- `CompassMathTest` (`:feature:tools`): normalization, non-finite handling,
  eight-sector cardinal boundaries, shortest-angle wrap-around delta,
  circular smoothing, degree rounding, `CompassAccuracy` mapping and
  `toUiState()`.

## See also

- [architecture.md](architecture.md) — module layout and dependency rules
- [ui-shell.md](ui-shell.md) — OLED theme and bottom navigation
- [workflow.md](workflow.md) — checks and definition of done
