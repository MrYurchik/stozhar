package ua.stozhar.app.links

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Opens an external http(s) link in the user's browser.
 *
 * Returns false when the device has no browser able to handle the intent so the
 * About screen can explain the problem instead of crashing. Offline devices
 * with a browser installed still open the link (the browser shows its own
 * offline state).
 */
fun openExternalLink(
    context: Context,
    url: String,
): Boolean {
    val intent =
        Intent(Intent.ACTION_VIEW, url.toUri()).apply {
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
