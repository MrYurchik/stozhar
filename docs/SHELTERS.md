# Stozhar Shelter Data Sources — Verification Report (APP-304)

This report evaluates candidate sources for a shelter layer in Stozhar and
prepares the CP-3 source decision that blocks APP-305. Every number below was
measured with live HTTP requests on **2026-12-23 between 17:54 and 18:05 UTC**
(Overpass, data.gov.ua CKAN API, municipal CKAN/ArcGIS APIs, direct CSV/JSON/
GeoJSON downloads and HTML inspection). Counts are point-in-time snapshots and
will drift as datasets are edited.

The acceptance criterion is explicit: **OSM `amenity=shelter` is not a bomb
shelter**, and only sources approved at CP-3 may be shown in APP-305.

## TL;DR for CP-3

1. **OSM `amenity=shelter` must never be used as a bomb-shelter layer.** In
   Ukraine it has 10,331 elements, but only 27 carry
   `shelter_type=bomb_shelter` (0.26%); the rest are public-transport shelters,
   gazebos, picnic shelters, weather shelters, etc. Querying
   `shelter_type=bomb_shelter` directly yields only 29 objects in the whole
   country.
2. **The official DSNS protective-structures registry is not openly
   downloadable.** `shelters.dsns.gov.ua` is a single-page app whose public API
   (`/api/v1/public/...`) returned **HTTP 502** during verification and whose
   backend hostname no longer resolves; its ArcGIS portal is private and shows
   no public shelter layer. No license or bulk-download terms exist. It cannot
   be integrated by an account-free offline app without an agreement with DSNS.
3. **data.gov.ua has 149 shelter datasets, but no national dataset.** They come
   from 132 different organizations (mostly local councils and regional state
   administrations), use 144 CC BY + 2 CC BY 4.0 + 3 unspecified licenses, and
   vary wildly in format and completeness. Only 18 of 149 contain JSON/GeoJSON;
   many are XLSX/PDF/RTF or have no coordinates at all.
4. **Three cities/regions publish usable machine-readable data today:**
   - Kyiv city: 4,775 shelters (ArcGIS REST, with coordinates and attributes)
     and 1,228 Points of Invincibility.
   - Lviv city (municipal territory): 58 protective structures + 4,797 simplest
     shelters + 2 dual-use facilities = 4,857 records, all with coordinates.
   - Zakarpattia oblast: 1,202 shelter points in one GeoJSON, but last updated
     2024-06-20 (stale).
   Ternopil oblast (1,924 rows) and Odesa oblast Points of Invincibility (649
   rows) have **no coordinates**, so they are list-only data.
5. **There is no national machine-readable Points of Invincibility feed.**
   The official site `nezlamnist.gov.ua` is a static informational page whose
   map container is empty and whose addresses are only available through
   Telegram/Viber chatbots (`@nezlamnistbot`). Open data exists only for Kyiv
   (1,228), Chernivtsi oblast (320), Odesa oblast (649, no coordinates), plus
   two small district/city datasets.
6. **A nationwide supplementary layer exists:** the Ministry of Communities
   barrier-free monitoring dataset contains `bombShelters.geojson` with 3,308
   geocoded points across 23 oblasts + Kyiv city (CC BY 4.0, survey dates
   2025-08-23 to 2025-12-08). It is an accessibility-monitoring sample, not the
   official civil-defence registry, and is unevenly distributed (Zhytomyr 592
   vs Ivano-Frankivsk 2).
7. **Recommended CP-3 decision (Option A below):** approve a clearly labelled
   **"open-data shelters" layer built only from CC BY municipal and ministry
   datasets, with per-record source, dataset date and the mandatory warning
   "not an official registry — check availability beforehand"**; omit
   any record without coordinates from the map; do not use OSM shelter tags,
   do not scrape the Points of Invincibility chatbot, and do not ship DSNS data
   without written permission. If the owner wants **official nationwide
   coverage**, choose **Option C**: request access to the DSNS registry first
   and keep APP-305 blocked until data is provided.

## Source comparison

| Source | Geographic scope | Records (live count) | Coordinates | License | Freshness signal | Usable in APP-305? |
|---|---|---|---:|---|---|---|
| OSM `amenity=shelter` (Overpass) | Ukraine | 10,331; 27 with `shelter_type=bomb_shelter` | Yes | ODbL 1.0 | `osm_base` 2026-12-23T17:54:34Z | **No — not bomb shelters** |
| DSNS registry (`shelters.dsns.gov.ua`) | Ukraine (claim ~52k) | API HTTP 502; not verifiable | Unknown | None published | None | **No — no public access/permission** |
| data.gov.ua portal | Ukraine, fragmented local datasets | 149 shelter datasets; 162 civil-defence-structure datasets; 5 Points of Invincibility datasets | Mixed, many missing | Mostly CC BY 4.0 | Per-dataset `metadata_modified` | **Only curated allowlist** |
| Kyiv city shelters (ArcGIS) | Kyiv city | 4,775 features | Yes (`lat`, `long`) | CC BY 4.0 (data.gov.ua) | 2026-12-23 / 2026-11-24 | Yes, with attribution label |
| Kyiv city Points of Invincibility | Kyiv city | 1,228 features | Yes (`lat`, `long`) | CC BY 4.0 (data.gov.ua mirror) | 2026-12-18 / 2026-11-24 | Yes, with attribution label |
| Lviv municipal shelters + simplest shelters + dual-use | Lviv municipal territory | 58 + 4,797 + 2 = 4,857 | Yes (`latitude`, `longitude`) | CC BY (Creative Commons Attribution) | 2026-12-02 / 2026-12-21 / 2026-10-30 | Yes, with attribution label |
| Zakarpattia oblast shelters (Carpathia portal) | Zakarpattia oblast | 1,202 GeoJSON points | Yes (Point) | CC BY 4.0 | 2024-06-20 (stale) | Only with date warning |
| Ternopil oblast protective structures | Ternopil oblast | 1,924 rows | **No** (street only) | CC BY | 2026-07-02 | List-only, not on map |
| Odesa oblast Points of Invincibility | Odesa oblast | 377 active + 272 standby = 649 | **No** (address only) | CC BY 4.0 | 2026-08-19 | List-only, not on map |
| Chernivtsi oblast Points of Invincibility | Chernivtsi oblast | 320 | Yes (`Lat`, `Long`) | CC BY 4.0 | 2026-08-26 | Yes, with attribution label |
| Ministry barrier-free monitoring `bombShelters.geojson` | 23 oblasts + Kyiv city | 3,308 points | Yes (`lat`, `lon`) | CC BY 4.0 | 2025-12-24 (resources) / 2026-01-12 (dataset) | Supplementary only, "not official" |
| Nezlamnist official website | Ukraine | No machine-readable data | n/a | None published | n/a | **No — do not scrape** |

