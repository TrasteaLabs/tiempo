package com.trastealabs.tiempo.data

import com.trastealabs.tiempo.domain.AiReport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.builtins.nullable
import java.io.File

/**
 * `ai_report.json` (016), aparte de `snapshot.json` para que la previsión y el widget no se enteren. La escribe
 * ReportRepository. `null` es «sin parte», nunca un fallo.
 */
class ReportStore(file: File, io: CoroutineDispatcher = Dispatchers.IO) :
    JsonFileStore<AiReport?>(file, AiReport.serializer().nullable, empty = null, io)
