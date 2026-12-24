package ua.stozhar.feature.packs

import android.content.Context
import androidx.annotation.StringRes
import ua.stozhar.core.download.DownloadFailure
import ua.stozhar.core.download.NetworkBlockReason
import ua.stozhar.core.download.PackUpdateChecker
import ua.stozhar.core.model.PackType

/**
 * Maps pack identifiers, categories and failure codes to Ukrainian string
 * resource identifiers.
 */
object PackLabels {
    private const val ROUTES_PREFIX = "routes-"
    private const val HTTP_CODE_PREFIX = "http_"

    /** Returns the Ukrainian category label resource for [type]. */
    @StringRes
    fun typeLabelRes(type: PackType): Int =
        when (type) {
            PackType.MAP -> R.string.packs_type_map
            PackType.POI -> R.string.packs_type_poi
            PackType.SETTLEMENTS -> R.string.packs_type_settlements
            PackType.ROUTES -> R.string.packs_type_routes
            PackType.WIKIPEDIA -> R.string.packs_type_wikipedia
            PackType.AI_MODEL -> R.string.packs_type_ai_model
            PackType.GUIDES -> R.string.packs_type_guides
            PackType.OTHER -> R.string.packs_type_other
        }

    /** Returns the localized display name for [packId], falling back to [fileName] or [packId]. */
    fun displayName(
        context: Context,
        packId: String,
        fileName: String?,
    ): String {
        val resId = knownNameRes(packId)
        return when {
            resId != null -> {
                context.getString(resId)
            }

            packId.startsWith(ROUTES_PREFIX) -> {
                val tile = packId.removePrefix(ROUTES_PREFIX).uppercase()
                context.getString(R.string.packs_name_routes_tile, tile)
            }

            else -> {
                fileName ?: packId
            }
        }
    }

    /** Returns the string resource for a known [packId], or `null` for dynamic/tile names. */
    @StringRes
    fun knownNameRes(packId: String): Int? = KNOWN_NAMES[packId]

    /** Maps a machine-readable failure code to a localized message description. */
    fun errorMessage(
        context: Context,
        errorCode: String?,
    ): String =
        when (val mapped = mapErrorCode(errorCode)) {
            is PackErrorText.Resource -> context.getString(mapped.resId)
            is PackErrorText.Http -> context.getString(R.string.packs_error_http, mapped.statusCode)
        }

    /** Pure-JVM mapping of a failure code to a resource id or HTTP status code. */
    fun mapErrorCode(errorCode: String?): PackErrorText =
        when {
            errorCode == NetworkBlockReason.WIFI_REQUIRED.code -> {
                PackErrorText.Resource(R.string.packs_error_wifi_required)
            }

            errorCode == NetworkBlockReason.NO_NETWORK.code -> {
                PackErrorText.Resource(R.string.packs_error_no_network)
            }

            errorCode == DownloadFailure.CODE_INSUFFICIENT_SPACE -> {
                PackErrorText.Resource(R.string.packs_error_insufficient_space)
            }

            errorCode == DownloadFailure.CODE_INTEGRITY -> {
                PackErrorText.Resource(R.string.packs_error_integrity)
            }

            errorCode == DownloadFailure.CODE_IO -> {
                PackErrorText.Resource(R.string.packs_error_io)
            }

            errorCode == DownloadFailure.CODE_STORAGE -> {
                PackErrorText.Resource(R.string.packs_error_storage)
            }

            errorCode == PackUpdateChecker.CODE_SOURCE_CHECK_FAILED -> {
                PackErrorText.Resource(R.string.packs_error_source_check)
            }

            errorCode != null && errorCode.startsWith(HTTP_CODE_PREFIX) -> {
                val status = errorCode.removePrefix(HTTP_CODE_PREFIX).toIntOrNull()
                if (status != null) {
                    PackErrorText.Http(status)
                } else {
                    PackErrorText.Resource(R.string.packs_error_unknown)
                }
            }

            else -> {
                PackErrorText.Resource(R.string.packs_error_unknown)
            }
        }

    private val KNOWN_NAMES: Map<String, Int> =
        mapOf(
            "map-ukraine" to R.string.packs_name_map_ukraine,
            "poi-ukraine" to R.string.packs_name_poi_ukraine,
            "poi-overpass" to R.string.packs_name_poi_overpass,
            "settlements-ukraine" to R.string.packs_name_settlements_ukraine,
            "wikipedia-uk-medicine-mini" to R.string.packs_name_wiki_med_mini,
            "wikipedia-uk-medicine-nopic" to R.string.packs_name_wiki_med_nopic,
            "wikipedia-uk-top-mini" to R.string.packs_name_wiki_top_mini,
            "wikipedia-uk-top-nopic" to R.string.packs_name_wiki_top_nopic,
            "wikipedia-uk-all-mini" to R.string.packs_name_wiki_all_mini,
            "ai-model-qwen3-1-7b-q8" to R.string.packs_name_model_qwen3_1_7b_q8,
            "ai-model-qwen3-4b-q4-k-m" to R.string.packs_name_model_qwen3_4b_q4_k_m,
            "ai-model-gemma3-1b-q4-k-m" to R.string.packs_name_model_gemma3_1b_q4_k_m,
            "guides" to R.string.packs_name_guides,
        )
}

/** Structured error text descriptor mapped from machine-readable download codes. */
sealed interface PackErrorText {
    /** Direct string resource reference. */
    data class Resource(
        @param:StringRes val resId: Int,
    ) : PackErrorText

    /** HTTP status error formatted with the numeric code. */
    data class Http(
        val statusCode: Int,
    ) : PackErrorText
}
