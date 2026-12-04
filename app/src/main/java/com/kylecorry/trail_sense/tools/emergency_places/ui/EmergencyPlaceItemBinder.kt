package com.kylecorry.trail_sense.tools.emergency_places.ui

import android.content.Context
import android.content.res.ColorStateList
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.kylecorry.sol.units.Distance
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.databinding.ItemEmergencyPlaceBinding
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.UserPreferences
import com.kylecorry.trail_sense.shared.Units
import com.kylecorry.trail_sense.shared.toRelativeDistance
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlace
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceCategory
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceSource
import com.kylecorry.trail_sense.tools.emergency_places.domain.NearbyEmergencyPlace

/**
 * Fills a place card. Used by the list and by the card shown when a place on the map is tapped.
 */
object EmergencyPlaceItemBinder {

    /**
     * [nearby] adds the distance and direction from the user, when the location is known.
     */
    fun bind(
        binding: ItemEmergencyPlaceBinding,
        place: EmergencyPlace,
        nearby: NearbyEmergencyPlace?
    ) {
        val context = binding.root.context
        val categoryName = context.getString(getName(place.category))

        binding.emergencyPlaceIcon.setImageResource(getIcon(place.category))
        binding.emergencyPlaceIcon.backgroundTintList =
            ColorStateList.valueOf(ContextCompat.getColor(context, getColor(place.category)))

        binding.emergencyPlaceName.text = place.name ?: categoryName
        binding.emergencyPlaceAddress.text = place.address
        binding.emergencyPlaceAddress.isVisible = place.address != null
        val sourceName = context.getString(getSourceName(place.source))
        // Unnamed places already show the category as their name
        binding.emergencyPlaceDetails.text =
            if (place.name != null) "$categoryName · $sourceName" else sourceName

        binding.emergencyPlaceDistance.isVisible = nearby != null
        if (nearby != null) {
            binding.emergencyPlaceDistance.text = formatDistanceAndDirection(context, nearby)
        }
    }

    fun formatDistanceAndDirection(context: Context, nearby: NearbyEmergencyPlace): String {
        val formatter = FormatService.getInstance(context)
        val units = UserPreferences(context).baseDistanceUnits
        val distance = Distance.meters(nearby.distanceMeters).convertTo(units).toRelativeDistance()
        val formattedDistance =
            formatter.formatDistance(distance, Units.getDecimalPlaces(distance.units), false)
        return "$formattedDistance\n${formatter.formatDirection(nearby.bearing.direction)}"
    }

    @StringRes
    fun getName(category: EmergencyPlaceCategory): Int {
        return when (category) {
            EmergencyPlaceCategory.Assembly -> R.string.emergency_places_assembly
            EmergencyPlaceCategory.Hospital -> R.string.emergency_places_hospital
            EmergencyPlaceCategory.Pharmacy -> R.string.emergency_places_pharmacy
            EmergencyPlaceCategory.Police -> R.string.emergency_places_police
            EmergencyPlaceCategory.FireStation -> R.string.emergency_places_fire_station
        }
    }

    @StringRes
    fun getPluralName(category: EmergencyPlaceCategory): Int {
        return when (category) {
            EmergencyPlaceCategory.Assembly -> R.string.emergency_places_assembly_plural
            EmergencyPlaceCategory.Hospital -> R.string.emergency_places_hospital_plural
            EmergencyPlaceCategory.Pharmacy -> R.string.emergency_places_pharmacy_plural
            EmergencyPlaceCategory.Police -> R.string.emergency_places_police_plural
            EmergencyPlaceCategory.FireStation -> R.string.emergency_places_fire_station_plural
        }
    }

    @DrawableRes
    fun getIcon(category: EmergencyPlaceCategory): Int {
        return when (category) {
            EmergencyPlaceCategory.Assembly -> R.drawable.ic_emergency_assembly
            EmergencyPlaceCategory.Hospital -> R.drawable.ic_emergency_hospital
            EmergencyPlaceCategory.Pharmacy -> R.drawable.ic_emergency_pharmacy
            EmergencyPlaceCategory.Police -> R.drawable.ic_emergency_police
            EmergencyPlaceCategory.FireStation -> R.drawable.ic_emergency_fire_station
        }
    }

    @ColorRes
    fun getColor(category: EmergencyPlaceCategory): Int {
        return when (category) {
            EmergencyPlaceCategory.Assembly -> R.color.emergency_place_assembly
            EmergencyPlaceCategory.Hospital -> R.color.emergency_place_hospital
            EmergencyPlaceCategory.Pharmacy -> R.color.emergency_place_pharmacy
            EmergencyPlaceCategory.Police -> R.color.emergency_place_police
            EmergencyPlaceCategory.FireStation -> R.color.emergency_place_fire_station
        }
    }

    @StringRes
    fun getSourceName(source: EmergencyPlaceSource): Int {
        return when (source) {
            EmergencyPlaceSource.Izmir -> R.string.emergency_places_source_izmir
            EmergencyPlaceSource.Konya -> R.string.emergency_places_source_konya
            EmergencyPlaceSource.OpenStreetMap -> R.string.emergency_places_source_osm
        }
    }
}
