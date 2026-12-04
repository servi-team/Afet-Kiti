package com.kylecorry.trail_sense.tools.emergency_places.domain

import com.kylecorry.sol.units.Bearing
import com.kylecorry.sol.units.Coordinate

data class NearbyEmergencyPlace(
    val place: EmergencyPlace,
    val distanceMeters: Float,
    val bearing: Bearing
)

object NearbyEmergencyPlaces {

    /**
     * Assembly areas farther than this are not "nearby": the user is told to check e-Devlet.
     */
    const val NEARBY_ASSEMBLY_METERS = 5000f

    /**
     * The [limit] places of the given [categories] closest to [location], nearest first.
     */
    fun find(
        places: List<EmergencyPlace>,
        location: Coordinate,
        categories: Set<EmergencyPlaceCategory>,
        limit: Int
    ): List<NearbyEmergencyPlace> {
        return places.asSequence()
            .filter { it.category in categories }
            .map { it to location.distanceTo(it.coordinate) }
            .sortedBy { it.second }
            .take(limit)
            .map { (place, distance) ->
                NearbyEmergencyPlace(place, distance, location.bearingTo(place.coordinate))
            }
            .toList()
    }

    /**
     * True if there is an assembly area within [NEARBY_ASSEMBLY_METERS] of [location].
     */
    fun hasNearbyAssemblyArea(places: List<EmergencyPlace>, location: Coordinate): Boolean {
        return places.any {
            it.category == EmergencyPlaceCategory.Assembly &&
                    location.distanceTo(it.coordinate) <= NEARBY_ASSEMBLY_METERS
        }
    }
}
