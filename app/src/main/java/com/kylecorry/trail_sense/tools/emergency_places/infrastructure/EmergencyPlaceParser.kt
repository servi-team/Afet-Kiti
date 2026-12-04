package com.kylecorry.trail_sense.tools.emergency_places.infrastructure

import com.kylecorry.andromeda.json.JsonConvert
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.shared.ProguardIgnore
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlace
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceCategory
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceSource
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class EmergencyPlaceFile(
    val source: EmergencyPlaceSource,
    val date: LocalDate?,
    val places: List<EmergencyPlace>
)

/**
 * Reads a data file made by app/src/data/emergency_places/build.py:
 * `{"source": "izmir", "date": "2026-11-25", "places": [[category, lat, lon, name, address], ...]}`.
 * Rows with an unknown category or invalid coordinates are skipped.
 */
object EmergencyPlaceParser {

    private const val INDEX_CATEGORY = 0
    private const val INDEX_LATITUDE = 1
    private const val INDEX_LONGITUDE = 2
    private const val INDEX_NAME = 3
    private const val INDEX_ADDRESS = 4

    fun parse(json: String, source: EmergencyPlaceSource): EmergencyPlaceFile {
        val file = JsonConvert.fromJson<PlaceFileJson>(json)
        val places = file?.places.orEmpty().mapIndexedNotNull { index, row ->
            parsePlace(row, "${source.id}-$index", source)
        }
        return EmergencyPlaceFile(source, parseDate(file?.date), places)
    }

    private fun parsePlace(
        row: List<Any?>?,
        id: String,
        source: EmergencyPlaceSource
    ): EmergencyPlace? {
        row ?: return null
        val category = EmergencyPlaceCategory.fromId(row.getOrNull(INDEX_CATEGORY) as? String)
            ?: return null
        val latitude = (row.getOrNull(INDEX_LATITUDE) as? Number)?.toDouble() ?: return null
        val longitude = (row.getOrNull(INDEX_LONGITUDE) as? Number)?.toDouble() ?: return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            return null
        }
        return EmergencyPlace(
            id,
            category,
            Coordinate(latitude, longitude),
            (row.getOrNull(INDEX_NAME) as? String)?.takeIf { it.isNotBlank() },
            (row.getOrNull(INDEX_ADDRESS) as? String)?.takeIf { it.isNotBlank() },
            source
        )
    }

    private fun parseDate(date: String?): LocalDate? {
        date ?: return null
        return try {
            LocalDate.parse(date)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    // Field names match the data file, do not rename
    private class PlaceFileJson(
        val date: String?,
        val places: List<List<Any?>?>?
    ) : ProguardIgnore
}
