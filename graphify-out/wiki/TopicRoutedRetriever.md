# TopicRoutedRetriever

> 22 nodes · cohesion 0.19

## Key Concepts

- **HybridRagRetriever** (17 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/HybridRagRetriever.kt`
- **RecordingRagDataSource** (9 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **FakeZimSearchSource** (9 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **.search()** (9 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **.generalQueryUsesZimSearchWhenWikipediaInstalled()** (7 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **.generalQuerySkipsZimWhenWikipediaNotInstalled()** (7 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **.medicineQueryScopesRagAndSkipsZim()** (7 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **.lowConfidenceQuerySearchesAllDomainsWithoutFiltering()** (7 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **HybridRagRetrieverTest** (6 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/HybridRagRetrieverTest.kt`
- **.searchFts()** (6 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **TopicRoutedRetrieverTest** (5 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **.getEmbeddedChunks()** (5 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **String** (4 connections)
- **TopicRoutedRetrieverTest.kt** (3 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`
- **Int** (3 connections)
- **List** (3 connections)
- **HybridRagRetriever.kt** (2 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/HybridRagRetriever.kt`
- **.fallsBackToFts5WhenEmbeddingsPackIsAbsent()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/HybridRagRetrieverTest.kt`
- **.hybridFusionCombinesFts5AndVectorRankings()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/HybridRagRetrieverTest.kt`
- **.respectsDomainFilterInBothModes()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/HybridRagRetrieverTest.kt`
- **HybridRagRetrieverTest.kt** (1 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/HybridRagRetrieverTest.kt`
- **.embeddingsPackLocatorRequiresNonEmptyModelAndTokenizer()** (1 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/HybridRagRetrieverTest.kt`

## Relationships

- [GuideDomain](GuideDomain.md) (12 shared connections)
- [HybridRagRetriever](HybridRagRetriever.md) (9 shared connections)
- [TopicRouter](TopicRouter.md) (4 shared connections)
- [TopicRoutingModels.kt](TopicRoutingModels.kt.md) (2 shared connections)

## Source Files

- `core/rag/src/main/kotlin/ua/stozhar/core/rag/HybridRagRetriever.kt`
- `core/rag/src/test/kotlin/ua/stozhar/core/rag/HybridRagRetrieverTest.kt`
- `core/rag/src/test/kotlin/ua/stozhar/core/rag/TopicRoutedRetrieverTest.kt`

## Audit Trail

- EXTRACTED: 90 (77%)
- INFERRED: 27 (23%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*