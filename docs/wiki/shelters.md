# Shelter Data Sources

Shelter data is safety-critical and needs an owner decision at **CP-3** before
APP-305 may show anything. APP-304 completed the live source verification on
2026-12-23; the full evidence, record counts, licenses and reproducible
commands are in [`../SHELTERS.md`](../SHELTERS.md). This page is the short
agent-facing summary.

## Hard rules

- **OSM `amenity=shelter` is not a bomb shelter.** In Ukraine it has 10,331
  elements, but 7,948 have a `shelter_type` and the top values are
  `public_transport` (3,108), `gazebo` (2,361) and `picnic_shelter` (1,537);
  only 27 are `shelter_type=bomb_shelter`. Querying
  `shelter_type=bomb_shelter` gives 29 low-quality objects nationwide. Never
  use OSM shelter tags for the shelter layer.
- **Do not scrape the official Points of Invincibility website or its
  chatbots.** `nezlamnist.gov.ua` is a static page with an empty map container;
  it only points to Telegram/Viber bots (`@nezlamnistbot`) and publishes no API
  or open-data license.
- **Do not integrate the DSNS registry without written permission.**
  `shelters.dsns.gov.ua` is a single-page app whose public API
  (`/api/v1/public/...`) returned HTTP 502 during verification, whose backend
  host does not resolve, and whose ArcGIS portal is private with no public
  shelter layer. No bulk download or license is published.
- **Only sources approved at CP-3** may appear in APP-305. Every record shown
  must carry its source dataset, publisher, dataset date and the warning
  "Check availability beforehand" (PLAN APP-305).
- **Refresh transport and partial failure UX:** `ShelterRepository` fetches
  allowlisted sources with OkHttp (matching the project stack) and sends
  browser-compatible `User-Agent`, `Accept`, `Accept-Language` and
  `Sec-Fetch-*` headers for portals that require them (Lviv/Kyiv). When a
  source fails during a refresh while others succeed, the expanded shelters
  panel surfaces a partial-failure count and per-source error status without
  discarding cached records. Expanded map panels reserve bottom clearance
  above the OSM attribution badge so scrolled rows never overlap attribution.

## Verified machine-readable sources (2026-12-23)

| Source | Scope | Records | Coordinates | License | Last update |
|---|---|---:|---|---|---|
| Kyiv city shelters (ArcGIS REST) | Kyiv city | 4,775 | Yes (`lat`/`long`) | CC BY 4.0 (data.gov.ua) | 2026-12-23 (mirror) / 2026-11-24 |
| Kyiv city Points of Invincibility (ArcGIS REST) | Kyiv city | 1,228 | Yes (`lat`/`long`) | CC BY 4.0 (data.gov.ua mirror) | 2026-12-18 / 2026-11-24 |
| Lviv protective structures (CSV) | Lviv municipal territory | 58 | Yes | CC BY | 2026-12-02 |
| Lviv simplest shelters (CSV) | Lviv municipal territory | 4,797 | Yes | CC BY | 2026-12-21 |
| Lviv dual-use structures (CSV) | Lviv municipal territory | 2 | Yes | CC BY | 2026-10-30 |
| Zakarpattia shelters (GeoJSON, Carpathia portal) | Zakarpattia oblast | 1,202 | Yes | CC BY 4.0 | 2024-06-20 (stale) |
| Chernivtsi oblast Points of Invincibility (JSON) | Chernivtsi oblast | 320 | Yes (`Lat`/`Long`) | CC BY 4.0 | 2026-08-26 |
| Odesa oblast Points of Invincibility (CSV, active + standby) | Odesa oblast | 377 + 272 | **No** (address only) | CC BY 4.0 | 2026-08-19 |
| Ternopil oblast protective structures (CSV) | Ternopil oblast | 1,924 | **No** (street only) | CC BY | 2026-07-02 |
| Ministry barrier-free monitoring `bombShelters.geojson` | 23 oblasts + Kyiv city | 3,308 | Yes | CC BY 4.0 | 2025-12-24 (resources) |

Additional open datasets exist on data.gov.ua: 149 match the Ukrainian shelter
query across 132 publishers, 162 match civil-defence structures, and 5 match
Points of Invincibility. Most are local CSV/XLSX/PDF exports without
coordinates; only 18 of the 149 shelter datasets offer JSON/GeoJSON. Licenses
in that set: 144 `cc-by`, 2 `CC-BY-4.0`, 3 `notspecified`.

## CP-3 options

- **Option A (recommended):** build APP-305 from a curated allowlist of the CC
  BY municipal/ministry datasets above, with coordinates only on the map,
  per-record source/date, deduplication by ~50 m and normalized address, and a
  banner stating "compiled from open data — not the official DSNS registry".
  Ternopil and Odesa records without coordinates are list-only or omitted.
- **Option B:** no shelter layer in the MVP; ship guides and POI only.
- **Option C:** request official DSNS/MoI data access first and keep APP-305
  blocked until it arrives.

## Attribution (APP-703)

- Kyiv City State Administration / Department of Municipal Security — CC BY
  4.0 (confirm Kyiv portal license wording; CKAN license fields are empty while
  data.gov.ua declares CC BY 4.0).
- Lviv City Council — CC BY.
- Department of Civil Protection and Defence Work of Zakarpattia RSA — CC BY
  4.0.
- Chernivtsi and Odesa Regional State Administrations — CC BY 4.0.
- Ternopil Regional State Administration — CC BY.
- Ministry for Communities, Territories and Infrastructure Development — CC BY
  4.0 (barrier-free monitoring, 2025).
- OpenStreetMap contributors — ODbL 1.0 (map/POI base; not shelter data).

## See also

- [SHELTERS.md](../SHELTERS.md) — full APP-304 report with live counts and
  verification commands
- [data-sources.md](data-sources.md) — verified base data sources (APP-201)
- [architecture.md](architecture.md) — module boundaries and offline rules
