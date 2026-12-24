# Local AI Engine (`:core:llm`)

`:core:llm` packages llama.cpp as an Android native library and exposes it to
Kotlin through a narrow JNI bridge. Everything runs offline on the device; the
module has no network permission and no Android UI dependencies.

## Pinned llama.cpp

| Item | Value |
|---|---|
| Upstream project | `https://github.com/ggml-org/llama.cpp` |
| Tag | `b13666` |
| Commit | `24dd489d89685466e8ada78ad3a1b5819c33beda` |
| Source archive SHA-256 | `b811d533a6fff4c976d4e1a67a7f168a78221a6556ea94a2d7c1546b74ac08aa` |

The Gradle task `:core:llm:prepareLlamaCpp` downloads the commit archive into
`~/.gradle/caches/stozhar/llama.cpp/`, verifies its SHA-256, extracts it into
`core/llm/build/third_party/llama.cpp`, and writes a `.stamp` file. Every
`configureCMake*`, `buildCMake*`, `externalNativeBuild*` and
`generateJsonModel*` task depends on it.

To upgrade llama.cpp, bump the commit, tag and archive checksum together in
`core/llm/build.gradle.kts`, rebuild, and re-run the instrumented tests below
against a real GGUF model.

## Native build

- NDK `30.0.16248370` and CMake `3.31.6`, matching `scripts/setup.sh` and the
  GitHub Actions workflow.
- ABIs: `arm64-v8a` (shipping target) and `x86_64` (emulators only).
- `src/main/cpp/CMakeLists.txt` adds the pinned llama.cpp tree with
  `BUILD_SHARED_LIBS=OFF`, CPU backend only, and tools/tests/examples/server,
  OpenMP, Llamafile, Metal, CUDA, Vulkan and BLAS disabled.
- The JNI library is `libstozhar_llm.so`. Only `JNI_OnLoad` and the
  `Java_ua_stozhar_core_llm_JniLlmBridge_*` entry points are exported.

### 16 KB memory pages

Android 15+ devices and Google Play require native libraries that can be loaded
with 16 KB memory pages. `CMakeLists.txt` links with:

```
-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384
```

Verify an APK/AAR with:

```bash
# LOAD segments must show Align 0x4000 for both ABIs
llvm-readelf -lW core/llm/build/intermediates/cxx/Debug/*/arm64-v8a/libstozhar_llm.so
llvm-readelf -lW core/llm/build/intermediates/cxx/Debug/*/x86_64/libstozhar_llm.so

# Native libraries must be zip-aligned for 16 KB pages
zipalign -c -P 16 -v 4 core/llm/build/outputs/apk/androidTest/debug/llm-debug-androidTest.apk
```

## Kotlin API

`LlmEngine` is the only public entry point besides the model classes:

- `LlmConfig(contextSize, batchSize, threadCount)` — session configuration with
  validation (`contextSize >= 64`, `batchSize` in `1..contextSize`,
  `threadCount` in `1..64`).
- `GenerationParams(maxTokens, temperature, topK, topP, repeatPenalty, seed)` —
  sampling settings. `temperature = 0` selects greedy decoding; a negative
  `seed` picks a fresh random seed.
- `LlmEngine.load(modelPath, config)` — checks that the file exists, loads the
  model on `Dispatchers.IO`, and publishes the native handle. Loading a second
  model or overlapping another operation fails with `IllegalStateException`.
- `LlmEngine.generate(prompt, params): Flow<GenerationEvent>` — cold flow that
  emits `GenerationEvent.Token(text)` chunks and one final
  `GenerationEvent.Completed(stopReason, generatedTokens, durationMs)`.
- `StopReason` — `END_OF_GENERATION`, `MAX_TOKENS`, `CONTEXT_LIMIT`,
  `CANCELLED`.
- `LlmEngine.cancel()` — thread-safe cancellation request; produces
  `Completed(CANCELLED)` when called during collection. The cancel flag is
  sticky for the active generation: `beginGeneration()` clears any stale flag
  before publishing the generation, so a cancel that arrives before the native
  decode loop starts is never lost.
- `LlmEngine.unload()` — cancels an active generation, waits for the native
  call to return, and frees the model and context. Native cancel and unload
  dispatch are serialized, so a handle can never be freed while a cancel
  request is using it. It is safe to load a new model afterwards.
- `LlmEngine.trimHeap()` — asks the native allocator to release unused pages.
- `LlmEngine.isLoaded`, `LlmEngine.nativeVersion` — state and llama.cpp
  version diagnostics.
- Battery saver (APP-504): the constructor accepts
  `isPowerSaveEnabled: () -> Boolean` (default `{ false }`). While it reports
  `true`, `load` and `generate` fail with
  `LlmException(PowerSavePolicy.LOCAL_AI_DISABLED_MESSAGE)` and a load that
  finishes after the toggle is released immediately.
  `LlmPowerSaveController(engine, isPowerSaveEnabled).apply()` cancels an
  active generation and unloads a resident model so switching the mode on
  stops local AI at once (see [tools-battery-saver.md](tools-battery-saver.md)).

Failures from llama.cpp surface as `LlmNativeException` (a subclass of
`LlmException`).

## JNI bridge

- `JniLlmBridge` implements the internal `LlmNativeBridge` interface and loads
  `libstozhar_llm.so` in its initializer. The bridge exists as an interface so
  JVM unit tests can substitute a fake.
- The native handle is a pointer to `Session { llama_model, llama_context,
  llama_vocab, llama_batch_ext, ... }`; it is never shared across engines.
