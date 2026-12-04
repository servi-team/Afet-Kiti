package com.kylecorry.trail_sense.tools.emergency_places.infrastructure

import android.annotation.SuppressLint
import android.content.Context
import com.kylecorry.luna.concurrency.onIO
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlace
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Loads the places bundled in assets/emergency_places. They are read once and kept in memory,
 * so going back to the tool is instant. Everything works without an internet connection.
 */
class EmergencyPlaceRepository private constructor(private val context: Context) {

    private val mutex = Mutex()
    private var files: List<EmergencyPlaceFile>? = null

    suspend fun getFiles(): List<EmergencyPlaceFile> = mutex.withLock {
        files ?: load().also { files = it }
    }

    suspend fun getPlaces(): List<EmergencyPlace> {
        return getFiles().flatMap { it.places }
    }

    private suspend fun load(): List<EmergencyPlaceFile> = onIO {
        EmergencyPlaceSource.entries.map { source ->
            val json = context.assets.open("$ASSET_FOLDER/${source.fileName}").use { stream ->
                stream.bufferedReader().readText()
            }
            EmergencyPlaceParser.parse(json, source)
        }
    }

    companion object {
        private const val ASSET_FOLDER = "emergency_places"

        @SuppressLint("StaticFieldLeak")
        private var instance: EmergencyPlaceRepository? = null

        @Synchronized
        fun getInstance(context: Context): EmergencyPlaceRepository {
            if (instance == null) {
                instance = EmergencyPlaceRepository(context.applicationContext)
            }
            return instance!!
        }
    }
}
