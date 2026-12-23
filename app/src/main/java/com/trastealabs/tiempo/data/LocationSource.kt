package com.trastealabs.tiempo.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.LocationRequest
import android.os.CancellationSignal
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import com.trastealabs.tiempo.domain.LatLon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

interface LocationSource {
    /** La posición de ahora; vale una que el móvil ya tenga si es de hace [maxAgeMs] o menos (029). */
    suspend fun current(maxAgeMs: Long): LatLon?
    suspend fun lastKnown(): LatLon?
    fun hasBackgroundPermission(): Boolean

    /** ¿Está encendida la ubicación del móvil? */
    fun isEnabled(): Boolean = true
}

/** De dónde sale una posición. Lanza si el servicio no está o falla; `null` si contesta que no tiene ninguna. */
internal interface PositionFinder {
    suspend fun current(maxAgeMs: Long): LatLon?
    suspend fun lastKnown(): LatLon?
}

/**
 * Ubicación del móvil: la de los servicios de Google y, si no están o fallan (029), la del propio Android. Sin permiso o
 * sin señal devuelve `null`, nunca lanza, y siempre con tope de tiempo: quien refresca espera con un cerrojo cogido.
 */
class DeviceLocationSource internal constructor(
    private val context: Context,
    private val google: PositionFinder,
    private val platform: PositionFinder,
) : LocationSource {
    constructor(context: Context) : this(context, GoogleFinder(context), PlatformFinder(context))

    private fun hasPermission(): Boolean =
        listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

    override suspend fun current(maxAgeMs: Long): LatLon? = ask(CURRENT_TIMEOUT_MS) { it.current(maxAgeMs) }

    override suspend fun lastKnown(): LatLon? = ask(LAST_KNOWN_TIMEOUT_MS) { it.lastKnown() }

    private suspend fun ask(timeoutMs: Long, get: suspend (PositionFinder) -> LatLon?): LatLon? {
        if (!hasPermission()) return null
        return try {
            withTimeoutOrNull(timeoutMs) { get(google) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Sin el mensaje de la excepción: no se apunta nada de la ubicación.
            Log.w(TAG, "Sin los servicios de ubicación de Google (${e.javaClass.simpleName})")
            try {
                withTimeoutOrNull(timeoutMs) { get(platform) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }

    override fun hasBackgroundPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override fun isEnabled(): Boolean = context.getSystemService(LocationManager::class.java).isLocationEnabled

    private companion object {
        const val TAG = "DeviceLocationSource"
        const val CURRENT_TIMEOUT_MS = 10_000L
        const val LAST_KNOWN_TIMEOUT_MS = 5_000L
    }
}

private fun Location.toLatLon() = LatLon(latitude, longitude)

/** El FusedLocationProvider de los servicios de Google. */
@SuppressLint("MissingPermission") // lo mira DeviceLocationSource antes de preguntar
private class GoogleFinder(private val context: Context) : PositionFinder {
    private val client by lazy { LocationServices.getFusedLocationProviderClient(context) }

    override suspend fun current(maxAgeMs: Long): LatLon? {
        val token = CancellationTokenSource()
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            .setMaxUpdateAgeMillis(maxAgeMs)
            .setDurationMillis(DURATION_MS)
            .build()
        return client.getCurrentLocation(request, token.token).await { token.cancel() }
    }

    override suspend fun lastKnown(): LatLon? = client.lastLocation.await()

    private suspend fun Task<Location>.await(onCancel: () -> Unit = {}): LatLon? = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { onCancel() }
        addOnSuccessListener { location: Location? -> if (cont.isActive) cont.resume(location?.toLatLon()) }
        addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
    }

    private companion object {
        const val DURATION_MS = 10_000L
    }
}

/** El `LocationManager` de Android, para un móvil sin los servicios de Google (029). */
@SuppressLint("MissingPermission")
internal class PlatformFinder(private val context: Context) : PositionFinder {
    private val manager by lazy { context.getSystemService(LocationManager::class.java) }

    /** Los que haya y estén encendidos, el mejor primero. */
    private fun providers(): List<String> =
        listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { it in manager.allProviders && manager.isProviderEnabled(it) }

    private fun last(): Location? =
        providers().mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.elapsedRealtimeNanos }

    override suspend fun current(maxAgeMs: Long): LatLon? {
        val known = last()
        if (known != null && (SystemClock.elapsedRealtimeNanos() - known.elapsedRealtimeNanos) / 1_000_000 <= maxAgeMs) {
            return known.toLatLon()
        }
        val provider = providers().firstOrNull() ?: return null
        val request = LocationRequest.Builder(0).setQuality(LocationRequest.QUALITY_BALANCED_POWER_ACCURACY).build()
        return suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            manager.getCurrentLocation(provider, request, signal, context.mainExecutor) { location: Location? ->
                if (cont.isActive) cont.resume(location?.toLatLon())
            }
        }
    }

    override suspend fun lastKnown(): LatLon? = last()?.toLatLon()
}
