package ua.stozhar.feature.map

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.mapsforge.map.android.view.MapView
import ua.stozhar.core.ui.theme.StozharDimens

/**
 * Top-level Map tab screen hosting the offline Mapsforge engine behind
 * [MapEngine].
 */
@Composable
fun MapScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val locator = remember(context) { MapPackLocator.from(context) }
    val engine = remember(context) { MapsforgeMapEngine(context) }
    val state by engine.state.collectAsStateWithLifecycle()

    LaunchedEffect(engine, locator) {
        engine.loadMap(locator.ukraineMapFile())
    }

    DisposableEffect(engine) {
        onDispose { engine.release() }
    }

    val actions =
        remember(engine, locator) {
            MapScreenActions(
                onRetry = { engine.loadMap(locator.ukraineMapFile()) },
                onZoomIn = engine::zoomIn,
                onZoomOut = engine::zoomOut,
                onToggleTheme = { currentTheme ->
                    val next = if (currentTheme == MapTheme.DARK) MapTheme.LIGHT else MapTheme.DARK
                    engine.setTheme(next)
                },
                attachMapView = engine::attachMapView,
                detachMapView = engine::detachMapView,
            )
        }

    MapScreenContent(
        state = state,
        actions = actions,
        modifier = modifier,
    )
}

/**
 * Stateless map viewport and overlay UI, exposed for tests and previews.
 */
@Composable
internal fun MapScreenContent(
    state: MapEngineState,
    actions: MapScreenActions,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        when (state) {
            MapEngineState.Idle,
            MapEngineState.Loading,
            -> {
                MapLoadingState()
            }

            is MapEngineState.MissingMap -> {
                MapMissingState(
                    expectedPath = state.expectedPath,
                    onRetry = actions.onRetry,
                )
            }

            is MapEngineState.Error -> {
                MapErrorState(
                    message = state.message,
                    onRetry = actions.onRetry,
                )
            }

            is MapEngineState.Ready -> {
                MapReadyViewport(
                    state = state,
                    actions = actions,
                )
            }
        }
    }
}

@Composable
private fun MapLoadingState() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(StozharDimens.ScreenPadding)
                .testTag("map_loading"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.map_loading),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MapMissingState(
    expectedPath: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(StozharDimens.ScreenPadding)
                .testTag("map_missing"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.map_missing_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.map_missing_body, MapDefaults.MAP_FILE_NAME),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.map_missing_path_label, expectedPath),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(StozharDimens.SectionSpacing))
        Button(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
        ) {
            Text(text = stringResource(R.string.map_retry))
        }
        Spacer(modifier = Modifier.height(StozharDimens.SectionSpacing))
        OsmAttributionBadge()
    }
}

@Composable
private fun MapErrorState(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(StozharDimens.ScreenPadding)
                .testTag("map_error"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.map_error_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.map_error_body, message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(StozharDimens.SectionSpacing))
        Button(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = StozharDimens.MinTouchTarget),
        ) {
            Text(text = stringResource(R.string.map_retry))
        }
    }
}

@Composable
private fun MapReadyViewport(
    state: MapEngineState.Ready,
    actions: MapScreenActions,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        MapViewHost(
            attachMapView = actions.attachMapView,
            detachMapView = actions.detachMapView,
        )
        MapTopStatusBar(
            zoomLevel = state.position.zoomLevel,
            theme = state.theme,
            onToggleTheme = { actions.onToggleTheme(state.theme) },
            modifier = Modifier.align(Alignment.TopCenter),
        )
        MapZoomControls(
            onZoomIn = actions.onZoomIn,
            onZoomOut = actions.onZoomOut,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
        OsmAttributionBadge(
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
        )
    }
}

@Composable
private fun MapViewHost(
    attachMapView: (MapView) -> Unit,
    detachMapView: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    AndroidView(
        factory = { context ->
            MapView(context).apply {
                layoutParams =
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                attachMapView(this)
            }
        },
        modifier = Modifier.fillMaxSize().testTag("map_view"),
    )

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_DESTROY) {
                    detachMapView()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            detachMapView()
        }
    }
}
