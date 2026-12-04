package com.kylecorry.trail_sense.tools.emergency_places.domain

import com.kylecorry.sol.units.Coordinate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class NearbyEmergencyPlacesTest {

    // Konak, İzmir
    private val location = Coordinate(38.4189, 27.1287)

    private val places = listOf(
        place("far-assembly", EmergencyPlaceCategory.Assembly, 38.50, 27.13),
        place("near-assembly", EmergencyPlaceCategory.Assembly, 38.42, 27.13),
        place("hospital", EmergencyPlaceCategory.Hospital, 38.419, 27.129),
        place("pharmacy", EmergencyPlaceCategory.Pharmacy, 38.43, 27.14)
    )

    @Test
    fun findsNearestOfSelectedCategories() {
        val nearby = NearbyEmergencyPlaces.find(
            places,
            location,
            setOf(EmergencyPlaceCategory.Assembly),
            limit = 10
        )

        assertEquals(listOf("near-assembly", "far-assembly"), nearby.map { it.place.id })
        assertTrue(nearby[0].distanceMeters < nearby[1].distanceMeters)
        // The far assembly area is about 9 km north
        assertEquals(9000f, nearby[1].distanceMeters, 200f)
        assertEquals(0f, nearby[1].bearing.value, 2f)
    }

    @Test
    fun limitsResults() {
        val nearby = NearbyEmergencyPlaces.find(
            places,
            location,
            EmergencyPlaceCategory.entries.toSet(),
            limit = 2
        )

        assertEquals(listOf("hospital", "near-assembly"), nearby.map { it.place.id })
    }

    @Test
    fun detectsNearbyAssemblyArea() {
        assertTrue(NearbyEmergencyPlaces.hasNearbyAssemblyArea(places, location))

        val onlyFar = places.filter { it.id != "near-assembly" }
        assertFalse(NearbyEmergencyPlaces.hasNearbyAssemblyArea(onlyFar, location))

        // Other categories don't count as assembly areas
        val noAssembly = places.filter { it.category != EmergencyPlaceCategory.Assembly }
        assertFalse(NearbyEmergencyPlaces.hasNearbyAssemblyArea(noAssembly, location))
    }

    private fun place(
        id: String,
        category: EmergencyPlaceCategory,
        latitude: Double,
        longitude: Double
    ): EmergencyPlace {
        return EmergencyPlace(
            id,
            category,
            Coordinate(latitude, longitude),
            null,
            null,
            EmergencyPlaceSource.OpenStreetMap
        )
    }
}
