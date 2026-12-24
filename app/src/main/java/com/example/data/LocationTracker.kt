package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.core.LocationReading
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LocationTracker(private val context: Context) {

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)
    private val locationManager: LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _reading = MutableStateFlow(LocationReading())
    val reading: StateFlow<LocationReading> = _reading.asStateFlow()

    private var isTracking = false

    private val fusedCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let(::publishLocation)
        }
    }

    private val fallbackListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            publishLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun start() {
        val granted = hasLocationPermission()
        if (!granted) {
            _reading.value = LocationReading(permissionGranted = false)
            return
        }
        if (isTracking) return
        isTracking = true
        _reading.value = _reading.value.copy(permissionGranted = true)

        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        // Try FusedLocationProviderClient first
        runCatching {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                loc?.let(::publishLocation)
            }
            val request = LocationRequest.Builder(
                if (hasFine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                1500L,
            )
                .setMinUpdateIntervalMillis(1000L)
                .setMinUpdateDistanceMeters(0.5f)
                .build()
            fusedClient.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
        }.onFailure {
            startFallbackLocationManager(hasFine)
        }

        // Also seed from LocationManager last known location if available
        runCatching {
            val gpsLast = if (hasFine) locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER) else null
            val netLast = locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            val best = listOfNotNull(gpsLast, netLast).maxByOrNull { it.time }
            if (best != null && !_reading.value.hasFix) {
                publishLocation(best)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startFallbackLocationManager(hasFine: Boolean) {
        val manager = locationManager ?: return
        runCatching {
            if (hasFine && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1500L,
                    0.5f,
                    fallbackListener,
                    Looper.getMainLooper(),
                )
            }
            if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                manager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    2500L,
                    2f,
                    fallbackListener,
                    Looper.getMainLooper(),
                )
            }
        }
    }

    fun stop() {
        if (!isTracking) return
        isTracking = false
        runCatching { fusedClient.removeLocationUpdates(fusedCallback) }
        runCatching { locationManager?.removeUpdates(fallbackListener) }
    }

    private fun publishLocation(location: Location) {
        _reading.value = LocationReading(
            latitude = location.latitude,
            longitude = location.longitude,
            altitudeMeters = if (location.hasAltitude()) location.altitude else null,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
            timestampMillis = location.time,
            permissionGranted = true,
        )
    }
}
