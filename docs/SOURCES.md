# Stozhar Data Sources — Verification Report (APP-201)

This report verifies every data source listed in PLAN.md section 3 with live
HTTP requests made on **2026-12-23 between 17:15 and 17:19 UTC**. Each entry
records the real URL, size, HTTP Range support, validators (`ETag`,
`Last-Modified`), license, update signal and rate limits observed from the
origin servers. Paths and file names that differ from the plan are called out
explicitly so downstream tasks (APP-202, APP-203, APP-204, APP-602, APP-703)
use verified values and do not embed guessed URLs.

## Summary

| # | Data | Verified base URL | Size (bytes) | Range | Validators | License | Rate limit |
|---|---|---|---|---|---|---|---|
| 1 | Map | `https://download.mapsforge.org/maps/v5/europe/ukraine.map` | 873,985,569 | Yes (206) | `ETag`, `Last-Modified` | ODbL 1.0 (OSM data) | "Not suitable for mass downloads"; use mirror |
| 2 | POI | `https://download.mapsforge.org/pois/v5/europe/ukraine.poi` | 269,451,264 | Yes (206) | `ETag`, `Last-Modified` | ODbL 1.0 (OSM data) | Same as map |
| 3 | Additional POI | `https://overpass.openstreetmap.fr/api/interpreter` (POST) | dynamic | n/a (query API) | none; use `osm3s.timestamp_osm_base` | ODbL 1.0 (OSM data) | Fair use; main instance capped and policy-restricted (see below) |
| 4 | Settlements | `https://download.geonames.org/export/dump/UA.zip` | 2,397,717 | Yes (206) | `ETag`, `Last-Modified` | CC BY 4.0 | None documented for dump files |
| 5 | Routes | `https://brouter.de/brouter/segments4/<tile>.rd5` (15 tiles for Ukraine) | 501,961,543 total | Yes (206) | `ETag`, `Last-Modified` | MIT (BRouter), ODbL (OSM data) | No numeric limit published; static files refreshed daily |
| 6 | Wikipedia | `https://library.kiwix.org/catalog/v2/entries?lang=ukr&count=-1` → `https://opds.library.kiwix.org/...` | 10 Ukrainian Wikipedia ZIMs, 27 MB to 28.2 GB | Catalog: 206; ZIM: 206 | Catalog: weak `ETag`; ZIM: `Last-Modified` + SHA-256 digest | CC BY-SA 4.0 (Wikipedia text) | No numeric limit published; downloaded via mirror redirect |
| 7 | AI models | `https://huggingface.co/<repo>/resolve/<revision>/<file>` | 0.75–2.94 GiB per candidate | Yes (206) | `X-Linked-Etag` = SHA-256, `X-Linked-Size`; revision commit SHA | Apache-2.0 (Qwen3) / Gemma Terms of Use (Gemma 3) | Anonymous: 500 API and 3,000 resolver requests per 5 min; gated repos return 401 |
| 8 | Guides | Local `content/guides/` inside the APK | n/a | n/a | App version | Per guide source (verbatim MoH/DSNS/TCCC documents) | n/a (no network) |

All HTTP probes used `curl` from a Linux host; responses were checked for status
code, headers and, where applicable, a 100-byte `Range: bytes=0-99` read that
must return `206 Partial Content` with `Content-Range: bytes 0-99/<total>`.

## 1. Map — Mapsforge `ukraine.map`

- **URL:** `https://download.mapsforge.org/maps/v5/europe/ukraine.map`
- **Listing:** directory `https://download.mapsforge.org/maps/v5/europe/` shows
  `ukraine.map`, modified `2026-09-24 09:49`, size `833M`.
- **HEAD:** `HTTP/2 200`, `Content-Length: 873985569` (833.5 MiB),
  `Last-Modified: Thu, 24 Sep 2026 01:49:14 GMT`,
  `ETag: "3417f621-65c30ce9c8d16"`, `Accept-Ranges: bytes`.
- **Range:** `GET` with `Range: bytes=0-99` returned `HTTP/2 206`,
  `Content-Range: bytes 0-99/873985569`, 100 bytes received.
- **Update signal:** `ETag` and `Last-Modified` (both present and stable).
  File name has no date, so conditional requests are the only cheap check.
- **License:** Map data (c) OpenStreetMap contributors, ODbL
  (`https://www.openstreetmap.org/copyright`,
  `http://opendatacommons.org/licenses/odbl/`), as stated on
  `https://download.mapsforge.org/`. Mapsforge software itself is LGPL-3.0
  (GitHub license API for `mapsforge/mapsforge`), compatible with GPLv3.
