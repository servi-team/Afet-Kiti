package com.kylecorry.trail_sense.tools.emergency_places.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.kylecorry.andromeda.alerts.Alerts
import com.kylecorry.andromeda.core.cache.DependencyRegistry
import com.kylecorry.andromeda.fragments.BoundFragment
import com.kylecorry.andromeda.markdown.MarkdownService
import com.kylecorry.andromeda.pickers.Pickers
import com.kylecorry.sol.units.Coordinate
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.databinding.FragmentEmergencyPlacesBinding
import com.kylecorry.trail_sense.shared.FormatService
import com.kylecorry.trail_sense.shared.navigation.NavControllerAppNavigation
import com.kylecorry.trail_sense.shared.sensors.LocationSubsystem
import com.kylecorry.trail_sense.tools.beacons.domain.Beacon
import com.kylecorry.trail_sense.tools.beacons.infrastructure.BeaconNavigator
import com.kylecorry.trail_sense.tools.beacons.infrastructure.persistence.BeaconService
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlace
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceCategory
import com.kylecorry.trail_sense.tools.emergency_places.domain.EmergencyPlaceSource
import com.kylecorry.trail_sense.tools.emergency_places.domain.NearbyEmergencyPlace
import com.kylecorry.trail_sense.tools.emergency_places.domain.NearbyEmergencyPlaces
import com.kylecorry.trail_sense.tools.emergency_places.infrastructure.EmergencyPlaceFile
import com.kylecorry.trail_sense.tools.emergency_places.infrastructure.EmergencyPlacePreferences
import com.kylecorry.trail_sense.tools.emergency_places.infrastructure.EmergencyPlaceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZoneId

/**
 * Nearest assembly areas and basic places (hospitals, pharmacies, police, fire stations).
 * The places are bundled with the app, so the list works without an internet connection.
 * The official, complete list of assembly areas is AFAD's lookup on e-Devlet, linked from here.
 */
class EmergencyPlacesFragment : BoundFragment<FragmentEmergencyPlacesBinding>() {

    private val repository by lazy { EmergencyPlaceRepository.getInstance(requireContext()) }
    private val locationSubsystem by lazy { LocationSubsystem.getInstance(requireContext()) }
    private val adapter = EmergencyPlaceAdapter { view, nearby -> showActions(view, nearby.place) }

    private lateinit var prefs: EmergencyPlacePreferences
    private var categories = EmergencyPlacePreferences.DEFAULT_CATEGORIES
    private var showMap = false
    private var mapController: EmergencyPlaceMapController? = null

    private var files = emptyList<EmergencyPlaceFile>()
    private var places = emptyList<EmergencyPlace>()
    private var location: Coordinate? = null
    private var isLoaded = false

    @StringRes
    private var message: Int? = null
    private var locationJob: Job? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = EmergencyPlacePreferences(requireContext())
        categories = prefs.categories
        showMap = prefs.showMap

