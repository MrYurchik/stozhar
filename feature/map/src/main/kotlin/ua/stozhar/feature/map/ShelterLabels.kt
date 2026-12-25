package ua.stozhar.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind

/** Localized Ukrainian label for a shelter kind. */
@Composable
internal fun shelterKindLabel(kind: ShelterKind): String =
    stringResource(
        when (kind) {
            ShelterKind.PROTECTIVE_STRUCTURE -> R.string.map_shelter_kind_protective
            ShelterKind.SIMPLE_SHELTER -> R.string.map_shelter_kind_simple
            ShelterKind.DUAL_USE -> R.string.map_shelter_kind_dual_use
            ShelterKind.INVINCIBILITY_POINT -> R.string.map_shelter_kind_invincibility
            ShelterKind.MONITORING_SHELTER -> R.string.map_shelter_kind_monitoring
            ShelterKind.UNKNOWN -> R.string.map_shelter_kind_unknown
        },
    )

/** Title for a shelter: its name or the localized kind label when unnamed. */
@Composable
internal fun shelterTitle(shelter: Shelter): String = shelter.name.ifBlank { shelterKindLabel(shelter.kind) }