## 1. OSM tags

Tool: Overpass API at `https://overpass.openstreetmap.fr/api/interpreter`
(responses: `osm3s.timestamp_osm_base` **2026-12-23T17:54:34Z** for the counts,
**2026-12-23T17:57:33Z** for the full `amenity=shelter` tag dump). Area
`3600060199` = relation 60199 (Ukraine, `ISO3166-1=UA`, `admin_level=2`).

Counts inside Ukraine (`out count`):

| Query | Nodes | Ways | Relations | Total |
|---|---:|---:|---:|---:|
| `amenity=shelter` | 4,842 | 5,477 | 12 | **10,331** |
| `amenity=shelter` + `shelter_type=*` | 3,471 | 4,468 | 9 | 7,948 |
| `shelter_type=*` (any tag) | 3,502 | 4,524 | 10 | 8,036 |
| `shelter_type=bomb_shelter` | 15 | 14 | 0 | **29** |
| `amenity=bomb_shelter` | 0 | 0 | 0 | 0 |
| `building=bunker` | 165 | 509 | 2 | 676 |
| `military=bunker` | 883 | 7,823 | 2 | 8,708 |
| `man_made=bunker` | 0 | 0 | 0 | 0 |
| `building=civil_defence` | 0 | 0 | 0 | 0 |
| `emergency=shelter` | 6 | 1 | 0 | 7 |
| `defence_structure=*` | 0 | 0 | 0 | 0 |
| `disaster_protection=*` | 0 | 0 | 0 | 0 |

All 10,331 `amenity=shelter` elements were downloaded with their tags to measure
what the tag actually means in Ukraine:

| `shelter_type` value | Elements |
|---|---:|
| `public_transport` | 3,108 |
| *(missing)* | 2,383 |
| `gazebo` | 2,361 |
| `picnic_shelter` | 1,537 |
| `lean_to` | 292 |
| `weather_shelter` | 253 |
| `pavilion` | 117 |
| `sun_shelter` | 113 |
| `nuclear` | 56 |
| `basic_hut` | 29 |
| `bomb_shelter` | 27 |
| `bomb` | 2 |
| other small values (`roof`, `pergola`, `changing_rooms`, `building`, `parking`, `tent`, `wildlife_hide`, ...) | 53 |

Global context from Taginfo (2026-12-23): `shelter_type=public_transport`
261,094 uses, `picnic_shelter` 113,195, `gazebo` 60,280, and
`shelter_type=bomb_shelter` only 664.

Observations:

- 7,948 of 10,331 `amenity=shelter` objects carry a `shelter_type`, and the
  dominant values are transit/picnic/garden structures. Only **27** combine
  `amenity=shelter` with `shelter_type=bomb_shelter` (0.26% of the tag).
- The 29 `shelter_type=bomb_shelter` objects are scattered point/way features
  with almost no usable attributes: a typical record has only `amenity`,
  `shelter_type` and sometimes `name`; no address, capacity, ownership, access
  schedule or readiness status. Some sample points are military bunkers
  (`building=bunker`, `military=bunker`, `bunker_type=bomb_shelter`).
- `military=bunker` (8,708 elements) and `building=bunker` (676) are generic
  bunker/military mapping, not a public shelter registry, and must not be shown
  to civilians as usable shelters.
- Mapping of Points of Invincibility in OSM is negligible: a name search for
  `Nezlamn` in Ukraine returned 167 elements, of which 159 are unrelated
  toponyms (the village "Nezlamne", "Nezlamnosti Square", streets); only 2
  elements are `amenity=charging_station` named "Point of Invincibility". There
  is no established OSM tag for them.
- License: OpenStreetMap data is ODbL 1.0 (see `docs/SOURCES.md` section 3 for
  Overpass endpoint reliability and terms).

**Verdict:** `amenity=shelter` is a generic shelter tag (bus stops, gazebos,
picnic shelters); it is **not** a bomb-shelter dataset. Filtering by
`shelter_type=bomb_shelter` produces 29 low-quality objects nationwide — not a
viable layer. Exclude OSM shelter tags from APP-305.

## 2. Official DSNS protective-structures registry

- **Public portal:** `https://shelters.dsns.gov.ua/` — HTTP 200, 500-byte Vite
  single-page app shell (`/assets/index-3d4b29c9.js`, 14,384,515 bytes,
  `Last-Modified: Tue, 05 Nov 2024 20:33:51 GMT`). The SPA is an ArcGIS
  Experience Builder front end plus a custom API client.
