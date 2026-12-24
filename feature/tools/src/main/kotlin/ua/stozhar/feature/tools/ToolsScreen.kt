package ua.stozhar.feature.tools

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.tools.battery.BatterySaverScreen
import ua.stozhar.feature.tools.compass.CompassScreen
import ua.stozhar.feature.tools.coordinates.CoordinatesScreen
import ua.stozhar.feature.tools.flashlight.FlashlightScreen

/**
 * Available tools shown inside the Tools bottom-navigation tab.
 */
private enum class ToolsTab(
    @param:StringRes val labelRes: Int,
    val testTag: String,
) {
    COMPASS(R.string.tools_tab_compass, "tools_tab_compass"),
    FLASHLIGHT(R.string.tools_tab_flashlight, "tools_tab_flashlight"),
    COORDINATES(R.string.tools_tab_coordinates, "tools_tab_coordinates"),
    BATTERY(R.string.tools_tab_battery, "tools_tab_battery"),
}

/**
 * Host screen for the Tools tab, switching between Compass, Flashlight & SOS,
 * the Coordinates converter and battery saver mode.
 *
 * Switching away from the Flashlight tab removes [FlashlightScreen] from the
 * composition, which disposes its lifecycle observer and turns the torch off.
 */
@Composable
fun ToolsScreen(modifier: Modifier = Modifier) {
    var selectedTab by rememberSaveable { mutableStateOf(ToolsTab.COMPASS) }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        ToolsTabBar(
            selectedTab = selectedTab,
            onSelect = { selectedTab = it },
        )
        when (selectedTab) {
            ToolsTab.COMPASS -> CompassScreen()
            ToolsTab.FLASHLIGHT -> FlashlightScreen()
            ToolsTab.COORDINATES -> CoordinatesScreen()
            ToolsTab.BATTERY -> BatterySaverScreen()
        }
    }
}

@Composable
private fun ToolsTabBar(
    selectedTab: ToolsTab,
    onSelect: (ToolsTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = StozharDimens.ScreenPadding, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ToolsTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            Surface(
                onClick = { onSelect(tab) },
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = StozharDimens.MinTouchTarget)
                        .testTag(tab.testTag),
                shape = RoundedCornerShape(StozharDimens.CardCorner),
                color =
                    if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                contentColor =
                    if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                border =
                    BorderStroke(
                        width = 1.dp,
                        color =
                            if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                    ),
            ) {
                BoxContent(
                    text = stringResource(tab.labelRes),
                    isSelected = isSelected,
                )
            }
        }
    }
}

@Composable
private fun BoxContent(
    text: String,
    isSelected: Boolean,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp)
                .semantics { selected = isSelected },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            // Four tool tabs share the row; labelMedium keeps every Ukrainian
            // label (including «Координати») readable without an ellipsis.
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
