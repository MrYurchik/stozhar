package ua.stozhar.feature.map

import android.content.Context
import org.mapsforge.map.rendertheme.XmlRenderTheme
import org.mapsforge.map.rendertheme.XmlRenderThemeMenuCallback
import org.mapsforge.map.rendertheme.XmlThemeResourceProvider
import java.io.InputStream

/**
 * Bundled OLED-friendly dark render theme for Mapsforge.
 *
 * Uses pure black backgrounds (`#000000`), muted surfaces, high-contrast amber
 * primary roads and teal national borders to match the Stozhar dark UI palette
 * with zero external asset or network dependencies.
 */
internal class StozharDarkRenderTheme(
    context: Context,
) : XmlRenderTheme {
    private val assets = context.applicationContext.assets
    private var menuCallback: XmlRenderThemeMenuCallback? = null
    private var resourceProvider: XmlThemeResourceProvider? = null

    override fun getMenuCallback(): XmlRenderThemeMenuCallback? = menuCallback

    override fun getRelativePathPrefix(): String = ASSET_DIR

    override fun getRenderThemeAsStream(): InputStream = assets.open(ASSET_PATH)

    override fun getResourceProvider(): XmlThemeResourceProvider? = resourceProvider

    override fun setMenuCallback(menuCallback: XmlRenderThemeMenuCallback?) {
        this.menuCallback = menuCallback
    }

    override fun setResourceProvider(resourceProvider: XmlThemeResourceProvider?) {
        this.resourceProvider = resourceProvider
    }

    companion object {
        const val ASSET_DIR = "mapsforge/"
        const val ASSET_PATH = "mapsforge/stozhar-dark.xml"
    }
}