- **API discovered in the bundle:** axios `baseUrl = "/api/v1"` (same origin),
  with public endpoints such as `/public/ukryttya/count`,
  `/public/ukryttya/get`, `/public/ukryttya/{id}`, `/public/main`,
  `/public/arcgis`, `/public/katootth/regions`, `/public/constants`,
  `/public/version`. The bundle also references
  `https://shelters.fms.dsns.gov.ua/api/v1` as a backend base URL.
- **Live probe 2026-12-23 17:59–18:05 UTC:** every API request to
  `https://shelters.dsns.gov.ua/api/v1/public/...` returned **HTTP 502 Bad
  Gateway** from nginx/1.18.0 (Ubuntu), including the recheck at 18:05 UTC.
  `shelters.fms.dsns.gov.ua` did not resolve in DNS (name or service not
  known). Only the static frontend files loaded. `robots.txt` is not served
  (falls through to the SPA HTML).
- **GIS portal:** `https://gisportal.fms.dsns.gov.ua/portal/` is an ArcGIS
  Enterprise portal with `access: private`. A public search
  (`/portal/sharing/rest/portals/self?f=json` and `/sharing/rest/search`) found
  **0 public layers** for the shelter, civil-defence-structures and
  protective-structures-fund queries (Ukrainian search terms); the only
  `shelter` hits are unrelated Esri solution
  templates and one user-created web map "Shelters Ukraine map" (not an
  official DSNS layer). Public map-service listing at
  `/arcgis/rest/services?f=json` returned HTTP 404.
- **Coverage claim:** web-search index snippets describe the system as
  "Accounting and visualisation of the civil-defence protective-structures
  fund (about 52 thousand objects displayed)" — i.e. about 52,000 objects.
  This figure is **not verified**, because the API that would serve it was
  down and no bulk export is exposed.
- **License / terms:** no open-data license, download endpoint or API terms are
  published on the public portal or the GIS portal.

**Verdict:** the DSNS registry is the authoritative national source by law, but
it is not publicly available as data: no bulk download, no license, API down
during verification, no DNS for the backend host, private GIS portal. An
account-free offline app must not depend on it. If nationwide official coverage
is required, the owner must request API/data access from DSNS or the Ministry
of Internal Affairs and grant written reuse permission.

## 3. National open data portal data.gov.ua

**Access method.** The portal HTML (`https://data.gov.ua/`, HTTP 200) works,
and the CKAN API works anonymously for data queries:

- `GET /api/3/action/package_search?q=...` → HTTP 200.
- `GET /api/3/action/package_show?id=...` → HTTP 200.
- `GET /api/3/action/status_show` → **HTTP 401** `{"error":{"__type":"Authorization Error","message":"Authentication required"},"success":false}`.
- Direct HTML tag search (`/dataset?tags=...`) is behind Cloudflare and
  returned **HTTP 403** ("Just a moment...") on 2026-12-23 for some tags, while
  dataset pages were 200. Use the CKAN JSON API and direct resource URLs, not
  HTML scraping.

**Shelter-related dataset counts (2026-12-23, `package_search`):**

| Query | Matching datasets |
|---|---:|
| Ukrainian `shelter` (`ukryttya`) | **149** |
| Ukrainian `civil-defence protective structures` | **162** |
| Ukrainian `Points of Invincibility` (`nezlamnosti`) | **5** |
| `shelter` (Latin) | 143 |

**Aggregate profile of the 149 datasets matching the Ukrainian shelter query:**

- 132 distinct publishing organizations; the top publisher is Lviv Regional
  State Administration (15 datasets). Almost all publishers are city/village
  councils, territorial communities or regional state administrations.
- Licenses: `cc-by` 144, `CC-BY-4.0` 2, `notspecified` 3. Portal footer
  states the default is Creative Commons Attribution 4.0.
- Freshness: 115 datasets modified in 2026, 17 in 2025, the rest older
  (earliest modification 2020-01-03; latest 2026-12-23).
- Resource formats are messy: 156 CSV, 378 XLSX, 17 JSON, 12 GeoJSON, 285 PDF,
  495 RTF, 2132 blank-format resources; there are malformed labels
  (`josn`, a `.csv` extension misspelled with a Cyrillic letter, `.CSV`,
  `.json`, `excel (.xlsx)`).
- 124 datasets have a single resource; several entries are misconfigured
  (one dataset lists 2,626 resources). Only **18** of 149 datasets offer
  JSON/GeoJSON resources.
- Schema hints are published for many datasets (for example the passport page
  `https://data.gov.ua/pages/835-recm-budget-contracts`): fields `uid`, `type`
  (shelter / simplest shelter / dual-use / quick-build / radiation shelter),
  `addressPostCode`, `CATUTTC`, `addressAdminUnitL1..L4`, `buildingName`,
  `addressThoroughfare`, `addressLocatorDesignator`, `latitude`/`longitude`
  (when geocoded), `capacity`, `balanceHolderName`. Actual compliance varies.

**Concrete datasets verified live:**

- Portal-wide examples confirmed on 2026-12-23: dataset
  `16026e7a-65dc-48cb-98ec-51fd702b8ef8` (Kyiv city protective structures;
  publisher Kyiv City State Administration; license `cc-by`;
  `metadata_modified` 2026-12-23T14:50:35Z; resource type JSON, but it is an
  ArcGIS API endpoint — see section 4).
- `b1e080c9-f5e8-413e-b6fc-7a755ed367c0` (Kyiv city Points of Invincibility;
  `cc-by`; `metadata_modified` 2026-12-18T10:01:43Z; resource GeoJSON API).
- `1fcc9ba4-a0a9-4f76-b8b0-909df44eb5b5` (Odesa oblast Points of
  Invincibility; Odesa Regional State Administration; `cc-by`; modified
  2026-08-19; files `active.csv` 377 rows and `standby.csv` 272 rows).
