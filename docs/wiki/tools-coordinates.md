# Tools: Coordinates Converter (`:core:model`, `:feature:tools`)

APP-503 implements an offline WGS84 <-> MGRS coordinates converter with one-tap
copying. The pure Kotlin conversion math lives in `:core:model` so map, search,
and marker features can reuse it without Android dependencies. The UI lives as
the third tab (**Координати**) inside `ToolsScreen` in `:feature:tools`.

## Components

| File | Responsibility |
|---|---|
| `core/model/.../MgrsConverter.kt` | `MgrsCoordinate` and `MgrsConverter` (WGS84 <-> MGRS, UTM zone calculation with Norway/Svalbard exceptions, WGS84 decimal/DMS formatting and parsing of decimal or DMS input) |
| `core/model/src/test/.../MgrsConverterTest.kt` | Unit tests covering Ukrainian reference points, global points, band-boundary round trips (both hemispheres), latitude band-edge decodes (GEOTRANS references, precisions 1-5), antimeridian zone-edge decodes (GEOTRANS sweep), precision truncation, special zones, polar rejection, invalid strings, and WGS84 decimal/DMS parsing |
| `core/model/src/test/resources/mgrs_antimeridian_vectors.csv` | GEOTRANS (`mgrs` 1.7.1) decode reference vectors for zones 1 and 60 near the +/-180 antimeridian (bands C-X, precisions 1-5) |
| `core/model/src/test/resources/mgrs_band_edge_vectors.csv` | GEOTRANS (`mgrs` 1.7.1) encode -> decode reference vectors near northern and southern latitude-band boundaries across zones, columns and precisions 1-5 |
| `feature/tools/.../coordinates/CoordinatesState.kt` | `CoordinateInputMode`, `CopiedCoordinate`, `CoordinatesUiState`, and pure transition helpers (`withConvertedInput`, `withInputMode`, `withPrecision`, `restoreCoordinatesUiState`) |
| `feature/tools/.../coordinates/CoordinatesScreen.kt` | Stateful `CoordinatesScreen` (Android `ClipboardManager`, `rememberSaveable` + `CoordinatesUiStateSaver`) and stateless OLED `CoordinatesContent` UI with a viewport-pinned copy confirmation banner |
| `feature/tools/src/test/.../coordinates/CoordinatesStateTest.kt` | Unit tests for default state, mode switching, error states, polar handling, precision changes, restored state across Activity recreation, and the `Saver` round trip |
| `feature/tools/.../ToolsScreen.kt` | Hosts `COMPASS`, `FLASHLIGHT`, `COORDINATES` and `BATTERY` tabs |

## Conversion details

- **Ellipsoid & projection**: WGS84 ellipsoid with standard transverse Mercator
  (UTM) series expansion (Snyder, USGS Professional Paper 1395), sub-centimeter
  accuracy inside each 6-degree zone.
- **Supported latitude range**: `[-80.0, 84.0)` (MGRS bands `C` through `X`,
  omitting `I` and `O`). Polar UPS zones (`A`, `B`, `Y`, `Z`) are rejected by
  `toMgrsOrNull` / `fromMgrsOrNull`.
- **UTM exceptions**: handles Norway (`32V`) and Svalbard (`31X`, `33X`, `35X`,
  `37X`).
- **Precision**: `toMgrs(point, precision)` truncates (floors) easting and
  northing into the containing grid square (`0..5`, where `5` is 1 m). Decoding
  returns the center of the encoded grid square.
- **Band-aware decode**: `fromMgrs` resolves the 2,000,000 m MGRS row cycle by
  decoding every valid candidate at the actual easting and selecting the one
  whose latitude falls inside the encoded latitude band, so southern-hemisphere
  coordinates near band boundaries decode correctly across the full zone width.
  Candidate cycles are bounded to the encoded hemisphere's valid UTM northing
  range (with band-edge overhang), and footprint latitudes beyond `86 deg` are
  rejected so diverged near-pole inverse-series results cannot win the band
  tie-break. Inverse-projection longitudes are wrapped into `[-180, 180)` so
  zone 1 and zone 60 cells touching the +/-180 antimeridian resolve; when no
  candidate cycle lies inside the band (within half a grid cell of overhang)
  decoding returns `null` instead of a point thousands of kilometres away.
- **WGS84 input formats**: `parseWgs84OrNull` accepts decimal degrees
  (`50.45010, 30.52340`, `50.4501° N, 30.5234° E`) and DMS
  (`50°27′00.4″N 30°31′24.2″E`, matching `formatWgs84Dms` output).
- **Zero runtime dependencies**: `:core:model` uses only Kotlin stdlib, `java.util.Locale`,
  and `kotlin.math`.
- **Reference accuracy**: `MgrsConverterTest.matchesReferenceMgrsVectors` asserts
  exact 1 m MGRS strings for 14 global points (including Kyiv, Lviv, Odesa,
  Kharkiv, Uzhhorod and Simferopol) against vectors generated with the
  GEOTRANS-based Python `mgrs` library, plus round-trip decoding within 1 m.

## UI & accessibility

- All user-visible strings are in Ukrainian in
  `feature/tools/src/main/res/values/strings.xml`.
- Pure-black OLED theme and `56 dp` minimum touch targets from `:core:ui`.
- Pre-populated with Kyiv (Maidan Nezalezhnosti, `50.45010, 30.52340`) as an
  offline example.
- Offers three copyable output cards: WGS84 decimal, WGS84 DMS, and MGRS
  (`100 m`, `10 m`, `1 m` precision selectors).
- One-tap copy uses Android `ClipboardManager`. The confirmation banner is
  pinned to the top of the coordinates viewport (inside a `Box`, outside the
  vertical scroll container) instead of being inserted into the scrolling
  column: tapping «Копіювати» on the MGRS card or the lower DMS card, which are
  only reachable after scrolling, keeps the `Скопійовано …` confirmation on
  screen and never shifts the tapped card. The banner keeps a polite
  `liveRegion` announcement for TalkBack and is cleared by the next input,
  mode, precision or clear action.
- Input mode, input text, precision and the resolved point survive Activity
  recreation (rotation, font-scale change, «Don't keep activities»):
  `CoordinatesScreen` holds the state in `rememberSaveable` with
  `CoordinatesUiStateSaver`. `restoreCoordinatesUiState` rebuilds the parsed
  point, formatted outputs and error state from the saved fields, and drops the
  transient copy confirmation, so the restored state is identical to the state
  before recreation (including MGRS mode after a precision change, where the
  input field holds a truncated grid reference while the WGS84 outputs keep the
  full-precision point). The scroll position is restored by
  `rememberScrollState`.
- Requires no runtime permissions and no network access.

## See also

- [domain-model.md](domain-model.md) — `:core:model` contracts
- [tools-compass.md](tools-compass.md) — Compass tool in `:feature:tools`
- [tools-flashlight.md](tools-flashlight.md) — Flashlight & SOS Morse tool in `:feature:tools`
- [architecture.md](architecture.md) — module layout and dependency rules
