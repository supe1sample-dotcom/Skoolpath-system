package com.example.data.device

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class NetworkMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    fun isCurrentlyConnected(): Boolean {
        val cm = connectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    val isConnectedFlow: Flow<Boolean> = callbackFlow {
        val cm = connectivityManager
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }

        trySend(isCurrentlyConnected())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(isCurrentlyConnected())
            }

            override fun onLost(network: Network) {
                trySend(isCurrentlyConnected())
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(isCurrentlyConnected())
            }
        }

        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            trySend(isCurrentlyConnected())
        }

        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }.distinctUntilChanged()
}

data class GpsReading(
    val statusLabel: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val capturedAtMillis: Long = System.currentTimeMillis(),
    val accuracyMeters: Float? = null
)

class GpsLocationMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private var activeListener: LocationListener? = null

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationServiceEnabled(): Boolean {
        val lm = locationManager ?: return false
        return try {
            LocationManagerCompat.isLocationEnabled(lm)
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun startTracking(onUpdate: (GpsReading) -> Unit) {
        stopTracking()
        val lm = locationManager
        if (lm == null) {
            onUpdate(GpsReading(statusLabel = "GPS unavailable"))
            return
        }
        if (!hasLocationPermission()) {
            onUpdate(GpsReading(statusLabel = "Permission denied"))
            return
        }
        if (!isLocationServiceEnabled()) {
            onUpdate(GpsReading(statusLabel = "GPS disabled"))
            return
        }

        onUpdate(GpsReading(statusLabel = "Updating"))
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                onUpdate(
                    GpsReading(
                        statusLabel = "Updating",
                        latitude = location.latitude,
                        longitude = location.longitude,
                        capturedAtMillis = location.time,
                        accuracyMeters = location.accuracy.takeIf { location.hasAccuracy() && it.isFinite() && it >= 0f }
                    )
                )
            }

            override fun onProviderEnabled(provider: String) {
                onUpdate(GpsReading(statusLabel = "Updating"))
            }

            override fun onProviderDisabled(provider: String) {
                if (!isLocationServiceEnabled()) {
                    onUpdate(GpsReading(statusLabel = "GPS disabled"))
                }
            }

            @Deprecated("Deprecated in Android API 29")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
            }
        }
        activeListener = listener

        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    com.example.BuildConfig.GPS_INTERVAL_MS,
                    0f,
                    listener,
                    Looper.getMainLooper()
                )
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    com.example.BuildConfig.GPS_INTERVAL_MS,
                    0f,
                    listener,
                    Looper.getMainLooper()
                )
            }
        } catch (_: Exception) {
        }
    }

    fun stopTracking() {
        val listener = activeListener ?: return
        try {
            locationManager?.removeUpdates(listener)
        } catch (_: Exception) {
        }
        activeListener = null
    }
}
