# .cancelBeforeNativeGenerateStartsIsNotLost

> 6 nodes · cohesion 0.33

## Key Concepts

- **QueueDispatcher** (5 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **LlmEngineTest.kt** (3 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.dispatch()** (3 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **.runAll()** (2 connections) — `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`
- **CoroutineContext** (1 connections)
- **Runnable** (1 connections)

## Relationships

- [LlmEngineTest](LlmEngineTest.md) (4 shared connections)
- [ControllerHarness](ControllerHarness.md) (1 shared connections)

## Source Files

- `core/llm/src/test/kotlin/ua/stozhar/core/llm/LlmEngineTest.kt`

## Audit Trail

- EXTRACTED: 15 (100%)
- INFERRED: 0 (0%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*