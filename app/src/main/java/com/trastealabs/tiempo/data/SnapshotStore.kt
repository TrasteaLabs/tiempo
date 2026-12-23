package com.trastealabs.tiempo.data

import com.trastealabs.tiempo.domain.StoredState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File

/** `snapshot.json`, la única fuente de verdad (C6). La escribe WeatherRepository. */
class SnapshotStore(file: File, io: CoroutineDispatcher = Dispatchers.IO) :
    JsonFileStore<StoredState>(file, StoredState.serializer(), StoredState(snapshot = null, lastAttemptFailed = false), io) {
    /**
     * Lo guardado; `null` si el fichero está y el disco no dejó leerlo (029). Entonces quien solo quiere apuntar un intento
     * fallido no debe escribir, o pisaría una previsión buena con una vacía.
     */
    suspend fun readOrNull(): StoredState? = load()?.value
}
