package com.trastealabs.tiempo.refresh

import android.util.Log
import androidx.annotation.VisibleForTesting
import com.trastealabs.tiempo.data.AirSource
import com.trastealabs.tiempo.data.KnownWarnings
import com.trastealabs.tiempo.data.LocationSource
import com.trastealabs.tiempo.data.PlaceLookup
import com.trastealabs.tiempo.data.RefreshLog
import com.trastealabs.tiempo.data.RefreshLogEntry
import com.trastealabs.tiempo.data.RefreshOutcome
import com.trastealabs.tiempo.data.SnapshotStore
import com.trastealabs.tiempo.data.WarningFetch
import com.trastealabs.tiempo.data.WarningSource
import com.trastealabs.tiempo.data.WeatherSource
import com.trastealabs.tiempo.data.rounded
import com.trastealabs.tiempo.domain.AirQuality
import com.trastealabs.tiempo.domain.BACKGROUND_FRESH_S
import com.trastealabs.tiempo.domain.LatLon
import com.trastealabs.tiempo.domain.LocationIssue
import com.trastealabs.tiempo.domain.OPEN_FRESH_S
import com.trastealabs.tiempo.domain.Place
import com.trastealabs.tiempo.domain.SavedPlace
import com.trastealabs.tiempo.domain.toPlace
import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.Warning
import com.trastealabs.tiempo.domain.WeatherSnapshot
import com.trastealabs.tiempo.domain.airDue
import com.trastealabs.tiempo.domain.keptAir
import com.trastealabs.tiempo.domain.stillFresh
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/**
 * Quién pide el refresco: la app porque alguien lo pide ([APP]: deslizar, reintentar, dar permiso), la app al abrirse o
 * volver a ella ([OPEN], 029: si es el mismo sitio y el dato es de hace nada, no se descarga) o el worker y la alarma (H7).
 */
enum class Trigger { APP, OPEN, BACKGROUND }

/**
 * Quién pidió el refresco de «donde estoy» (015 P2): el trabajo periódico, la alarma de respaldo o la app al abrirla.
 * [MORNING] (018 P2): el que lanza la notificación de la mañana justo antes de avisar.
 */
@Serializable
enum class RefreshOrigin { WORKER, ALARM, APP, MORNING }

/** Qué pasó con AEMET en un refresco (015); en el registro de P2 se escribe tal cual. */
@Serializable
enum class AemetOutcome { UNCHANGED, NEW, FAILED, NOT_APPLICABLE }

/** AEMET en un refresco: qué pasó y cuántos bytes de cuerpo llegaron por la red. */
internal data class AemetReport(val outcome: AemetOutcome, val bytes: Long) {
    /**
     * Lo que se apunta en el registro. Una consulta que no bajó nada (0 bytes) es «sin cambios» aunque `news` fuese
     * `true` (sin fuente conocida y todo salió de la caché, `review-p1`): «nuevos» solo cuando llegó algo.
     */
    fun forLog(): AemetReport =
        if (outcome == AemetOutcome.NEW && bytes == 0L) copy(outcome = AemetOutcome.UNCHANGED) else this

    companion object {
        val NOT_APPLICABLE = AemetReport(AemetOutcome.NOT_APPLICABLE, 0)
    }
}

/** Cómo acabó una descarga: el resultado para quien la pidió y lo que pasó con AEMET. */
private class Download(val result: RefreshResult, val aemet: AemetReport)

sealed interface RefreshResult {
    data object Ok : RefreshResult
    data object Offline : RefreshResult
    data object NoLocation : RefreshResult

    /** 029: lo guardado es tan reciente que no se ha descargado nada. No se apunta en el registro: no es un refresco. */
    data object Fresh : RefreshResult

    /** Hay una previsión al día, recién bajada o de hace unos minutos: se puede pedir lo que va detrás (fiabilidad, parte). */
    val upToDate: Boolean get() = this == Ok || this == Fresh
}

/**
 * Único sitio que descarga y escribe datos (C6); app y widget solo leen `state`.
 * [onUpdated] repinta los widgets al terminar cada refresco, haya ido bien o mal.
 * El aire y el polen (005) van dentro del snapshot y se piden solo cuando toca ([airDue]).
 */
