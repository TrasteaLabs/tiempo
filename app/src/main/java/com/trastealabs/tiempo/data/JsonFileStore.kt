package com.trastealabs.tiempo.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Un dato en un fichero JSON, con su copia en memoria (029: lo que tenían repetido la previsión, la fiabilidad y el parte).
 * La escritura es atómica (fichero temporal + renombrar) para que nadie lea nunca un fichero a medias. El que escribe tiene
 * que ser uno solo; de eso se encarga cada repositorio con su Mutex. Un fichero ausente o roto por su formato es [empty].
 */
abstract class JsonFileStore<T>(
    private val file: File,
    private val serializer: KSerializer<T>,
    private val empty: T,
    private val io: CoroutineDispatcher,
) {
    /** Lo leído, aunque sea «no hay nada»: así lo vacío también se recuerda y no se vuelve al disco cada vez. */
    protected data class Loaded<T>(val value: T)

    /** `null` = aún sin leer. */
    private val cache = MutableStateFlow<Loaded<T>?>(null)

    val state: Flow<T> = flow {
        // 029: si el disco no dejó leer, se enseña vacío pero no se recuerda: la siguiente lectura lo vuelve a intentar.
        if (load() == null) emit(empty)
        emitAll(cache.filterNotNull().map { it.value })
    }

    /** Lo que se enseña: lo guardado o, si no se pudo leer, vacío (que no se guarda en ningún sitio). */
    suspend fun read(): T = load().let { if (it == null) empty else it.value }

    /** Disco y memoria a la vez (024): cancelado a medias, el disco tendría lo nuevo y la memoria lo de antes. */
    suspend fun write(value: T) {
        withContext(NonCancellable + io) {
            AtomicFile.write(file, json.encodeToString(serializer, value))
            cache.value = Loaded(value)
        }
    }

    /** Lo guardado; `null` si el fichero está y el disco no dejó leerlo (029): entonces no se sabe qué hay. */
    protected suspend fun load(): Loaded<T>? {
        cache.value?.let { return it }
        val fromDisk = readFromDisk() ?: return cache.value
        cache.compareAndSet(null, fromDisk)
        return cache.value ?: fromDisk
    }

    private suspend fun readFromDisk(): Loaded<T>? = withContext(io) {
        try {
            Loaded(if (!file.exists()) empty else json.decodeFromString(serializer, file.readText()))
        } catch (e: SerializationException) {
            Loaded(empty)
        } catch (e: IllegalArgumentException) {
            Loaded(empty)
        } catch (e: IOException) {
            null
        }
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
