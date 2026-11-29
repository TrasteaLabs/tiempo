package com.trastealabs.tiempo.data

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * La petición, cancelable de verdad (024, como ya hacía `AirQualityClient`): si se cancela la corrutina (vence un
 * `withTimeout`, se cancela el trabajo), se corta la llamada en vez de seguir bajando. Con `execute()` dentro de
 * `withTimeoutOrNull` el tope no cortaba nada: el hilo seguía bloqueado hasta que acababa la descarga.
 *
 * [read] lee la respuesta en el hilo de OkHttp (y la cierra al acabar); lo que lance llega a quien llama.
 */
internal suspend fun <T> OkHttpClient.fetch(request: Request, read: (Response) -> T): T =
    suspendCancellableCoroutine { cont ->
        val call = newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = cont.resumeWithException(e)

            override fun onResponse(call: Call, response: Response) {
                val result = try {
                    response.use(read)
                } catch (e: Exception) {
                    cont.resumeWithException(e)
                    return
                }
                cont.resume(result)
            }
        })
    }
