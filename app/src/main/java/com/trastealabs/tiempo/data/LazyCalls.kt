package com.trastealabs.tiempo.data

import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Un cliente de red que no se crea hasta la primera petición (029). Montar OkHttp carga los certificados del sistema, y
 * antes pasaba en el hilo principal en cada arranque del proceso, también cuando solo despertaba el widget. Las peticiones
 * ya salen en segundo plano, así que lo paga quien descarga.
 */
class LazyCalls(create: () -> OkHttpClient) : Call.Factory {
    private val client by lazy(create)

    override fun newCall(request: Request): Call = client.newCall(request)
}
