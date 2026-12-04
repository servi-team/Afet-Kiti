package com.kylecorry.trail_sense.tools.emergency_places.domain

import com.kylecorry.sol.units.Coordinate

/**
 * An assembly area or a basic place (hospital, pharmacy, ...) bundled with the app.
 * [name] and [address] are missing for some places, mostly from OpenStreetMap.
 */
data class EmergencyPlace(
    val id: String,
    val category: EmergencyPlaceCategory,
    val coordinate: Coordinate,
    val name: String?,
    val address: String?,
    val source: EmergencyPlaceSource
)
