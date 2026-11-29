package com.trastealabs.tiempo.data

import com.trastealabs.tiempo.domain.SavedPlaces
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Lee y escribe `saved_places.json`, la lista de sitios guardados (006). Como SnapshotStore: escritura atómica y un
 * solo escritor (SavedPlacesRepository con su Mutex). Sin fichero: lista vacía.
 *
 * 024: antes, un fichero que no se podía leer daba una lista vacía que se guardaba en memoria, y el siguiente sitio
 * guardado pisaba los demás. Ahora:
 * - Un fallo del disco **no** es una lista vacía para quien escribe: [readOrNull] da `null`, [write] se niega y nada se
 *   guarda en memoria, así que la siguiente lectura lo vuelve a intentar.
 * - Un fichero roto (JSON que no se entiende) no se arregla solo esperando: se aparta como `saved_places.json.roto`
 *   (solo el último; nada sale del móvil) y se sigue con la lista vacía, para que se pueda volver a guardar sitios.
 *   Si no se puede apartar, se trata como un fallo del disco.
 */
class SavedPlacesStore(private val file: File, private val io: CoroutineDispatcher = Dispatchers.IO) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = MutableStateFlow<SavedPlaces?>(null)
    private val diskLock = Mutex()

    val state: Flow<SavedPlaces> = flow {
        read()
        emitAll(cache.filterNotNull())
    }

    /** Lo que se enseña: lo guardado o, si no se pudo leer, una lista vacía (que no se guarda en ningún sitio). */
    suspend fun read(): SavedPlaces = readOrNull() ?: SavedPlaces()

    /** Lo guardado; `null` si el fichero está y no se pudo leer. Quien va a escribir parte de aquí, nunca de [read]. */
    suspend fun readOrNull(): SavedPlaces? {
        cache.value?.let { return it }
        // Una lectura de disco cada vez: dos a la vez apartarían dos veces el mismo fichero roto.
        return diskLock.withLock {
            cache.value ?: readFromDisk()?.also { cache.compareAndSet(null, it) }?.let { cache.value ?: it }
        }
    }

    /** Lanza [UnreadableSavedPlaces] si lo de disco no se ha podido leer: escribir encima perdería la lista. */
    suspend fun write(s: SavedPlaces) {
        if (readOrNull() == null) throw UnreadableSavedPlaces()
        // Disco y memoria a la vez, aunque se cancele (024).
        withContext(NonCancellable + io) {
            AtomicFile.write(file, json.encodeToString(SavedPlaces.serializer(), s))
            cache.value = s
        }
    }

    private suspend fun readFromDisk(): SavedPlaces? = withContext(io) {
        val text = try {
            if (!file.exists()) return@withContext SavedPlaces()
            file.readText()
        } catch (e: IOException) {
            return@withContext null
        }
        try {
            json.decodeFromString(SavedPlaces.serializer(), text)
        } catch (e: SerializationException) {
            setAside()
        } catch (e: IllegalArgumentException) {
            setAside()
        }
    }

    /** Aparta el fichero roto y da la lista vacía; `null` si no se pudo apartar (entonces no se escribe encima). */
    private fun setAside(): SavedPlaces? {
        val aside = File(file.path + ".roto")
        if (aside.exists() && !aside.delete()) return null
        return if (file.renameTo(aside)) SavedPlaces() else null
    }
}

/** `saved_places.json` está y no se pudo leer: no se escribe encima (024). */
class UnreadableSavedPlaces : IOException("saved_places.json no se pudo leer; no se escribe encima")
