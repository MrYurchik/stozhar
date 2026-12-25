# TopicRouter

> 27 nodes · cohesion 0.11

## Key Concepts

- **TopicRouter** (19 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRouter.kt`
- **.buildDomainScores()** (8 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRouter.kt`
- **TopicRouterTest** (8 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- **.route()** (7 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRouter.kt`
- **.computeSimilarityScores()** (6 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRouter.kt`
- **.chunkWithVector()** (6 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- **.resolveSignalMode()** (4 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRouter.kt`
- **DomainScore** (4 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutingModels.kt`
- **TopicSignalMode** (3 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutingModels.kt`
- **TopicRouterTest.kt** (3 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- **TopicRouter.kt** (2 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRouter.kt`
- **String** (2 connections)
- **Map** (2 connections)
- **Double** (2 connections)
- **.achievesAtLeastNinetyPercentAccuracyOnUkrainianEvalSet()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- **.blankAndVagueQueriesFallBackToAllDomains()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- **.ambiguousCrossDomainQueryFallsBackToAllDomains()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- **.combinesRuleAndEmbeddingSimilarityWhenEmbedderAvailable()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- **.generalDomainEnablesZimSearchFlag()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- **.buildsNormalizedDomainCentroidsFromChunks()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- **Config** (1 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRouter.kt`
- **Boolean** (1 connections)
- **List** (1 connections)
- **EvalSuite** (1 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- **EvalCase** (1 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`
- *... and 2 more nodes in this community*

## Relationships

- [HybridRagRetriever](HybridRagRetriever.md) (5 shared connections)
- [TopicRoutedRetriever](TopicRoutedRetriever.md) (4 shared connections)
- [GuideDomain](GuideDomain.md) (4 shared connections)
- [SafeAiGuardrail](SafeAiGuardrail.md) (2 shared connections)
- [TopicRoutingModels.kt](TopicRoutingModels.kt.md) (2 shared connections)

## Source Files

- `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRouter.kt`
- `core/rag/src/main/kotlin/ua/stozhar/core/rag/TopicRoutingModels.kt`
- `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRouterTest.kt`

## Audit Trail

- EXTRACTED: 75 (79%)
- INFERRED: 20 (21%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*