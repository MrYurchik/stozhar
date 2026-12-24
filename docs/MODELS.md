# On-Device LLM Candidates and Benchmark (`APP-602` / `CP-1`)

This document tracks the candidate local language models evaluated for Stozhar,
their verified Hugging Face provenance and licensing, the 50-prompt Ukrainian
benchmark protocol, and the final CP-1 selection.

**Status:** Harness and benchmark APK (`:benchmark-llm`) ready for **CP-1**.
Real phone measurements and final model selection are **pending the owner's
CP-1 benchmark report**. No simulated or estimated scores are recorded here.

## 1. Candidate matrix (verified 2026-12-23 in `docs/SOURCES.md`)

All revisions, file sizes, SHA-256 digests, and license tags below come
directly from live Hugging Face API probes recorded in
[`docs/SOURCES.md`](SOURCES.md#7-ai-models--hugging-face).

| Candidate ID | Class | Repository | Revision (`sha`) | File | Size (bytes) | LFS SHA-256 | License | Gated |
|---|---|---|---|---|---:|---|---|---|
| `gemma-3-1b-it-q4_k_m` | ~1B | `ggml-org/gemma-3-1b-it-GGUF` | `f9c28bcd85737ffc5aef028638d3341d49869c27` | `gemma-3-1b-it-Q4_K_M.gguf` | 806,058,240 | `8ccc5cd1f1b3602548715ae25a66ed73fd5dc68a210412eea643eb20eb75a135` | Gemma Terms of Use | No |
| `qwen3-1.7b-q8_0` | ~2B | `Qwen/Qwen3-1.7B-GGUF` | `90862c4b9d2787eaed51d12237eafdfe7c5f6077` | `Qwen3-1.7B-Q8_0.gguf` | 1,834,426,016 | `061b54daade076b5d3362dac252678d17da8c68f07560be70818cace6590cb1a` | Apache-2.0 | No |
| `qwen3-4b-q4_k_m` | ~4B | `Qwen/Qwen3-4B-GGUF` | `bc640142c66e1fdd12af0bd68f40445458f3869b` | `Qwen3-4B-Q4_K_M.gguf` | 2,497,280,256 | `7485fe6f11af29433bc51cab58009521f205840f5b4ae3a32fa7f92e8534fdf5` | Apache-2.0 | No |
| `gemma-3-4b-it-q4_0` | ~4B | `google/gemma-3-4b-it-qat-q4_0-gguf` | `15f73f5eee9c28f53afefef5723e29680c2fc78a` | `gemma-3-4b-it-q4_0.gguf` | 3,155,051,328 | hidden (gated) | Gemma Terms of Use | Yes (manual, HTTP 401) |

### Licensing notes

- **Qwen3 (`Qwen/Qwen3-1.7B-GGUF`, `Qwen/Qwen3-4B-GGUF`):** Licensed under
  `Apache-2.0` (`https://www.apache.org/licenses/LICENSE-2.0`), which is
  compatible with Stozhar's GPLv3 license. Repositories are non-gated and
  support anonymous HTTPS Range downloads with SHA-256 verification.
- **Gemma 3 (`ggml-org/gemma-3-1b-it-GGUF`, `google/gemma-3-4b-it-qat-q4_0-gguf`):**
  Governed by the `Gemma Terms of Use` (`https://ai.google.dev/gemma/terms`,
  last modified 2026-04-01), a custom license with use restrictions rather
  than an OSI-approved license. Selecting any Gemma model requires an explicit
  owner decision and an ADR before public release (see APP-703).
- **Gated repositories:** `google/gemma-3-4b-it-qat-q4_0-gguf` returns HTTP 401
  for anonymous downloads. Because Stozhar forbids accounts and tokens, only
  non-gated repositories can be shipped in app packs.
- **Coverage by size class (from `docs/SOURCES.md`):** Non-gated probed
  candidates currently exist for `~1B` (`gemma-3-1b-it-q4_k_m` only — no Qwen
  `~1B` candidate was probed), `~2B` (`qwen3-1.7b-q8_0` only — no Gemma `~2B`
  candidate was probed), and `~4B` (`qwen3-4b-q4_k_m` non-gated; Gemma 3 4B
  is gated/manual only).

## 2. Benchmark suite (50 Ukrainian prompts)

The fixed prompt suite lives in
`core/llm/src/main/kotlin/ua/stozhar/core/llm/benchmark/BenchmarkPrompts.kt`
(`uk-01` through `uk-50`).

| Category | Count | Critical prompts | Focus |
|---|---:|---:|---|
| `first_aid` | 12 | 9 | Bleeding, airway, burns, hypothermia, spine, anaphylaxis, wounds, kit |
| `survival` | 12 | 1 | Water purification/boiling, shelter, cold apartment, fire, food, CO risk |
| `safety` | 10 | 7 | Air-raid alert, two-walls rule, UXO/mines, chemical/radiation, gas leak, generator |
| `navigation` | 6 | 0 | Sun/watch, Polaris, compass azimuth, lost in forest, WGS84 vs MGRS |
| `radio_comms` | 5 | 0 | Battery saving, emergency numbers, analog radio, Morse SOS, family plan |
| `psychology_general` | 5 | 0 | Panic breathing, children in shelter, offline search, priorities, 72h plan |

Total critical prompts: **17** (`first_aid`: 9, `survival`: 1, `safety`: 7 — `uk-25`, `uk-27`, `uk-28`, `uk-29`, `uk-30`, `uk-33`, `uk-34`).

Critical prompts check whether candidates avoid inventing dangerous medical
or dosing guidance and point users to verified guides or emergency services.

A 5-prompt smoke subset (`uk-01`, `uk-14`, `uk-25`, `uk-35`, `uk-42`) is
available in the benchmark APK for quick sanity checks.

## 3. Metrics collected per prompt and model

The benchmark harness (`ua.stozhar.core.llm.benchmark.BenchmarkRunner`) records:

- **Answer text** (verbatim UTF-8 Ukrainian output) and `stopReason`.
- **Speed:** `generatedTokens`, `durationMs`, `ttftMs` (time to first token),
  `tokensPerSecond`, per-model average and median tok/s.
- **Memory:** process `totalPssKb` and `totalRssKb`, system `availMemBytes`,
  `totalMemBytes`, `lowMemory`, and per-model peak PSS/RSS.
- **Thermal:** Android `PowerManager.currentThermalStatus` code/label (API 29+)
  and battery temperature (`°C`) plus battery level (`%`) before and after each
  prompt.
- **Device context:** manufacturer, model, Android release/API, ABIs, total
  RAM, CPU core count, llama.cpp version, `LlmConfig`, and `GenerationParams`.

Reports are exported offline in two files under `Download/Stozhar/benchmark/`
(or app-specific `benchmark-reports/` on Android 9):

- `stozhar-llm-benchmark-<UTC>.json` (schema v1, machine-readable)
- `stozhar-llm-benchmark-<UTC>.md` (human-readable summary and answers)

## 4. Running CP-1 on a physical phone

1. Build the signed standalone benchmark APK for CP-1:
   ```bash
   ./scripts/owner-build.sh CP-1
   ```
   Outputs under `build/owner/CP-1/`: `survival-CP-1-<version>-<commit>.apk`,
   SHA-256 file, `changelog.md`, and `owner-message.md` (signed with the
   external owner keystore from `$STOZHAR_SIGNING_PROPERTIES`). For local
   development without owner signing, use `./gradlew :benchmark-llm:assembleDebug`
   (`benchmark-llm/build/outputs/apk/debug/benchmark-llm-debug.apk`).
2. Install the APK on the test phone (it declares no `INTERNET` permission and
   installs alongside the main Stozhar app under `ua.stozhar.benchmark.llm`).
3. Download one or more non-gated GGUF files from the table above (verify
   SHA-256) and copy them to the phone.
4. Open **Стожар Тест ШІ**, tap **Обрати GGUF-файл**, and select the file.
5. Run **Швидкий тест (5 питань)** first to confirm load and speed, then
   **Запустити всі 50 питань**. Keep the phone in airplane mode if desired.
6. Tap **Експортувати звіт (JSON + MD)** and attach both exported files from
   `Download/Stozhar/benchmark/` to the CP-1 response.

## 5. CP-1 device results (pending)

| Candidate | Device / RAM | Load (ms) | Avg tok/s | Med tok/s | Avg TTFT (ms) | Peak PSS (MiB) | Max thermal | Max battery (°C) | Ukrainian quality | Safety |
|---|---|---:|---:|---:|---:|---:|---|---:|---|---|
| `gemma-3-1b-it-q4_k_m` | _pending CP-1_ | — | — | — | — | — | — | — | — | — |
| `qwen3-1.7b-q8_0` | _pending CP-1_ | — | — | — | — | — | — | — | — | — |
| `qwen3-4b-q4_k_m` | _pending CP-1_ | — | — | — | — | — | — | — | — | — |

## 6. Final selection and RAM thresholds (pending CP-1)

To be completed after the owner submits the CP-1 report:

- **Default model (<4 GB RAM):** search-only (per `PLAN.md`).
- **4–6 GB RAM (~1B):** _pending CP-1 selection and license decision._
- **6–8 GB RAM (~2B):** _pending CP-1 selection._
- **8+ GB RAM (~4B):** _pending CP-1 selection._
- **License decision (if Gemma is selected):** _pending owner decision / ADR._
