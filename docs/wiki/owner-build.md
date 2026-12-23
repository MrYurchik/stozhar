# Owner Builds and Report Export

Owner checkpoints (CP-0 to CP-6) use minified `alpha` APKs that install over
previous builds without losing data. The same code also powers the in-app
diagnostic report export.

## Alpha build type

`app/build.gradle.kts` defines the `alpha` build type:

- `applicationIdSuffix = ".alpha"`, so the owner package is
  `ua.stozhar.app.alpha` and installs next to `ua.stozhar.app.dev` debug builds.
- `isDebuggable = false`, `isMinifyEnabled = true`, `isShrinkResources = true`,
  with `matchingFallbacks += listOf("release")` for library modules that only
  declare `debug` and `release`.
- NDK ABIs are limited to `arm64-v8a` (owner devices) and `x86_64` (emulator
  verification).
- `versionName` and `versionCode` can be overridden with the Gradle properties
  `-Pstozhar.versionName` and `-Pstozhar.versionCode`. Both default to
  `0.1.0` / `1` for non-owner builds.

## Persistent external signing

Owner signing material never lives in the repository. Gradle reads a Java
properties file from:

1. `STOZHAR_SIGNING_PROPERTIES` (environment variable), or
2. `$HOME/.stozhar-signing/keystore.properties`.

The properties file holds `storeFile`, `storePassword`, `keyAlias`,
`keyPassword` and optionally `storeType` (default `PKCS12`). Debug and check
builds do not require it; `assembleAlpha` needs a valid keystore. `storeFile`
may be absolute or relative to the properties file.

`scripts/owner-build.sh` creates the persistent PKCS12 keystore and properties
file on first use under `$HOME/.stozhar-signing` (override the directory with
`STOZHAR_SIGNING_DIR`, `STOZHAR_SIGNING_KEYSTORE` or
`STOZHAR_SIGNING_PROPERTIES`). The script refuses signing or state paths inside
the repository, refuses to replace an existing keystore if the properties file
is missing, and applies `chmod 700` to the directory and `chmod 600` to the
key and properties files.

Because the package name, signing certificate and versionCode are kept stable
and increasing, a later alpha APK installs with `adb install -r` over the
previous one and keeps app data.

## Owner build script

```bash
./scripts/owner-build.sh CP-N [--out DIR] [--version-code N] [--since REV] \
    [--title TEXT] [--allow-dirty]
```

The script:

1. Resolves the toolchain from `scripts/env.sh` when `JAVA_HOME` or
   `ANDROID_HOME` is missing.
2. Refuses to build from a dirty working tree unless `--allow-dirty` is passed.
3. Reuses the persistent external key (or creates it once).
4. Runs `./gradlew :app:assembleAlpha -Pstozhar.versionCode=<n>`.
5. Verifies the package id, versionCode and APK signature with `aapt2` and
   `apksigner`.
6. Writes these artifacts to `build/owner/<CP-N>/` by default:

| Artifact | Purpose |
|---|---|
| `survival-CP-N-<version>-<commit>.apk` | Owner APK |
| `survival-CP-N-<version>-<commit>.apk.sha256` | Checksum in `sha256sum -c` format |
| `changelog.md` | Version, commit, checksum and commit list since the last owner build |
| `owner-message.md` | Message draft using the AGENTS.md checkpoint template |
| `apksigner-verify.txt` | Signature verification details |
| `build.log` | Gradle output for the run |

`owner-build.state` in the signing directory records the last versionCode and
commit. The next run defaults to `previous versionCode + 1` and uses the last
commit as the changelog base. `--version-code` must still be higher than the
recorded value. Checkpoint ids must match `CP-<number>`.

## Export report

The placeholder screen has an export-report button whose Ukrainian label lives
in `strings.xml` (`export_report`), backed by `ua.stozhar.app.report`:

- `ReportSnapshot` is a strict allow-list: generation time, app version name
  and code, device manufacturer and model, Android release and SDK, and the
  app's own log tail. Coordinates, map markers/bookmarks and chat text are not
  part of the type.
- `RollingLogFile` keeps at most 400 lines in the app's private storage (200
  lines exported, 500 characters per message). `StozharApplication` starts it
  and logs `app started`; export itself logs `report export started` and
  `report export completed`.
- `SensitiveDataFilter` adds defense in depth by collapsing control characters
  and replacing coordinate-shaped values (`geo:` URIs, `lat=`/`lon=` labels,
  decimal pairs) with fixed placeholders before writing or exporting.
- `ReportExporter` writes `stozhar-report-<timestamp>.txt` to
  `Downloads/Stozhar` through MediaStore on Android 10+ and to app-specific
  external storage (`reports/`) on older releases, without storage permissions.
- The screen shows in-progress, saved-path and error states.

## Verification

- Unit tests: `ReportFormatterTest`, `RollingLogFileTest`,
  `SensitiveDataFilterTest` in `app/src/test/kotlin/ua/stozhar/app/report`.
- Manual upgrade check: install the first alpha APK, launch it, export a
  report, build again (versionCode increments), `adb install -r` the new APK
  and confirm the app data (for example the rolling log entries) survived.
- `./scripts/check.sh` must stay green; it does not require owner signing
  material.

## See also

- [architecture.md](architecture.md) — module layout and `:app` responsibilities
- [workflow.md](workflow.md) — task lifecycle and release rules
- [`../../AGENTS.md`](../../AGENTS.md) — owner checkpoint template
