package com.example.meteo.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** Position du téléphone (localisation approximative, sans service Google). */
object Localisation {

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    suspend fun obtenir(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        // 1) Dernière position connue
        for (fournisseur in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)) {
            try {
                val loc = lm.getLastKnownLocation(fournisseur)
                if (loc != null) return loc
            } catch (e: Exception) {
                // permission absente ou fournisseur indisponible : on essaie le suivant
            }
        }

        // 2) Sinon, on demande une position (15 s maximum)
        return try {
            if (!lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) return null
            withTimeoutOrNull(15_000) {
                suspendCancellableCoroutine<Location> { cont ->
                    val ecouteur = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            if (cont.isActive) cont.resume(location)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {}
                    }
                    cont.invokeOnCancellation { lm.removeUpdates(ecouteur) }
                    lm.requestSingleUpdate(
                        LocationManager.NETWORK_PROVIDER,
                        ecouteur,
                        Looper.getMainLooper()
                    )
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Nom de la ville correspondant aux coordonnées (null si le téléphone ne sait pas le trouver). */
    @Suppress("DEPRECATION")
    suspend fun nomLieu(context: Context, lat: Double, lon: Double): String? =
        withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) {
                    null
                } else {
                    Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1)
                        ?.firstOrNull()
                        ?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
                }
            } catch (e: Exception) {
                null
            }
        }
}
