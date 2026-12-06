package com.example.tabunganpintar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.doOnLayout
import androidx.fragment.app.Fragment
import com.google.android.gms.maps.CameraUpdate
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polygon
import com.google.android.gms.maps.model.PolygonOptions
import java.util.Locale

/**
 * Peta Kampus (Praktek 11, Google Maps + GPS).
 *
 * - The two UNSRI boost areas from [UnsriCampusGeofence.areas] are drawn as boxes (Polygon) with a
 *   marker each. Gold normally; green for the campus where the player is getting the 2× boost.
 * - The player's position is the Maps SDK "my location" dot, shown only while the campus boost is
 *   switched on and location permission was given (the same opt-in as the boost). This screen never
 *   asks for permission itself, and the app does not read, store or send the coordinates.
 * - Opened over the Main tab with addToBackStack by [MainActivity.showCampusMap]; Back or KEMBALI
 *   pops it. The game keeps running underneath.
 * - Without MAPS_API_KEY the map is not created at all and the screen says so.
 */
class CampusMapFragment : Fragment(), OnMapReadyCallback {
    private var map: GoogleMap? = null
    private var mapView: View? = null
    private val markers = mutableMapOf<String, Marker>()
    private val boxes = mutableMapOf<String, Polygon>()

    private lateinit var statusText: TextView
    private lateinit var dotHint: TextView

    /** What is drawn now; snapshots arrive every second, so the map only changes when these do. */
    private var shownStatus: CampusLocationCheck? = null
    private var shownActiveCampus: String? = null
    private var shownDot: Boolean? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_campus_map, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        view.findViewById<PixelSpriteView>(R.id.campusMapTitleIcon).sprite = Sprites.PIN
        // A cyan key, from its style and attributes in fragment_campus_map.xml.
        view.findViewById<PixelButton>(R.id.campusMapBack).apply {
            setOnClickListener {
                animateButtonPress(context, it)
                parentFragmentManager.popBackStack()
            }
        }
        view.findViewById<View>(R.id.campusMapFrame).background = insetFrame(context)
        statusText = view.findViewById(R.id.campusMapStatus)
        dotHint = view.findViewById(R.id.campusMapDotHint)

