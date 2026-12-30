package dev.narumi.kestrel.core.location

import android.annotation.SuppressLint
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.LifecycleStartEffect

@SuppressLint("MissingPermission")
@Composable
fun rememberCurrentLocation(enabled: Boolean): State<LatLng?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<LatLng?>(null) }

    val lm = remember(context) { context.getSystemService<LocationManager>() }
    if (!enabled || lm == null) return state
    LifecycleStartEffect(lm) {
        val listener = LocationListener { loc -> state.value = loc.toLatLng() }
        val providers =
            listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
            )
        providers.forEach { provider ->
            runCatching {
                lm.getLastKnownLocation(provider)?.let { state.value = it.toLatLng() }
                lm.requestLocationUpdates(provider, 1000L, 0f, listener)
            }
        }
        onStopOrDispose { runCatching { lm.removeUpdates(listener) } }
    }

    return state
}

private fun Location.toLatLng(): LatLng = LatLng(latitude, longitude)