class WeatherRepository(
    private val weather: WeatherSource,
    private val warnings: WarningSource,
    private val air: AirSource,
    private val places: PlaceLookup,
    private val location: LocationSource,
    /** `internal` solo para la demo (debug), que escribe en este mismo almacén. */
    @get:VisibleForTesting
    internal val store: SnapshotStore,
    private val nowSeconds: () -> Long = { System.currentTimeMillis() / 1000 },
    private val onUpdated: suspend () -> Unit = {},
    /** Los sitios guardados (006); null en los tests de antes, y entonces no hay guardados. */
    private val saved: SavedPlacesRepository? = null,
    /** El registro de refrescos de «donde estoy» (015 P2); null en los tests de antes, y entonces no se escribe. */
    private val log: RefreshLog? = null,
) {
    private val mutex = Mutex()

    /** Las descargas de los guardados, de una en una; aparte del de «donde estoy» para que el fondo no las retrase. */
    private val savedMutex = Mutex()

    val state: Flow<StoredState> get() = store.state

    private val _locationIssue = MutableStateFlow<LocationIssue?>(null)

    /**
     * 029: por qué el último refresco de la app se hizo con el último sitio y no con la posición de ahora; `null` si la
     * encontró. Solo en memoria. El segundo plano no lo toca: sin permiso «todo el tiempo» usa siempre el último sitio.
     */
    val locationIssue: StateFlow<LocationIssue?> = _locationIssue.asStateFlow()

    /** Lo guardado de un sitio guardado; vacío si no hay guardados. */
    fun savedState(id: String): Flow<StoredState> =
        saved?.stores?.snapshot(id)?.state ?: flowOf(StoredState(null, lastAttemptFailed = false))

    /**
     * Descarga un sitio guardado con su nombre y su posición, sin GPS ni lista de lugares (006). Escribe solo en su
     * carpeta y no avisa al widget (H13). Si el sitio se borra mientras descarga, no se escribe nada.
     */
    suspend fun refreshSaved(place: SavedPlace): RefreshResult {
        val saved = saved ?: return RefreshResult.Offline
        return savedMutex.withLock {
            val target = saved.stores.snapshot(place.id)
            val at = place.toPlace()
            download(at, exact = at.position, target.readOrNull(), save = { next ->
                saved.lock.withLock { if (saved.containsLocked(place.id)) target.write(next) }
            }).result
        }
    }

    /**
     * [origin] solo sirve para el registro (015 P2): por defecto, la app es [RefreshOrigin.APP] y el segundo plano
     * [RefreshOrigin.WORKER]; la alarma de respaldo pasa [RefreshOrigin.ALARM].
     */
    suspend fun refresh(
        trigger: Trigger,
        origin: RefreshOrigin = if (trigger == Trigger.BACKGROUND) RefreshOrigin.WORKER else RefreshOrigin.APP,
    ): RefreshResult {
        val download = mutex.withLock { refreshLocked(trigger, origin) }
        val at = nowSeconds()
        repaint()
        // Después de repintar y sin que un fallo cambie el resultado (H14).
        writeLog(at, origin, download.result, download.aemet)
        return download.result
    }

    private suspend fun repaint() {
        try {
            onUpdated()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudieron repintar los widgets", e)
        }
    }

    private suspend fun writeLog(at: Long, origin: RefreshOrigin, result: RefreshResult, aemet: AemetReport) {
        val log = log ?: return
        val outcome = when (result) {
            RefreshResult.Ok -> RefreshOutcome.OK
            RefreshResult.Offline -> RefreshOutcome.OFFLINE
            RefreshResult.NoLocation -> RefreshOutcome.NO_LOCATION
            // Apuntarlo como bueno falsearía el «peor hueco» de Ajustes (029).
            RefreshResult.Fresh -> return
        }
        val shown = aemet.forLog()
        try {
            log.append(RefreshLogEntry(at, origin, outcome, shown.outcome, shown.bytes))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo escribir el registro de refrescos", e)
        }
    }

    private suspend fun refreshLocked(trigger: Trigger, origin: RefreshOrigin): Download {
        // null = el disco no dejó leer (029): se sigue como si no hubiera nada, pero sin escribir encima un fallo.
        val previous = store.readOrNull()
        val last = previous?.snapshot
        if (trigger == Trigger.BACKGROUND && previous != null && stillFresh(previous, nowSeconds(), BACKGROUND_FRESH_S)) {
            return Download(RefreshResult.Fresh, AemetReport.NOT_APPLICABLE)
        }
        val found = findPosition(trigger)
        // La exacta solo vive aquí, para el filtro de zonas de AEMET (029, F7): lo que se guarda y lo que sale va redondeado.
        val exact = found ?: last?.place?.position
            ?: return Download(RefreshResult.NoLocation, AemetReport.NOT_APPLICABLE)
        val position = if (found != null) found.rounded() else exact
        if (trigger == Trigger.OPEN && previous != null && last?.place?.position == position &&
            stillFresh(previous, nowSeconds(), OPEN_FRESH_S)
        ) {
            return Download(RefreshResult.Fresh, AemetReport.NOT_APPLICABLE)
        }

        var forecastSaved = false
        return try {
            // La misma posición es el mismo sitio (029): buscar el nombre otra vez carga la lista entera de lugares.
            val place = last?.place?.takeIf { it.position == position }
                ?: withContext(Dispatchers.Default) { places.nearest(position) }.let { Place(it.name, it.countryCode, position) }
            download(
                place, exact, previous,
                save = {
                    store.write(it)
                    if (!it.lastAttemptFailed) forecastSaved = true
                },
                onSlow = ::repaint,
            )
        } catch (e: CancellationException) {
            // Cortado mientras esperaba a AEMET (el aviso de la mañana espera 25 s): la previsión ya está guardada y cuenta.
            if (forecastSaved) {
                withContext(NonCancellable) {
                    writeLog(nowSeconds(), origin, RefreshResult.Ok, AemetReport(AemetOutcome.FAILED, 0))
                }
            }
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo actualizar", e)
            if (forecastSaved) return Download(RefreshResult.Ok, AemetReport(AemetOutcome.FAILED, 0))
            if (previous != null) store.write(previous.copy(lastAttemptFailed = true))
            Download(RefreshResult.Offline, AemetReport.NOT_APPLICABLE)
        }
    }

    /** La posición de ahora, sin redondear; `null` si no se puede saber, y entonces vale la del último sitio. */
    private suspend fun findPosition(trigger: Trigger): LatLon? {
        if (trigger == Trigger.BACKGROUND) {
            // Sin permiso "todo el tiempo" Android no da la ubicación en segundo plano: el último sitio (H7).
            if (!location.hasBackgroundPermission()) return null
            return location.current(BACKGROUND_POSITION_AGE_MS) ?: location.lastKnown()
        }
        val found = location.current(APP_POSITION_AGE_MS) ?: location.lastKnown()
        _locationIssue.value = when {
            found != null -> null
            location.isEnabled() -> LocationIssue.NOT_FOUND
            else -> LocationIssue.OFF
        }
        return found
    }

    /**
     * La previsión de [place], con AEMET (solo en España) y el aire (si toca) pedidos a la vez que Open-Meteo.
     *
     * 029: en cuanto contesta Open-Meteo se guarda ([save]), con los avisos y el aire que hubiera del mismo sitio; lo demás
     * se añade al llegar, en un segundo guardado. Si tarda, [onSlow] repinta mientras el widget. Si Open-Meteo falla se marca
     * el intento y, si AEMET contesta, se guardan sus avisos con su hora, solo si lo guardado es de este mismo sitio.
     *
     * [previous] es lo guardado de ese sitio (de ahí sale lo que se le dice a AEMET para no bajar lo que ya se tiene, 015), o
     * `null` si no se pudo leer. [exact] es la posición sin redondear, solo para el filtro de zonas.
     */
    private suspend fun download(
        place: Place,
        exact: LatLon,
        previous: StoredState?,
        save: suspend (StoredState) -> Unit,
        onSlow: suspend () -> Unit = {},
    ): Download = coroutineScope {
        val position = place.position
        val old = previous?.snapshot
        val aemet = if (place.countryCode == "ES") async { fetchWarnings(position, old?.knownWarnings(), exact) } else null
        val airCall = if (airDue(old?.air, position, nowSeconds())) async { fetchAir(position) } else null

        val forecast = try {
            weather.fetch(position)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Open-Meteo no respondió", e)
            null
        }
        if (forecast == null) {
            // Open-Meteo falla = sin conexión (H13): no se toca la previsión, solo se marca el intento.
            airCall?.cancel()
            if (previous != null) save(previous.copy(lastAttemptFailed = true))
            val fresh = if (old?.place == place) aemet?.await() else null.also { aemet?.cancel() }
            if (old != null && fresh != null) {
                save(StoredState(old.withWarnings(fresh, old), lastAttemptFailed = true))
                return@coroutineScope Download(RefreshResult.Offline, reportOf(place, fresh))
            }
            return@coroutineScope Download(RefreshResult.Offline, AemetReport.NOT_APPLICABLE)
        }

        fun snapshot(warnings: WarningFetch?, air: AirQuality?) = StoredState(
            // Si el aire no llegó, se queda el guardado del mismo sitio (H3 del 005).
            forecast.copy(place = place).withWarnings(warnings, old).copy(air = keptAir(air, old?.air, position)),
            lastAttemptFailed = false,
        )
        save(snapshot(null, null))
        if (aemet != null || airCall != null) {
            val quick = withTimeoutOrNull(SLOW_AFTER_MS) {
                aemet?.await()
                airCall?.await()
                true
            }
            if (quick == null) onSlow()
            save(snapshot(aemet?.await(), airCall?.await()))
        }
        Download(RefreshResult.Ok, reportOf(place, aemet?.await()))
    }

    private fun reportOf(place: Place, fetched: WarningFetch?): AemetReport = when {
        place.countryCode != "ES" -> AemetReport.NOT_APPLICABLE
        fetched == null -> AemetReport(AemetOutcome.FAILED, 0)
        fetched.news -> AemetReport(AemetOutcome.NEW, fetched.bytes)
        else -> AemetReport(AemetOutcome.UNCHANGED, fetched.bytes)
    }

    /** Lo que ya se sabe de los avisos de este sitio; nada si no es de España o es de antes de la 015. */
    private fun WeatherSnapshot.knownWarnings(): KnownWarnings? =
        warningsSource?.takeIf { place.countryCode == "ES" }?.let { KnownWarnings(it, place.position, warnings, warningsByExact) }

    /** null = AEMET no respondió; no es un error para el usuario (H16). */
    private suspend fun fetchWarnings(position: LatLon, known: KnownWarnings?, exact: LatLon): WarningFetch? = try {
        // Con tope: un tar.gz que llegue muy lento no debe retrasar la previsión ni el widget.
        withTimeoutOrNull(AEMET_TIMEOUT_MS) { warnings.fetch(position, known, exact) }
            ?: null.also { Log.w(TAG, "AEMET tarda demasiado") }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "AEMET no respondió", e)
        null
    }

    /** null = el aire no llegó a tiempo o falló; la previsión sale igual (H3 del 005). */
    private suspend fun fetchAir(position: LatLon): AirQuality? = try {
        // Con tope y llamada cancelable: la previsión no espera nunca más de lo que ya espera a AEMET.
        withTimeoutOrNull(AIR_TIMEOUT_MS) { air.fetch(position) }
            ?: null.also { Log.w(TAG, "El aire tarda demasiado") }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "El aire no respondió", e)
        null
    }

    /**
     * Fuera de España no hay avisos. Si AEMET falló, siguen los guardados del mismo sitio
     * (activeWarning ya descarta los caducados), con su fuente solo si el sitio no se ha movido: si se ha movido,
     * esos avisos no se daran por buenos para la posición nueva en el refresco siguiente.
     */
    private fun WeatherSnapshot.withWarnings(fresh: WarningFetch?, previous: WeatherSnapshot?): WeatherSnapshot = when {
        place.countryCode != "ES" -> copy(warnings = emptyList(), warningsFetchedAt = null, warningsSource = null)
        fresh != null -> copy(
            warnings = fresh.warnings,
            warningsFetchedAt = nowSeconds(),
            warningsSource = fresh.source,
            warningsByExact = fresh.byExact,
        )
        previous != null && previous.place.name == place.name && previous.place.countryCode == place.countryCode ->
            copy(
                warnings = previous.warnings,
                warningsFetchedAt = previous.warningsFetchedAt,
                warningsSource = previous.warningsSource.takeIf { previous.place.position == place.position },
                warningsByExact = previous.warningsByExact,
            )
        else -> copy(warnings = emptyList(), warningsFetchedAt = null, warningsSource = null)
    }

    private companion object {
        const val TAG = "WeatherRepository"
        const val AEMET_TIMEOUT_MS = 30_000L
        const val AIR_TIMEOUT_MS = 15_000L

        /** Lo que se espera a AEMET y al aire antes de repintar el widget con la previsión sola (029). */
        const val SLOW_AFTER_MS = 3_000L

        /** Edad que se le admite a una posición que el móvil ya tenga (029): en la app, poca, o al llegar a otro sitio saldría el de antes. */
        const val APP_POSITION_AGE_MS = 60_000L
        const val BACKGROUND_POSITION_AGE_MS = 15 * 60_000L
    }
}
