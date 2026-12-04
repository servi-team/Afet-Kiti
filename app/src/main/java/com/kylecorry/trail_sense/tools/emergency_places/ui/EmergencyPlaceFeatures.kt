package com.kylecorry.trail_sense.tools.emergency_places.ui

import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlace
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/**
 * Converts places to GeoJSON features for the map.
 * Only the values the map styles and taps need are stored; the rest is looked up by id.
 */
object EmergencyPlaceFeatures {

    const val PROPERTY_ID = "id"
    const val PROPERTY_CATEGORY = "category"

    fun toFeatureCollection(places: List<EmergencyPlace>): FeatureCollection {
        return FeatureCollection.fromFeatures(places.map { toFeature(it) })
    }

    fun toFeature(place: EmergencyPlace): Feature {
        // GeoJSON order is longitude, latitude
        val point = Point.fromLngLat(place.coordinate.longitude, place.coordinate.latitude)
        val feature = Feature.fromGeometry(point, null, place.id)
        feature.addStringProperty(PROPERTY_ID, place.id)
        feature.addStringProperty(PROPERTY_CATEGORY, place.category.id)
        return feature
    }

    fun toLocationFeatureCollection(location: Coordinate?): FeatureCollection {
        if (location == null) {
            return FeatureCollection.fromFeatures(emptyList())
        }
        val point = Point.fromLngLat(location.longitude, location.latitude)
        return FeatureCollection.fromFeature(Feature.fromGeometry(point))
    }

    fun getId(feature: Feature): String? {
        return if (feature.hasNonNullValueForProperty(PROPERTY_ID)) {
            feature.getStringProperty(PROPERTY_ID)
        } else {
            null
        }
    }
}