- **Rate limit / terms:** The server home page labels the primary server
  "not suitable for mass downloads" and recommends the mirror at
  `https://ftp-stud.hs-esslingen.de/pub/Mirrors/download.mapsforge.org/maps/v5/`.
  The mirror was verified with the same file:
  `HTTP/2 200`, `Content-Length: 873985569`,
  `Last-Modified: Thu, 24 Sep 2026 01:49:14 GMT`,
  `ETag: "3417f621-65c30ce9c8d16"`, `Accept-Ranges: bytes`. No numeric rate
  limit is published; the app should use conditional requests (`If-None-Match`
  / `If-Modified-Since`) and one connection at a time.
- **Attribution requirement:** show "OpenStreetMap contributors, ODbL" in the
  app (APP-301 / APP-703).

## 2. POI — Mapsforge `ukraine.poi`

- **Path correction:** `https://download.mapsforge.org/maps/v5/europe/ukraine.poi`
  returns **HTTP 404**. POI files live under `/pois/`, not `/maps/`.
- **Verified URL (current v5 format):**
  `https://download.mapsforge.org/pois/v5/europe/ukraine.poi`
  - Listing: `2026-10-26 23:20`, size `257M`.
  - HEAD: `HTTP/2 200`, `Content-Length: 269451264` (257.0 MiB),
    `Last-Modified: Mon, 26 Oct 2026 15:20:40 GMT`,
    `ETag: "100f8000-65ebfdf6b52a6"`, `Accept-Ranges: bytes`.
  - Range: `HTTP/2 206`, `Content-Range: bytes 0-99/269451264`, 100 bytes.
  - Mirror `https://ftp-stud.hs-esslingen.de/pub/Mirrors/download.mapsforge.org/pois/v5/europe/ukraine.poi`:
    `HTTP/2 200`, identical size, `Last-Modified` and `ETag`.
- **Legacy path (also exists):**
  `https://download.mapsforge.org/pois/europe/ukraine.poi`
  - HEAD: `HTTP/2 200`, `Content-Length: 174792704` (166.7 MiB),
    `Last-Modified: Sat, 28 Mar 2026 22:49:44 GMT`,
    `ETag: "a6b2000-64e1d6f12082f"`, `Accept-Ranges: bytes`.
  - This older file predates the v5 map and is not paired with
    `maps/v5/europe/ukraine.map`; APP-202 should pin the `/pois/v5/` path.
- **Update signal:** `ETag` and `Last-Modified`.
- **License:** ODbL 1.0 (OpenStreetMap data) from the same server page.
- **Rate limit / terms:** same as the map — primary server "not suitable for
  mass downloads", mirror recommended, no numeric limit published.

## 3. Additional POI — Overpass API (per oblast)

Overpass returns query results, not a static file, so there is no file size,
`ETag` or `Range`. Verifications used a POST with form field
`data=<Overpass QL>` and a query for hospitals in a central Kyiv bounding box
(`nwr["amenity"="hospital"](50.35,30.35,50.55,30.65)`).

| Endpoint | Result at verification time | Notes |
|---|---|---|
| `https://overpass-api.de/api/interpreter` (FOSSGIS main) | **HTTP 502** on status and both test queries (0.15 s) | Body: "server is currently at capacity. All query workers are busy and the request queue is full." Retried after backoff, same result. |
| `https://overpass.openstreetmap.fr/api/interpreter` | **HTTP 200**, valid JSON, real Kyiv hospital objects, `timestamp_osm_base` `2026-12-23T17:16:00Z` | Version 0.7.62.7 advertised on `https://overpass.openstreetmap.fr/`; generator string "Overpass API via overpass-rust v.0.3.6". 0.15–0.53 s per small query. |
| `https://ovp.dresel.systems/api/interpreter` (Europe) | **HTTP 200**, valid JSON, `timestamp_osm_base` `2026-12-22T21:21:12Z` | Overpass 0.7.62.11; 2.1 s for the test query. Daily Europe extract from Geofabrik (~03:15 UTC). |
| `https://overpass.private.coffee/api/interpreter` | Status **HTTP 500**; query returned an HTML OSM3S error (`runtime error: open64: ... No such file or directory`) | Previously `overpass.kumi.systems`; not operational at verification time. |
| `https://overpass.osm.ch/api/interpreter` | HTTP 200 but **empty result** for the Kyiv test query | Swiss-only regional extract; cannot serve Ukraine data. |

- **License:** Open Database License (ODbL) 1.0 for OpenStreetMap data. Every
  JSON response carries `osm3s.copyright`: "The data included in this document
  is from www.openstreetmap.org. The data is made available under ODbL."
- **Update signal:** request date plus `osm3s.timestamp_osm_base` in the
  response; there are no HTTP validators for query results.
- **Rate limits / policy:**
  - FOSSGIS terms for `overpass-api.de` (`https://www.fossgis.de/arbeitsgruppen/osm-server/nutzungsbedingungen/`):
    requires an identifying `User-Agent`, at most **2 downloading connections**
    (scripts: **1 connection**), forbids bulk downloads, requires attribution
    and a link to `https://www.openstreetmap.org/fixthemap`, and states that
    apps which only consume OSM data (rather than edit it) are strongly
    discouraged. Bulk/automated app usage is not an acceptable fit for the
    main instance.
  - `overpass.openstreetmap.fr`: no published numeric limit on its page;
    treat as fair use, one query at a time.
  - `ovp.dresel.systems`: free without an API key, **4 parallel queries per IP**
    (per region), queries up to 16 GB RAM; an identifying `User-Agent` or
    `Referer` is requested. Europe data is updated nightly.
  - `overpass.private.coffee` (per OSM wiki): no rate limit, but it was down
    during verification.
