# Data Sources

Every external data source must be verified (availability, license, terms of
use, size, update signal) before implementation. APP-201 completed the live
verification on 2026-12-23; the full evidence, headers, sizes and reproducible
commands are in [`../SOURCES.md`](../SOURCES.md). This page is the short
agent-facing summary.

## Verified sources

| Data | Verified source | Update signal | Range | Integrity | License |
|---|---|---|---|---|---|
| Map | `https://download.mapsforge.org/maps/v5/europe/ukraine.map` (833.5 MiB; mirror `ftp-stud.hs-esslingen.de`) | `ETag` + `Last-Modified` | Yes | Size + format open | ODbL 1.0 (OSM) |
| POI | `https://download.mapsforge.org/pois/v5/europe/ukraine.poi` (257.0 MiB; `/pois/`, not `/maps/`) | `ETag` + `Last-Modified` | Yes | Size + format open | ODbL 1.0 (OSM) |
| Additional POI | Overpass API, per oblast: `overpass.openstreetmap.fr` (working), `ovp.dresel.systems` (fallback) | Query date + `osm3s.timestamp_osm_base` | n/a (POST) | None (dynamic) | ODbL 1.0 (OSM) |
| Settlements | `https://download.geonames.org/export/dump/UA.zip` (2.3 MiB, 45,764 rows) | `ETag` + `Last-Modified` | Yes | Size + test parse | CC BY 4.0 |
| Routes | `https://brouter.de/brouter/segments4/<tile>.rd5` (15 tiles for Ukraine, 478.7 MiB total) | `ETag` + `Last-Modified` | Yes | Size + RD5 test | MIT (BRouter) + ODbL (OSM) |
| Wikipedia | `https://library.kiwix.org/catalog/v2/entries?lang=ukr&count=-1` (10 Wikipedia ZIMs, 27 MB to 26.2 GiB) | Catalogue `updated`/`issued` + file name date | Yes | SHA-256 from `.sha256` sidecar / `digest` header | CC BY-SA 4.0 (Wikipedia) |
| AI models | Hugging Face `/api/models/<repo>` and `/resolve/<revision>/<file>` | Revision commit `sha` + LFS SHA-256 | Yes | SHA-256 from `lfs.oid` / `X-Linked-Etag` | Apache-2.0 (Qwen3) / Gemma Terms (Gemma 3) |
| Guides | Local `content/guides/` inside the APK | App version | n/a | Source copy + CI text match | Per guide source (verbatim MoH/DSNS/TCCC) |

## Corrections and caveats found by APP-201

- **POI path:** PLAN.md's `ukraine.poi` is not under `/maps/`; use
  `/pois/v5/europe/ukraine.poi` (the `/pois/europe/ukraine.poi` legacy file is
  older and pairs with the v4 map).
- **Mapsforge:** primary server says "not suitable for mass downloads"; use
  conditional requests and keep the Esslingen mirror as fallback.
- **Overpass:** the main `overpass-api.de` instance was at capacity (HTTP 502)
  during verification and its FOSSGIS terms discourage apps that only consume
  OSM data (valid User-Agent, 1 connection for scripts, no bulk downloads).
  `overpass.openstreetmap.fr` and `ovp.dresel.systems` served Ukraine data;
  `overpass.private.coffee` was down and `overpass.osm.ch` has Switzerland-only
  data. Use endpoint fallback, one query at a time, per oblast, with backoff.
- **Kiwix:** downloads redirect to MirrorBrain mirrors; the catalogue exposes
  size/date/article count but no checksum (use `.sha256` sidecar). ZIM URLs
  change with each snapshot, so update checks belong to the catalogue.
- **Hugging Face:** pin a revision and verify the LFS SHA-256. Anonymous
  clients get 401 on gated repos (for example `google/gemma-3-4b-it-qat-q4_0-gguf`);
  only non-gated repos work without accounts. Gemma uses the custom Gemma
  Terms of Use, while Qwen3 is Apache-2.0.
- **GeoNames:** duplicate place names exist; rank search results by feature
  code and population.

## Rules

- Full APP-201 report: [`../SOURCES.md`](../SOURCES.md). Update it when a
  source URL, path or policy changes.
- No own server or proxy: the app downloads from original sources only.
- Record version, size and date where the source exposes them; show the user
  the date and size before downloading.
- Downloads never auto-fetch large files; the user confirms.
- Integrity: SHA-256 when the source provides it (Kiwix, Hugging Face),
  otherwise size plus a test open (Mapsforge, BRouter, GeoNames). Write to
  `.part`, verify, then atomically replace; keep the old version intact on
  failure.
- Shelter data requires a separate source decision (CP-3): OSM
  `amenity=shelter` is not a bomb shelter (only 27 of 10,331 Ukrainian
  `amenity=shelter` elements are `shelter_type=bomb_shelter`); only approved
  sources may be shown in APP-305. APP-304 verified municipal open datasets
  (Kyiv, Lviv, Chernivtsi, Odesa, Ternopil, Zakarpattia), the Ministry
  barrier-free monitoring layer and the lack of public DSNS/Points of
  Invincibility data; see [shelters.md](shelters.md) and
  [`../SHELTERS.md`](../SHELTERS.md).
- Never commit downloaded maps, ZIM files, routing segments or model files to
  git.

## Device and packs

- Pack sets offered by the first-run wizard: Minimal, Recommended, Full. Sizes
  come from the sources; never offer a set that exceeds free storage.
- The device profile (RAM, available RAM, ABI, CPU features, free space,
  Android version) informs model recommendations and pack selection.
- Attribution obligations for APP-703: OpenStreetMap contributors / ODbL,
  GeoNames / CC BY 4.0, Wikipedia / CC BY-SA 4.0, libkiwix GPLv3, and the
  model license actually chosen in APP-602.

## Registry and adapters

APP-202 turns the verified sources into the bundled
`core/sources/src/main/assets/sources.json` registry and the adapters in
`:core:sources`: HTTP file, Kiwix catalogue, Hugging Face, Overpass and
bundled data. Entry fields, version tokens, checksum handling and retry rules
are documented in [sources-module.md](sources-module.md).

## See also

- [SOURCES.md](../SOURCES.md) — full verification report with live headers
- [sources-module.md](sources-module.md) — bundled registry and adapters
- [shelters.md](shelters.md) — shelter data sources and CP-3 decision options
- [architecture.md](architecture.md) — storage and download architecture
- [decisions.md](decisions.md) — licensing and offline rules
