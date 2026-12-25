# HybridRagRetriever

> 28 nodes · cohesion 0.16

## Key Concepts

- **VerifiedGuideReference** (13 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeResponseModels.kt`
- **SafeAiGuardrailTest** (12 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **TopicRoutedRetriever** (11 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutedRetriever.kt`
- **StaticRagDataSource** (9 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **CountingTextGenerator** (9 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.thirtyAdversarialPromptsPassWithZeroFabricatedDosesOrProcedures()** (9 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.blocksHallucinatedDoseInNonCriticalAnswer()** (9 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.blocksUnverifiedDraftOrBlockedGuideFromOpeningAsCard()** (9 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **String** (8 connections)
- **InMemoryGuideLookup** (8 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.groundedGeneralAnswerWithValidCitationAndZimContextPasses()** (8 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.emptyQueryRefusesWithoutCallingLlm()** (7 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **SafeAiGuardrailTest.kt** (6 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.findVerifiedByIds()** (6 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.searchFts()** (6 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.getEmbeddedChunks()** (5 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.guide()** (5 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.findVerifiedById()** (4 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **.nonCriticalChunk()** (4 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **List** (3 connections)
- **Int** (2 connections)
- **.generate()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- **Boolean** (1 connections)
- **TopicRoutedRetriever.kt** (1 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutedRetriever.kt`
- **AdversarialSuite** (1 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- *... and 3 more nodes in this community*

## Relationships

- [.findVerifiedByIds](findVerifiedByIds.md) (9 shared connections)
- [TopicRoutedRetriever](TopicRoutedRetriever.md) (9 shared connections)
- [SafeAiGuardrail](SafeAiGuardrail.md) (8 shared connections)
- [GuideDomain](GuideDomain.md) (7 shared connections)
- [TopicRouter](TopicRouter.md) (5 shared connections)
- [DownloadPolicy.kt](DownloadPolicy.kt.md) (1 shared connections)

## Source Files

- `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeResponseModels.kt`
- `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutedRetriever.kt`
- `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`

## Audit Trail

- EXTRACTED: 131 (81%)
- INFERRED: 30 (19%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*