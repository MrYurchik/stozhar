# Vendored BRouter Routing Core

Pure-Java offline routing engine vendored from upstream BRouter because
`org.btools:brouter-core` is not published on Maven Central (only on GitHub
Packages, which requires authentication).

- **Upstream:** https://github.com/abrensch/brouter
- **Tag:** `v1.7.11` (2026-12-18)
- **Commit:** `ddceb13809a78ed8e0305f6ccf7b9dfa9bef2b68`
- **Included modules (`src/main/java` only):**
  - `brouter-util`
  - `brouter-codec`
  - `brouter-expressions`
  - `brouter-mapaccess` (excluding `Rd5Download.java` so zero HTTP/network code is embedded)
  - `brouter-core`
- **License:** MIT (see `LICENSE` in this directory), compatible with GPLv3.
- **Bundled profiles and lookup table (`feature/map/src/main/assets/brouter/`):**
  - `lookups.dat`
  - `car-vario.brf` (driving profile)
  - `hiking-mountain.brf` (walking/foot profile)

All routing data (`.rd5` segments) is derived from OpenStreetMap (ODbL 1.0)
and downloaded separately into app-private storage (`<filesDir>/packs/routes-<tile>/<tile>.rd5`).