- **Implications for APP-202 / APP-303:**
  - Do not hardcode a single public endpoint. Use a configurable list with at
    least the working `overpass.openstreetmap.fr` and
    `ovp.dresel.systems` endpoints, sequential requests, an identifying
    `User-Agent` (for example `Stozhar/<version> (Android)`), and exponential
    backoff on 429/502/504.
  - Fetch one oblast at a time (`area` by ISO 3166-2 code or relation id), never
    the whole country in one query, and cache results on device keyed by query
    date.
  - Because public instances are overloaded and the main instance discourages
    app-only consumers, shipping pre-built POI data (built at release time from
    Overpass or Geofabrik) is a safer option for APP-303; decide in APP-202.

## 4. Settlements — GeoNames `UA.zip`

- **URL:** `https://download.geonames.org/export/dump/UA.zip`
- **Listing:** `2026-12-23 03:56`, size `2.3M`.
- **HEAD:** `HTTP/1.1 200`,
  `Content-Length: 2397717` (2.3 MiB),
  `Last-Modified: Wed, 23 Dec 2026 02:56:24 GMT`,
  `ETag: "249615-663443c88d746"`, `Accept-Ranges: bytes`,
  `Content-Type: application/zip`.
- **Range:** `HTTP/1.1 206`, `Content-Range: bytes 0-99/2397717`, 100 bytes.
- **Download and content check:** the archive was downloaded and opened.
  - SHA-256 of `UA.zip`: `0de4faaf3eb61be2e547815d84270abd37741202d68325d08772fbffe2427168`
    (no upstream checksum file was found; this value is only a point-in-time
    record).
  - Contents: `readme.txt` (8,843 B) and `UA.txt` (8,823,692 B).
  - `UA.txt`: 45,764 rows, 19 tab-separated UTF-8 fields, 33,762 records in
    feature class `P` (populated places), 10,929 of them with a non-zero
    population value. Fields follow `readme.txt`: geonameid, name, asciiname,
    alternatenames, latitude, longitude, feature class/code, country code,
    admin1-4 codes, population, elevation, dem, timezone, modification date.
  - Names include Ukrainian alternate names; duplicate names exist (for
    example several distinct records named "Lviv"), so search must rank by
    feature code and population and not assume name uniqueness.
- **Update signal:** `Last-Modified` (file is rebuilt daily; the observed
  modification was the same day at 02:56 UTC). No per-file version in the
  name, so use `If-Modified-Since` / `ETag`.
- **License:** Creative Commons Attribution 4.0
  (`https://creativecommons.org/licenses/by/4.0/`), per
  `https://download.geonames.org/export/dump/readme.txt` and
  `https://www.geonames.org/export/`. Attribution to GeoNames is required;
  commercial use is allowed; data is provided "as is".
- **Rate limits:** No limit is documented for dump file downloads. The
  GeoNames web services (not used by Stozhar) have a 10,000 credits/day and
  1,000 credits/hour per-username limit; the app must not call them.

## 5. Routes — BRouter segments

- **URL pattern:** `https://brouter.de/brouter/segments4/<tile>.rd5`
- **Directory:** `https://brouter.de/brouter/segments4/` lists per-tile files
  plus `diff/` and a zero-byte marker file
  `0_timestamps_are_map_snapshot_time_in_CET_timezone`. Tiles are 5 x 5 degree
  squares; all listed tiles carried timestamp `23-Dec-2026 01:03`.
- **HEAD sample (E30_N50.rd5):** `HTTP/1.1 200`,
  `Content-Length: 22923326`, `Last-Modified: Wed, 23 Dec 2026 01:03:01 GMT`,
  `ETag: "6b2b1dc5-15dc83e"`, `Accept-Ranges: bytes`,
  `Content-Type: application/octet-stream`.
- **Range sample (E30_N50.rd5):** `HTTP/1.1 206`,
  `Content-Range: bytes 0-99/22923326`, 100 bytes received.
- **Tiles covering Ukraine (15 tiles, total 501,961,543 bytes = 478.7 MiB):**

