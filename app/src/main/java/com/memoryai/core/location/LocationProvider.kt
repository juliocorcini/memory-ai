package com.memoryai.core.location

import android.content.Context
import android.location.Geocoder
import com.google.android.gms.location.LocationServices
import com.memoryai.core.common.AppDispatchers
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float?
)

@Singleton
class LocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers
) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    suspend fun getLastLocation(): LocationSnapshot? = withContext(dispatchers.io) {
        suspendCancellableCoroutine { cont ->
            fusedClient.lastLocation
                .addOnSuccessListener { location ->
                    if (location == null) {
                        cont.resume(null)
                    } else {
                        cont.resume(
                            LocationSnapshot(
                                latitude = location.latitude,
                                longitude = location.longitude,
                                accuracy = if (location.hasAccuracy()) location.accuracy else null
                            )
                        )
                    }
                }
                .addOnFailureListener { cont.resume(null) }
        }
    }

    suspend fun reverseGeocode(latitude: Double, longitude: Double): String? =
        withContext(dispatchers.io) {
            if (!Geocoder.isPresent()) return@withContext null
            val geocoder = Geocoder(context, Locale.getDefault())
            try {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                addresses?.firstOrNull()?.getAddressLine(0)
            } catch (_: Exception) {
                null
            }
        }
}
