# BenchmarkReportFormatter

> 36 nodes · cohesion 0.11

## Key Concepts

- **JniLlmBridge** (16 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **Long** (15 connections)
- **LlmConfig** (12 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- **LlmNativeBridge** (11 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **String** (9 connections)
- **LlmTokenSink** (9 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.generate()** (7 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.nativeGenerate()** (7 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.generate()** (6 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.load()** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.nativeLoad()** (5 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **LlmNativeBridge.kt** (4 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.load()** (4 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **sha256()** (3 connections) — `core/llm/build.gradle.kts`
- **.cancel()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.nativeCancel()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.nativeResetCancel()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.nativeUnload()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.nativeVersion()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.resetCancel()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.unload()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.version()** (3 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **ByteArray** (2 connections)
- **.nativeTrimHeap()** (2 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- **.trimHeap()** (2 connections) — `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- *... and 11 more nodes in this community*

## Relationships

- [LlmEngineTest](LlmEngineTest.md) (9 shared connections)
- [LlmEngine](LlmEngine.md) (6 shared connections)

## Source Files

- `core/llm/build.gradle.kts`
- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmModels.kt`
- `core/llm/src/main/kotlin/ua/stozhar/core/llm/LlmNativeBridge.kt`
- `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`

## Audit Trail

- EXTRACTED: 156 (97%)
- INFERRED: 5 (3%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*