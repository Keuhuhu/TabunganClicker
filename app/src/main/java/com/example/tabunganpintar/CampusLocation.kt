package com.example.tabunganpintar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

sealed interface CampusLocationCheck {
    data object Off : CampusLocationCheck
    data object Checking : CampusLocationCheck
    /**
     * Outside every campus box. [distanceMeters] is the distance to the edge of the nearest box
     * ([nearestCampus]), rounded up to 100 m; it lives only in memory, like the fix it came from.
     */
    data class OutsideCampus(val nearestCampus: String, val distanceMeters: Int) : CampusLocationCheck
    data object Inaccurate : CampusLocationCheck
    data object NoFix : CampusLocationCheck
    data object GpsDisabled : CampusLocationCheck
    data object PermissionUnavailable : CampusLocationCheck
    data class OnCampus(val campusName: String) : CampusLocationCheck
}

private fun Location.isFreshGpsFix(): Boolean {
    val ageNanos = SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos
    return ageNanos >= 0L && ageNanos <= UnsriCampusGeofence.MAX_LOCATION_AGE_MS * 1_000_000L
}

/** One campus box: inside it, a fresh and accurate fix turns the income buff on. Also drawn on Peta Kampus. */
data class CampusArea(
    val name: String,
    val minLatitude: Double,
    val maxLatitude: Double,
    val minLongitude: Double,
    val maxLongitude: Double
) {
    val centerLatitude: Double get() = (minLatitude + maxLatitude) / 2
    val centerLongitude: Double get() = (minLongitude + maxLongitude) / 2

    fun contains(latitude: Double, longitude: Double): Boolean =
        latitude in minLatitude..maxLatitude && longitude in minLongitude..maxLongitude

    /**
     * Teori 10's "Jarak ke Kampus" with Location.distanceTo, measured to the nearest point of this box
     * rather than its centre: the Indralaya box is about 3 km across, so the centre would overstate it.
     */
    fun distanceFrom(location: Location): Float {
        val nearest = Location(location.provider).apply {
            latitude = location.latitude.coerceIn(minLatitude, maxLatitude)
            longitude = location.longitude.coerceIn(minLongitude, maxLongitude)
        }
        return location.distanceTo(nearest)
    }
}

object UnsriCampusGeofence {
    /** The same boxes decide the buff and are drawn on the map, so the two never disagree. */
    val areas = listOf(
        CampusArea("Indralaya", -3.2413889, -3.2100000, 104.6355556, 104.6650000),
        CampusArea("Bukit Besar", -2.9875000, -2.9833333, 104.7311111, 104.7336111)
    )

    fun check(location: Location): CampusLocationCheck {
        if (!location.isFreshGpsFix()) return CampusLocationCheck.NoFix
        if (!location.hasAccuracy() || location.accuracy > MAX_ACCURACY_METERS) {
            return CampusLocationCheck.Inaccurate
        }
        val campus = areas.firstOrNull { it.contains(location.latitude, location.longitude) }
            ?: return outside(location)
        return CampusLocationCheck.OnCampus(campus.name)
    }

    /**
     * The nearest campus and how far its edge is, rounded up to 100 m. The rounding keeps the status
     * from changing (and the game from saving) on every small GPS wobble.
     */
    private fun outside(location: Location): CampusLocationCheck.OutsideCampus {
        val (area, meters) = areas.map { it to it.distanceFrom(location) }.minBy { it.second }
        val rounded = (kotlin.math.ceil(meters / DISTANCE_STEP_METERS).toInt() * DISTANCE_STEP_METERS.toInt())
            .coerceAtLeast(DISTANCE_STEP_METERS.toInt())
        return CampusLocationCheck.OutsideCampus(area.name, rounded)
    }

    private const val DISTANCE_STEP_METERS = 100f

    const val MAX_ACCURACY_METERS = 100f
    const val MAX_LOCATION_AGE_MS = 30_000L
}

/**
 * Tracks location only while the owning Activity is foreground and monitoring is explicitly enabled.
 *
 * Source: the Fused Location Provider from Google Play services (as in the course's GPS material),
 * which picks the best of GPS, Wi-Fi and cell. On a device without Google Play services it falls back
 * to Android's LocationManager GPS provider. Either way every fix goes through the same
 * [UnsriCampusGeofence.check] (at most 30 s old, accuracy 100 m or better, inside a campus box); the
 * last known fix is used at the start only when it is that fresh. Outside, the check also gives the
 * distance to the nearest campus. Coordinates are only compared in memory; they are never stored,
 * logged or sent, and neither is the distance.
 */
