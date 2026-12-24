package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.core.LocationReading
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Dual-pipeline location tracker combining native Android [LocationManager] (direct hardware
 * GNSS/GPS, works offline and without Google Play Services) with [FusedLocationProviderClient].
 */
class LocationTracker(private val context: Context) {

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)
    private val locationManager: LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _reading = MutableStateFlow(LocationReading())
    val reading: StateFlow<LocationReading> = _reading.asStateFlow()

    private var isTracking = false
    private var fusedRegistered = false
    private val registeredNativeProviders = mutableSetOf<String>()
    private var bestLocation: Location? = null
    private var fusedTokenSource: CancellationTokenSource? = null
    private var nativeCancelSignal: CancellationSignal? = null

    private val fusedCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach(::considerLocation)
            result.lastLocation?.let(::considerLocation)
        }
    }

    private val nativeListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            considerLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

        override fun onProviderEnabled(provider: String) {
            _reading.value = _reading.value.copy(isProviderEnabled = isLocationServiceEnabled())
            if (isTracking && hasLocationPermission()) {
                attachNativeProviderIfNeeded(provider, hasFinePermission())
                requestImmediateNativeFix(provider)
            }
        }

        override fun onProviderDisabled(provider: String) {
            registeredNativeProviders.remove(provider)
            _reading.value = _reading.value.copy(isProviderEnabled = isLocationServiceEnabled())
        }
    }

    fun hasLocationPermission(): Boolean = hasFinePermission() || hasCoarsePermission()

    private fun hasFinePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    private fun hasCoarsePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    fun isLocationServiceEnabled(): Boolean {
        val manager = locationManager ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                manager.isLocationEnabled
            } else {
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun start() {
        val granted = hasLocationPermission()
        val enabled = isLocationServiceEnabled()
        if (!granted) {
            stop()
            _reading.value = LocationReading(
                permissionGranted = false,
                isProviderEnabled = enabled,
            )
            return
        }

        isTracking = true
        _reading.value = _reading.value.copy(
            permissionGranted = true,
            isProviderEnabled = enabled,
        )

        val hasFine = hasFinePermission()

        // Always attach native LocationManager providers directly so hardware GPS works even
        // when Google Play Services is unavailable, blocked, or offline in the field.
        seedFromLastKnownNative(hasFine)
        attachAllNativeProviders(hasFine)
        if (!(_reading.value.hasFix)) {
            requestImmediateNativeFix(LocationManager.GPS_PROVIDER)
            requestImmediateNativeFix(LocationManager.NETWORK_PROVIDER)
        }

        // Also run FusedLocationProviderClient in parallel for fast network/Wi-Fi/GNSS fusion.
        attachFusedClient(hasFine)
    }

    @SuppressLint("MissingPermission")
    private fun seedFromLastKnownNative(hasFine: Boolean) {
        val manager = locationManager ?: return
        val candidates = buildList {
            if (hasFine) add(LocationManager.GPS_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        val available = runCatching { manager.allProviders }.getOrDefault(emptyList())
        candidates
            .filter { it in available }
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .sortedBy { it.time }
            .forEach(::considerLocation)
    }

    private fun attachAllNativeProviders(hasFine: Boolean) {
        val manager = locationManager ?: return
        val available = runCatching { manager.allProviders }.getOrDefault(emptyList())
        val targets = buildList {
            if (hasFine) add(LocationManager.GPS_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        targets.filter { it in available }.forEach { provider ->
            attachNativeProviderIfNeeded(provider, hasFine)
        }
    }

    @SuppressLint("MissingPermission")
    private fun attachNativeProviderIfNeeded(provider: String, hasFine: Boolean) {
        val manager = locationManager ?: return
        if (provider in registeredNativeProviders) return
        if (provider == LocationManager.GPS_PROVIDER && !hasFine) return

        val enabled = runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        if (!enabled && provider != LocationManager.PASSIVE_PROVIDER) return

        val minTimeMs = when (provider) {
            LocationManager.GPS_PROVIDER -> 1000L
            LocationManager.PASSIVE_PROVIDER -> 1000L
            else -> 1500L
        }
        // minDistance = 0f guarantees stationary updates and immediate initial GNSS locks
        runCatching {
            manager.requestLocationUpdates(
                provider,
                minTimeMs,
                0f,
                nativeListener,
                Looper.getMainLooper(),
            )
            registeredNativeProviders.add(provider)
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestImmediateNativeFix(provider: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val manager = locationManager ?: return
        if (provider == LocationManager.GPS_PROVIDER && !hasFinePermission()) return
        val isAvailable = runCatching {
            provider in manager.allProviders && manager.isProviderEnabled(provider)
        }.getOrDefault(false)
        if (!isAvailable) return

        val signal = nativeCancelSignal ?: CancellationSignal().also { nativeCancelSignal = it }
        runCatching {
            manager.getCurrentLocation(
                provider,
                signal,
                ContextCompat.getMainExecutor(context),
            ) { loc ->
                loc?.let(::considerLocation)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun attachFusedClient(hasFine: Boolean) {
        if (fusedRegistered) return
        runCatching {
            fusedClient.lastLocation
                .addOnSuccessListener { loc -> loc?.let(::considerLocation) }

            val priority = if (hasFine) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }

            fusedTokenSource?.cancel()
            val tokenSource = CancellationTokenSource()
            fusedTokenSource = tokenSource
            fusedClient.getCurrentLocation(priority, tokenSource.token)
                .addOnSuccessListener { loc -> loc?.let(::considerLocation) }

            val request = LocationRequest.Builder(priority, 1500L)
                .setMinUpdateIntervalMillis(1000L)
                .setMinUpdateDistanceMeters(0f)
                .setWaitForAccurateLocation(false)
                .build()

            fusedClient.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
                .addOnSuccessListener { fusedRegistered = true }
                .addOnFailureListener { fusedRegistered = false }
        }
    }

    fun stop() {
        isTracking = false
        fusedRegistered = false
        registeredNativeProviders.clear()
        fusedTokenSource?.cancel()
        fusedTokenSource = null
        nativeCancelSignal?.cancel()
        nativeCancelSignal = null
        runCatching { fusedClient.removeLocationUpdates(fusedCallback) }
        runCatching { locationManager?.removeUpdates(nativeListener) }
    }

    private fun considerLocation(incoming: Location) {
        val current = bestLocation
        if (current == null || isBetterLocation(incoming, current)) {
            bestLocation = incoming
            _reading.value = LocationReading(
                latitude = incoming.latitude,
                longitude = incoming.longitude,
                altitudeMeters = if (incoming.hasAltitude()) incoming.altitude else null,
                accuracyMeters = if (incoming.hasAccuracy()) incoming.accuracy else null,
                timestampMillis = incoming.time,
                permissionGranted = true,
                isProviderEnabled = isLocationServiceEnabled(),
                provider = incoming.provider,
            )
        }
    }

    /**
     * Prevents coarse network fixes from overwriting a fresher/sharper hardware GPS fix while
     * still accepting rapid initial fixes and switching if a fix becomes stale.
     */
    private fun isBetterLocation(candidate: Location, current: Location): Boolean {
        val timeDelta = candidate.time - current.time
        val isMuchNewer = timeDelta > 15_000L
        val isMuchOlder = timeDelta < -15_000L
        val isNewer = timeDelta > 0L

        if (isMuchNewer) return true
        if (isMuchOlder) return false

        val candAcc = if (candidate.hasAccuracy()) candidate.accuracy else Float.MAX_VALUE
        val currAcc = if (current.hasAccuracy()) current.accuracy else Float.MAX_VALUE
        val accDelta = candAcc - currAcc

        val isMoreAccurate = accDelta < 0f
        val isSignificantlyLessAccurate = accDelta > 50f
        val isSameProvider = candidate.provider == current.provider
        val isCandidateGps = candidate.provider == LocationManager.GPS_PROVIDER

        return when {
            isMoreAccurate -> true
            isCandidateGps && isNewer && !isSignificantlyLessAccurate -> true
            isNewer && !isSignificantlyLessAccurate && isSameProvider -> true
            isNewer && accDelta <= 20f -> true
            else -> false
        }
    }
}
