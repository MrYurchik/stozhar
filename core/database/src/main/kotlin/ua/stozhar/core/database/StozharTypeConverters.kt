package ua.stozhar.core.database

import androidx.room.TypeConverter
import ua.stozhar.core.model.GuideDomain
import ua.stozhar.core.model.PackState
import ua.stozhar.core.model.PoiCategory
import ua.stozhar.core.model.ShelterKind

/**
 * Room type converters for domain enums.
 *
 * Enum constants are stored by name so the database stays readable and stable
 * when the declaration order of an enum changes. Unknown values read from
 * newer data map to the safe fallback instead of crashing the app.
 */
internal class StozharTypeConverters {
    @TypeConverter
    fun fromPoiCategory(category: PoiCategory): String = category.name

    @TypeConverter
    fun toPoiCategory(value: String): PoiCategory =
        PoiCategory.entries.firstOrNull { it.name == value } ?: PoiCategory.OTHER

    @TypeConverter
    fun fromPackState(state: PackState): String = state.name

    @TypeConverter
    fun toPackState(value: String): PackState = PackState.entries.firstOrNull { it.name == value } ?: PackState.FAILED

    @TypeConverter
    fun fromGuideDomain(domain: GuideDomain): String = domain.key

    @TypeConverter
    fun toGuideDomain(value: String): GuideDomain = GuideDomain.fromKey(value) ?: GuideDomain.GENERAL

    @TypeConverter
    fun fromShelterKind(kind: ShelterKind): String = kind.name

    @TypeConverter
    fun toShelterKind(value: String): ShelterKind =
        ShelterKind.entries.firstOrNull { it.name == value } ?: ShelterKind.UNKNOWN
}
