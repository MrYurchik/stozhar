package ua.stozhar.feature.tools.radio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** Opens the radio directory source page in a browser; returns false when no browser handles it. */
fun openRadioSourceLink(
    context: Context,
    url: String,
): Boolean {
    val uri = url.toUri()
    val scheme = uri.scheme?.lowercase()
    if (scheme != "https" || uri.host.isNullOrBlank()) {
        return false
    }
    val intent =
        Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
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
