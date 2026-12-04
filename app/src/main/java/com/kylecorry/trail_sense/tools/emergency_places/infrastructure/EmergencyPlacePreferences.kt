package com.kylecorry.trail_sense.tools.emergency_places.infrastructure

import android.content.Context
import com.kylecorry.trail_sense.shared.preferences.PreferencesSubsystem
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceCategory

/**
 * Remembers the choices made on the Assembly Areas screen. Kept in preferences because the app
 * recreates tool screens from scratch after configuration changes.
 */
class EmergencyPlacePreferences(context: Context) {

    private val preferences = PreferencesSubsystem.getInstance(context).preferences

    /**
     * The categories shown. Category ids are stored, so reordering the enum keeps the choice.
     */
    var categories: Set<EmergencyPlaceCategory>
        get() {
            val saved = preferences.getString(KEY_CATEGORIES) ?: return DEFAULT_CATEGORIES
            return saved.split(SEPARATOR)
                .mapNotNull { EmergencyPlaceCategory.fromId(it) }
                .toSet()
                .ifEmpty { DEFAULT_CATEGORIES }
        }
        set(value) = preferences.putString(
            KEY_CATEGORIES,
            value.joinToString(SEPARATOR) { it.id }
        )

    /**
     * True if the map was the last view shown, false for the list.
     */
    var showMap: Boolean
        get() = preferences.getBoolean(KEY_SHOW_MAP) ?: false
        set(value) = preferences.putBoolean(KEY_SHOW_MAP, value)

    companion object {
        val DEFAULT_CATEGORIES = setOf(EmergencyPlaceCategory.Assembly)
        private const val SEPARATOR = ","
        private const val KEY_CATEGORIES = "pref_emergency_places_categories"
        private const val KEY_SHOW_MAP = "pref_emergency_places_show_map"
    }
}
