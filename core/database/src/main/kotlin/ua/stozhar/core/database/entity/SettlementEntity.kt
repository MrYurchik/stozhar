package ua.stozhar.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room representation of a populated place (settlement) imported from the
 * offline GeoNames `UA.zip` dump (`feature_class = 'P'`).
 *
 * [id] is the GeoNames `geonameid`, keeping SQLite's implicit `rowid` as the
 * join key of the external content FTS5 table `settlements_fts`.
 */
@Entity(tableName = "settlements")
data class SettlementEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val asciiName: String,
    val searchText: String,
    val latitude: Double,
    val longitude: Double,
    val featureCode: String,
    val admin1Code: String,
    val population: Long,
    val sourceId: String,
)
