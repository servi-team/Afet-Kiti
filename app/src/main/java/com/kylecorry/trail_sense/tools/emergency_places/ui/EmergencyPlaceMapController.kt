package com.kylecorry.trail_sense.tools.emergency_places.ui

import android.content.Context
import android.graphics.Color
import android.graphics.PointF
import android.graphics.RectF
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.shared.maplibre.OpenFreeMap
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlace
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceCategory
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.has
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.not
import org.maplibre.android.style.expressions.Expression.step
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconSize
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point

/**
 * Shows emergency places on a MapLibre map with OpenFreeMap tiles. Each category has its own
 * color and icon (the same as the list), nearby places are clustered, and the user's location
 * is shown as a blue dot. The base map needs the internet; the places are stored in the app.
 *
 * Add it to the view lifecycle with `lifecycle.addObserver(controller)` so the map is started,
 * paused and destroyed with the fragment's view.
 */
class EmergencyPlaceMapController(
    context: Context,
    private val onPlaceSelected: (EmergencyPlace?) -> Unit
) : DefaultLifecycleObserver {

    val view: MapView

    private val appContext = context.applicationContext
    private val isNightMode = OpenFreeMap.isNightMode(context)
    private val touchTolerance = TOUCH_TOLERANCE_DP * context.resources.displayMetrics.density
    private val boundsPadding =
        (BOUNDS_PADDING_DP * context.resources.displayMetrics.density).toInt()

    private var map: MapLibreMap? = null
    private var placeSource: GeoJsonSource? = null
    private var locationSource: GeoJsonSource? = null
    private var places = emptyList<EmergencyPlace>()
    private var placesById = emptyMap<String, EmergencyPlace>()
    private var location: Coordinate? = null
    private var hasCenteredOnLocation = false

    init {
        OpenFreeMap.initialize(appContext)
        val options = MapLibreMapOptions.createFromAttributes(context)
            .camera(
                CameraPosition.Builder()
                    .target(OpenFreeMap.TURKEY_CENTER)
                    .zoom(OpenFreeMap.TURKEY_ZOOM)
                    .build()
            )
            .tiltGesturesEnabled(false)
            .attributionEnabled(true)
        view = MapView(context, options)
    }

    fun setPlaces(places: List<EmergencyPlace>) {
        this.places = places
        placesById = places.associateBy { it.id }
        placeSource?.setGeoJson(EmergencyPlaceFeatures.toFeatureCollection(places))
    }

    /**
     * The first known location centers the map on the user; later updates only move the dot.
     */
    fun setLocation(location: Coordinate?) {
        this.location = location
        locationSource?.setGeoJson(EmergencyPlaceFeatures.toLocationFeatureCollection(location))
        centerOnLocationOnce()
    }

    override fun onCreate(owner: LifecycleOwner) {
        view.onCreate(null)
        view.getMapAsync { map ->
            this.map = map
            map.uiSettings.isRotateGesturesEnabled = false
            map.setStyle(OpenFreeMap.getStyleUrl(isNightMode)) { style ->
                OpenFreeMap.localizeLabels(style)
                addLayers(style)
                // The view has its final size once the style is loaded
                map.moveCamera(
                    CameraUpdateFactory.newLatLngBounds(OpenFreeMap.TURKEY_BOUNDS, boundsPadding)
                )
                centerOnLocationOnce()
            }
            map.addOnMapClickListener { onMapClick(it) }
        }
    }

    override fun onStart(owner: LifecycleOwner) = view.onStart()

    override fun onResume(owner: LifecycleOwner) = view.onResume()

    override fun onPause(owner: LifecycleOwner) = view.onPause()

    override fun onStop(owner: LifecycleOwner) = view.onStop()

    override fun onDestroy(owner: LifecycleOwner) {
        map = null
        placeSource = null
        locationSource = null
        view.onDestroy()
    }

    private fun centerOnLocationOnce() {
        val location = location ?: return
        val map = map ?: return
        if (hasCenteredOnLocation || placeSource == null) {
            return
        }
        hasCenteredOnLocation = true
        map.moveCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(location.latitude, location.longitude),
                LOCATION_ZOOM
            )
        )
    }

    private fun addLayers(style: Style) {
        EmergencyPlaceCategory.entries.forEach { category ->
            val icon = ContextCompat.getDrawable(appContext, EmergencyPlaceItemBinder.getIcon(category))
            if (icon != null) {
                style.addImage(category.id, icon)
            }
        }

        val options = GeoJsonOptions()
            .withCluster(true)
            .withClusterRadius(CLUSTER_RADIUS)
            .withClusterMaxZoom(CLUSTER_MAX_ZOOM)
        val newPlaceSource = GeoJsonSource(
            SOURCE_PLACES,
            EmergencyPlaceFeatures.toFeatureCollection(places),
            options
        )
        style.addSource(newPlaceSource)
        placeSource = newPlaceSource

        val newLocationSource = GeoJsonSource(
            SOURCE_LOCATION,
            EmergencyPlaceFeatures.toLocationFeatureCollection(location)
        )
        style.addSource(newLocationSource)
        locationSource = newLocationSource

        val strokeColor = if (isNightMode) Color.BLACK else Color.WHITE
        val clusterColor = if (isNightMode) CLUSTER_COLOR_NIGHT else CLUSTER_COLOR_DAY

        style.addLayer(
            CircleLayer(LAYER_CLUSTERS, SOURCE_PLACES)
                .withFilter(has(PROPERTY_POINT_COUNT))
                .withProperties(
                    circleColor(clusterColor),
                    circleRadius(
                        step(
                            get(PROPERTY_POINT_COUNT), literal(14f),
                            stop(10, 18f),
                            stop(100, 23f),
                            stop(1000, 28f)
                        )
                    ),
                    circleStrokeColor(strokeColor),
                    circleStrokeWidth(2f)
                )
        )

        style.addLayer(
            SymbolLayer(LAYER_CLUSTER_COUNT, SOURCE_PLACES)
                .withFilter(has(PROPERTY_POINT_COUNT))
                .withProperties(
                    textField(Expression.toString(get(PROPERTY_POINT_COUNT))),
                    textFont(arrayOf(OpenFreeMap.FONT_BOLD)),
                    textSize(12f),
                    textColor(Color.WHITE),
                    textAllowOverlap(true),
                    textIgnorePlacement(true)
                )
        )

        style.addLayer(
            CircleLayer(LAYER_POINTS, SOURCE_PLACES)
                .withFilter(not(has(PROPERTY_POINT_COUNT)))
                .withProperties(
                    circleColor(categoryColor()),
                    circleRadius(POINT_RADIUS),
                    circleStrokeColor(strokeColor),
                    circleStrokeWidth(1.5f)
                )
        )

        style.addLayer(
            SymbolLayer(LAYER_POINT_ICONS, SOURCE_PLACES)
                .withFilter(not(has(PROPERTY_POINT_COUNT)))
                .withProperties(
                    iconImage(get(EmergencyPlaceFeatures.PROPERTY_CATEGORY)),
                    iconSize(ICON_SCALE),
                    iconAllowOverlap(true),
                    iconIgnorePlacement(true)
                )
        )

        style.addLayer(
            CircleLayer(LAYER_LOCATION, SOURCE_LOCATION)
                .withProperties(
                    circleColor(LOCATION_COLOR),
                    circleRadius(7f),
                    circleStrokeColor(Color.WHITE),
                    circleStrokeWidth(2.5f)
                )
        )
    }

    /**
     * Same colors as the list (see [EmergencyPlaceItemBinder.getColor]).
     */
    private fun categoryColor(): Expression {
        val stops = EmergencyPlaceCategory.entries.map { category ->
            Expression.stop(
                category.id,
                Expression.color(
                    ContextCompat.getColor(appContext, EmergencyPlaceItemBinder.getColor(category))
                )
            )
        }
        return Expression.match(
            get(EmergencyPlaceFeatures.PROPERTY_CATEGORY),
            Expression.color(Color.GRAY),
            *stops.toTypedArray()
        )
    }

    private fun onMapClick(latLng: LatLng): Boolean {
        val map = map ?: return false
        val point = map.projection.toScreenLocation(latLng)
        val area = touchArea(point)

        val cluster = map.queryRenderedFeatures(area, LAYER_CLUSTERS).firstOrNull()
        if (cluster != null) {
            val center = cluster.geometry() as? Point ?: return false
            // The expansion zoom is where the cluster first splits, which can be a tiny step
            val minimumZoom = map.cameraPosition.zoom + MIN_CLUSTER_ZOOM_STEP
            val expansionZoom =
                placeSource?.getClusterExpansionZoom(cluster)?.toDouble() ?: minimumZoom
            val zoom = maxOf(expansionZoom, minimumZoom)
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(center.latitude(), center.longitude()),
                    zoom
                )
            )
            onPlaceSelected(null)
            return true
        }

        val place = map.queryRenderedFeatures(area, LAYER_POINTS)
            .firstNotNullOfOrNull { feature ->
                EmergencyPlaceFeatures.getId(feature)?.let { placesById[it] }
            }
        onPlaceSelected(place)
        return place != null
    }

    private fun touchArea(point: PointF): RectF {
        return RectF(
            point.x - touchTolerance,
            point.y - touchTolerance,
            point.x + touchTolerance,
            point.y + touchTolerance
        )
    }

    companion object {
        private const val SOURCE_PLACES = "emergency-places"
        private const val SOURCE_LOCATION = "emergency-places-location"
        private const val LAYER_CLUSTERS = "emergency-place-clusters"
        private const val LAYER_CLUSTER_COUNT = "emergency-place-cluster-count"
        private const val LAYER_POINTS = "emergency-place-points"
        private const val LAYER_POINT_ICONS = "emergency-place-point-icons"
        private const val LAYER_LOCATION = "emergency-places-my-location"

        private const val PROPERTY_POINT_COUNT = "point_count"

        private const val CLUSTER_RADIUS = 50
        private const val CLUSTER_MAX_ZOOM = 14
        private const val TOUCH_TOLERANCE_DP = 12f
        private const val MIN_CLUSTER_ZOOM_STEP = 1.5
        private const val BOUNDS_PADDING_DP = 16f
        private const val LOCATION_ZOOM = 14.0

        private const val POINT_RADIUS = 12f
        private const val ICON_SCALE = 0.7f

        private val CLUSTER_COLOR_DAY = Color.rgb(84, 110, 122)
        private val CLUSTER_COLOR_NIGHT = Color.rgb(96, 125, 139)
        private val LOCATION_COLOR = Color.rgb(30, 136, 229)
    }
}
