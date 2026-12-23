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

### Development environment

On a clean Linux x86_64 machine with KVM (`/dev/kvm`), install the pinned toolchain:

```bash
./scripts/setup.sh
source scripts/env.sh
```

`scripts/setup.sh` installs everything into `${STOZHAR_TOOLS_DIR:-$HOME/.stozhar-dev}` (outside the repository), writes `local.properties`, creates the `stozhar_api37` AVD and verifies that the emulator boots with a cold headless boot. It is idempotent: re-running it skips already installed tools and re-verifies pinned versions.

Requirements: `curl`, `tar`, `unzip`, `sha256sum`, KVM access for the boot check, and about 12 GB of free disk space. Use `--no-boot` to skip the emulator boot check on machines without KVM, or `--verify-boot` to boot the existing AVD without reinstalling anything.

Pinned toolchain:

| Component | Version |
|---|---|
| JDK (Eclipse Temurin) | `21.0.13.1+2` |
| Android command-line tools | `24.0` |
| Platform-Tools | `37.0.3` |
| Android platform | `android-37.2` (rev `2.0.0`) |
| Build-Tools | `37.0.0` |
| NDK | `30.0.16248370` (r30) |
| CMake | `3.31.6` |
| Emulator | `37.3.10` |
| System image (AVD `stozhar_api37`, device `pixel_7`) | `system-images;android-37.2;default;x86_64` (rev `8.0.0`) |

The script asserts every pinned version after installation, so the toolchain cannot drift silently.

### Building the app

```bash
source scripts/env.sh
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk` with application ID `ua.stozhar.app.dev` (the debug build type appends `.dev` so it can be installed next to a release build); release builds use `ua.stozhar.app`.

Install and launch it on a running emulator or device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n ua.stozhar.app.dev/ua.stozhar.app.MainActivity
```

### Local deploy and smoke test

With an emulator or device connected (`adb devices`), run everything in one
command:

```bash
./scripts/deploy-local.sh <serial>
```

The script builds the debug APK, installs it on the given device (`-s <serial>`),
cold-launches `ua.stozhar.app.dev/ua.stozhar.app.MainActivity`, captures a
screenshot, runs the Maestro smoke flow in `.maestro/smoke.yaml` and dumps the
app logcat and crash buffer.

A report is written to `build/reports/smoke/` on both success and failure:

| File | Contents |
|---|---|
| `report.md` | result, device info, commit, APK SHA-256 and per-step status |
| `build.log`, `install.log`, `launch.log` | raw output of each step |
| `screenshot.png` | screen captured after launch |
| `maestro.log`, `maestro/` | Maestro output and per-run artifacts |
| `logcat.txt`, `logcat-crash.txt` | app process logcat and crash buffer |

The script finds the Maestro CLI on `PATH`, in `~/.maestro/bin` or in
`$STOZHAR_TOOLS_DIR/maestro/bin` (override with `MAESTRO_BIN`). If none is
present, it downloads a pinned Maestro CLI release (version `2.14.0`, verified
by SHA-256) into `$STOZHAR_TOOLS_DIR/maestro`. Set `MAESTRO_VERSION` and
`MAESTRO_SHA256` together to use a different release. The script exits non-zero
when any step fails, when the app crashes, or when the smoke flow fails, and
still writes the report.

### Checks and CI

`./scripts/check.sh` runs the full quality gate locally:

- **ktlint** for all Kotlin sources and Gradle build scripts (`.editorconfig`)
- **detekt** static analysis (`config/detekt/detekt.yml`)
- **Android Lint** for every module, with warnings treated as errors (`config/lint/lint.xml`)
- **Unit tests**: `testDebugUnitTest` for Android modules and `test` for pure Kotlin modules
- **Debug APK** build, written to `app/build/outputs/apk/debug/app-debug.apk`

The same script runs in GitHub Actions (`.github/workflows/ci.yml`) on every push to `main` and every pull request. The workflow fails on any ktlint, detekt, Android Lint or unit-test failure and uploads the debug APK as the `stozhar-debug-apk` artifact.

### Project layout

| Module | Responsibility |
|---|---|
| `:app` | application entry point, navigation, Hilt DI wiring |
| `:core:model` | shared models and contracts (pure Kotlin, no Android UI dependencies) |
| `:core:ui` | theme and reusable Compose components |
| `:core:database` | Room, FTS5, bundled SQLite |
| `:core:sources` | data sources and version checks |
| `:core:download` | downloads, resume and integrity checks |
| `:core:device` | device profile and model recommendations |
| `:core:llm` | llama.cpp integration and JNI bridge |
| `:core:rag` | retrieval index, search and topic routing |
| `:feature:map`, `:feature:library`, `:feature:guides`, `:feature:tools`, `:feature:assistant`, `:feature:packs` | feature screens; feature modules never depend on each other |

All dependency and plugin versions are pinned in `gradle/libs.versions.toml`; the Gradle wrapper uses a checksummed Gradle distribution. `minSdk` is 28, `compileSdk` is Android API 37.2, and `targetSdk` is 36 (the current Google Play requirement).

## Contributing

- Work on a branch from `main`: `feat/APP-123-short-description` or `fix/APP-123-short-description` (Latin characters only).
- Commits follow [Conventional Commits](https://www.conventionalcommits.org/), e.g. `feat(map): add POI filter [APP-303]`.
- Run `./scripts/check.sh` before opening a pull request; CI runs the same checks.
- Fill in the pull request template: what changed, how to verify, screenshots for UI changes.
- All repository docs, code comments, commits and pull requests are in **English**. App UI strings are in **Ukrainian** and live only in `strings.xml`.
- New dependencies must have a license compatible with GPLv3.
- Never commit secrets, signing keys, `keystore.properties`, map files or AI models.

## License

Stozhar is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

See [LICENSE](LICENSE) for the full text.
