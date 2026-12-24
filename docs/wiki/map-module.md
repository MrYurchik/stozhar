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

## Verification

- Unit tests (`:feature:map:testDebugUnitTest`): `MapEngineContractTest`
  covers Ukraine center bounds, zoom clamping, WGS84 pan clamping and
  `MapPackLocator` file validation; `MapEngineControllerTest` covers
  `MapEngineStateController` transitions, generation guards, cancellation
  cleanup, retained handle attachment without emitting `Loading`, and attach
  error handling.
- Instrumented Compose tests (`:feature:map:connectedDebugAndroidTest`):
  `MapScreenTest` verifies the loading, missing-map (with OSM attribution and
  retry), error, and `Ready` overlay states (zoom controls, theme toggle and
  OSM attribution).
- Offline rendering in airplane mode is verified by QA once a valid
  `ukraine.map` file is placed at `<filesDir>/packs/map-ukraine/ukraine.map`.

## See also

- [architecture.md](architecture.md) — module boundaries and stack
- [data-sources.md](data-sources.md) — Mapsforge `ukraine.map` source and license
- [downloads-module.md](downloads-module.md) — pack storage layout
- [ui-shell.md](ui-shell.md) — OLED theme and bottom navigation
