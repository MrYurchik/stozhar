# MapScreenContent

> 35 nodes · cohesion 0.21

## Key Concepts

- **MapScreenContent()** (30 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/MapScreen.kt`
- **MapScreenActions** (25 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/MapScreenActions.kt`
- **PoiLayerState** (25 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiModels.kt`
- **StozharTheme()** (21 connections) — `core/ui/src/main/kotlin/ua/stozhar/core/ui/theme/StozharTheme.kt`
- **MapScreenTest** (21 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.readyState()** (15 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **PoiCluster** (14 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiModels.kt`
- **.poi()** (12 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.poiDetailCardShowsFieldsDistanceSourceAndActions()** (10 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.poiPanelExpandedHidesMapControlsAndNearestRowsAreFullyTappable()** (10 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **MapCameraPosition** (10 connections) — `feature/map/src/main/kotlin/ua/stozhar/feature/map/MapEngine.kt`
- **PoiDistance** (9 connections) — `core/database/src/main/kotlin/ua/stozhar/core/database/search/NearestPoiSearch.kt`
- **.poiFilterPanelShowsAllCategoriesAndInvokesCallbacks()** (8 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.poiNearestListShowsDistancesAndSelectsPoi()** (8 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.poiNearestRowRetapOfSelectedPoiCollapsesPanelAndShowsDetailCard()** (8 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.poiPanelExpandedHidesDetailCardUntilCategoryIsToggledOff()** (8 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.poiPillAndStatusUseCappedCountWhenViewportQueryWasTruncated()** (8 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.trackingStateShowsAccuracyIndicator()** (7 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.permissionDeniedStateRendersCleanlyAndAllowsManualPin()** (6 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.manualPinModeAndClearActionsInvokeCallbacks()** (6 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.poiPanelShowsPackMissingState()** (6 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.poiPanelShowsErrorTextAndRetryInvokesCallback()** (6 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.poiPanelShowsEmptyStateWhenNoVisiblePois()** (6 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.poiPanelHidesFiltersWhenLayerDisabled()** (6 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- **.readyStateShowsOverlayControlsAndAttribution()** (5 connections) — `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- *... and 10 more nodes in this community*

## Relationships

- [PositionState](PositionState.md) (14 shared connections)
- [Poi](Poi.md) (6 shared connections)
- [PoiControls.kt](PoiControls.kt.md) (6 shared connections)
- [AndroidGpsLocationSource](AndroidGpsLocationSource.md) (5 shared connections)
- [PoiOverlayLayer](PoiOverlayLayer.md) (5 shared connections)
- [PoiModels.kt](PoiModels.kt.md) (4 shared connections)
- [PoiCategory](PoiCategory.md) (3 shared connections)
- [PoiLayerController](PoiLayerController.md) (3 shared connections)
- [MapEngineState](MapEngineState.md) (3 shared connections)
- [MapEngineStateController](MapEngineStateController.md) (3 shared connections)
- [Emergency Guides Content](Emergency_Guides_Content.md) (3 shared connections)
- [LocationModels.kt](LocationModels.kt.md) (2 shared connections)

## Source Files

- `core/database/src/main/kotlin/ua/stozhar/core/database/search/NearestPoiSearch.kt`
- `core/ui/src/main/kotlin/ua/stozhar/core/ui/theme/StozharTheme.kt`
- `feature/map/src/androidTest/kotlin/ua/stozhar/feature/map/MapScreenTest.kt`
- `feature/map/src/main/kotlin/ua/stozhar/feature/map/MapEngine.kt`
- `feature/map/src/main/kotlin/ua/stozhar/feature/map/MapScreen.kt`
- `feature/map/src/main/kotlin/ua/stozhar/feature/map/MapScreenActions.kt`
- `feature/map/src/main/kotlin/ua/stozhar/feature/map/PoiModels.kt`

## Audit Trail

- EXTRACTED: 145 (47%)
- INFERRED: 166 (53%)
- AMBIGUOUS: 0 (0%)

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*