- `538d77ae-f0ed-461e-8f35-ed910ea8094a` (Chernivtsi oblast Points of
  Invincibility; `cc-by`; modified 2026-08-26; `pointinvincibility.json`,
  320 records).
- `oda-te-protective-structures` (Ternopil oblast protective structures;
  `cc-by`; modified 2026-07-02; `protectiveStructures.csv`, 1,924 rows).
- `38997a1f-2e86-4bd7-9054-cd9cd206d825` (Ministry of Communities barrier-free
  monitoring; `cc-by`; modified 2026-01-12; contains `bombShelters.geojson` —
  see section 6).

**Data-quality examples (live downloads):**

- Ternopil oblast CSV: 1,924 rows, 16 columns (`uid`, `registratioNumber`,
  `fieldCompletionIndicator`, `date`, `ownership`, `meansOfCommunication`,
  `protectiveProperties`, owner fields, `region`, `area`, `community`,
  `settlement`, `street`). **No latitude/longitude or house-number columns**;
  55 communities, 556 settlements; mean `fieldCompletionIndicator` 0.735 (min
  0.448, max 0.985); `protectiveProperties` is null for 1,385 rows; dates
  range 1928-01-25 to 2026-04-08 (dirty data).
- Odesa oblast Points of Invincibility: 377 active rows (capacity sum 40,162)
  + 272 standby rows (271 with capacity, sum 15,183); columns `id, status,
  addressAdminUnitL1, addressAdminUnitL2, addressPostName,
  addressThoroughfare, addressLocatorDesignator, pointName, capacityPersons`.
  **No coordinates.**
- Other portal datasets are only addresses/XLSX lists; for example a
  district-level shelter list in Kyiv (dataset
  `96e8845a-4d19-452b-a21f-d79426da52a0`) is a single XLSX with no update
  since 2024-04-03.

**Verdict:** data.gov.ua is the legal backbone (clear CC BY licenses, public
API, per-dataset metadata), but there is no single national shelter dataset.
The app must use a curated allowlist of specific datasets and handle each
format; many entries are unusable for a map because coordinates are missing.

## 4. Municipal datasets

### 4.1 Kyiv city

Portal: `https://data.kyivcity.gov.ua/` — CKAN API works (HTTP 200,
`/api/3/action/package_search`, `/package_show`); plain `curl` without a browser
User-Agent got 403, with a normal desktop User-Agent it returned 200.

**Shelters** — dataset `dani-pro-roztashuvannia-zakhysnykh-sporud-tsyvilno`
(identifier `b777ec20-703d-452b-bac2-608d820b1e7a`), publisher Department of
Municipal Security. Resource is a geospatial ArcGIS REST query endpoint:

`https://gis.kyivcity.gov.ua/server/rest/services/KYIV_API/stiykist/MapServer/0/query?where=1%3D1&returnCountOnly=true&f=json`

- `returnCountOnly` → **4,775** features (HTTP 200, 2026-12-23).
- Fields (`outFields=*`): `objectid`, `district`, `address`, `type`, `kind`,
  `type_building`, `owner`, `type_ownership`, `tel`, `invalid`,
  `description`, `phonenumb`, `rgb`, `globalid`, `guid`, `actual`,
  `working_time`, `rampant`, `lat`, `long`. Coordinates are stored in the
  attributes (`lat`/`long`, e.g. 50.42495585, 30.47700269) and geometry is
  returned as GeoJSON when requested.
- Type breakdown (`groupByFieldsForStatistics=type`, sums to 4,775; values are
  Ukrainian strings in the dataset): simplest shelter 3,709 (four spelling
  variants differing in case/whitespace); dual-use structures 934 (three
  variants); metro station entrance 59; shelter 56; primary (mobile) shelter
  10; basement 1; dual-use structure with radiation-shelter properties 1;
  5 blank.
- Freshness: data.gov.ua mirror modified 2026-12-23T14:50:35Z; Kyiv portal
  dataset `metadata_modified` 2026-11-24T14:47:23Z; data.gov.ua update
  frequency "more than once per day".
- License: data.gov.ua declares `cc-by` / "Creative Commons Attribution 4.0".
  The Kyiv CKAN dataset has `license_id: null` and no license title; the
  resource page text says "Open Data Licence — free forever for personal or
  commercial use". **Treat as CC BY 4.0 with attribution to Kyiv City State
  Administration / Department of Municipal Security, and confirm the license
  wording before public release (APP-703).**

**Points of Invincibility** — dataset
`dani-pro-roztashuvannia-punktiv-obihrivu-punktiv-nezlamnosti-v-misti-kyievi-dep-municipal`
(identifier `29f8a002-099a-45e3-9b9a-aeda213b17cb` on the Kyiv portal;
`b1e080c9-f5e8-413e-b6fc-7a755ed367c0` on data.gov.ua), publisher Department of
Municipal Security. ArcGIS resource:

`https://gis.kyivcity.gov.ua/server/rest/services/KYIV_API/stiykist/MapServer/2/query?where=1%3D1&returnCountOnly=true&f=json`

- Count → **1,228** features (HTTP 200, 2026-12-23).
- Fields: `objectid`, `globalid`, `name_po`, `type_po`, `district`,
  `address`, `working_time`, `pandus`, `square`, `count_people`, `heater`,
  `generator`, `charge`, `water`, `internet`, `cellular`, `first_aid`,
  `type_po1`, `actual`, `rgb`, `availability`, `last_edited_date`, `rampant`,
  `destination`, `timeworkfilter`, `lat`, `long`.
- Freshness: Kyiv portal `metadata_modified` 2026-11-24T14:48:31Z;
  data.gov.ua mirror 2026-12-18T10:01:43Z.