| Tile | Size (bytes) | Tile | Size (bytes) | Tile | Size (bytes) |
|---|---:|---|---:|---|---:|
| E20_N50 | 69,232,785 | E25_N50 | 29,141,288 | E30_N50 | 22,923,326 |
| E35_N50 | 25,536,130 | E40_N50 | 14,156,576 | E20_N45 | 68,322,399 |
| E25_N45 | 41,085,178 | E30_N45 | 21,595,170 | E35_N45 | 24,036,647 |
| E40_N45 | 14,529,354 | E20_N40 | 67,060,075 | E25_N40 | 38,363,291 |
| E30_N40 | 16,045,853 | E35_N40 | 18,943,915 | E40_N40 | 30,989,556 |

  Spot-check HEAD on E25_N45.rd5 returned the same `Last-Modified`
  (`Wed, 23 Dec 2026 01:03:01 GMT`), `ETag: "6b2b1dc5-272e8fa"`,
  `Content-Length: 41085178`, `Accept-Ranges: bytes`.
- **Update signal:** `Last-Modified` and `ETag` per tile file. The site notes
  that segment timestamps are the map snapshot time in CET and that the OSM
  snapshot is about 2 days older than the file timestamp. Files are regenerated
  daily around 01:03 UTC (observed), so conditional requests avoid re-downloading
  unchanged tiles.
- **Companion routing profiles:** `https://brouter.de/brouter/profiles2/<name>.brf`
  (directory lists 36 profiles including `car-fast.brf`, `car-eco.brf`,
  `hiking-beta.brf`, `trekking.brf`, `shortest.brf`, `safety.brf`). Sample HEAD
  `car-fast.brf`: `HTTP/1.1 200`, `Content-Length: 11876`,
  `Last-Modified: Wed, 22 Apr 2026 10:04:44 GMT`, `ETag: "69e89d3c-2e64"`,
  `Accept-Ranges: bytes`. These are small and needed for APP-307 (walking and
  driving profiles).
- **License:** BRouter software is MIT
  (`https://raw.githubusercontent.com/abrensch/brouter/master/LICENSE`,
  "Copyright (c) 2019 BRouter contributors"); the routing segment data is
  derived from OpenStreetMap and is ODbL 1.0. BRouter is compatible with
  GPLv3; attribution to OpenStreetMap is required.
- **Rate limit / terms:** No numeric limit is published for the static segment
  directory. The site describes its online routing service as a trial and for
  convenience; offline segment downloads are plain nginx static files. The
  privacy policy states standard HTTP logs are kept for two weeks plus ten days
  in backups. Be polite: sequential downloads, conditional requests, and only
  the tiles inside Ukraine.

## 6. Wikipedia — Kiwix catalogue and ZIM files

- **Catalogue URL:**
  `https://library.kiwix.org/catalog/v2/entries?lang=ukr&count=-1`
  redirects `HTTP/2 301` to
  `https://opds.library.kiwix.org/catalog/v2/entries?lang=ukr&count=-1`
  (`HTTP/2 200`, `Content-Type: application/atom+xml;profile=opds-catalog;...`).
  The filtered catalogue returned `<totalResults>88</totalResults>` entries for
  language `ukr`; adding `&category=wikipedia` returns 10 entries.
- **Catalogue headers:** a weak `ETag` (observed
  `W/"1797963245541594854.3750475/z"` and a different value on the next
  request because the feed is rebuilt on demand), `Cache-Control: max-age=0,
  must-revalidate`, `Accept-Ranges: bytes`, `Access-Control-Allow-Origin: *`,
  and `Access-Control-Expose-Headers` including `Content-Range,
  Content-Length, Accept-Ranges`. A catalogue `Range` request returned
  `HTTP/2 206` with `Content-Range: 0-199/*`. No `Last-Modified` header is
  sent; the feed contains a generation `<updated>` stamp (observed
  `2026-12-23T17:15:24Z`).
- **Catalogue API filters** (from `/catalog/v2/searchdescription.xml`):
  `q`, `lang`, `name`, `flavour`, `tag`, `maxsize`, `count`, `start`. Live
  checks: `name=wikipedia_uk_top` returned 3 entries (base name without
  flavour/date), `flavour=mini&lang=ukr&category=wikipedia` returned 3,
  `category=wikipedia&lang=ukr` returned 10. A full ZIM file name with date
  (`name=wikipedia_uk_top_mini_2026-10`) returned 0, so adapters must filter by
  base name and flavour.
- **Ukrainian Wikipedia ZIMs in the catalogue (2026-12-23):**

