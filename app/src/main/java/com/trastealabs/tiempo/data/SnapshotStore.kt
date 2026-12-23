package com.trastealabs.tiempo.data

import com.trastealabs.tiempo.domain.StoredState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Lee y escribe `snapshot.json`, la única fuente de verdad (C6). La escritura es atómica
 * (fichero temporal + renombrar) para que nadie lea nunca un fichero a medias.
 * El que escribe tiene que ser uno solo; de eso se encarga WeatherRepository con su Mutex.
 */
class SnapshotStore(private val file: File, private val io: CoroutineDispatcher = Dispatchers.IO) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = MutableStateFlow<StoredState?>(null)

    val state: Flow<StoredState> = flow {
        // 029: si el disco no dejó leer, se enseña vacío pero no se recuerda: la siguiente lectura lo vuelve a intentar.
        if (readOrNull() == null) emit(EMPTY)
        emitAll(cache.filterNotNull())
    }

    /** Lo que se enseña: lo guardado o, si no se pudo leer, sin datos (que no se guarda en ningún sitio). */
    suspend fun read(): StoredState = readOrNull() ?: EMPTY

    /**
     * Lo guardado; `null` si el fichero está y el disco no dejó leerlo (029). Entonces no se sabe qué hay: quien solo quiere
     * apuntar un intento fallido no debe escribir, o pisaría una previsión buena con una vacía.
     */
    suspend fun readOrNull(): StoredState? {
        cache.value?.let { return it }
        val fromDisk = readFromDisk() ?: return cache.value
        cache.compareAndSet(null, fromDisk)
        return cache.value ?: fromDisk
    }

    /** Disco y memoria a la vez (024): cancelado a medias, el disco tendría lo nuevo y la memoria lo de antes. */
    suspend fun write(s: StoredState) {
        withContext(NonCancellable + io) {
            AtomicFile.write(file, json.encodeToString(StoredState.serializer(), s))
            cache.value = s
        }
    }

    /** Sin fichero o ilegible por su formato, vacío; `null` si falló el disco. */
    private suspend fun readFromDisk(): StoredState? = withContext(io) {
        try {
            if (!file.exists()) EMPTY else json.decodeFromString(StoredState.serializer(), file.readText())
        } catch (e: SerializationException) {
            EMPTY
        } catch (e: IllegalArgumentException) {
            EMPTY
        } catch (e: IOException) {
            null
        }
    }

    private companion object {
        val EMPTY = StoredState(snapshot = null, lastAttemptFailed = false)
    }
}
