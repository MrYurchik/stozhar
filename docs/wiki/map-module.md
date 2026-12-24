# Offline Map Module (`:feature:map`)

`:feature:map` implements offline vector map rendering for Ukraine using
Mapsforge (`0.25.0`, LGPLv3 — compatible with GPLv3), isolated behind the
engine-agnostic `MapEngine` interface (APP-301).

## What ships in the module

| Path | Purpose |
|---|---|
| `MapEngine.kt` | Engine-agnostic contract (`MapEngine`, `MapEngineState`, `MapCameraPosition`, `MapTheme`, `MapDefaults`) |
| `MapEngineStateController.kt` | Engine-independent state machine managing IO loading, generation guards, retained unattached handles, and view attachment |
| `MapPackLocator.kt` | Resolves `<filesDir>/packs/map-ukraine/ukraine.map`, matching `DownloadStorage` and `sources.json` |
| `MapsforgeMapEngine.kt` | Offline-only Mapsforge implementation wrapping `MapView`, `MapFile`, `ManagedTileRendererLayer` and `TileCache` |
| `StozharDarkRenderTheme.kt` | Loads the bundled OLED dark render theme (`assets/mapsforge/stozhar-dark.xml`) |
| `MapScreen.kt` | Compose screen wired to the Map bottom-navigation tab with loading, empty, error and ready states |
| `MapScreenActions.kt` | Action callbacks and overlay UI components (`MapTopStatusBar`, `MapZoomControls`, `OsmAttributionBadge`) |
| `LocationModels.kt` | Pure Kotlin geolocation models (`LocationFix`, `AccuracyLevel`, `GpsStatus`, `PositionState`), accuracy classifier and coordinate formatter |
| `PositionStateController.kt` | Engine-independent state machine for GPS lifecycle, permission-denied state, accuracy updates, and manual position override |
| `AndroidGpsLocationSource.kt` | Platform-only `LocationManager` (`GPS_PROVIDER`) wrapper with zero Google Play Services dependency |
| `MapPositionOverlayHolder.kt` | Mapsforge overlay holder drawing the GPS accuracy circle, GPS dot, manual position pin, and tap-to-pin layer |
| `MapPositionControls.kt` | Ukrainian Compose overlay UI for GPS status/accuracy banner, manual pin mode bar, and GPS/pin action buttons |
| `MapPositionBindings.kt` | Wiring helpers connecting `MapScreen` to `AndroidGpsLocationSource`, `PositionStateController`, and `MapsforgeMapEngine` |
| `assets/mapsforge/stozhar-dark.xml` | Self-contained Mapsforge v5 dark render theme (`#000000` background, amber roads, teal borders) |
| `res/values/strings.xml` | Ukrainian UI strings, control descriptions and OSM attribution |

## Architecture

- Downstream map tasks (APP-302 geolocation, APP-303 POI, APP-305 shelters,
  APP-306 place search, APP-307 routes, APP-308 markers) interact with
  `MapEngine` rather than Mapsforge classes directly.
- `MapsforgeMapEngine` delegates state transitions to `MapEngineStateController`
  and reads strictly from a local `.map` file using `MapFile` and
  `ManagedTileRendererLayer` (avoiding wasted initial `RenderThemeFuture`
  compilation and releasing replaced themes safely), with zero network calls
  or online tile sources.
- When a map opens before `MapViewHost` is attached, `MapEngineStateController`
  retains the opened handle and attaches it synchronously inside
  `attachActiveMapIfPresent()` without re-opening `MapFile` or transitioning
  back through `Loading`.
- Before opening a file for rendering, `loadMap` validates the file header with
  `MapFile` and transitions to `MissingMap` (absent or empty file) or `Error`
  (unreadable/corrupt header).
- Native resources (`TileRendererLayer`, `TileCache`, `MapDataStore`, `MapView`)
  are released deterministically on `detachMapView()` and `release()`.

## UI and controls

