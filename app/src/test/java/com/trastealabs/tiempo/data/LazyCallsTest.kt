package com.trastealabs.tiempo.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Test

/** 029 (REN-14): el cliente de red no se monta al arrancar, solo al pedir algo, y una sola vez. */
class LazyCallsTest {
    @Test fun `no crea el cliente hasta la primera peticion y lo reutiliza`() {
        var created = 0
        val calls = LazyCalls { created++; OkHttpClient() }
        OpenMeteoClient(calls)
        assertEquals(0, created)
        val request = Request.Builder().url("http://localhost/").build()
        calls.newCall(request)
        calls.newCall(request)
        assertEquals(1, created)
    }
}
