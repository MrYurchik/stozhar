package ua.stozhar.feature.guides.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.stozhar.core.ui.theme.StozharDimens
import ua.stozhar.feature.guides.R
import ua.stozhar.feature.guides.data.EmergencyNumber
import ua.stozhar.feature.guides.data.UKRAINE_EMERGENCY_NUMBERS
import ua.stozhar.feature.guides.data.dialEmergencyNumber

/**
 * High-contrast OLED strip of official Ukrainian emergency phone numbers.
 * Tapping any chip opens the system dialer (`ACTION_DIAL`) without placing a
 * call automatically.
 */
@Composable
fun EmergencyNumbersBar(
    modifier: Modifier = Modifier,
    numbers: List<EmergencyNumber> = UKRAINE_EMERGENCY_NUMBERS,
) {
    val context = LocalContext.current
    var dialFailed by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth().testTag("guides_emergency_bar"),
        shape = RoundedCornerShape(StozharDimens.CardCorner),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.guides_emergency_heading),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                numbers.forEach { entry ->
                    val label = stringResource(entry.labelRes)
                    val dialDescription =
                        stringResource(
                            R.string.guides_emergency_dial_description,
                            entry.number,
                            label,
                        )
                    OutlinedButton(
                        onClick = { dialFailed = !dialEmergencyNumber(context, entry.number) },
                        modifier =
                            Modifier
                                .heightIn(min = StozharDimens.MinTouchTarget)
                                .testTag("emergency_dial_${entry.number}")
                                .semantics { contentDescription = dialDescription },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = entry.number,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            if (dialFailed) {
                Text(
                    text = stringResource(R.string.guides_dial_error),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
