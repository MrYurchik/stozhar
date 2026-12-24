package ua.stozhar.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory
import java.util.Locale
import kotlin.math.roundToInt

internal const val METERS_PER_KILOMETER = 1_000.0
private const val UKRAINIAN_LOCALE = "uk-UA"

/** Localized label for a POI category, shared by filters, nearest list and detail card. */
@Composable
internal fun poiCategoryLabel(category: PoiCategory): String =
    stringResource(
        when (category) {
            PoiCategory.HOSPITAL -> R.string.map_poi_category_hospital
            PoiCategory.PHARMACY -> R.string.map_poi_category_pharmacy
            PoiCategory.DRINKING_WATER -> R.string.map_poi_category_water
            PoiCategory.FUEL -> R.string.map_poi_category_fuel
            PoiCategory.POLICE -> R.string.map_poi_category_police
            PoiCategory.DSNS -> R.string.map_poi_category_dsns
            PoiCategory.SHELTER -> R.string.map_poi_category_shelter
            PoiCategory.OTHER -> R.string.map_poi_category_other
        },
    )

/** Formats a distance in meters or kilometers using the Ukrainian locale. */
@Composable
internal fun formatPoiDistance(meters: Double): String =
    if (meters < METERS_PER_KILOMETER) {
        stringResource(R.string.map_poi_distance_meters, meters.roundToInt())
    } else {
        stringResource(R.string.map_poi_distance_kilometers, formatDistanceKilometers(meters))
    }

/** Formats kilometers with one decimal and a comma separator, e.g. `2,4`. */
internal fun formatDistanceKilometers(meters: Double): String =
    String.format(Locale.forLanguageTag(UKRAINIAN_LOCALE), "%.1f", meters / METERS_PER_KILOMETER)

/** Title for a POI: its name or the localized category label when unnamed. */
@Composable
internal fun poiTitle(poi: Poi): String = poi.name.ifBlank { poiCategoryLabel(poi.category) }
