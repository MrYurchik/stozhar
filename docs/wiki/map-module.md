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
| `PoiModels.kt` | POI layer defaults, status, cluster and state models (`PoiDefaults`, `PoiLayerState`, `PoiCluster`) |
| `PoiPackLocator.kt` | Resolves `<filesDir>/packs/poi-ukraine/ukraine.poi` and the import marker file |
| `PoiRepository.kt` | One-time pack import into Room, viewport and nearest-POI queries, process-wide provider |
| `PoiClusterer.kt` | Pure Kotlin Web-Mercator grid clustering with dominant category selection |
| `PoiLayerController.kt` | POI layer state holder (import status, filters, clusters, selection, nearest list) |
| `MapPoiOverlayHolder.kt` | Mapsforge overlay layer drawing category markers and numbered clusters with tap hit-testing |
| `PoiControls.kt`, `PoiDetailCard.kt`, `PoiLabels.kt` | Ukrainian POI filter panel, nearest list, detail card and distance/category formatting |
| `PoiLayerEffects.kt` | Compose effects: import, debounced viewport/nearest loading, overlay updates and tap handling |
| `ShelterModels.kt` | Shelter layer defaults, status, cluster, viewport result and UI state models (`ShelterDefaults`, `ShelterLayerState`, `ShelterCluster`) |
| `ShelterSourceRegistry.kt` | Curated CP-3 Variant A allowlist of approved CC BY municipal and Ministry barrier-free shelter datasets |
| `ShelterPackLocator.kt` | Resolves `<filesDir>/packs/shelters/<source-id>.<ext>` for locally cached offline snapshots |
| `ShelterParsers.kt` | Pure Kotlin parsers for ArcGIS GeoJSON/JSON, Lviv municipal CSVs, Chernivtsi JSON, Zakarpattia GeoJSON, and Ministry barrier-free GeoJSON |
| `ShelterDeduplicator.kt` | Deterministic multi-source deduplication (municipal priority over Ministry monitoring snapshot) |
| `ShelterClusterer.kt` | Pure Kotlin Web-Mercator grid clustering (`60 px` cell) for shelter markers |
| `ShelterLayerController.kt` | Engine-independent shelter layer state holder (`StateFlow<ShelterLayerState>`) |
| `ShelterRepository.kt` | Room-backed offline-first repository with conditional HTTP sync (`If-None-Match` / `If-Modified-Since`) |
| `MapShelterOverlayHolder.kt` | Mapsforge overlay layer rendering diamond shelter markers and numbered clusters with tap hit-testing |
| `ShelterControls.kt`, `ShelterDetailCard.kt`, `ShelterLabels.kt` | Ukrainian shelter filter panel, disclaimer banner, source/date attribution, detail card and kind labels |
| `ShelterLayerEffects.kt` | Compose effects: local load, explicit allowlist refresh, debounced viewport/nearest loading, overlay updates and tap handling |
| `SettlementPackLocator.kt` | Resolves `<filesDir>/packs/settlements-ukraine/UA.zip` and the import marker file |
| `CoordinateSearchParser.kt` | Pure Kotlin parser for WGS84 (decimal, decimal-comma, DMS) and MGRS coordinate queries via `MgrsConverter` |
| `PlaceSearchModels.kt` | Place search defaults, import status, result types (`Coordinates`, `Settlement`, `PoiItem`) and UI state |
| `PlaceSearchRepository.kt` | One-time GeoNames `UA.zip` import and offline search combining coordinates, settlements and POI names (no address search in MVP) |
| `PlaceSearchController.kt` | Engine-independent place search state holder (`StateFlow<PlaceSearchState>`) |
| `PlaceSearchControls.kt`, `PlaceSearchEffects.kt` | Ukrainian search pill, expandable panel, GeoNames attribution and debounced offline query effects |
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
- **Overlay layering**: the expanded POI filter panel sits at the top of the
  viewport and can grow over the right-hand control column. While it is open,
  `+`/`−`, *Ручна точка* and *Моє місце (GPS)* are hidden so nearest rows stay
  fully tappable across their whole width; they return when the panel
  collapses. The panel height is capped at 70% of the map viewport and its
  content scrolls when it exceeds that, and an open detail card is suppressed
  while the panel is expanded so the two never draw over each other.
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
- **Battery saver GPS cadence (APP-504)**: `PositionDefaults.updateInterval()`
  selects 2 s / 5 m normally and 10 s / 20 m in battery saver. `MapScreen`
  observes `PowerSaveSettings.enabled` and calls
  `AndroidGpsLocationSource.refreshCadence()`, which drops and re-creates the
  `requestLocationUpdates` registration at the new cadence without stopping
  tracking (see [tools-battery-saver.md](tools-battery-saver.md)).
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
  manual pin mode/clear callbacks, the POI filter panel, detail card, status
  states, nearest POI list, the hidden-controls-while-expanded layout contract
  (right-edge nearest-row taps open the detail card and collapse the panel),
  re-tapping the already-selected nearest row while the panel is open
  (collapses the panel and restores the detail card), detail-card suppression
  while the panel is open, and capped viewport-count labels;
  `PoiRepositoryTest` imports a Mapsforge v5 `.poi` fixture through the
  bundled SQLite driver into Room and verifies nearest-POI ranking on Kyiv test
  coordinates, category filters, viewport bounds, truncation reporting,
  idempotent re-import and the missing-pack state.
