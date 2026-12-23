package ua.stozhar.app.version

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat

/** Installed application version as shown on the About screen. */
data class AppVersion(
    val name: String,
    val code: Long,
)

/** Formats a version as `name (code)`, e.g. `0.1.0 (1)`. */
fun formatAppVersion(version: AppVersion): String = "${version.name} (${version.code})"

/**
 * Reads the installed version from the package manager so the About screen
 * matches the actual APK (including the `.dev` / `.alpha` application ids).
 */
fun readAppVersion(context: Context): AppVersion? =
    runCatching {
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        val name = packageInfo.versionName?.takeIf { it.isNotBlank() } ?: ""
        AppVersion(
            name = name,
            code = PackageInfoCompat.getLongVersionCode(packageInfo),
        )
    }.getOrNull()?.takeIf { it.name.isNotEmpty() }