- License: `cc-by` on data.gov.ua; Kyiv portal license fields are `null` and
  the resource page mentions "Open Data Licence"; treat as CC BY 4.0 with
  attribution and flag for APP-703 confirmation.

### 4.2 Lviv city (municipal territorial community)

Portal: `https://opendata.city-adm.lviv.ua/` — CKAN API HTTP 200. Search for
the Ukrainian shelter term / `shelter` returns 3 datasets, all licensed `cc-by`
("Creative Commons Attribution"):

| Dataset (portal name) | File | Rows (excl. header) | Coordinates | Metadata modified | File `Last-Modified` |
|---|---|---:|---|---|---|
| `zahysni-sporudy-lvivska-mth` (protective structures) | `shelters.csv`, 14,520 B | 58 (50 storage shelters + 8 radiation shelters) | `longitude`, `latitude` (58/58 valid) | 2026-12-02T14:41:18Z | 2026-12-02 14:37:10 GMT |
| `ukryttia_lviv_ns` (simplest and primary mobile shelters) | `simpleshelter.csv`, 2,076,101 B | 4,797 (4,771 in residential buildings) | `lon`, `lat` (4,797/4,797 valid) | 2026-12-21T09:06:30Z | 2026-11-11 10:58:48 GMT |
| `sporudy-podviynoho-pryznachennia-lvivska-mtg` (dual-use structures) | `shelters.csv`, 1,504 B | 2 | `lon`, `lat` (2/2 valid) | 2026-10-30T11:29:29Z | 2026-10-30 10:42:01 GMT |

- Protective structures columns: `settlement`, `district`, `street_type`,
  `street_name`, `housenumber`, `object_type`, `ownership`,
  `separately_or_builtin`, `status`, `24/7_access`, `area`, `capacity`,
  `longitude`, `latitude`.
- Simplest shelters columns (25): `uid`, `object`, `CATUTTC`, address fields
  (`addressPostCode`, `addressAdminUnitL1..L4`, `addressPostName`,
  `addressThoroughfare`, `addressLocatorDesignator`, `addressLocatorBuilding`,
  `district`, `entrance`, `addressDescription`), `ownershipForm`,
  `separatelyOrBuiltin`, `status`, `allDayAccess`, `commentAllDayAccess`,
  `area`, `capacity`, `balanceHolderName`, `lon`, `lat`.

This is the richest open municipal shelter dataset verified: coordinates,
capacity, area, 24/7 access and status for ~4.8k records. Note that the
"simplest shelters" list is dominated by residential building basements
(4,771 of 4,797), which is safety-relevant: access depends on the building
manager/keys, so the UI must show "check availability beforehand".

### 4.3 Zakarpattia oblast (Carpathia open data portal)

Portal: `https://data.carpathia.gov.ua/` — CKAN API HTTP 200. Search for
the Ukrainian shelter term returns 1 dataset:
`a5d41e84-071a-4841-b23d-c69da873e6cc` (Department of Civil Protection and
Defence Work of Zakarpattia RSA), license `CC-BY-4.0`, modified 2024-06-20.
Resource `transcarpathianbombshelters.geojson`:

- 598,873 bytes, HTTP 200, downloaded and parsed.
- **1,202 Point features**, all with coordinates; properties: `OTG`, `Number`,
  `City`, `Name`, `Area`, `People`, `TypeZs`, `Property`, `Adress`, `Rajon`,
  `Type`, `Bezbar`.
- Only 1 dataset, last updated 2024-06-20 — **stale by ~2.5 years** at
  verification; useful only with an explicit "data as of 2024" label.

### 4.4 Ternopil oblast

Dataset `oda-te-protective-structures` (Ternopil Regional State
Administration), CC BY, modified 2026-07-02, CSV 1,924 rows — see section 3.
**No coordinates** (only settlement/street), average field completion 0.735.
Map use requires geocoding addresses, which the project does not support
(address search is post-MVP APP-802). Treat as list-only or omit.

### 4.5 Other municipal portals checked (2026-12-23)

| Endpoint | Result |
|---|---|
| `https://smart.khmr.gov.ua/opendataportal` (Kharkiv geoportal "Open Map") | HTTP 200 HTML geo-portal; no CKAN API found; no machine-readable shelter dataset identified in the probe |
| `https://data.kharkiv.gov.ua/`, `https://data.omr.gov.ua/`, `https://opendata.odessa.ua/`, `https://data.zp.gov.ua/`, `https://opendata.if.ua/`, `https://data.vinnytsia.gov.ua/`, `https://opendata.poltava.gov.ua/`, `https://opendata.dniprorada.gov.ua/` | connection/DNS failure (no HTTP response) from the verification host |
| `https://data.kyivcity.gov.ua/` | HTTP 200 with browser User-Agent (403 without); CKAN API works |
| `https://opendata.city-adm.lviv.ua/` | HTTP 200; CKAN API works |
| `https://data.carpathia.gov.ua/` | HTTP 200; CKAN API works |

Other oblast/city datasets exist on data.gov.ua under generic UUIDs, but they
are discovered through the portal API, not through dedicated city portals.

## 5. Regions and Points of Invincibility

Local authorities and the national portal use the term "Punkty Nezlamnosti"
(Points of Invincibility) for heated emergency support points (electricity,
heat, water, mobile connectivity, first aid).

- **Official national website:** `https://nezlamnist.gov.ua/` — HTTP 200,
  static HTML (~61 KB), title "Point of Invincibility" (translated from the
  Ukrainian title). The page contains a `<section id="map">` whose container
  is empty; there is **no map script, no API URL and no dataset table/JSON in
  the HTML**. The page explicitly says addresses are available in the official
  Telegram and Viber chatbots (`@nezlamnistbot`). Only third-party analytics
  scripts (Google Tag Manager, Cloudflare) are loaded. There is no open-data
  license or bulk-download option. **Do not scrape or automate the chatbot.**