        val focusRow = view.findViewById<LinearLayout>(R.id.campusMapFocusRow)
        UnsriCampusGeofence.areas.forEachIndexed { index, area ->
            val key = PixelButton(context).apply {
                text = area.name.uppercase(Locale.ROOT)
                setTextSizeRes(R.dimen.text_label)
                setAccent(context.getColor(R.color.gold))
                contentDescription = getString(R.string.campus_map_focus_description, area.name)
                isEnabled = BuildConfig.MAPS_CONFIGURED
                setOnClickListener {
                    animateButtonPress(context, it)
                    focusOn(area)
                }
            }
            focusRow.addView(key, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (index > 0) marginStart = context.dimenPx(R.dimen.space_small)
            })
        }

        if (BuildConfig.MAPS_CONFIGURED) {
            // SupportMapFragment as a child fragment; reused if the view is created again.
            val mapFragment = childFragmentManager.findFragmentById(R.id.campusMapContainer) as? SupportMapFragment
                ?: SupportMapFragment.newInstance().also {
                    childFragmentManager.beginTransaction().replace(R.id.campusMapContainer, it).commitNow()
                }
            mapView = view.findViewById(R.id.campusMapContainer)
            mapFragment.getMapAsync(this)
        } else {
            view.findViewById<View>(R.id.campusMapNotConfigured).visibility = View.VISIBLE
        }

        update(host().gameSnapshots.value)
        collectSnapshot(::update)
    }

    override fun onMapReady(googleMap: GoogleMap) {
        // The screen may already be closed by the time the map is ready.
        val context = context ?: return
        val container = mapView ?: return
        map = googleMap
        googleMap.uiSettings.apply {
            isZoomControlsEnabled = true
            isMapToolbarEnabled = false
        }
        UnsriCampusGeofence.areas.forEach { area ->
            boxes[area.name] = googleMap.addPolygon(
                PolygonOptions()
                    .add(
                        LatLng(area.minLatitude, area.minLongitude),
                        LatLng(area.minLatitude, area.maxLongitude),
                        LatLng(area.maxLatitude, area.maxLongitude),
                        LatLng(area.maxLatitude, area.minLongitude)
                    )
                    .strokeWidth(context.dp(2).toFloat())
            )
            googleMap.addMarker(
                MarkerOptions()
                    .position(LatLng(area.centerLatitude, area.centerLongitude))
                    .title(area.name)
            )?.let { markers[area.name] = it }
        }
        // Draw the current status on the new map, whatever was shown before it was ready.
        shownActiveCampus = null
        shownDot = null
        applyCampusColors(force = true)
        applyLocationDot()
        // Both campuses in view. The bounds need the map's size, so wait until it is laid out.
        container.doOnLayout {
            map?.moveCamera(allCampusesCamera(it.width, it.height))
        }
    }

    override fun onDestroyView() {
        map = null
        mapView = null
        markers.clear()
        boxes.clear()
        shownStatus = null
        shownActiveCampus = null
        shownDot = null
        super.onDestroyView()
    }

    private fun update(snapshot: GameSnapshot?) {
        val context = context ?: return
        if (view == null) return
        val status = snapshot?.campusLocationStatus ?: CampusLocationCheck.Off
        if (status != shownStatus) {
            shownStatus = status
            statusText.text = campusHintText(context, status)
            val onCampus = status is CampusLocationCheck.OnCampus
            statusText.setTextColor(context.getColor(if (onCampus) R.color.green else R.color.ink))
            applyCampusColors(force = false)
        }
        applyLocationDot()
    }

    /** Gold boxes and pins; the campus where the boost is active turns green (Praktek 11: pin colors). */
    private fun applyCampusColors(force: Boolean) {
        val context = context ?: return
        val active = (shownStatus as? CampusLocationCheck.OnCampus)?.campusName
        if (map == null || (!force && active == shownActiveCampus)) return
        shownActiveCampus = active
        val gold = context.getColor(R.color.gold)
        val green = context.getColor(R.color.green)
        UnsriCampusGeofence.areas.forEach { area ->
            val here = area.name == active
            val color = if (here) green else gold
            boxes[area.name]?.apply {
                strokeColor = color
                fillColor = ColorUtils.setAlphaComponent(color, BOX_FILL_ALPHA)
            }
            markers[area.name]?.apply {
                setIcon(
                    BitmapDescriptorFactory.defaultMarker(
                        if (here) BitmapDescriptorFactory.HUE_GREEN else BitmapDescriptorFactory.HUE_YELLOW
                    )
                )
                snippet = getString(if (here) R.string.campus_map_snippet_active else R.string.campus_map_snippet)
                if (isInfoWindowShown) showInfoWindow()
            }
        }
    }

    /**
     * The blue "my location" dot follows the campus boost opt-in: on only while the boost is switched
     * on and permission was given from the Main tab. The Maps SDK draws it; the app reads no coordinates.
     */
    private fun applyLocationDot() {
        val context = context ?: return
        val optedIn = GamePreferences.campusBoostEnabled(context)
        val permitted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val showDot = optedIn && permitted
        dotHint.visibility = if (BuildConfig.MAPS_CONFIGURED && !showDot) View.VISIBLE else View.GONE
        val googleMap = map ?: return
        if (showDot == shownDot) return
        shownDot = showDot
        try {
            googleMap.isMyLocationEnabled = showDot
        } catch (_: SecurityException) {
            // Permission was taken away in system settings meanwhile: no dot.
            shownDot = false
        }
    }

    private fun focusOn(area: CampusArea) {
        val googleMap = map ?: return
        val container = mapView ?: return
        val update = CameraUpdateFactory.newLatLngBounds(
            boundsOf(listOf(area)),
            container.width,
            container.height,
            cameraPadding(container.width, container.height)
        )
        if (motionEnabled(requireContext())) googleMap.animateCamera(update) else googleMap.moveCamera(update)
        markers[area.name]?.showInfoWindow()
    }

    private fun allCampusesCamera(width: Int, height: Int): CameraUpdate =
        CameraUpdateFactory.newLatLngBounds(boundsOf(UnsriCampusGeofence.areas), width, height, cameraPadding(width, height))

    /** newLatLngBounds throws when the padding leaves no room, so keep it under a quarter of the map on a small screen. */
    private fun cameraPadding(width: Int, height: Int): Int =
        minOf(requireContext().dp(CAMERA_PADDING_DP), minOf(width, height) / 4)

    private fun boundsOf(areas: List<CampusArea>): LatLngBounds = LatLngBounds.Builder().apply {
        areas.forEach { area ->
            include(LatLng(area.minLatitude, area.minLongitude))
            include(LatLng(area.maxLatitude, area.maxLongitude))
        }
    }.build()

    private companion object {
        const val CAMERA_PADDING_DP = 40
        /** About 30% opaque: the streets inside the box stay readable. */
        const val BOX_FILL_ALPHA = 0x4D
    }
}