| ZIM file | Flavour | Issued / updated | Size (bytes) | Articles | Media |
|---|---|---|---:|---:|---:|
| `wikipedia_uk_all_maxi_2026-04.zim` | maxi | 2026-04-23 | 28,156,515,073 | 2,510,567 | 2,294,395 |
| `wikipedia_uk_all_mini_2026-10.zim` | mini | 2026-10-28 | 4,769,228,127 | 2,952,432 | 15,796 |
| `wikipedia_uk_all_nopic_2026-07.zim` | nopic | 2026-07-22 | 10,684,796,181 | 2,526,926 | 147,111 |
| `wikipedia_uk_medicine_2026-07.zim` | (plain) | 2026-07-16 | 883,254,865 | 20,018 | 18,736 |
| `wikipedia_uk_medicine_maxi_2026-07.zim` | maxi | 2026-07-16 | 422,928,508 | 20,018 | 18,502 |
| `wikipedia_uk_medicine_mini_2026-10.zim` | mini | 2026-10-14 | 27,038,867 | 19,952 | 298 |
| `wikipedia_uk_medicine_nopic_2026-07.zim` | nopic | 2026-07-16 | 93,988,160 | 20,018 | 1,656 |
| `wikipedia_uk_top_maxi_2026-10.zim` | maxi | 2026-10-10 | 2,754,888,077 | 159,000 | 305,352 |
| `wikipedia_uk_top_mini_2026-10.zim` | mini | 2026-10-10 | 206,087,707 | 154,730 | 1,965 |
| `wikipedia_uk_top_nopic_2026-10.zim` | nopic | 2026-10-10 | 1,005,106,095 | 158,999 | 26,466 |

  The entry summary is in Ukrainian and the catalogue titles are localized
  (the Ukrainian names of Wikipedia and WikiMed); do not depend on titles for
  logic, use the stable `name` / file name and `flavour` fields.
- **ZIM download test (`wikipedia_uk_top_mini_2026-10.zim`):**
  - `https://download.kiwix.org/zim/wikipedia/wikipedia_uk_top_mini_2026-10.zim`
    redirects (`301`) to `https://lb.download.kiwix.org/...`, which redirects
    (`302`) to a regional mirror (observed `mirror.accum.se`, then
    `laotzu.ftp.acc.umu.se`). `MirrorBrain` headers on the redirect advertise
    duplicate mirrors (`mirrors.dotsrc.org`, `ftp.nluug.nl`,
    `mirror.download.kiwix.org`, `ftp.fau.de`), a `.meta4` metalink URL and a
    `.torrent` URL.
  - Final mirror response: `HTTP/1.1 200`, `Content-Length: 206087707`
    (196.5 MiB), `Last-Modified: Sat, 10 Oct 2026 02:14:26 GMT`,
    `Accept-Ranges: bytes`. No `ETag` is sent by the final mirror.
  - `Range: bytes=0-99` followed the redirects and returned
    `HTTP/1.1 206`, `Content-Range: bytes 0-99/206087707`, 100 bytes.
  - **SHA-256:** the `lb.download.kiwix.org` redirect sends
    `digest: SHA-256=6g93M8IOI+wSOPKUjm0pTZkm9MrLhOGCyDoPORZmMUU=`
    (base64), and the sidecar
    `https://download.kiwix.org/zim/wikipedia/wikipedia_uk_top_mini_2026-10.zim.sha256`
    returns
    `ea0f7733c20e23ec1238f2948e6d294d9926f4cacb84e182c83a0f3916663145`.
    Decoding the base64 digest produces the same hex value (verified).
- **Update signal:** the catalogue's per-entry `<updated>` / `<issued>` date and
  the date embedded in the ZIM file name. ZIM URLs change when a new snapshot
  is published, so APP-204 must re-fetch the catalogue (conditionally with the
  weak `ETag`) and compare `name` + `issued` / size; ZIM mirrors themselves do
  not provide a stable ETag across releases.