- Offline rendering in airplane mode is verified by QA once a valid
  `ukraine.map` file is placed at `<filesDir>/packs/map-ukraine/ukraine.map`.

## POI layer and filters (APP-303)

- **Data source**: the offline Mapsforge POI pack at
  `<filesDir>/packs/poi-ukraine/ukraine.poi` (the `mapsforge-poi-ukraine`
  entry in `sources.json`, `packId` `poi-ukraine`). `PoiPackLocator` resolves
  the path; `PoiRepository` imports the supported categories into the Room
  `pois` table once per pack version. The import marker
  `.poi-import-marker` stores pack size, modification time and import format
  version, so re-opening the map is instant and a re-downloaded pack triggers
  a clean replace of rows with `sourceId = mapsforge-poi-ukraine`.
- **Pack format**: Mapsforge v5 `.poi` files are SQLite databases.
  `MapsforgePoiPackReader` opens the file read-only with `BundledSQLiteDriver`
  (R-Tree + FTS5 enabled in the bundled SQLite), resolves category ids by their
  English names in `poi_categories` (`Hospitals`, `Pharmacies`,
  `Drinking water sources`, `Fuel stations`, `Police stations`,
  `Fire stations`), reads coordinates from the `poi_index` R-Tree and parses
  `\r`-separated `key=value` tags with `PoiTagMapper`. Medical clinics are
  grouped under `HOSPITAL`; fire/rescue stations map to `DSNS`.
- **Categories and filters**: hospital, pharmacy, drinking water, fuel, police
  and DSNS (fire station) categories are shown as category-colored markers.
  The `POI` pill on the map expands a panel with the layer toggle, six filter
  chips, import status and the nearest-POI list. Each control has a 56 dp touch
  target and Ukrainian labels from `strings.xml`.
