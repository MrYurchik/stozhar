package ua.stozhar.core.sources

import okhttp3.OkHttpClient
import ua.stozhar.core.model.PackVersion

/**
 * Dispatches a version check to the adapter that knows the entry's source type.
 *
 * [create] wires the default adapters around one shared [OkHttpClient]. The
 * `userAgent` must identify the app and its version (for example
 * `Stozhar/0.1.0 (Android)`), as required by the Overpass and Hugging Face
 * usage policies.
 */
class SourceAdapters(
    val httpFile: HttpFileSourceAdapter,
    val kiwixCatalog: KiwixCatalogAdapter,
    val huggingFace: HuggingFaceAdapter,
    val overpass: OverpassAdapter,
    val bundled: BundledSourceAdapter,
) {
    /** Queries the source described by [entry]. */
    suspend fun check(
        entry: SourceEntry,
        installed: PackVersion? = null,
    ): SourceVersion =
        when (entry) {
            is HttpFileEntry -> httpFile.check(entry, installed)
            is KiwixEntry -> kiwixCatalog.check(entry, installed)
            is HuggingFaceEntry -> huggingFace.check(entry, installed)
            is OverpassEntry -> overpass.check(entry, installed)
            is BundledEntry -> bundled.check(entry, installed)
        }

    companion object {
        /** Builds the default adapter set sharing one HTTP client. */
        fun create(
            client: OkHttpClient,
            userAgent: String,
            appVersionProvider: () -> String,
        ): SourceAdapters =
            SourceAdapters(
                httpFile = HttpFileSourceAdapter(client, userAgent),
                kiwixCatalog = KiwixCatalogAdapter(client, userAgent),
                huggingFace = HuggingFaceAdapter(client, userAgent),
                overpass = OverpassAdapter(client, userAgent),
                bundled = BundledSourceAdapter(appVersionProvider),
            )
    }
}
