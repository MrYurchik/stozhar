# ControllerHarness

> 23 nodes · cohesion 0.21

## Key Concepts

- **ControllerHarness** (12 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.drainAll()** (12 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **MapEngineControllerTest** (11 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **FakeHandle** (9 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.supersededLoadClosesStaleHandleAndKeepsLatestResult()** (5 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.releaseCancelsPendingLoadAndResetsToIdle()** (5 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.zoomPanThemeAndReleaseBehaveDeterministically()** (5 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **QueueDispatcher** (5 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.drain()** (5 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **MapEngineControllerTest.kt** (4 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.loadMapWithAttachedViewEmitsReadyOnlyAfterAttachSucceeds()** (4 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.loadMapAttachFailureNeverEmitsReady()** (4 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.attachActiveMapIfPresentAttachesRetainedHandleWithoutLoadingOrReopening()** (4 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.attachActiveMapIfPresentSetsErrorAndCleansUpOnFailure()** (4 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.releaseAndSupersededLoadCloseRetainedUnattachedHandle()** (4 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.loadMapTransitionsIdleToLoadingToMissing()** (3 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.loadMapTransitionsToErrorOnCorruptHeader()** (3 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.dispatch()** (3 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **.hasPending()** (3 connections) — `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`
- **CoroutineDispatcher** (2 connections)
- **CoroutineContext** (1 connections)
- **Runnable** (1 connections)
- **Boolean** (1 connections)

## Relationships

- [.cancelBeforeNativeGenerateStartsIsNotLost](cancelBeforeNativeGenerateStartsIsNotLost.md) (1 shared connections)
- [GeoPoint](GeoPoint.md) (1 shared connections)

## Source Files

- `feature/map/src/test/kotlin/ua/stozhar/feature/map/MapEngineControllerTest.kt`

## Audit Trail

- EXTRACTED: 109 (99%)
- INFERRED: 1 (1%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*