- **Open data on data.gov.ua** (Ukrainian Points of Invincibility query, 5
  datasets, all `cc-by`):
  1. Kyiv city Points of Invincibility — 1,228 features with coordinates and
     amenity fields (section 4.1).
  2. Chernivtsi oblast Points of Invincibility — JSON, 320 records, all with
     `Lat`/`Long`; fields include `name`, `description`, `CATUTTC`, address
     fields, `area`, `capacityPeople`, `heatingType`, `backupPowerSource`,
     `generator`, `freeWiFi`, `accessibilityPeople`, `timeWork`; modified
     2026-08-26; CC BY 4.0.
  3. Odesa oblast Points of Invincibility — `active.csv` 377 rows +
     `standby.csv` 272 rows; no coordinates; capacities 40,162 + 15,183;
     modified 2026-08-19; CC BY 4.0.
  4. Vyzhnytsia raion (Chernivtsi oblast) Points of Invincibility — JSON,
     modified 2026-10-30; CC BY 4.0.
  5. Kozyatyn city council Points of Invincibility — modified 2026-10-08;
     CC BY 4.0.
- **OSM:** no usable mapping (2 `charging_station` elements named "Point of
  Invincibility" in all of Ukraine; see section 1).

**Verdict:** no national machine-readable source exists. Coverage is limited to
one city (Kyiv), two oblasts (Chernivtsi with coordinates, Odesa without), and
two small local datasets.

## 6. Ministry of Communities barrier-free monitoring (national dataset)

Dataset `38997a1f-2e86-4bd7-9054-cd9cd206d825` —
"Monitoring and assessment of the barrier-freeness of physical environment
objects" — publisher: Ministry for Communities, Territories and Infrastructure
Development of Ukraine; license `cc-by` (CC BY 4.0); dataset
`metadata_modified` 2026-01-12T14:03:08Z; resources last modified
2025-12-24. It contains 12 GeoJSON/JSON resources (including `buildings`,
`infrastructure`, `objects`, `constructions` up to 352 MB), among them
**`bombShelters.geojson`**.

Live download of `bombShelters.geojson` (resource id
`c052e365-a0a0-4120-a16c-6eebe2107ab1`):

- HTTP 200, **27,188,175 bytes**, `Last-Modified: Wed, 24 Dec 2025 13:12:58
  GMT`, `ETag: "1766581978.422366-27188175-3125614436"`.
- **3,308 Point features**, all with the single `kind` value meaning "shelter".
- Properties: `id`, `url`, `title`, `addressAdminUnitL1`,
  `addressAdminUnitL2`, `addressPostName`, `addressThoroughfare`,
  `addressLocatorDesignator`, `lat`, `lon`, `kind`, `rating`,
  `ratingAuthority`, `notes`, `updateDate`, `categories`.
- All 3,308 have valid numeric `lat`/`lon`. Field `url` points to a third-party
  barrier-free map (`lun.ua`); `categories` is an embedded JSON/string list of
  accessibility criteria; `notes` can say e.g. "mobile shelter".
- Coverage: **24 distinct region/admin-unit values** = 23 oblasts + Kyiv city;
  Luhansk oblast, Crimea and Sevastopol are absent. Distribution is highly
  uneven: Zhytomyr 592, Poltava 436, Zaporizhzhia 413, Kyiv city 412, Lviv
  194, Ternopil 193, Volyn 176, Kyiv oblast 132, Vinnytsia 107, Rivne 94,
  Cherkasy 80, Odesa 74, Chernihiv 72, Dnipro 67, Kharkiv 57, Khmelnytskyi
  49, Kirovohrad 47, Sumy 35, Mykolaiv 33, Chernivtsi 22, Zakarpattia 12,
  Donetsk 5, Kherson 4, Ivano-Frankivsk 2.
- Survey dates (`updateDate`): 2025-08-23 to 2025-12-08 (no nulls).
- `rating` is a 0–1 accessibility score; 241 features have rating 0.

**Verdict:** the only nationwide geospatial shelter-like dataset with a
permissive license and coordinates, but it is an accessibility-monitoring
sample (3,308 points nationwide) rather than the civil-defence fund: Kyiv city
alone has 4,775 shelters in its official open dataset, and DSNS claims ~52,000
objects nationally. Usable only as a supplementary layer clearly marked "not
an official registry / barrier-free monitoring data of 2025".

## 7. Coverage assessment

- **National official fund:** claimed ~52,000 objects (DSNS portal snippet,
  not verified; API unavailable). No public per-object data.
- **Open data with coordinates (usable on a map today):**
  - Kyiv city: 4,775 shelters + 1,228 Points of Invincibility.
  - Lviv municipal territory: 4,857 shelters.
  - Zakarpattia oblast: 1,202 shelters (data as of June 2024).
  - Chernivtsi oblast: 320 Points of Invincibility.
  - Ministry barrier-free monitoring: 3,308 shelters nationwide (2025 sample).
  - Total known unique-ish open records: roughly 15,700, concentrated in a few
    cities/regions; duplicates between Kyiv city portal and the Ministry sample
    are likely and must be deduplicated by coordinates (~50 m) and normalized
    address.
- **Open data without coordinates:** Ternopil oblast 1,924 shelter rows; Odesa
  oblast 649 Points of Invincibility. These cannot be placed on a map without
  geocoding, which is out of MVP scope (post-MVP APP-802).
- **OSM:** 10,331 `amenity=shelter` elements, only 27 bomb shelters; unusable.
- **Points of Invincibility nationally:** no single list; official website
  delegates to chatbots; 5 regional open datasets only.

## 8. Licenses and attribution

| Source | License | Attribution / obligations |
|---|---|---|
| OpenStreetMap / Overpass | ODbL 1.0 | "© OpenStreetMap contributors"; link to `openstreetmap.org/copyright`; share-alike applies to derived databases |
| data.gov.ua datasets | CC BY 4.0 by default (144 `cc-by`, 2 `CC-BY-4.0`, 3 unspecified in the 149 shelter set) | Attribute publisher/dataset title, license link, indicate changes; check each dataset's license field; 3 `notspecified` datasets require permission before use |
| Kyiv city datasets | CC BY 4.0 on data.gov.ua; Kyiv portal CKAN license fields `null` and resource page says "Open Data Licence" | Attribute Kyiv City State Administration / Department of Municipal Security; confirm license text before release (APP-703) |
| Lviv city datasets | CC BY ("Creative Commons Attribution") | Attribute Lviv City Council; link license |
| Zakarpattia (Carpathia) dataset | CC BY 4.0 | Attribute Department of Civil Protection and Defence Work of Zakarpattia RSA |
| Ministry barrier-free dataset | CC BY 4.0 | Attribute Ministry for Communities, Territories and Infrastructure Development; note monitoring origin |
| DSNS registry | No license / terms published | Not usable without written permission |
| nezlamnist.gov.ua | No open-data license published | Do not scrape or redistribute |

All selected open datasets use permissive attribution licenses compatible with
including derived data in a GPLv3 application; attribution and license texts
must appear both in the record card (source, date, link) and in the
attributions screen (APP-703). ODbL share-alike is relevant only if OSM data is
combined into a published derived database; the recommended approach avoids OSM
shelter data entirely.

## 9. Recommendation for CP-3

The owner must choose one of three options at CP-3. APP-305 depends on this
decision.

### Option A (recommended): curated open-data shelter layer, clearly labelled

Ship APP-305 with a curated allowlist of open datasets only:

1. **Kyiv city** — shelters (4,775) and Points of Invincibility (1,228) from
   the Kyiv ArcGIS REST endpoints (with data.gov.ua metadata).
2. **Lviv municipal territory** — 58 protective structures, 4,797 simplest
   shelters, 2 dual-use facilities.
3. **Chernivtsi oblast** — 320 Points of Invincibility with coordinates.
4. **Zakarpattia oblast** — 1,202 shelters (stale 2024 data; show dataset date).
5. **Ministry barrier-free `bombShelters.geojson`** — 3,308 nationwide points,
   clearly labelled as 2025 monitoring data, not the official registry.
6. **Optional list-only (no map pins):** Ternopil oblast 1,924 shelters, Odesa
   oblast 649 Points of Invincibility — omit from the MVP map or show a
   per-settlement list without coordinates.

Mandatory product rules for Option A:

- Each record shows its source dataset, publisher, dataset date and link, and
  the warning "Check availability beforehand" (per PLAN APP-305).
- Header/banner states the layer is compiled from open data and is **not the
  official DSNS registry**; no UI text may imply official status.
- Deduplicate by rounded coordinates (~50 m) and normalized address; when two
  sources conflict, prefer the municipal dataset over the Ministry monitoring
  snapshot.
- Only records with coordinates appear on the map; update is checked against
  each source's `Last-Modified`/`ETag` or ArcGIS `last_edited_date`; no own
  server is required (data comes from the original public sources or is bundled
  at app release).
- Never use OSM `amenity=shelter` / `shelter_type` shelter tags for this layer;
  never scrape `nezlamnist.gov.ua` bots; do not integrate DSNS data without
  written permission.

### Option B: no shelter layer in MVP

Do not implement APP-305 now; keep only emergency guides and POI. Lowest
legal/safety risk, but the map loses a feature the plan expects. Acceptable if
the owner decides unverified open data is worse than no data.

### Option C: request official DSNS/MoI access first

Block APP-305 and ask the owner to request a data-sharing agreement with DSNS
or the Ministry of Internal Affairs for the protective-structures fund
(including coordinates, capacity, access hours and update cadence). Meanwhile
no shelter layer ships. Choose this if official nationwide coverage and legal
authority are mandatory for the product.

### Recommended decision

**Option A**, provided the owner accepts the "open data, not official registry"
label and the limited coverage (Kyiv, Lviv, Chernivtsi, Zakarpattia, nationwide
2025 monitoring sample), with Option C as the fallback if the owner wants
official national data. Do **not** ship a layer built on OSM
`amenity=shelter`.

### Open questions for the owner (CP-3)

1. Approve Option A, B or C?
2. Accept inclusion of the Ministry barrier-free monitoring points (3,308,
   2025) as supplementary data, or restrict the map to municipal datasets only?
3. Is the stale Zakarpattia dataset (2024) acceptable with a date warning?
4. For Kyiv data, confirm the CC BY 4.0 attribution wording used in APP-703
   given the Kyiv portal license metadata gap.
5. Confirm no official DSNS data will be integrated until written permission
   exists.

## Verification commands (reproducible)

Run on 2026-12-23 (UTC). Placeholders/IDs are exactly as verified.

```bash
# OSM counts (Overpass, working France instance)
curl -sS -A "Stozhar-research/1.0" \
  --data-urlencode 'data=[out:json][timeout:60];area(3600060199)->.a;nwr["amenity"="shelter"](area.a);out count;' \
  https://overpass.openstreetmap.fr/api/interpreter
curl -sS -A "Stozhar-research/1.0" \
  --data-urlencode 'data=[out:json][timeout:60];area(3600060199)->.a;nwr["shelter_type"="bomb_shelter"](area.a);out count;' \
  https://overpass.openstreetmap.fr/api/interpreter
curl -sS -A "Stozhar-research/1.0" \
  --data-urlencode 'data=[out:json][timeout:60];area(3600060199)->.a;nwr["building"="bunker"](area.a);out count;' \
  https://overpass.openstreetmap.fr/api/interpreter

# DSNS registry: frontend loads, API returns 502, backend host does not resolve
curl -sSI https://shelters.dsns.gov.ua/
curl -sS -o /dev/null -w '%{http_code}\n' -H 'Accept: application/json' \
  https://shelters.dsns.gov.ua/api/v1/public/ukryttya/count
getent hosts shelters.fms.dsns.gov.ua
curl -sS 'https://gisportal.fms.dsns.gov.ua/portal/sharing/rest/portals/self?f=json'

# data.gov.ua API
curl -sS 'https://data.gov.ua/api/3/action/package_search?q=%D1%83%D0%BA%D1%80%D0%B8%D1%82%D1%82%D1%8F&rows=0'
curl -sS 'https://data.gov.ua/api/3/action/package_search?q=%D0%BD%D0%B5%D0%B7%D0%BB%D0%B0%D0%BC%D0%BD%D0%BE%D1%81%D1%82%D1%96&rows=10'
curl -sS 'https://data.gov.ua/api/3/action/package_show?id=1fcc9ba4-a0a9-4f76-b8b0-909df44eb5b5'
curl -sS -o /dev/null -w '%{http_code}\n' https://data.gov.ua/api/3/action/status_show

# Kyiv city ArcGIS counts
curl -sS 'https://gis.kyivcity.gov.ua/server/rest/services/KYIV_API/stiykist/MapServer/0/query?where=1%3D1&returnCountOnly=true&f=json'
curl -sS 'https://gis.kyivcity.gov.ua/server/rest/services/KYIV_API/stiykist/MapServer/2/query?where=1%3D1&returnCountOnly=true&f=json'
curl -sS 'https://data.kyivcity.gov.ua/api/3/action/package_search?q=shelter&rows=5'

# Lviv city CSVs
curl -sSI 'https://opendata.city-adm.lviv.ua/dataset/fd53f07e-f24c-46b8-a144-af4dc2517242/resource/d0b78f95-4059-46f7-8e46-0ccfa0b9f477/download/shelters.csv'
curl -sSI 'https://opendata.city-adm.lviv.ua/dataset/f2aac59a-b533-45ba-a8b9-7e4c6dd4c8e8/resource/ad333fef-61cd-4415-bb5b-486bc27c6bc3/download/simpleshelter.csv'
curl -sS 'https://opendata.city-adm.lviv.ua/api/3/action/package_search?q=shelter&rows=5'

# Zakarpattia GeoJSON
curl -sS 'https://data.carpathia.gov.ua/api/3/action/package_show?id=a5d41e84-071a-4841-b23d-c69da873e6cc'

# Ministry barrier-free monitoring (bombShelters.geojson, 27,188,175 bytes)
curl -sSI 'https://data.gov.ua/dataset/546b7215-44f3-42eb-bf16-f74c9883a0b8/resource/c052e365-a0a0-4120-a16c-6eebe2107ab1/download/bombshelters.geojson'

# Nezlamnist official page (static HTML, no data API)
curl -sS https://nezlamnist.gov.ua/ | grep -o 'id="map"' | head -1
```

## References

- PLAN.md section 9, APP-304 and APP-305 (shelter research and layer) and CP-3.
- AGENTS.md section 1 (no backend, offline by default) and section 6 (guide
  content rules; not applicable to shelter datasets but the "verify source"
  principle applies).
- `docs/SOURCES.md` — verified OSM/Overpass endpoints, ODbL, and data-source
  handling rules (APP-201).
- DSNS public portal: <https://shelters.dsns.gov.ua/>; GIS portal:
  <https://gisportal.fms.dsns.gov.ua/portal/>
- data.gov.ua portal and CKAN API: <https://data.gov.ua/>,
  <https://data.gov.ua/api/3>; shelter datasets:
  - Kyiv city shelters: <https://data.gov.ua/dataset/16026e7a-65dc-48cb-98ec-51fd702b8ef8>
  - Kyiv city Points of Invincibility: <https://data.gov.ua/dataset/b1e080c9-f5e8-413e-b6fc-7a755ed367c0>
  - Odesa oblast Points of Invincibility: <https://data.gov.ua/dataset/1fcc9ba4-a0a9-4f76-b8b0-909df44eb5b5>
  - Chernivtsi oblast Points of Invincibility: <https://data.gov.ua/dataset/538d77ae-f0ed-461e-8f35-ed910ea8094a>
  - Ternopil oblast protective structures: <https://data.gov.ua/dataset/oda-te-protective-structures>
  - Ministry barrier-free monitoring: <https://data.gov.ua/dataset/38997a1f-2e86-4bd7-9054-cd9cd206d825>
- Kyiv open data portal: <https://data.kyivcity.gov.ua/> (CKAN dataset
  `dani-pro-roztashuvannia-zakhysnykh-sporud-tsyvilno`,
  `dani-pro-roztashuvannia-punktiv-obihrivu-punktiv-nezlamnosti-v-misti-kyievi-dep-municipal`)
- Lviv open data portal: <https://opendata.city-adm.lviv.ua/>
- Zakarpattia (Carpathia) open data portal: <https://data.carpathia.gov.ua/>
- Official Points of Invincibility site: <https://nezlamnist.gov.ua/>
- OpenStreetMap shelter tags and Taginfo:
  <https://wiki.openstreetmap.org/wiki/Tag:amenity%3Dshelter>,
  <https://wiki.openstreetmap.org/wiki/Key:shelter_type>,
  <https://taginfo.openstreetmap.org/keys/shelter_type>
