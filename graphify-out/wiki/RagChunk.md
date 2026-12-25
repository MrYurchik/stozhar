# RagChunk

> 18 nodes · cohesion 0.19

## Key Concepts

- **RagSourceDocument** (7 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/RagModels.kt`
- **RoomRagIndexRepository** (7 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/RoomRagIndexRepository.kt`
- **.searchFts()** (7 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/RoomRagIndexRepository.kt`
- **.syncDocuments()** (6 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/RoomRagIndexRepository.kt`
- **.getEmbeddedChunks()** (6 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/RoomRagIndexRepository.kt`
- **Int** (4 connections)
- **toModel()** (4 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/RoomRagIndexRepository.kt`
- **MarkdownHeadingChunkerTest** (4 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/MarkdownHeadingChunkerTest.kt`
- **RoomRagIndexRepository.kt** (3 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/RoomRagIndexRepository.kt`
- **List** (3 connections)
- **String** (3 connections)
- **.embeddedChunkCount()** (3 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/RoomRagIndexRepository.kt`
- **toEntity()** (3 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/RoomRagIndexRepository.kt`
- **.chunkCount()** (2 connections) — `core/rag/src/main/kotlin/ua/stozhar/core/rag/RoomRagIndexRepository.kt`
- **.splitsByNestedHeadingsAndTracksBreadcrumbPath()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/MarkdownHeadingChunkerTest.kt`
- **.splitsOversizedSectionOnParagraphBoundaries()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/MarkdownHeadingChunkerTest.kt`
- **.preservesVerbatimContentWithoutHeadings()** (2 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/MarkdownHeadingChunkerTest.kt`
- **MarkdownHeadingChunkerTest.kt** (1 connections) — `core/rag/src/test/kotlin/ua/stozhar/core/rag/MarkdownHeadingChunkerTest.kt`

## Relationships

- [GuideDomain](GuideDomain.md) (7 shared connections)
- [.chunk](chunk.md) (1 shared connections)
- [Fixed Decisions and ADR Process](Fixed_Decisions_and_ADR_Process.md) (1 shared connections)
- [GuideEmbeddingsBundle.kt](GuideEmbeddingsBundle.kt.md) (1 shared connections)
- [RagChunkDao](RagChunkDao.md) (1 shared connections)

## Source Files

- `core/rag/src/main/kotlin/ua/stozhar/core/rag/RagModels.kt`
- `core/rag/src/main/kotlin/ua/stozhar/core/rag/RoomRagIndexRepository.kt`
- `core/rag/src/test/kotlin/ua/stozhar/core/rag/MarkdownHeadingChunkerTest.kt`

## Audit Trail

- EXTRACTED: 62 (90%)
- INFERRED: 7 (10%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*