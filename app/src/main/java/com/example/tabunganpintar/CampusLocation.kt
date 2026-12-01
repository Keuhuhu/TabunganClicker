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

sealed interface CampusLocationCheck {
    data object Off : CampusLocationCheck
    data object Checking : CampusLocationCheck
    data object OutsideCampus : CampusLocationCheck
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

object UnsriCampusGeofence {
    private data class Bounds(
        val name: String,
        val minLatitude: Double,
        val maxLatitude: Double,
        val minLongitude: Double,
        val maxLongitude: Double
    ) {
        fun contains(latitude: Double, longitude: Double): Boolean =
            latitude in minLatitude..maxLatitude && longitude in minLongitude..maxLongitude
    }

    private val campuses = listOf(
        Bounds("Indralaya", -3.2413889, -3.2100000, 104.6355556, 104.6650000),
        Bounds("Bukit Besar", -2.9875000, -2.9833333, 104.7311111, 104.7336111)
    )

    fun check(location: Location): CampusLocationCheck {
        if (!location.isFreshGpsFix()) return CampusLocationCheck.NoFix
        if (!location.hasAccuracy() || location.accuracy > MAX_ACCURACY_METERS) {
            return CampusLocationCheck.Inaccurate
        }
        val campus = campuses.firstOrNull { it.contains(location.latitude, location.longitude) }
            ?: return CampusLocationCheck.OutsideCampus
        return CampusLocationCheck.OnCampus(campus.name)
    }

    const val MAX_ACCURACY_METERS = 100f
    const val MAX_LOCATION_AGE_MS = 30_000L
}

/** Tracks GPS only while the owning Activity is foreground and monitoring is explicitly enabled. */
class CampusLocationMonitor(
    context: Context,
    private val onStatusChanged: (CampusLocationCheck) -> Unit
) {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val handler = Handler(Looper.getMainLooper())
    private var listener: LocationListener? = null
    private var currentStatus: CampusLocationCheck = CampusLocationCheck.Off

    val isRunning: Boolean get() = listener != null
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
        val gpsListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                handler.removeCallbacks(noFixWatchdog)
                report(UnsriCampusGeofence.check(location))
                handler.postDelayed(noFixWatchdog, UnsriCampusGeofence.MAX_LOCATION_AGE_MS)
            }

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
        handler.postDelayed(noFixWatchdog, UnsriCampusGeofence.MAX_LOCATION_AGE_MS)
        return try {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                10_000L,
                20f,
                gpsListener,
                Looper.getMainLooper()
            )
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
}