- **Zoom and pan**: Native Mapsforge touch gestures (pinch-to-zoom and drag
  pan) plus explicit `+` / `−` buttons sized to `StozharDimens.MinTouchTarget`
  (56 dp) for gloved or stressed operation.
- **Dark theme**: Defaults to `MapTheme.DARK` (`stozhar-dark.xml`), with a
  top-right toggle switching to `MapsforgeThemes.DEFAULT` (light) and back.
- **OSM attribution**: Always-visible `© OpenStreetMap contributors · ODbL`
  badge in the map viewport (and in the missing-map state).
- **States**: `Loading`, `MissingMap` (explains that `ukraine.map` has not been
  downloaded yet, with a retry button), `Error` (polite live region + retry
  button), and `Ready`.

## Map file location

`MapPackLocator.from(context)` looks at:

```text
<context.filesDir>/packs/map-ukraine/ukraine.map
```

This matches `DownloadRuntime` (`filesDir/packs`) and the
`mapsforge-map-ukraine` entry in `core/sources/src/main/assets/sources.json`.

## Geolocation and manual position (APP-302)

- **Platform GPS without Google Play Services**: `AndroidGpsLocationSource` uses
  Android's `LocationManager` (`GPS_PROVIDER`) directly and declares
  `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` in `:feature:map`'s
  manifest (`android.hardware.location.gps` marked `required="false"`).
- **Accuracy indicator**: `classifyAccuracy()` maps horizontal accuracy into
  `HIGH` (≤ 20 m), `MEDIUM` (≤ 100 m), `LOW` (> 100 m), and `UNKNOWN`. Both a
  Ukrainian status banner (`GPS ±N м · <quality>`) and a translucent Mapsforge
  `Circle` overlay reflect the latest fix.
- **Manual position pin (GPS jamming)**: Users can toggle manual pin mode to
  tap anywhere on the map or press *Закріпити в центрі*. While a manual pin is
  set, it overrides GPS as `effectivePosition` and disables auto-follow so
  jammed/spoofed fixes cannot pull the camera away. A distinct amber marker
  renders on the map, and *Скинути* clears the override.
- **Permission denied**: Runtime permissions are requested only when the user
  taps *Моє місце (GPS)*. Denying or revoking permission (or `SecurityException`
  / disabled GPS provider) transitions cleanly to `GpsStatus.PermissionDenied`
  (or `ProviderDisabled`) while leaving map browsing and manual pinning fully
  usable.
- **Z-ordering**: `MapsforgeMapEngine` inserts the base `TileRendererLayer` at
  index `0` so position overlays always render above map tiles, including after
  theme switches.

## Verification

- Unit tests (`:feature:map:testDebugUnitTest`): `MapEngineContractTest`
  covers Ukraine center bounds, zoom clamping, WGS84 pan clamping and
  `MapPackLocator` file validation; `MapEngineControllerTest` covers
  `MapEngineStateController` transitions, generation guards, cancellation
  cleanup, retained handle attachment without emitting `Loading`, and attach
  error handling; `PositionStateControllerTest` covers accuracy classification
  and sanitization, coordinate formatting, permission-denied and provider
  lifecycle transitions, and manual position override under GPS jamming.
- Instrumented Compose tests (`:feature:map:connectedDebugAndroidTest`):
  `MapScreenTest` verifies the loading, missing-map (with OSM attribution and
  retry), error, `Ready` overlay states (zoom controls, theme toggle and OSM
  attribution), permission-denied banner and controls, GPS accuracy indicator,
  and manual pin mode/clear callbacks.
- Offline rendering in airplane mode is verified by QA once a valid
  `ukraine.map` file is placed at `<filesDir>/packs/map-ukraine/ukraine.map`.

## See also

- [architecture.md](architecture.md) — module boundaries and stack
- [data-sources.md](data-sources.md) — Mapsforge `ukraine.map` source and license
- [downloads-module.md](downloads-module.md) — pack storage layout
- [ui-shell.md](ui-shell.md) — OLED theme and bottom navigation
