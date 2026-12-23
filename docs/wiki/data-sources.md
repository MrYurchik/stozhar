# Data Sources

Every external data source must be verified (availability, license, terms of
use, size, update signal) before implementation. The research report from
APP-201 is stored in `docs/SOURCES.md`; this page tracks the planned source
landscape.

## Planned sources

| Data | Source | Update signal | Notes |
|---|---|---|---|
| Map | `download.mapsforge.org`, `ukraine.map` | `Last-Modified` / `ETag` | Mapsforge format |
| POI | `download.mapsforge.org`, `ukraine.poi` | `Last-Modified` / `ETag` | Base points of interest |
| Additional POI | Overpass API, per region | Query date | Fetch per oblast to limit size |
| Settlements | GeoNames, `UA.zip` | `Last-Modified` | Place search index |
| Routes | `brouter.de`, `segments4/*.rd5` | `Last-Modified` | BRouter routing segments |
| Wikipedia | `library.kiwix.org` catalog, language `ukr` | Catalog date | ZIM packages via libkiwix |
| AI models | Hugging Face | `revision` + SHA-256 | Candidate Qwen/Gemma classes ~1B, ~2B, ~4B |
| Guides | `content/guides/` inside the APK | App version | Verified guide content only |

## Rules

- Verify availability, license and terms of use with real requests before
  implementation; write findings to `docs/SOURCES.md` (APP-201).
- No own server or proxy: the app downloads from original sources only.
- Record version, size and date where the source exposes them; show the user
  the date and size before downloading.
- Downloads never auto-fetch large files; the user confirms.
- Integrity: SHA-256 when the source provides it, otherwise size plus a test
  open. Write to `.part`, verify, then atomically replace; keep the old version
  intact on failure.
- Shelter data requires a separate source decision (CP-3): OSM
  `amenity=shelter` is not a bomb shelter; only approved sources may be shown
  in APP-305.
- Never commit downloaded maps, ZIM files, routing segments or model files to
  git.

## Device and packs

- Pack sets offered by the first-run wizard: Minimal, Recommended, Full. Sizes
  come from the sources; never offer a set that exceeds free storage.
- The device profile (RAM, available RAM, ABI, CPU features, free space,
  Android version) informs model recommendations and pack selection.

## See also

- [architecture.md](architecture.md) — storage and download architecture
- [decisions.md](decisions.md) — licensing and offline rules
