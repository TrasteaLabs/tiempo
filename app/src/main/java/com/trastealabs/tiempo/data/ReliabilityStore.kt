package com.trastealabs.tiempo.data

import com.trastealabs.tiempo.domain.StoredReliability
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File

/** `reliability.json`, aparte de `snapshot.json` para que el widget no se entere (H7). La escribe ReliabilityRepository. */
class ReliabilityStore(file: File, io: CoroutineDispatcher = Dispatchers.IO) :
    JsonFileStore<StoredReliability>(file, StoredReliability.serializer(), StoredReliability(), io)
