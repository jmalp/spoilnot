package com.parcha.spoilnot.feature.grocery.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.grocery.domain.StoreGeofence
import com.parcha.spoilnot.feature.grocery.ui.StoreGeofenceReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/**
 * $0 on-device store geofencing powered by Android's built-in [LocationManager] proximity alerts and on-device
 * [Geocoder]. Never calls any paid Places/Maps API and never uploads live GPS coordinates.
 */
@Singleton
class StoreGeofenceManager @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val armedListIds = mutableSetOf<String>()

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Arms proximity alerts ONLY for lists that have `storeLocation.autoInStore == true` AND at least one unchecked
     * item left to buy, removing alerts for lists that are empty or disabled.
     */
    @SuppressLint("MissingPermission")
    fun syncGeofences(lists: List<GroceryList>, uncheckedCountByList: Map<String, Int>, enabled: Boolean) {
        val manager = context.getSystemService(LocationManager::class.java) ?: return
        if (!enabled || !hasLocationPermission()) {
            clearAll(manager)
            return
        }
        val toArm = StoreGeofence.armedLists(lists, uncheckedCountByList)
        val keepIds = toArm.mapTo(HashSet()) { it.id }
        val toRemove = armedListIds.filter { it !in keepIds }
        toRemove.forEach { listId ->
            runCatching { manager.removeProximityAlert(proximityPendingIntent(listId, "", 0, false)) }
            armedListIds.remove(listId)
        }
        toArm.forEach { list ->
            val loc = list.storeLocation ?: return@forEach
            val count = uncheckedCountByList[list.id] ?: 0
            val pi = proximityPendingIntent(list.id, list.name, count, loc.exitUnpack)
            runCatching {
                manager.addProximityAlert(loc.lat, loc.lng, loc.radiusMeters.toFloat(), -1L, pi)
                armedListIds.add(list.id)
            }.onFailure { Timber.w(it, "Could not register proximity alert for %s", list.name) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun clearAll(manager: LocationManager) {
        armedListIds.toList().forEach { listId ->
            runCatching { manager.removeProximityAlert(proximityPendingIntent(listId, "", 0, false)) }
        }
        armedListIds.clear()
    }

    /** Returns the freshest cached device coordinates if location permission is granted, or null. */
    @SuppressLint("MissingPermission")
    fun lastKnownCoordinates(): Pair<Double, Double>? {
        if (!hasLocationPermission()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = runCatching { manager.getProviders(true) }.getOrDefault(emptyList())
        val best = providers
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        return best?.let { it.latitude to it.longitude }
    }

    /** Requests a fresh single location fix (API 30+) or falls back to the freshest cached fix. */
    @SuppressLint("MissingPermission")
    suspend fun currentCoordinates(): Pair<Double, Double>? {
        if (!hasLocationPermission()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val provider = when {
                manager.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (provider != null) {
                val fresh = withTimeoutOrNull(LOCATION_FIX_TIMEOUT_MS) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val cancelSignal = android.os.CancellationSignal()
                        cont.invokeOnCancellation { cancelSignal.cancel() }
                        runCatching {
                            manager.getCurrentLocation(provider, cancelSignal, context.mainExecutor) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        }.onFailure { if (cont.isActive) cont.resume(null) }
                    }
                }
                if (fresh != null) return fresh.latitude to fresh.longitude
            }
        }
        return lastKnownCoordinates()
    }

    /** Best-effort on-device reverse geocode to pre-fill a readable address label. */
    suspend fun reverseGeocodeLabel(lat: Double, lng: Double): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())

            @Suppress("DEPRECATION")
            val results = geocoder.getFromLocation(lat, lng, 1)
            val addr = results?.firstOrNull() ?: return@runCatching null
            listOfNotNull(
                addr.featureName?.takeIf { it.isNotBlank() && it != addr.subThoroughfare },
                listOfNotNull(addr.subThoroughfare, addr.thoroughfare).joinToString(" ").takeIf { it.isNotBlank() },
                addr.locality?.takeIf { it.isNotBlank() },
            ).distinct().joinToString(", ").take(120).ifBlank { addr.getAddressLine(0)?.take(120) }
        }.getOrNull()
    }

    /** Best-effort on-device forward geocode when the user enters a street address without tapping GPS. */
    suspend fun geocodeAddress(address: String): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        val clean = address.trim()
        if (clean.isEmpty() || !Geocoder.isPresent()) return@withContext null
        runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())

            @Suppress("DEPRECATION")
            val results = geocoder.getFromLocationName(clean, 1)
            results?.firstOrNull()?.let { it.latitude to it.longitude }
        }.getOrNull()
    }

    private fun proximityPendingIntent(
        listId: String,
        listName: String,
        itemCount: Int,
        exitUnpack: Boolean,
    ): PendingIntent {
        val intent = Intent(context, StoreGeofenceReceiver::class.java)
            .setAction("com.parcha.spoilnot.STORE_GEOFENCE.$listId")
            .putExtra(StoreGeofenceReceiver.EXTRA_LIST_ID, listId)
            .putExtra(StoreGeofenceReceiver.EXTRA_LIST_NAME, listName)
            .putExtra(StoreGeofenceReceiver.EXTRA_ITEM_COUNT, itemCount)
            .putExtra(StoreGeofenceReceiver.EXTRA_EXIT_UNPACK, exitUnpack)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(context, listId.hashCode(), intent, flags)
    }

    private companion object {
        const val LOCATION_FIX_TIMEOUT_MS = 6_000L
    }
}