- `LlmTokenSink.onToken(ByteArray)` receives UTF-8 bytes. C++ buffers partial
  code points before emitting, so every chunk decoded by Kotlin is valid text.
  If generation stops on `MAX_TOKENS`/`CONTEXT_LIMIT` in the middle of a
  multi-byte code point, the incomplete trailing bytes are dropped. Bytes are
  used instead of JNI strings to avoid modified-UTF-8 limitations for
  characters outside the BMP.
- `nativeGenerate` returns a packed `jlong`: low 32 bits hold the stop code,
  high 32 bits hold the generated token count.
- `nativeGenerate` never clears the session cancel flag. Kotlin calls
  `nativeResetCancel` in `beginGeneration()` (before publishing the
  generation) so a cancel request that races with generation start is
  preserved; `nativeCancel` only sets the flag.
- `LlmEngine` streams tokens with `trySendBlocking` so a fast native decode
  loop back-pressures the collector instead of silently dropping events when
  the flow buffer is full.
- `llama_backend_init()` runs once per process; `llama_log_set` forwards logs
  to logcat under the `StozharLlm` tag. Model and context are freed on every
  `unload`, so repeated load/unload cycles release their memory.
- Release builds currently disable R8 minification. If minification is enabled
  later, keep `ua.stozhar.core.llm.JniLlmBridge`, `LlmTokenSink` and
  `LlmNativeException` names intact.

## Generation flow

1. Reset KV memory with `llama_memory_clear`, build a sampler chain from
   `GenerationParams`, and tokenize the prompt.
2. Prompt tokens longer than `batchSize` are decoded in chunks with
   `llama_batch_ext` and `llama_process(LLAMA_PROCESS_TYPE_DECODE)`.
3. Each generated token is sampled with `llama_sampler_sample`, checked for
   end-of-generation, converted to a UTF-8 piece, and streamed to Kotlin.
4. Cancellation is an atomic flag checked between tokens and returned from the
   context abort callback, so `llama_process` also stops during prompt
   processing. A failed decode returns `2` and maps to `StopReason.CANCELLED`.
5. A prompt that does not fit in `contextSize` fails with
   `LlmNativeException`; a generation that reaches the end of the context
   stops with `StopReason.CONTEXT_LIMIT`.

## Tests

- JVM unit tests (`core/llm/src/test/.../LlmEngineTest.kt`) use a fake
  `LlmNativeBridge` to cover configuration validation, load/unload state,
  streaming, cancellation (external, before the native call starts, and via
  flow cancellation), cancel/unload serialization, concurrent generation
  rejection, error propagation, context-limit mapping and reloads.
- Instrumented tests (`core/llm/src/androidTest/.../LlmEngineInstrumentedTest.kt`)
  run on an emulator or device with a real GGUF model and verify generation,
  Ukrainian UTF-8 streaming, cancellation latency, chunked prompts, context
  overflow, and 20 load/unload cycles without native memory growth.

```bash
./scripts/check.sh

# Push a small GGUF model once, then run the on-device tests.
adb push qwen2.5-0.5b-instruct-q4_k_m.gguf /data/local/tmp/stozhar-llm-test.gguf
./gradlew :core:llm:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.llmModelPath=/data/local/tmp/stozhar-llm-test.gguf
```

The instrumentation test reads the model directly when possible and otherwise
streams it through the shell user into app cache (SELinux often blocks direct
access to `/data/local/tmp`). Tests are skipped when no model is available.
The leak check records PSS/RSS after each cycle, ignores the first two warm-up
cycles, and fails if memory grows by more than 8 MB from cycle 2 to cycle 20.

Latest emulator verification (Android 17, `x86_64`, Qwen2.5-0.5B-Instruct
Q4_K_M): all 5 instrumented tests passed, 0 skipped, with 0 cycle failures.
The leak check measured +736 kB PSS and +760 kB RSS growth from warm-up to
cycle 20, and cancellation completed in 4 ms.

## On-device benchmark (`APP-602` / `CP-1`)

`ua.stozhar.core.llm.benchmark` provides the offline benchmark harness used at
CP-1 to compare Qwen and Gemma candidates (~1B, ~2B, ~4B):

- `BenchmarkPrompts` — fixed suite of 50 Ukrainian prompts across 6 categories
  (`first_aid`, `survival`, `safety`, `navigation`, `radio_comms`,
  `psychology_general`), plus a 5-prompt smoke subset.
- `BenchmarkCandidates` — pinned Hugging Face GGUF metadata, SHA-256 digests,
  and license/gating flags copied from `docs/SOURCES.md`.
- `BenchmarkRunner` — loads a GGUF file via `LlmEngine`, records verbatim
  answers, TTFT, tok/s, PSS/RSS RAM, Android thermal status, and battery
  temperature, captures per-prompt errors without aborting, and always unloads
  and trims heap in `finally`.
- `BenchmarkReportFormatter` — pure-Kotlin JSON (schema v1) and Markdown
  serializers with full UTF-8/Ukrainian escaping.
- `BenchmarkReportExporter` — writes both `.json` and `.md` reports offline to
  `Download/Stozhar/benchmark/` via MediaStore (or app-specific files on
  Android 9).

The standalone `:benchmark-llm` application module
(`ua.stozhar.benchmark.llm`, no `INTERNET` permission) packages this harness as
an installable APK with Ukrainian UI (`strings.xml`) so the owner can pick a
GGUF file, run the 5- or 50-prompt suite, cancel, and export reports directly
on a phone. See [`docs/MODELS.md`](../MODELS.md) for the candidate matrix,
license analysis, and CP-1 instructions.

## See also

- [architecture.md](architecture.md) — module layout and stack
- [data-sources.md](data-sources.md) — model download source and checksums
- [MODELS.md](../MODELS.md) — CP-1 benchmark candidates, protocol and results
