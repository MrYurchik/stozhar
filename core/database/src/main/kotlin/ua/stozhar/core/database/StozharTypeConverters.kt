package ua.stozhar.core.database

import androidx.room.TypeConverter
import ua.stozhar.core.model.PoiCategory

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
}