class CampusLocationMonitor(
    context: Context,
    private val onStatusChanged: (CampusLocationCheck) -> Unit
) {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val handler = Handler(Looper.getMainLooper())
    private var fusedClient: FusedLocationProviderClient? = null
    private var fusedCallback: LocationCallback? = null
    private var listener: LocationListener? = null
    private var currentStatus: CampusLocationCheck = CampusLocationCheck.Off

    val isRunning: Boolean get() = fusedCallback != null || listener != null
    val status: CampusLocationCheck get() = currentStatus

    private val noFixWatchdog = Runnable { report(CampusLocationCheck.NoFix) }

    fun start(): Boolean {
        if (isRunning) return true
        val fineGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted) {
            report(CampusLocationCheck.PermissionUnavailable)
            return false
        }
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            report(CampusLocationCheck.GpsDisabled)
            return false
        }

        report(CampusLocationCheck.Checking)
        handler.postDelayed(noFixWatchdog, UnsriCampusGeofence.MAX_LOCATION_AGE_MS)
        val playServices = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext)
        return if (playServices == ConnectionResult.SUCCESS) startFused() else startLocationManager()
    }

    private fun onFix(location: Location) {
        handler.removeCallbacks(noFixWatchdog)
        report(UnsriCampusGeofence.check(location))
        handler.postDelayed(noFixWatchdog, UnsriCampusGeofence.MAX_LOCATION_AGE_MS)
    }

    /** Periodic updates from FusedLocationProviderClient: LocationRequest sets the pace, LocationCallback receives fixes. */
    private fun startFused(): Boolean {
        val client = LocationServices.getFusedLocationProviderClient(appContext)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MS)
            .setMinUpdateDistanceMeters(MIN_UPDATE_DISTANCE_METERS)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let(::onFix)
            }

            override fun onLocationAvailability(availability: LocationAvailability) {
                // Location switched off while monitoring: same message as the GPS provider being disabled.
                if (!availability.isLocationAvailable && !locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    handler.removeCallbacks(noFixWatchdog)
                    report(CampusLocationCheck.GpsDisabled)
                }
            }
        }
        fusedClient = client
        fusedCallback = callback
        return try {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                .addOnFailureListener {
                    // Play services could not start updates: try the platform GPS provider instead.
                    if (fusedCallback === callback) {
                        stopFused()
                        startLocationManager()
                    }
                }
            // Teori 10's lastLocation: a recent known fix gives the first status at once. As the course
            // warns, it may be old, so only a fix that passes the same 30 s freshness rule is used.
            client.lastLocation.addOnSuccessListener { last: Location? ->
                if (last != null && last.isFreshGpsFix() && fusedCallback === callback) onFix(last)
            }
            true
        } catch (_: SecurityException) {
            handler.removeCallbacks(noFixWatchdog)
            stopFused()
            report(CampusLocationCheck.PermissionUnavailable)
            false
        }
    }

    private fun stopFused() {
        val callback = fusedCallback ?: return
        fusedClient?.removeLocationUpdates(callback)
        fusedCallback = null
        fusedClient = null
    }

    /** Fallback without Google Play services: LocationManager's GPS provider, as before the Fused migration. */
    private fun startLocationManager(): Boolean {
        val gpsListener = object : LocationListener {
            override fun onLocationChanged(location: Location) = onFix(location)

            override fun onProviderDisabled(provider: String) {
                handler.removeCallbacks(noFixWatchdog)
                report(CampusLocationCheck.GpsDisabled)
            }

            override fun onProviderEnabled(provider: String) {
                report(CampusLocationCheck.Checking)
                handler.postDelayed(noFixWatchdog, UnsriCampusGeofence.MAX_LOCATION_AGE_MS)
            }

            @Deprecated("Deprecated in Android")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
                if (status == android.location.LocationProvider.OUT_OF_SERVICE) {
                    report(CampusLocationCheck.NoFix)
                }
            }
        }
        listener = gpsListener
        return try {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                UPDATE_INTERVAL_MS,
                MIN_UPDATE_DISTANCE_METERS,
                gpsListener,
                Looper.getMainLooper()
            )
            // The platform's last known GPS fix, used only while still fresh (as with lastLocation above).
            locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?.takeIf { it.isFreshGpsFix() && listener === gpsListener }
                ?.let(::onFix)
            true
        } catch (_: SecurityException) {
            handler.removeCallbacks(noFixWatchdog)
            listener = null
            report(CampusLocationCheck.PermissionUnavailable)
            false
        } catch (_: IllegalArgumentException) {
            handler.removeCallbacks(noFixWatchdog)
            listener = null
            report(CampusLocationCheck.GpsDisabled)
            false
        }
    }

    fun stop() {
        handler.removeCallbacks(noFixWatchdog)
        stopFused()
        listener?.let {
            try {
                locationManager.removeUpdates(it)
            } catch (_: SecurityException) {
                // Permission may be revoked while monitoring is stopped.
            }
        }
        listener = null
        report(CampusLocationCheck.Off)
    }

    private fun report(status: CampusLocationCheck) {
        if (currentStatus == status) return
        currentStatus = status
        onStatusChanged(status)
    }

    private companion object {
        /** A fix every 10 s, well inside the 30 s freshness limit (MAX_LOCATION_AGE_MS). */
        const val UPDATE_INTERVAL_MS = 10_000L
        /**
         * No distance filter. A fix only counts for 30 s, so a player sitting still on campus must keep
         * getting fixes; with a 20 m filter the updates stopped and the boost dropped to NoFix after 30 s.
         */
        const val MIN_UPDATE_DISTANCE_METERS = 0f
    }
}