- **Panel and detail card interaction**: `PoiControls` expansion state is
  hoisted into `MapReadyViewport`. Selecting a POI from the nearest list or
  from a map marker collapses the panel before the detail card appears, so the
  card is never drawn over a half-visible list; expanding the panel hides the
  detail card until the panel collapses again (the selection survives, and
  switching off the selected POI's category clears it).
- **Clustering**: `PoiClusterer` groups POIs in a Web-Mercator grid whose size
  is held at 56 screen pixels at every zoom level, so zooming in splits
  clusters until individual markers appear. Clusters show the member count and
  the dominant category color; tapping a cluster centers the map and zooms in
  by two levels, tapping a single marker opens the detail card.
- **Detail card**: shows name (or the category label for unnamed POIs),
  category, distance from the active GPS or manual position, address, phone,
  opening hours, source attribution (`OpenStreetMap · ODbL`) and actions
  *Показати на карті* / *Закрити*.
- **Nearest-POI search**: `NearestPoiSearch` computes haversine distances,
  bounding boxes and deterministic ranking (distance, then id) and is shared
  with place search. `PoiRepository.nearest` pre-filters with the Room
  bounding-box query and ranks exact distances; the panel lists the nearest
  POIs around the active position and unit tests verify ordering on Kyiv test
  coordinates.
- **States**: importing, pack missing, ready with visible count, empty
  viewport / filtered-out categories, error with retry, and layer hidden.
  Viewport queries are debounced by 150 ms and read only the POIs inside the
  visible map bounds.
- **Viewport cap and truthful count**: `PoiRepository.queryViewport` loads at
  most `PoiDefaults.VIEWPORT_LIMIT` (3,000) POIs per viewport, ordered by
  distance from the viewport centre. To detect truncation it requests one extra
  row and returns `PoiViewportResult(pois, truncated)`; `queryVisible` remains
  the list-only wrapper. When `truncated` is true,
  `PoiLayerState.isViewportTruncated` is set and the pill and status line render capped
  labels (`POI · 3000+`, `POI у видимій області: 3000+`) instead of claiming an
  exact visible-area total. Because the cap keeps the nearest-to-centre rows,
  country-level zoom can leave far edges of the viewport without markers; the
  capped label documents that the count is a lower bound, not the full
  viewport total. `PoiRepositoryTest` covers the truncation boundary and
  `PoiLayerControllerTest` covers flag lifecycle.

## Shelters layer (APP-305)

- **Approved sources only (CP-3 Variant A)**: `ShelterSourceRegistry` restricts
  all local imports and HTTP refreshes to the owner-approved open CC BY
  datasets documented in `docs/SHELTERS.md`: Kyiv protective structures and
  Points of Invincibility (ArcGIS REST), Lviv municipal CSVs, Chernivtsi
  Points of Invincibility JSON, Zakarpattia GeoJSON, and the Ministry of
  Infrastructure barrier-free monitoring GeoJSON snapshot. OpenStreetMap
  `amenity=shelter` tags, the DSNS registry API, and `nezlamnist.gov.ua` /
  chatbot scraping are explicitly excluded.
- **Room schema v7**: `:core:database` adds dedicated `shelters` and
  `shelter_sync_state` tables (`MIGRATION_6_7`, schema exported to
  `core/database/schemas/ua.stozhar.core.database.StozharDatabase/7.json`) so
  shelters remain separate from `pois` and retain full provenance (`sourceId`,
  `sourcePublisher`, `sourceUrl`, `datasetDate`, `isStale`,
  `isMonitoringSnapshot`, `mergedSourceIds`) plus conditional HTTP sync metadata
  (`etag`, `lastModified`, `recordCount`, `updatedAtEpochMs`, `lastStatus`).
- **Offline-first updates and deduplication**: On map load, `ShelterRepository`
  reads stored Room rows or imports snapshots cached under
  `<filesDir>/packs/shelters/`. Explicit refresh fetches only allowlisted
  sources using `If-None-Match` / `If-Modified-Since` with a consistent
  `User-Agent` and a 10 MiB download cap, rejects HTML responses and CKAN
  `package_show` envelopes before parsing, persists normalized `Last-Modified`
  dates (`YYYY-MM-DD`), replaces rows atomically inside a Room `@Transaction`,
  and preserves existing offline records when offline, empty-parsed, or on
  fetch errors. The ~27.2 MB Ministry barrier-free monitoring GeoJSON is
  disabled by default (`isEnabledByDefault = false`) until streaming import is
  implemented. `ShelterDeduplicator` uses a `0.001°` grid cell (>= 68.5 m E-W
  across Ukraine) and merges
  duplicates within the same kind group (protective/simple/dual-use shelters
  vs Points of Invincibility) when within ~50 m with matching normalized address
  or ~15 m without both addresses, preferring official municipal records over
  the Ministry monitoring snapshot and keeping all contributing source IDs.
- **Safety disclaimer and attribution**: Both the expanded shelter panel and
  every shelter detail card display source name, dataset date, and the
  Ukrainian warning to verify availability beforehand (`strings.xml`). Records
  from the Ministry barrier-free dataset are additionally marked as not an
  official registry / 2025 monitoring data.
- **Overlay and panel behavior**: `MapShelterOverlayHolder` draws diamond
  markers distinct from circular POI markers and clusters at 60 px in
  Web-Mercator coordinates. In `MapReadyViewport`, `poiPanelExpanded` and
  `shelterPanelExpanded` are mutually exclusive; opening either panel hides
  zoom/position controls and suppresses detail cards so nothing overlaps.
- **Unit tests**: `ShelterSourceRegistryTest`, `ShelterParsersTest`,
  `ShelterDeduplicatorTest`, `ShelterClustererTest`,
  `ShelterLayerControllerTest`, and `ShelterRepositoryTest` verify allowlist
  exclusions, direct resource URLs, HTML/CKAN envelope rejection, bounded
  downloads, transactional replacement, RFC 7231 `Last-Modified`
  normalization, duplicate merging across the full Ukraine latitude range,
  clustering, and controller state transitions.

## Offline routing (APP-307)

- **Embedded BRouter core (MIT, GPLv3-compatible)**: Because `org.btools:brouter-core` is not published on Maven Central, `:feature:map` vendors the pure-Java sources from upstream BRouter `v1.7.11` (`ddceb13809a78ed8e0305f6ccf7b9dfa9bef2b68`) under `feature/map/src/main/java/btools/` (`brouter-util`, `brouter-codec`, `brouter-expressions`, `brouter-mapaccess`, `brouter-core`), omitting `Rd5Download.java` so zero HTTP/network code is embedded. Vendored upstream `DefaultLocale` lint findings are scoped in `config/lint/lint.xml` to keep the upstream files verbatim.
- **Profiles and lookup table**: `feature/map/src/main/assets/brouter/` bundles `lookups.dat`, `hiking-mountain.brf` (`RouteProfile.FOOT`), and `car-vario.brf` (`RouteProfile.CAR`). `RoutePackLocator.ensureBundledAssets` copies them into `<filesDir>/packs/brouter/profiles2/` when missing or changed in size.
- **Ukraine segment selection**: `BRouterTiles` catalogs all 15 `5° x 5°` tiles covering Ukraine (`routes-e20-n50` through `routes-e40-n40`), matching `core/sources/src/main/assets/sources.json`. `RoutePackLocator` reads installed `.rd5` files directly from `<filesDir>/packs/routes-<tile>/<tile>.rd5` and maintains a flat symlink directory (`<filesDir>/packs/brouter/segments4/`) for BRouter's `NodesCache` without duplicating segment data, pruning stale links automatically.
- **Offline execution and missing-segment errors**: `BRouterEngine` runs BRouter strictly offline on `Dispatchers.IO`, passing a mutable waypoint list (required because `RoutingEngine.doRouting` clears the list internally). If any required `.rd5` tile covering the start-to-end bounding rectangle is missing/empty—or if BRouter reports a missing neighbor `datafile <tile>.rd5 not found` error during a detour—it returns `RouteStatus.MissingSegment` with the tile name(s) and expected pack path(s).
- **Map UI and overlays**: `RoutePanelPill`, `RoutePanel`, and `RoutePickModeBar` provide Ukrainian UI strings (`strings.xml`) for foot/car profile switching, installed segment counts (`N / 15`), tap-to-pick start/end endpoints (mutually exclusive with manual pin mode), swap/clear actions, distance/duration/ascent summary, BRouter + OSM attribution, and polite live-region errors. `MapRouteOverlayHolder` draws the route polyline and start/end markers on the Mapsforge viewport. In `MapReadyViewport`, `routePanelExpanded` is mutually exclusive with the POI, shelter, and place-search panels.
- **Verification**: `BRouterTilesAndLocatorTest` and `RoutingControllerAndEngineTest` cover catalog alignment, coordinate-to-tile mapping, symlink synchronization, controller transitions, missing-segment errors, and missing-asset errors. Real-segment verification against `E30_N50.rd5` in Kyiv confirmed both profiles offline: `hiking-mountain.brf` (59 nodes, 1305 m, 932 s, 4 m ascent, 0.208 s) and `car-vario.brf` (45 nodes, 1330 m, 214 s, 3 m ascent, 0.085 s).

## Bookmarks & GPX import/export (APP-308)

- **Room schema v10**: `:core:database` adds the `bookmarks` table (`BookmarkEntity`, `BookmarkDao`, `MIGRATION_9_10`, schema exported to `core/database/schemas/ua.stozhar.core.database.StozharDatabase/10.json`). Each row stores a stable string `id` (UUID by default), `name`, nullable `note`, `latitude`, `longitude`, nullable `elevationMeters`, `category` key, nullable `symbol`, nullable `colorHex`, `createdAtEpochMs`, and `updatedAtEpochMs`.
- **GPX 1.1 round-trip codec (`GpxBookmarkCodec`)**: Pure Kotlin XML encoder/decoder using safe DOM parsing (DOCTYPE/external entities disabled). Preserves all fields verbatim across export/import round-trips: exact IEEE 754 `lat`/`lon`, `<ele>`, `<time>` (ISO-8601 UTC milliseconds), `<name>`, `<desc>` (omitted when `null` so `null` vs `""` is preserved), `<sym>`, `<type>` (`BookmarkCategory.key`), and `<extensions>` (`stozhar:id`, `stozhar:color`, `stozhar:updatedAt` matched strictly on `BookmarkDefaults.STOZHAR_GPX_NAMESPACE` and exact local name so foreign extension elements are ignored). External GPX waypoints without Stozhar extensions import cleanly (`<cmt>` fallback for note, generated UUID, malformed coordinates counted as skipped).
- **Offline repository and overlay**: `BookmarkRepository` wraps `BookmarkDao` on `Dispatchers.IO` with zero network access. `MapBookmarkOverlayHolder` draws colored bookmark dots with a white halo (and selection ring), validates ASCII hex digits strictly in `resolveBookmarkColor()`, supports tap hit-testing, and provides tap-to-pick mode for creating a bookmark directly on the map. Direct map taps on bookmarks, POIs, or shelters mutually clear the other detail-card selections so cards never stack.
- **Map UI and SAF import/export**: `BookmarkPanelPill`, `BookmarkPanel`, `BookmarkPickModeBar`, `BookmarkDetailCard`, and `BookmarkEditorDialog` expose Ukrainian UI strings (`strings.xml`) for create, edit (preserving full-precision unchanged coordinates and `""` notes), delete (clearing selection only for the deleted bookmark), category selection, coordinate/elevation validation, Room/IO error feedback via `BookmarkStatus.Error`, and bounded Android Storage Access Framework (`CreateDocument` / `OpenDocument` capped at 16 MiB) GPX export/import. In `MapReadyViewport`, `bookmarkPanelExpanded` is mutually exclusive with the POI, shelter, place-search, and route panels.
- **Tests**: `GpxBookmarkCodecTest` verifies full-field round-trip (including Ukrainian apostrophes, quotes, newlines, XML special characters, `null` vs empty note, `0.0` elevation), empty list round-trip, external GPX import with skipped invalid waypoints, foreign-namespace extension isolation (both alongside `stozhar:*` and without Stozhar extensions), DOCTYPE/XXE rejection, bounded UTF-8 stream reading, malformed XML rejection, entity mapping, and strict ASCII hex color resolution. `BookmarkControllerTest` covers selection, deletion refresh, tap-to-pick, and edit dialog state. `StozharDatabaseMigrationTest.migration9To10CreatesBookmarksTable` validates Room schema upgrade from v9 to v10.

## See also

- [architecture.md](architecture.md) — module boundaries and stack
- [data-sources.md](data-sources.md) — Mapsforge `ukraine.map` source and license
- [downloads-module.md](downloads-module.md) — pack storage layout
- [ui-shell.md](ui-shell.md) — OLED theme and bottom navigation
