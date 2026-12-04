package com.kylecorry.trail_sense.tools.emergency_places.domain

/**
 * [id] is the category used in the bundled data files (see app/src/data/emergency_places).
 */
enum class EmergencyPlaceCategory(val id: String) {
    Assembly("assembly"),
    Hospital("hospital"),
    Pharmacy("pharmacy"),
    Police("police"),
    FireStation("fire_station");

    companion object {
        fun fromId(id: String?): EmergencyPlaceCategory? {
            return entries.firstOrNull { it.id == id }
        }
    }
}
