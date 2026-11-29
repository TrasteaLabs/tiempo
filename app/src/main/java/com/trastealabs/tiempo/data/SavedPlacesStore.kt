package com.trastealabs.tiempo.data

import com.trastealabs.tiempo.domain.SavedPlaces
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
 * Lee y escribe `saved_places.json`, la lista de sitios guardados (006). Como SnapshotStore: escritura atómica y un
 * solo escritor (SavedPlacesRepository con su Mutex). Sin fichero: lista vacía.
 *
 * 024: un fichero que está y no se puede leer (roto, o un fallo del disco) **no** es una lista vacía para quien escribe:
 * [readOrNull] da `null`, [write] se niega y nada se guarda en memoria, así que la siguiente lectura lo vuelve a intentar.
 * Antes, la lista vacía se guardaba en memoria y el siguiente sitio guardado pisaba los demás.
 */
class SavedPlacesStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = MutableStateFlow<SavedPlaces?>(null)

    val state: Flow<SavedPlaces> = flow {
        read()
        emitAll(cache.filterNotNull())
    }

    /** Lo que se enseña: lo guardado o, si no se pudo leer, una lista vacía (que no se guarda en ningún sitio). */
    suspend fun read(): SavedPlaces = readOrNull() ?: SavedPlaces()

    /** Lo guardado; `null` si el fichero está y no se pudo leer. Quien va a escribir parte de aquí, nunca de [read]. */
    suspend fun readOrNull(): SavedPlaces? {
        cache.value?.let { return it }
        val fromDisk = readFromDisk() ?: return null
        cache.compareAndSet(null, fromDisk)
        return cache.value ?: fromDisk
    }

    /** Lanza [UnreadableSavedPlaces] si lo de disco no se ha podido leer: escribir encima perdería la lista. */
    suspend fun write(s: SavedPlaces) {
        if (readOrNull() == null) throw UnreadableSavedPlaces()
        // Disco y memoria a la vez, aunque se cancele (024).
        withContext(NonCancellable + Dispatchers.IO) {
            AtomicFile.write(file, json.encodeToString(SavedPlaces.serializer(), s))
            cache.value = s
        }
    }

    private suspend fun readFromDisk(): SavedPlaces? = withContext(Dispatchers.IO) {
        try {
            if (!file.exists()) SavedPlaces() else json.decodeFromString(SavedPlaces.serializer(), file.readText())
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        } catch (e: IOException) {
            null
        }
    }
}

/** `saved_places.json` está y no se pudo leer: no se escribe encima (024). */
class UnreadableSavedPlaces : IOException("saved_places.json no se pudo leer; no se escribe encima")
