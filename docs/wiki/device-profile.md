# Device Capability Profiler

`:core:device` detects the device characteristics needed to pick data packs
and local AI models. It produces the validated `DeviceProfile` contract from
`:core:model` and has no dependency on feature modules, UI or storage.

Package: `ua.stozhar.core.device`.

## Detected characteristics

| Characteristic | Android source | `DeviceProfile` field |
|---|---|---|
| Total RAM | `ActivityManager.MemoryInfo.totalMem` | `totalRamBytes` |
| Available RAM | `ActivityManager.MemoryInfo.availMem` | `availableRamBytes` |
| ABI | `Build.SUPPORTED_ABIS` (primary supported entry) | `abi` |
| CPU features | `Features`, `flags` and `cpu features` lines in `/proc/cpuinfo` | `cpuFeatures` |
| Free storage | `StatFs` on the data directory | `freeStorageBytes` |
| Total storage | `StatFs` on the data directory | `totalStorageBytes` |
| Android version | `Build.VERSION.SDK_INT`, `Build.VERSION.RELEASE` | `androidSdkInt`, `androidRelease` |

CPU features from every core are merged, because big.LITTLE devices publish a
separate `/proc/cpuinfo` block per core. Feature names are trimmed and
lowercased with `Locale.ROOT`. A missing or unreadable `/proc/cpuinfo` yields an
empty set rather than a failure.

## Components

- **`DeviceProbe`** — single-method interface returning a raw `DeviceReadings`
  snapshot. It keeps Android API calls out of the profiler so unit tests can
  supply deterministic readings.
- **`DeviceReadings`** — unvalidated measurements in bytes, exactly as read
  from the platform.
- **`AndroidDeviceProbe`** — production `DeviceProbe` backed by
  `ActivityManager`, `StatFs`, `Build` and `/proc/cpuinfo`. The storage
  directory and CPU info file are constructor parameters (defaulting to the
  data directory and `/proc/cpuinfo`).
- **`CpuInfoParser`** — parses `/proc/cpuinfo` text into a set of CPU feature
  names. It understands ARM `Features`, ARM64 `cpu features` and x86 `flags`
  lines.
- **`DeviceCapabilityProfiler`** — reads the probe on an injected dispatcher
  (default `Dispatchers.IO`) and maps the readings to `DeviceProfile`.

## Normalization rules

- Total RAM must be positive; otherwise profiling fails with
  `IllegalArgumentException`.
- Available RAM is clamped to `0..totalRamBytes`.
- Negative storage values become zero.
- A total storage value smaller than free storage (or negative) is dropped and
  reported as `null` instead of failing the whole profile.
- The first entry of `SUPPORTED_ABIS` that maps to a known `Abi` wins; if none
  maps, the profile uses `Abi.UNKNOWN`.
- Blank CPU feature names are discarded; blank Android release becomes `null`.
- Remaining contract invariants (non-positive SDK level, for example) are
  enforced by `DeviceProfile`.

## Usage

```kotlin
val profiler = DeviceCapabilityProfiler(AndroidDeviceProbe(context))
val profile = profiler.profile()
```

`profile()` is a suspend function; call it from a coroutine scope. The
profiler and probe are stateless and safe to reuse.

## Tests

Unit tests in `core/device/src/test/kotlin/ua/stozhar/core/device/` run on the
JVM with a fake `DeviceProbe`:

- `DeviceCapabilityProfilerTest` covers the 3, 4, 6, 8 and 12 GB RAM profiles,
  ABI resolution, normalization of inconsistent readings, absent optional
  fields and invalid input rejection.
- `CpuInfoParserTest` covers ARM and x86 `/proc/cpuinfo` lines, merging across
  cores, normalization and missing features.

Android framework classes are only touched by `AndroidDeviceProbe`, which is
covered by compilation and Android Lint rather than JVM unit tests.

## Module dependencies

`:core:device` depends on `:core:model` for `DeviceProfile` and `Abi`, and on
`kotlinx-coroutines-android` for dispatcher support. `libs.junit` is test-only.
It does not depend on other `:core:*` or `:feature:*` modules.

## See also

- [domain-model.md](domain-model.md) — `DeviceProfile` and `Abi` contracts
- [architecture.md](architecture.md) — module layout and dependency rules