        binding.emergencyPlacesList.adapter = adapter
        binding.emergencyPlacesTitle.subtitle.text = ""
        binding.emergencyPlacesTitle.rightButton.setOnClickListener { updateLocation() }
        binding.emergencyPlacesCategories.setOnClickListener { pickCategories() }
        binding.emergencyPlacesOfficialLookup.setOnClickListener { openUrl(E_DEVLET_URL) }
        binding.emergencyPlacesNotice.setOnClickListener { openUrl(E_DEVLET_URL) }
        binding.emergencyPlacesAttribution.setOnClickListener { showSources() }
        binding.emergencyPlacesViewToggle.check(
            if (showMap) R.id.emergency_places_view_map else R.id.emergency_places_view_list
        )
        binding.emergencyPlacesViewToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                setShowMap(checkedId == R.id.emergency_places_view_map)
            }
        }
        if (showMap) {
            createMapIfNeeded()
        }
        updateCategoryLabel()
        updateContentVisibility()
        load()
    }

    override fun onDestroyView() {
        // The map view itself is destroyed by its view lifecycle observer
        mapController = null
        super.onDestroyView()
    }

    private fun load() {
        binding.emergencyPlacesLoading.isVisible = true
        viewLifecycleOwner.lifecycleScope.launch {
            files = repository.getFiles()
            places = files.flatMap { it.places }
            isLoaded = true
            binding.emergencyPlacesLoading.isVisible = false
            location = getKnownLocation()
            showPlaces(scrollToTop = true)
            updateLocation()
        }
    }

    /**
     * Shows the last known location right away, then asks for a fresh one.
     */
    private fun updateLocation() {
        locationJob?.cancel()
        binding.emergencyPlacesTitle.rightButton.isEnabled = false
        locationJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) {
                    locationSubsystem.updateLocation()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the last known location
            }
            binding.emergencyPlacesTitle.rightButton.isEnabled = true
            val newLocation = getKnownLocation()
            if (newLocation != location) {
                location = newLocation
                showPlaces(scrollToTop = true)
            }
        }
    }

    private fun getKnownLocation(): Coordinate? {
        return locationSubsystem.location.takeIf { it != Coordinate.zero }
    }

    private fun showPlaces(scrollToTop: Boolean) {
        if (!isLoaded) {
            return
        }
        val location = location
        val shown = places.filter { it.category in categories }

        mapController?.setPlaces(shown)
        mapController?.setLocation(location)
        showSelectedPlace(null)

        binding.emergencyPlacesTitle.subtitle.text =
            if (location != null) getString(R.string.emergency_places_sorted_by_distance) else ""

        binding.emergencyPlacesNotice.isVisible = location != null &&
                EmergencyPlaceCategory.Assembly in categories &&
                !NearbyEmergencyPlaces.hasNearbyAssemblyArea(places, location)
        binding.emergencyPlacesNotice.setText(R.string.emergency_places_no_nearby_assembly)

        val nearby = location?.let {
            NearbyEmergencyPlaces.find(places, it, categories, LIST_LIMIT)
        }.orEmpty()
        setMessage(
            when {
                location == null -> R.string.emergency_places_location_unknown
                nearby.isEmpty() -> R.string.emergency_places_empty
                else -> null
            }
        )
        adapter.submitList(nearby) {
            if (scrollToTop && isBound) {
                binding.emergencyPlacesList.scrollToPosition(0)
            }
        }
    }

    private fun setMessage(@StringRes message: Int?) {
        this.message = message
        if (message != null) {
            binding.emergencyPlacesMessage.setText(message)
        }
        updateContentVisibility()
    }

    private fun updateContentVisibility() {
        binding.emergencyPlacesList.isVisible = isLoaded && !showMap && message == null
        binding.emergencyPlacesMessageView.isVisible = isLoaded && !showMap && message != null
        binding.emergencyPlacesMapContainer.isVisible = showMap
    }

    private fun setShowMap(show: Boolean) {
        if (show == showMap) {
            return
        }
        showMap = show
        prefs.showMap = show
        if (show) {
            createMapIfNeeded()
        }
        showSelectedPlace(null)
        updateContentVisibility()
    }

    /**
     * MapLibre is only started once the map is opened, so the list costs nothing extra.
     */
    private fun createMapIfNeeded() {
        if (mapController != null) {
            return
        }
        val controller = EmergencyPlaceMapController(requireContext()) { showSelectedPlace(it) }
        binding.emergencyPlacesMapHolder.addView(controller.view)
        viewLifecycleOwner.lifecycle.addObserver(controller)
        controller.setPlaces(places.filter { it.category in categories })
        controller.setLocation(location)
        mapController = controller
    }

    private fun showSelectedPlace(place: EmergencyPlace?) {
        val card = binding.emergencyPlacesMapCard
        if (place == null) {
            card.root.isVisible = false
            return
        }
        val nearby = location?.let {
            NearbyEmergencyPlace(place, it.distanceTo(place.coordinate), it.bearingTo(place.coordinate))
        }
        EmergencyPlaceItemBinder.bind(card, place, nearby)
        card.root.setOnClickListener { showActions(it, place) }
        card.root.isVisible = true
    }

    private fun updateCategoryLabel() {
        binding.emergencyPlacesCategories.text = when {
            categories.size == EmergencyPlaceCategory.entries.size ->
                getString(R.string.emergency_places_all_categories)

            categories.size == 1 ->
                getString(EmergencyPlaceItemBinder.getPluralName(categories.first()))

            else -> getString(R.string.emergency_places_category_count, categories.size)
        }
    }

    private fun pickCategories() {
        val options = EmergencyPlaceCategory.entries
        Pickers.items(
            requireContext(),
            getString(R.string.emergency_places_categories),
            options.map { getString(EmergencyPlaceItemBinder.getPluralName(it)) },
            options.indices.filter { options[it] in categories }
        ) { indices ->
            // At least one category must stay selected
            if (indices.isNullOrEmpty()) {
                return@items
            }
            val selected = indices.map { options[it] }.toSet()
            if (selected != categories) {
                categories = selected
                prefs.categories = selected
                updateCategoryLabel()
                showPlaces(scrollToTop = true)
            }
        }
    }

    /**
     * A popup menu: one tap starts the action, which matters in an emergency.
     */
    private fun showActions(anchor: View, place: EmergencyPlace) {
        val actions = listOf(
            getString(R.string.emergency_places_navigate),
            getString(R.string.emergency_places_open_in_maps)
        )
        Pickers.menu(anchor, actions) { index ->
            when (index) {
                0 -> navigate(place)
                1 -> openInMaps(place)
            }
            true
        }
    }

    /**
     * Opens the app's compass navigation to the place. It works offline.
     */
    private fun navigate(place: EmergencyPlace) {
        val beacon = Beacon.temporary(place.coordinate, name = getTitle(place), visible = false)
        val navigator = BeaconNavigator(
            BeaconService(requireContext()),
            NavControllerAppNavigation(findNavController())
        )
        viewLifecycleOwner.lifecycleScope.launch {
            navigator.navigateTo(beacon)
        }
    }

    private fun openInMaps(place: EmergencyPlace) {
        val lat = place.coordinate.latitude
        val lon = place.coordinate.longitude
        val label = Uri.encode(getTitle(place))
        startActivityOrToast(
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon($label)")),
            R.string.earthquakes_no_map_app
        )
    }

    private fun openUrl(url: String) {
        startActivityOrToast(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)),
            R.string.emergency_places_no_browser
        )
    }

    private fun startActivityOrToast(intent: Intent, @StringRes error: Int) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showSources() {
        val markdown = DependencyRegistry.get<MarkdownService>()
        val details = getString(
            R.string.emergency_places_sources_details,
            formatSourceDate(EmergencyPlaceSource.Izmir),
            formatSourceDate(EmergencyPlaceSource.Konya),
            formatSourceDate(EmergencyPlaceSource.OpenStreetMap)
        )
        Alerts.dialog(
            requireContext(),
            getString(R.string.emergency_places_sources),
            markdown.toMarkdown(details),
            cancelText = null,
            allowLinks = true
        )
    }

    private fun formatSourceDate(source: EmergencyPlaceSource): String {
        val file = files.firstOrNull { it.source == source }
        val date = file?.date ?: return "-"
        val formatter = FormatService.getInstance(requireContext())
        return formatter.formatDate(
            date.atStartOfDay(ZoneId.systemDefault()),
            includeWeekDay = false
        )
    }

    private fun getTitle(place: EmergencyPlace): String {
        return place.name ?: getString(EmergencyPlaceItemBinder.getName(place.category))
    }

    override fun generateBinding(
        layoutInflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentEmergencyPlacesBinding {
        return FragmentEmergencyPlacesBinding.inflate(layoutInflater, container, false)
    }

    companion object {
        const val E_DEVLET_URL =
            "https://www.turkiye.gov.tr/afet-ve-acil-durum-yonetimi-acil-toplanma-alani-sorgulama"
        private const val LIST_LIMIT = 100
        private const val LOCATION_TIMEOUT_MILLIS = 30_000L
    }
}