- **License:** Wikipedia text is Creative Commons Attribution-ShareAlike 4.0.
  Verified live through the Ukrainian Wikipedia API:
  `https://uk.wikipedia.org/w/api.php?action=query&meta=siteinfo&siprop=rightsinfo&format=json`
  returns `{"url":"https://creativecommons.org/licenses/by-sa/4.0/deed.uk","text":"Creative Commons Attribution-Share Alike 4.0"}`.
  Kiwix / libkiwix is GPLv3 (compatible with Stozhar's GPLv3). Attribution and
  a link to the license must be shown (APP-703).
- **Rate limits:** No numeric limit is published for the catalogue or mirrors.
  The catalogue is a public OPDS endpoint with CORS enabled; downloads are
  redirected to MirrorBrain mirrors, so load is spread. Use one active
  download at a time, conditional catalogue requests, and range resume for
  large ZIMs; never bundle ZIM files in git.

## 7. AI models — Hugging Face

- **Metadata API:** `https://huggingface.co/api/models/<owner>/<repo>` returns
  the current `sha` (commit revision), `lastModified`, `gated` state, license
  tags / `cardData.license`, and the sibling file list. The tree endpoint
  `https://huggingface.co/api/models/<owner>/<repo>/tree/main` adds each file's
  `size` and, for LFS files, `lfs.oid` (the SHA-256 checksum).
- **Download URL:** `https://huggingface.co/<owner>/<repo>/resolve/<revision>/<file>`.
  Pin the revision `sha` from the metadata API. The resolve endpoint redirects
  (`302`) to a CDN URL and returns `X-Linked-Size` and `X-Linked-Etag`, where
  `X-Linked-Etag` equals the LFS `oid` (SHA-256). The CDN honours
  `Accept-Ranges: bytes`.
- **Live download test (Qwen/Qwen3-1.7B-GGUF, `Qwen3-1.7B-Q8_0.gguf`):**
  - `HEAD` followed the `302` to `us.aws.cdn.hf.co`: `HTTP/2 200`,
    `accept-ranges: bytes`, `content-length: 1834426016`,
    `x-linked-size: 1834426016`,
    `x-linked-etag: "061b54daade076b5d3362dac252678d17da8c68f07560be70818cace6590cb1a"`.
  - `Range: bytes=0-99` returned `HTTP/2 206`,
    `content-range: bytes 0-99/1834426016`, 100 bytes received.
  - The LFS `oid` reported by the tree API equals `x-linked-etag`; this is the
    SHA-256 value APP-203 should compare after download.
- **Candidate classes from PLAN.md section 3 / APP-602 (~1B, ~2B, ~4B):**
  these repositories were probed on 2026-12-23 as concrete, currently available
  examples (the final model choice belongs to APP-602 and `docs/MODELS.md`):

| Repository | Revision (sha) | License | Gated | Example quantized file | Size (bytes) | LFS SHA-256 |
|---|---|---|---|---:|---:|---|
| `Qwen/Qwen3-1.7B-GGUF` | `90862c4b9d2787eaed51d12237eafdfe7c5f6077` | Apache-2.0 | No | `Qwen3-1.7B-Q8_0.gguf` | 1,834,426,016 | `061b54daade076b5d3362dac252678d17da8c68f07560be70818cace6590cb1a` |
| `Qwen/Qwen3-4B-GGUF` | `bc640142c66e1fdd12af0bd68f40445458f3869b` | Apache-2.0 | No | `Qwen3-4B-Q4_K_M.gguf` | 2,497,280,256 | `7485fe6f11af29433bc51cab58009521f205840f5b4ae3a32fa7f92e8534fdf5` |
| `ggml-org/gemma-3-1b-it-GGUF` | `f9c28bcd85737ffc5aef028638d3341d49869c27` | Gemma Terms of Use | No | `gemma-3-1b-it-Q4_K_M.gguf` | 806,058,240 | `8ccc5cd1f1b3602548715ae25a66ed73fd5dc68a210412eea643eb20eb75a135` |
| `google/gemma-3-4b-it-qat-q4_0-gguf` | `15f73f5eee9c28f53afefef5723e29680c2fc78a` | Gemma Terms of Use | Yes (manual) | `gemma-3-4b-it-q4_0.gguf` | 3,155,051,328 | hidden for anonymous API; download returns HTTP 401 |

  Additional available files: `ggml-org/gemma-3-1b-it-GGUF` also has
  `gemma-3-1b-it-Q8_0.gguf` (1,069,306,368 B) and `gemma-3-1b-it-f16.gguf`
  (2,006,573,568 B); `Qwen/Qwen3-4B-GGUF` also has `Q5_0`, `Q5_K_M`, `Q6_K`
  and `Q8_0` (4,280,404,704 B) variants. A live HEAD of the non-gated Gemma
  file returned `HTTP/2 200` with `x-linked-size: 806058240`,
  `x-linked-etag: "8ccc5cd1f1b3602548715ae25a66ed73fd5dc68a210412eea643eb20eb75a135"`
  and `accept-ranges: bytes`.
- **License facts verified:**
  - Qwen3 repositories declare `license:apache-2.0` in the API and include an
    `Apache License Version 2.0` `LICENSE` file (fetched live). Apache-2.0 is
    compatible with GPLv3.
  - Gemma 3 repositories declare `license:gemma`; `google/gemma-3-1b-it` is
    covered by the `Gemma Terms of Use`
    (`https://ai.google.dev/gemma/terms`, last modified 2026-04-01), a custom
    license with use restrictions rather than an OSI license. `ggml-org`'s
    Gemma conversion carries the same `license: gemma` tag and links to those
    terms, and contains no separate `LICENSE` file in the tree. Using Gemma in
    a GPLv3 app and redistributing it needs an explicit owner/license decision
    (APP-602 / APP-703; consider an ADR if Gemma is chosen).
- **Gating:** `google/gemma-3-4b-it-qat-q4_0-gguf` is `gated: manual`.
  Anonymous `resolve` returned **HTTP 401**; an anonymous app cannot download
  it, and PLAN.md forbids accounts and tokens. Only non-gated repositories
  (`Qwen/Qwen3-*`, `ggml-org/gemma-3-1b-it-GGUF`) are usable for an
  account-free client.
- **Update signal:** revision `sha` (commit) plus per-file SHA-256 from
  `lfs.oid` / `X-Linked-Etag`; the API `lastModified` changes on commit. Pin
  the revision in `sources.json`, compare it with the metadata API, and verify
  the SHA-256 after download.
- **Rate limits (verified):** a live metadata request returned
  `ratelimit: "api";r=491;t=267` and
  `ratelimit-policy: "fixed window";"api";q=500;w=300`, i.e. 500 API requests
  per 300-second window for anonymous clients. The official rate-limit page
  (`https://huggingface.co/docs/hub/rate-limits`, values as of September 2025)
  lists for anonymous users per IP: **500 API**, **3,000 resolvers**, **100
  pages** requests per 5-minute window. Exceeding a bucket returns HTTP 429
  with `RateLimit` / `RateLimit-Policy` headers. Resolver downloads (file
  downloads) have the highest allowance; the app should use `/resolve/` URLs
  for downloads and call the metadata API sparingly.

## 8. Guides — `content/guides/` in the APK

- **Nature:** local application asset, not an HTTP source. There is nothing to
  verify with a network request; no URL, size, `Range`, `ETag`, license or rate
  limit applies to the download layer.
- **Repository state at verification (2026-12-23):** the `feature/guides`
  module exists only as a Gradle skeleton (`build.gradle.kts`, `src/main/AndroidManifest.xml`);
  no `content/guides/` directory or guide files exist yet. They will be added
  by APP-403/APP-404 inside the APK.
- **Update signal:** the application version (`versionCode` / `versionName`);
  guide changes ship with an app update.
- **License / provenance:** each guide must keep its original source
  (`source_url`, `source_date`, `retrieved_at`, `source_sha256`, `status`) and
  follow the rules in PLAN.md section 7: allowed sources are current MoH,
  DSNS and official Ukrainian TCCC materials; text is verbatim; status
  `source_verified` is required before release; the app shows source, date and
  link to the original.
- **Rate limits:** none.

## Cross-source findings and recommendations

1. **POI path differs from PLAN.md.** `/maps/v5/europe/ukraine.poi` is 404;
   the current file is `/pois/v5/europe/ukraine.poi` (257 MiB) and the legacy
   file is `/pois/europe/ukraine.poi` (167 MiB). APP-202 must use the `/pois/v5/`
   path with the v5 map.
2. **Mapsforge primary server asks for mirror use.** Both map and POI are
   available byte-identically on the Esslingen mirror, which the site itself
   recommends; support a primary + mirror URL pair in the source registry.
3. **Overpass is the least dependable source.** The main FOSSGIS instance was
   at capacity (502) during all probes and its terms discourage apps that only
   consume OSM data. `overpass.openstreetmap.fr` and `ovp.dresel.systems`
   answered correctly for Kyiv data; `private.coffee` was broken and
   `overpass.osm.ch` has Swiss data only. Plan for endpoint fallback, sequential
   per-oblast queries, identifying User-Agent, backoff, and local caching; or
   pre-build POI packs at release time.
4. **Kiwix downloads are large and versioned by file name.** The catalogue
   exposes size, issue date and article count, but not a checksum; SHA-256 is
   available via the `.sha256` sidecar and the MirrorBrain `digest` header.
   ZIM files can be 27 MB (`wikipedia_uk_medicine_mini`) up to 26.2 GiB
   (`wikipedia_uk_all_maxi`), so the pack wizard must show sizes and let the
   user choose flavours. Catalogue URLs change with each snapshot; detect
   updates through the catalogue, not by polling one ZIM URL.
5. **Hugging Face provides strong integrity data.** Pin the revision commit,
   read the LFS `oid` (SHA-256) and `size`, download from `/resolve/<revision>/`,
   support Range resume and verify SHA-256 after download. Anonymous apps can
   only use non-gated repositories; Gemma has a custom license while Qwen3 is
   Apache-2.0.
6. **GeoNames dump is small and self-contained.** `UA.zip` is 2.3 MiB with
   45,764 records; ship it as a pack and parse locally. It carries no upstream
   checksum, so integrity relies on `ETag` / `Last-Modified`, size and a test
   parse.
7. **Integrity model per source:** upstream SHA-256 exists for ZIM (sidecar /
   digest header) and Hugging Face (LFS oid / `X-Linked-Etag`); for mapsforge
   map/POI, BRouter segments and GeoNames there is no upstream checksum — use
   size from `Content-Length`, `ETag` / `Last-Modified`, and a format test
   (Mapsforge open, RD5 header check, ZIP/CVS parse). This matches PLAN.md
   APP-203's "SHA-256 when the source provides it, otherwise size and test
   open" rule.
8. **Attribution obligations (APP-703):** OpenStreetMap contributors / ODbL
   for map, POI, routing segments and Overpass; GeoNames / CC BY 4.0;
   Wikipedia / CC BY-SA 4.0; Qwen license text (Apache-2.0) or Gemma Terms of
   Use as applicable; Kiwix / libkiwix GPLv3.

## Verification commands (reproducible)

Run on 2026-12-23 (UTC); replace `<...>` placeholders as needed.

```bash
# 1. Map
curl -sSI https://download.mapsforge.org/maps/v5/europe/ukraine.map
curl -sS -r 0-99 -D - -o /dev/null https://download.mapsforge.org/maps/v5/europe/ukraine.map
curl -sSI https://ftp-stud.hs-esslingen.de/pub/Mirrors/download.mapsforge.org/maps/v5/europe/ukraine.map

# 2. POI (correct v5 path; /maps/v5/europe/ukraine.poi returns 404)
curl -sSI https://download.mapsforge.org/maps/v5/europe/ukraine.poi
curl -sSI https://download.mapsforge.org/pois/v5/europe/ukraine.poi
curl -sS -r 0-99 -D - -o /dev/null https://download.mapsforge.org/pois/v5/europe/ukraine.poi

# 3. Overpass
curl -sS -A "Stozhar-research/1.0" https://overpass-api.de/api/status
curl -sS -A "Stozhar-research/1.0" \
  --data-urlencode 'data=[out:json][timeout:25];nwr["amenity"="hospital"](50.35,30.35,50.55,30.65);out center 3;' \
  https://overpass.openstreetmap.fr/api/interpreter
curl -sS -A "Stozhar-research/1.0" \
  --data-urlencode 'data=[out:json][timeout:25];nwr["amenity"="hospital"](50.44,30.44,50.48,30.55);out center 2;' \
  https://ovp.dresel.systems/api/interpreter

# 4. GeoNames
curl -sSI https://download.geonames.org/export/dump/UA.zip
curl -sS -r 0-99 -D - -o /dev/null https://download.geonames.org/export/dump/UA.zip
curl -sS https://download.geonames.org/export/dump/readme.txt

# 5. BRouter
curl -sS https://brouter.de/brouter/segments4/
curl -sSI https://brouter.de/brouter/segments4/E30_N50.rd5
curl -sS -r 0-99 -D - -o /dev/null https://brouter.de/brouter/segments4/E30_N50.rd5
curl -sSI https://brouter.de/brouter/profiles2/car-fast.brf

# 6. Kiwix / Wikipedia
curl -sSL "https://library.kiwix.org/catalog/v2/entries?lang=ukr&count=-1"
curl -sSL "https://library.kiwix.org/catalog/v2/entries?lang=ukr&category=wikipedia&count=-1"
curl -sSLI https://download.kiwix.org/zim/wikipedia/wikipedia_uk_top_mini_2026-10.zim
curl -sSL -r 0-99 -D - -o /dev/null https://lb.download.kiwix.org/zim/wikipedia/wikipedia_uk_top_mini_2026-10.zim
curl -sSL https://download.kiwix.org/zim/wikipedia/wikipedia_uk_top_mini_2026-10.zim.sha256
curl -sS "https://uk.wikipedia.org/w/api.php?action=query&meta=siteinfo&siprop=rightsinfo&format=json"

# 7. Hugging Face
curl -sS https://huggingface.co/api/models/Qwen/Qwen3-1.7B-GGUF
curl -sS https://huggingface.co/api/models/Qwen/Qwen3-1.7B-GGUF/tree/main
curl -sSL -I https://huggingface.co/Qwen/Qwen3-1.7B-GGUF/resolve/main/Qwen3-1.7B-Q8_0.gguf
curl -sSL -r 0-99 -D - -o /dev/null https://huggingface.co/Qwen/Qwen3-1.7B-GGUF/resolve/main/Qwen3-1.7B-Q8_0.gguf
curl -sS -o /dev/null -w '%{http_code}\n' \
  https://huggingface.co/google/gemma-3-4b-it-qat-q4_0-gguf/resolve/main/gemma-3-4b-it-q4_0.gguf
```

## References

- PLAN.md section 3 (data sources) and APP-201 acceptance criteria.
- OpenStreetMap copyright and ODbL: <https://www.openstreetmap.org/copyright>,
  <https://opendatacommons.org/licenses/odbl/>
- Mapsforge download server and license notice: <https://download.mapsforge.org/>
- Overpass API public instances and policies:
  <https://wiki.openstreetmap.org/wiki/Overpass_API#Public_Overpass_API_instances>,
  <https://www.fossgis.de/arbeitsgruppen/osm-server/nutzungsbedingungen/>
- GeoNames export readme and terms: <https://download.geonames.org/export/dump/readme.txt>,
  <https://www.geonames.org/export/>
- BRouter site, offline page, license and privacy policy:
  <https://brouter.de/>, <https://brouter.de/brouter/offline.html>,
  <https://github.com/abrensch/brouter/blob/master/LICENSE>,
  <https://brouter.de/brouter/privacypolicy.html>
- Kiwix OPDS catalogue: <https://library.kiwix.org/catalog/v2/root.xml>;
  downloads: <https://download.kiwix.org/zim/wikipedia/>
- Hugging Face Hub API and rate limits:
  <https://huggingface.co/docs/hub/rate-limits>,
  <https://huggingface.co/Qwen/Qwen3-1.7B-GGUF>,
  <https://huggingface.co/Qwen/Qwen3-4B-GGUF>,
  <https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF>,
  <https://ai.google.dev/gemma/terms>
