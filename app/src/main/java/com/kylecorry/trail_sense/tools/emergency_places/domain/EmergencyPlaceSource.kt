package com.kylecorry.trail_sense.tools.emergency_places.domain

/**
 * Where the bundled places come from. Each source is a separate file in
 * assets/emergency_places, so each file keeps the license of its source.
 */
enum class EmergencyPlaceSource(val id: String) {
    /**
     * İzmir Metropolitan Municipality open data (CC BY 4.0): official assembly areas
     */
    Izmir("izmir"),

    /**
     * Konya Metropolitan Municipality open data (CC BY 4.0): official assembly areas
     */
    Konya("konya"),

    /**
     * OpenStreetMap contributors (ODbL): assembly points and basic places in Türkiye
     */
    OpenStreetMap("osm");

    val fileName: String
        get() = "$id.json"
}
