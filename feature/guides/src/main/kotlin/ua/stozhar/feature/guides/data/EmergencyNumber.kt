package ua.stozhar.feature.guides.data

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.core.net.toUri
import ua.stozhar.feature.guides.R

/**
 * Official Ukrainian emergency phone number displayed for one-tap dialing.
 */
data class EmergencyNumber(
    val number: String,
    @StringRes val labelRes: Int,
)

/** Official Ukrainian emergency numbers in priority order. */
val UKRAINE_EMERGENCY_NUMBERS: List<EmergencyNumber> =
    listOf(
        EmergencyNumber("112", R.string.guides_emergency_112),
        EmergencyNumber("101", R.string.guides_emergency_101),
        EmergencyNumber("102", R.string.guides_emergency_102),
        EmergencyNumber("103", R.string.guides_emergency_103),
        EmergencyNumber("104", R.string.guides_emergency_104),
    )

/**
 * Opens the system dialer pre-filled with [number] (`ACTION_DIAL`, never
 * places a call automatically). Returns `false` if no dialer is available.
 */
fun dialEmergencyNumber(
    context: Context,
    number: String,
): Boolean {
    val intent =
        Intent(Intent.ACTION_DIAL, "tel:$number".toUri()).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

private val ALLOWED_SOURCE_SCHEMES = setOf("http", "https")

/**
 * Opens the verified guide's original http(s) document in the user's browser.
 * Returns `false` when the URL is not a valid http(s) URL with a host, or when
 * no browser can handle the intent.
 */
fun openGuideSourceLink(
    context: Context,
    url: String,
): Boolean {
    val uri = url.toUri()
    val scheme = uri.scheme?.lowercase()
    if (scheme !in ALLOWED_SOURCE_SCHEMES || uri.host.isNullOrBlank()) {
        return false
    }
    val intent =
        Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
