package com.trastealabs.tiempo.data

import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.domain.LatLon
import com.trastealabs.tiempo.domain.WarningLevel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.IOException

class AemetClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: AemetClient

    private fun rss() = javaClass.getResource("/aemet_rss.xml")!!.readText()
        .replace("{BASE}", server.url("").toString().trimEnd('/'))

    private fun tarGz() = Buffer().write(javaClass.getResource("/aemet_avisos.tar.gz")!!.readBytes())

    @Before fun setUp() {
        server = MockWebServer().apply { start() }
        client = AemetClient(OkHttpClient(), server.url("/rss/CAP_AFAE_RSS.xml").toString())
    }

    @After fun tearDown() = server.shutdown()

    @Test fun `un tope corta la descarga de verdad, sin esperar a que acabe (024)`() = runBlocking {
        // El tar.gz no llega nunca: con execute() el tope de 300 ms no cortaba y la llamada esperaba los 10 s de lectura.
        server.enqueue(MockResponse().setBody(rss()))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val started = System.nanoTime()
        val result = withTimeoutOrNull(300) { client.fetch(TestData.place.position, null) }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertNull(result)
        assertTrue("tardó $elapsedMs ms", elapsedMs < 3_000)
    }

    @Test fun `RSS y tar gz dan solo los avisos cuyo poligono contiene el punto`() = runTest {
        server.enqueue(MockResponse().setBody(rss()))
        server.enqueue(MockResponse().setBody(tarGz()))

        val warnings = client.fetchFor(TestData.place.position)

        assertEquals(listOf("tormentas"), warnings.map { it.phenomenon })
        assertEquals(WarningLevel.ORANGE, warnings.single().level)
        assertEquals("Llanura de Ejemplo", warnings.single().areaName)
        assertEquals("/rss/CAP_AFAE_RSS.xml", server.takeRequest().path)
        assertEquals(
            "/documentos_d/eltiempo/prediccion/avisos/cap/Z_CAP_C_LEMM_20250610093000_AFAE.tar.gz",
            server.takeRequest().path,
        )
    }

    @Test fun `en la costa cuenta la posicion exacta, aunque la redondeada caiga fuera de la zona (029)`() = runTest {
        server.enqueue(MockResponse().setBody(rss()))
        server.enqueue(MockResponse().setBody(tarGz()))
        server.enqueue(MockResponse().setBody(rss()))
        // La zona inventada acaba en 43,5 de latitud: 43,4951 está dentro y, redondeada, 43,50 cae ya fuera.
        val exact = LatLon(43.4951, -8.0)
        val rounded = exact.rounded()
        assertEquals(LatLon(43.5, -8.0), rounded)

        val fetch = client.fetch(rounded, null, exact)
        assertEquals(listOf("lluvias"), fetch.warnings.map { it.phenomenon })

        // Lo guardado se sigue comparando con la redondeada: mismo sitio y mismo tar.gz, no se vuelve a bajar.
        val again = client.fetch(rounded, KnownWarnings(fetch.source!!, rounded, fetch.warnings, fetch.byExact), LatLon(43.4969, -8.0))
        assertEquals(fetch.warnings, again.warnings)
        assertTrue(again.byExact)
        assertEquals(3, server.requestCount)
    }

    @Test fun `el segundo plano miro con la redondeada y la app, con la exacta, encuentra el aviso (029)`() = runTest {
        repeat(2) {
            server.enqueue(MockResponse().setBody(rss()))
            server.enqueue(MockResponse().setBody(tarGz()))
        }
        server.enqueue(MockResponse().setBody(rss()))
        val exact = LatLon(43.4951, -8.0)
        val rounded = exact.rounded()
        val background = client.fetch(rounded, null)
        assertEquals(emptyList<Any>(), background.warnings)

        val open = client.fetch(rounded, KnownWarnings(background.source!!, rounded, background.warnings, background.byExact), exact)
        assertEquals(listOf("lluvias"), open.warnings.map { it.phenomenon })
        assertFalse("es el mismo fichero de AEMET", open.news)

        // Y el siguiente refresco de fondo, con la redondeada, no lo vuelve a perder.
        val later = client.fetch(rounded, KnownWarnings(open.source!!, rounded, open.warnings, open.byExact))
        assertEquals(open.warnings, later.warnings)
        assertTrue(later.byExact)
    }

    @Test fun `con la redondeada sola, ese mismo punto se quedaria sin aviso (029)`() = runTest {
        server.enqueue(MockResponse().setBody(rss()))
        server.enqueue(MockResponse().setBody(tarGz()))
        assertEquals(emptyList<Any>(), client.fetchFor(LatLon(43.5, -8.0)))
    }

    @Test fun `en la otra zona salen los suyos`() = runTest {
        server.enqueue(MockResponse().setBody(rss()))
        server.enqueue(MockResponse().setBody(tarGz()))

        val warnings = client.fetchFor(LatLon(43.2, -8.0))

        assertEquals(listOf("lluvias"), warnings.map { it.phenomenon })
        assertEquals("Costa Lejana", warnings.single().areaName)
    }

    @Test fun `la peticion a AEMET no lleva la ubicacion (C9)`() = runTest {
        server.enqueue(MockResponse().setBody(rss()))
        server.enqueue(MockResponse().setBody(tarGz()))
        client.fetchFor(TestData.place.position)
        repeat(2) {
            val url = server.takeRequest().requestUrl!!
            assertTrue(url.query == null)
        }
    }

    @Test fun `si AEMET falla se lanza el error para que lo trate quien llama`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503))
        try {
            client.fetchFor(TestData.place.position)
            fail("debería fallar")
        } catch (_: IOException) {
        }
    }

    @Test fun `un RSS sin enlace al tar gz es un fallo`() = runTest {
        server.enqueue(MockResponse().setBody("<rss><channel><item><title>Otra cosa</title></item></channel></rss>"))
        try {
            client.fetchFor(TestData.place.position)
            fail("debería fallar")
        } catch (_: IOException) {
        }
    }

    @Test fun `fetch sin conocido da los mismos avisos que fetchFor, con la fuente y los bytes de red`() = runTest {
        server.enqueue(MockResponse().setBody(rss()))
        server.enqueue(MockResponse().setBody(tarGz()))

        val fetch = client.fetch(TestData.place.position, null)

        assertEquals(listOf("tormentas"), fetch.warnings.map { it.phenomenon })
        assertTrue(fetch.news)
        assertTrue(fetch.source!!.endsWith("/Z_CAP_C_LEMM_20250610093000_AFAE.tar.gz"))
        assertTrue(fetch.bytes > 0)
        repeat(2) { assertTrue(server.takeRequest().requestUrl!!.query == null) }
    }
}
