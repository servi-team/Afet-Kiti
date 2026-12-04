package com.kylecorry.trail_sense.shared.maplibre

import android.content.Context
import android.content.res.Configuration
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.SymbolLayer
import java.util.Locale

/**
 * Shared setup for MapLibre maps with OpenFreeMap tiles (free, no account or API key).
 * Attribution is added by MapLibre from the style.
 */
object OpenFreeMap {

    private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
    private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"

    const val FONT_BOLD = "Noto Sans Bold"

    // Türkiye with a small margin, so the Aegean and the eastern border are visible
    val TURKEY_BOUNDS: LatLngBounds = LatLngBounds.Builder()
        .include(LatLng(35.6, 25.5))
        .include(LatLng(42.3, 44.9))
        .build()
    val TURKEY_CENTER = LatLng(39.0, 35.0)
    const val TURKEY_ZOOM = 4.5

    /**
     * Call before creating a map view.
     */
    fun initialize(context: Context) {
        MapLibre.getInstance(context.applicationContext)
        // The app does not have the network state permission, so MapLibre must not check it.
        // Tiles that can't be downloaded are simply not drawn.
        MapLibre.setConnected(true)
    }

    fun isNightMode(context: Context): Boolean {
        return (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
    }

    fun getStyleUrl(isNightMode: Boolean): String {
        return if (isNightMode) STYLE_DARK else STYLE_LIGHT
    }

    /**
     * OpenFreeMap labels places in Latin script (e.g. "TURKEY"). Prefer the name in the
     * device language when the map data has one (e.g. "TÜRKİYE"), otherwise keep the Latin name.
     */
    fun localizeLabels(style: Style) {
        val language = Locale.getDefault().language
        val localizedName = Expression.coalesce(
            get("name:$language"),
            get("name:latin"),
            get("name")
        )
        style.layers.filterIsInstance<SymbolLayer>().forEach { layer ->
            val textField = layer.textField
            if (textField.isExpression && textField.expression.toString().contains("name:latin")) {
                layer.setProperties(textField(localizedName))
            }
        }
    }
}
