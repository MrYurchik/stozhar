# Stozhar

**Stozhar** is an offline-first survival app for Android, built for Ukraine.

After the required data packs are downloaded, the app works fully in airplane mode: offline maps, routes, Wikipedia, emergency guides and a local AI assistant run entirely on the device.

There is no own server, no accounts, and no analytics. All data is downloaded directly from its original sources.

## Status

Early development (pre-alpha). The repository has just been initialized; project scaffolding and build scripts are being added.

## Planned features

- **Offline map** (Mapsforge) with points of interest — hospitals, pharmacies, drinking water, gas stations, police, emergency services.
- **Routes** (BRouter) with walking and driving profiles.
- **Offline Wikipedia** (Kiwix ZIM).
- **Verified emergency guides** with original source, date and checksum.
- **Tools**: compass, flashlight and SOS, coordinates (WGS84/MGRS), battery saving mode, radio frequency directory.
- **Local AI assistant** (llama.cpp) that answers strictly from downloaded, verified content.

## Tech stack

- Kotlin, Jetpack Compose, Material 3
- Coroutines / Flow, Hilt, Room + BundledSQLiteDriver, OkHttp, WorkManager
- Mapsforge (map), BRouter (routing), libkiwix (Wikipedia), llama.cpp (local AI)
- `minSdk` 28, `arm64-v8a` primary ABI (`x86_64` for emulators only)

## Building

Environment setup and build scripts (`scripts/setup.sh`, `scripts/check.sh`) are added in the infrastructure tasks. Build instructions will be documented here as soon as the project skeleton exists.

## Contributing

- Work on a branch from `main`: `feat/APP-123-short-description` or `fix/APP-123-short-description` (Latin characters only).
- Commits follow [Conventional Commits](https://www.conventionalcommits.org/), e.g. `feat(map): add POI filter [APP-303]`.
- Run `./scripts/check.sh` before opening a pull request once the script is available.
- Fill in the pull request template: what changed, how to verify, screenshots for UI changes.
- All repository docs, code comments, commits and pull requests are in **English**. App UI strings are in **Ukrainian** and live only in `strings.xml`.
- New dependencies must have a license compatible with GPLv3.
- Never commit secrets, signing keys, `keystore.properties`, map files or AI models.

## License

Stozhar is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

See [LICENSE](LICENSE) for the full text.
