# SafeAiGuardrail

> 30 nodes · cohesion 0.16

## Key Concepts

- **SafeAiGuardrail** (15 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- **SafeAiResponse** (13 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeResponseModels.kt`
- **SafeResponseModels.kt** (11 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeResponseModels.kt`
- **.respondNonEmpty()** (8 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- **.handleCriticalQuery()** (8 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- **.handleNonCriticalQuery()** (8 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- **SafeCitation** (8 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeResponseModels.kt`
- **String** (7 connections)
- **.verifyGeneratedAnswer()** (7 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- **.buildCitations()** (7 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- **.respond()** (6 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- **.collectCriticalGuideIds()** (6 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- **TopicRouteDecision** (6 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutingModels.kt`
- **RoutedSearchResult** (6 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutingModels.kt`
- **List** (5 connections)
- **.buildGroundedUserPrompt()** (5 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- **SafeResponseKind** (5 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeResponseModels.kt`
- **CriticalTopicAssessment** (4 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/CriticalTopicPolicy.kt`
- **.emptyDecision()** (4 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- **.search()** (4 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutedRetriever.kt`
- **OpenVerifiedGuideCard** (3 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeResponseModels.kt`
- **GroundedAnswer** (3 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeResponseModels.kt`
- **HonestRefusal** (3 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeResponseModels.kt`
- **Int** (2 connections)
- **.blocksOutputWithoutCitationOrWithOutOfRangeCitation()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`
- *... and 5 more nodes in this community*

## Relationships

- [HybridRagRetriever](HybridRagRetriever.md) (8 shared connections)
- [.findVerifiedByIds](findVerifiedByIds.md) (4 shared connections)
- [.hasAnyPhrase](hasAnyPhrase.md) (2 shared connections)
- [TopicRouter](TopicRouter.md) (2 shared connections)
- [.verifyAgainstCitations](verifyAgainstCitations.md) (2 shared connections)
- [TopicRoutingModels.kt](TopicRoutingModels.kt.md) (2 shared connections)
- [GuideDomain](GuideDomain.md) (1 shared connections)

## Source Files

- `core/rag/src/main/kotlin/ua/stozhar/core/rag/CriticalTopicPolicy.kt`
- `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeAiGuardrail.kt`
- `core/rag/src/main/kotlin/ua/stozhar/core/rag/SafeResponseModels.kt`
- `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutedRetriever.kt`
- `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutingModels.kt`
- `core/rag/src/test/kotlin/ua/stozhar/core/rag/SafeAiGuardrailTest.kt`

## Audit Trail

- EXTRACTED: 153 (95%)
- INFERRED: 8 (5%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*