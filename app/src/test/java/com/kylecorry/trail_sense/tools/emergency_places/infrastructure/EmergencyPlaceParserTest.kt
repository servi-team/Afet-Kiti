package com.kylecorry.trail_sense.tools.emergency_places.infrastructure

import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceCategory
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.time.LocalDate

internal class EmergencyPlaceParserTest {

    @Test
    fun parsesPlaces() {
        val json = """
            {"source":"izmir","date":"2026-11-25","places":[
              ["assembly",38.35974,26.30964,"1 No'lu Toplanma Alanı","Üniversite Mah., 4261/1 Sk., Çeşme"],
              ["hospital",38.4,27.1,null,null]
            ]}
        """.trimIndent()

        val file = EmergencyPlaceParser.parse(json, EmergencyPlaceSource.Izmir)

        assertEquals(EmergencyPlaceSource.Izmir, file.source)
        assertEquals(LocalDate.of(2026, 11, 25), file.date)
        assertEquals(2, file.places.size)

        val assembly = file.places[0]
        assertEquals("izmir-0", assembly.id)
        assertEquals(EmergencyPlaceCategory.Assembly, assembly.category)
        assertEquals(38.35974, assembly.coordinate.latitude, 0.000001)
        assertEquals(26.30964, assembly.coordinate.longitude, 0.000001)
        assertEquals("1 No'lu Toplanma Alanı", assembly.name)
        assertEquals("Üniversite Mah., 4261/1 Sk., Çeşme", assembly.address)
        assertEquals(EmergencyPlaceSource.Izmir, assembly.source)

        val hospital = file.places[1]
        assertEquals(EmergencyPlaceCategory.Hospital, hospital.category)
        assertNull(hospital.name)
        assertNull(hospital.address)
    }

    @Test
    fun skipsInvalidRows() {
        val json = """
            {"date":"not a date","places":[
              ["unknown",38.0,27.0,"a",null],
              ["pharmacy","38.0",27.0,"b",null],
              ["police",95.0,27.0,"c",null],
              ["fire_station",38.0],
              null,
              ["fire_station",38.0,27.0,"  ",""]
            ]}
        """.trimIndent()

        val file = EmergencyPlaceParser.parse(json, EmergencyPlaceSource.OpenStreetMap)

        assertNull(file.date)
        assertEquals(1, file.places.size)
        assertEquals(EmergencyPlaceCategory.FireStation, file.places[0].category)
        // Blank text is treated as missing
        assertNull(file.places[0].name)
        assertNull(file.places[0].address)
    }

    @Test
    fun invalidJsonHasNoPlaces() {
        val file = EmergencyPlaceParser.parse("not json", EmergencyPlaceSource.Konya)
        assertTrue(file.places.isEmpty())
    }

    @Test
    fun bundledFilesAreValid() {
        EmergencyPlaceSource.entries.forEach { source ->
            val json = File("src/main/assets/emergency_places/${source.fileName}").readText()
            val file = EmergencyPlaceParser.parse(json, source)

            assertTrue(file.date != null, "${source.fileName} has no date")
            assertTrue(file.places.isNotEmpty(), "${source.fileName} has no places")
            assertEquals(file.places.size, file.places.map { it.id }.toSet().size)
            file.places.forEach {
                // Türkiye with a margin
                assertTrue(it.coordinate.latitude in 35.0..43.0, "${it.id} latitude")
                assertTrue(it.coordinate.longitude in 25.0..45.5, "${it.id} longitude")
            }
        }
    }
}
