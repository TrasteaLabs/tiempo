package com.trastealabs.tiempo.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.domain.AiProvider
import com.trastealabs.tiempo.domain.AiReport
import com.trastealabs.tiempo.domain.Sky
import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.WIDGET_MAX
import com.trastealabs.tiempo.domain.Warning
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.domain.WeatherSnapshot
import com.trastealabs.tiempo.domain.reportFacts
import com.trastealabs.tiempo.ui.theme.weatherIcon
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Lo que pinta el 4×2 (010, P3), sin dibujar nada. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetFrameTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val now = TestData.at(2025, 6, 10, 10, 20)
    private val snapshot = TestData.snapshot(now, currentC = 12.0)
    private val state = StoredState(snapshot, lastAttemptFailed = false)

    private fun frame(s: StoredState = state, at: Long = now, layout: WidgetLayout = WidgetLayout.LARGE) = widgetFrame(s, layout, at, context)

    private fun warning(level: WarningLevel, phenomenon: String, expires: Long = now + 3600) =
        Warning("a-$phenomenon", level, phenomenon, "Llanura de Ejemplo", now - 3600, expires, null, "", null, now - 7200)

    private fun withWarnings(vararg w: Warning) = StoredState(snapshot.copy(warnings = w.toList()), false)

    @Test fun `el fondo es el del cielo de ahora y sin datos el de sin datos (026)`() {
        assertEquals(widgetBackdrop(state, now), frame().backdrop)
        assertEquals(WidgetBackdrop.CLOUDY, frame().backdrop) // TestData: código 3, nublado
        assertEquals(LOADING_BACKDROP, frame(StoredState(null, false)).backdrop)
        WidgetLayout.entries.forEach { assertEquals(frame().backdrop, frame(layout = it).backdrop) }
    }

    // ---------- 025 · los próximos días (el de días) ----------

    @Test fun `el de dias empieza manana, con el dia corto, el icono, max y min y la lluvia de la lista de la app (025)`() {
        val f = frame(layout = WidgetLayout.TALL)
        // El 10-6-2025 es martes: los días, de miércoles a martes, siete como mucho.
        assertEquals(listOf("Mié", "Jue", "Vie", "Sáb", "Dom", "Lun", "Mar"), f.days.map { it.label })
        assertEquals("miércoles", f.days[0].spoken)
        assertEquals("19°", f.days[0].max) // TestData: 18 + i y 9 + i
        assertEquals("10°", f.days[0].min)
        assertTrue(f.days.all { it.icon != 0 })
        assertEquals("30 %", f.days[0].rain)
        // Los demás tamaños no los calculan.
        for (layout in listOf(WidgetLayout.SMALL, WidgetLayout.MEDIUM, WidgetLayout.LARGE)) assertTrue(frame(layout = layout).days.isEmpty())
    }

    @Test fun `los dias cruzan el cambio de mes y una lluvia por debajo del umbral no sale (025)`() {
        val endOfMonth = TestData.at(2025, 6, 28, 10, 0) // sábado
        val s = TestData.snapshot(endOfMonth).let { snap ->
            snap.copy(daily = snap.daily.mapIndexed { i, d -> if (i == 2) d.copy(precipProbabilityMax = 19) else d })
        }
        val f = frame(StoredState(s, false), at = endOfMonth, layout = WidgetLayout.TALL)
        assertEquals(listOf("Dom", "Lun", "Mar", "Mié"), f.days.take(4).map { it.label })
        assertNull(f.days[1].rain) // lunes 30: 19 %
    }

    @Test fun `con pocos dias guardados salen los que hay, y con el dato de ayer no sale hoy como proximo (025)`() {
        val short = snapshot.copy(daily = snapshot.daily.take(3)) // hoy, mañana y pasado
        assertEquals(listOf("Mié", "Jue"), frame(StoredState(short, false), layout = WidgetLayout.TALL).days.map { it.label })
        val old = TestData.snapshot(TestData.at(2025, 6, 9, 20, 0))
        assertEquals("Mié", frame(StoredState(old, true), layout = WidgetLayout.TALL).days.first().label)
        assertTrue(frame(StoredState(null, false), layout = WidgetLayout.TALL).days.isEmpty())
    }

    @Test fun `la lluvia gana a la frase de la IA, y sin lluvia va la frase (025)`() {
        val wet = snapshot.copy(hourly = snapshot.hourly.map { if (it.time in now + 3 * 3600..now + 5 * 3600) it.copy(precipMm = 2.0, weatherCode = 61) else it })
        val withRain = widgetFrame(StoredState(wet, false), WidgetLayout.LARGE, now, context, "Sol toda la mañana")
        assertEquals("Lluvia a las 14:00", withRain.rain?.text)
        assertNull(withRain.phrase)
        val dry = widgetFrame(StoredState(snapshot, false), WidgetLayout.LARGE, now, context, "Sol toda la mañana")
        assertNull(dry.rain)
        assertEquals("Sol toda la mañana", dry.phrase)
    }

    @Test fun `en el 4x1 las horas no llevan porcentaje, ni en la pantalla ni en TalkBack (025)`() {
        val f = frame(layout = WidgetLayout.MEDIUM)
        assertTrue(f.hours.all { it.rain == null })
        assertFalse(widgetDescription(f, context, hoursShown = 3).contains("de lluvia"))
    }

    @Test fun `TalkBack lee los dias que se ven (025)`() {
        val d = widgetDescription(frame(layout = WidgetLayout.TALL), context, hoursShown = 0, daysShown = 2)
        assertTrue(d, d.contains(". Próximos días: miércoles, máxima 19° y mínima 10°, 30 % de lluvia; jueves,"))
        assertFalse(d, d.contains("viernes"))
    }

    @Test fun `sin datos no hay sitio y la foto es la de nubes`() {
        val f = frame(StoredState(null, false))
        assertNull(f.place)
        assertTrue(f.hours.isEmpty())
        assertNull(f.warning)
        assertNull(f.age)
        assertNull(f.moonPhase)
        assertEquals("Abre la app para empezar", widgetDescription(f, context))
    }

    @Test fun `las horas empiezan en la siguiente, sin Ahora, con icono, temperatura y lluvia desde el 20 por ciento (025)`() {
        val f = frame()
        assertEquals(listOf("11:00", "12:00", "13:00", "14:00", "15:00", "16:00", "17:00", "18:00"), f.hours.map { it.label })
        assertEquals("10°", f.hours[0].temp)
        assertTrue(f.hours.all { it.icon != 0 })
        assertEquals("20 %", f.hours[0].rain) // TestData: 20 % en todas las horas
        assertEquals("Villa Ejemplo", f.place)
        assertEquals("12°", f.temp)
        assertEquals("18°", f.max)
        assertEquals("9°", f.min)
        assertEquals("Máx 18° · Mín 9°", f.range)
        assertEquals("Nublado", f.skyText)
    }

    @Test fun `por debajo del 20 por ciento la hora no lleva lluvia`() {
        val dry = snapshot.copy(hourly = snapshot.hourly.map { it.copy(precipProbability = 19) })
        assertTrue(frame(StoredState(dry, false)).hours.all { it.rain == null })
        val none = snapshot.copy(hourly = snapshot.hourly.map { it.copy(precipProbability = null) })
        assertTrue(frame(StoredState(none, false)).hours.all { it.rain == null })
        val full = snapshot.copy(hourly = snapshot.hourly.map { it.copy(precipProbability = 100) })
        assertTrue(frame(StoredState(full, false)).hours.all { it.rain == "100 %" })
    }

    @Test fun `el 4x1 lleva horas y el pequeno ninguna`() {
        assertEquals("11:00", frame(layout = WidgetLayout.MEDIUM).hours.first().label)
        assertTrue(frame(layout = WidgetLayout.SMALL).hours.isEmpty())
    }

    @Test fun `la maxima nunca por debajo de la cifra de ahora, como la cabecera (025, N1)`() {
        val hot = StoredState(TestData.snapshot(now, currentC = 21.6), false) // máxima del día 18
        val f = frame(hot)
        assertEquals("22°", f.temp)
        assertEquals("22°", f.max)
        assertEquals("Máx 22° · Mín 9°", f.range)
        val cold = frame(StoredState(TestData.snapshot(now, currentC = 4.0), false))
        assertEquals("4°", cold.min)
    }

    @Test fun `la edad del dato, y sin conexion vieja`() {
        assertEquals(WidgetAge(DataTime("10:20", "de las 10:20"), false), frame().age)
        val offline = StoredState(TestData.snapshot(now, fetchedAt = TestData.at(2025, 6, 10, 8, 15)), true)
        assertEquals(WidgetAge(DataTime("08:15", "de las 08:15"), true), frame(offline).age)
    }

    @Test fun `con varios avisos sale el mas grave, con su hora de fin si el fenomeno es corto`() {
        val s = withWarnings(
            warning(WarningLevel.YELLOW, "viento"),
            warning(WarningLevel.RED, "tormentas", expires = TestData.at(2025, 6, 10, 21, 0)),
            warning(WarningLevel.ORANGE, "lluvias"),
        )
        assertEquals("Tormentas · hasta las 21:00", frame(s).warning!!.text)
        assertEquals(WarningLevel.RED, frame(s).warning!!.level)
        assertEquals("Tormentas · hasta las 21:00", frame(s, layout = WidgetLayout.TALL).warning!!.text)
        assertEquals("Tormentas", frame(s, layout = WidgetLayout.MEDIUM).warning!!.text)
    }

    @Test fun `un fenomeno largo va solo, y un aviso que acaba otro dia tambien`() {
        val long = withWarnings(warning(WarningLevel.ORANGE, "temperaturas máximas", expires = TestData.at(2025, 6, 10, 20, 0)))
        assertEquals("Temperaturas máximas", frame(long).warning!!.text)
        val tomorrow = withWarnings(warning(WarningLevel.ORANGE, "tormentas", expires = TestData.at(2025, 6, 11, 6, 0)))
        assertEquals("Tormentas", frame(tomorrow).warning!!.text)
    }

    @Test fun `con aviso y sin conexion estan las dos cosas (025, hallazgo 1)`() {
        val both = StoredState(snapshot.copy(warnings = listOf(warning(WarningLevel.RED, "tormentas"))), lastAttemptFailed = true)
        for (layout in WidgetLayout.entries) {
            val f = frame(both, layout = layout)
            assertEquals(layout.name, WarningLevel.RED, f.warning!!.level)
            assertTrue(layout.name, f.age!!.stale)
            val d = widgetDescription(f, context)
            assertTrue("$layout: $d", d.contains("Aviso rojo: Tormentas") && d.endsWith("Sin conexión, datos de las 10:20"))
        }
    }

    @Test fun `la luna real solo va en la noche despejada, en lugar del icono, y donde se aprecia (031)`() {
        val night = TestData.at(2025, 6, 10, 23, 30)
        fun at(code: Int, phase: Double, layout: WidgetLayout): WidgetFrame {
            val s = TestData.snapshot(night).let { s ->
                s.copy(current = s.current.copy(weatherCode = code, isDay = false), daily = s.daily.map { it.copy(moonPhase = phase) })
            }
            return frame(StoredState(s, false), at = night, layout = layout)
        }
        for (layout in listOf(WidgetLayout.SMALL, WidgetLayout.LARGE, WidgetLayout.TALL)) {
            assertEquals(layout.name, 0.3, at(0, 0.3, layout).moonPhase!!, 0.0)
            // Con nubes el icono ya trae su creciente, y con luna nueva no se vería nada: en los dos casos, el icono.
            for (code in listOf(2, 3, 45, 61, 73, 95)) assertNull("$layout $code", at(code, 0.3, layout).moonPhase)
            assertNull(layout.name, at(0, 0.02, layout).moonPhase)
        }
        // En el 4×1, a 18 dp no se aprecia la fase: el creciente de siempre.
        assertNull(at(0, 0.3, WidgetLayout.MEDIUM).moonPhase)
        assertNull(frame().moonPhase)
    }

    @Test fun `pasada la medianoche el max y min son los del dia nuevo`() {
        val late = TestData.at(2025, 6, 10, 23, 59)
        val after = TestData.at(2025, 6, 11, 0, 1)
        val f = frame(StoredState(TestData.snapshot(late), false), at = after)
        assertEquals("19°", f.max)
        assertEquals("10°", f.min)
    }

    @Test fun `menos 5 y 44 grados`() {
        assertEquals("−5°", frame(StoredState(TestData.snapshot(now, currentC = -5.0), false)).temp)
        val hot = TestData.at(2025, 6, 10, 15, 0)
        val f = frame(StoredState(TestData.snapshot(hot, currentC = 44.0), false), at = hot)
        assertEquals("44°", f.temp)
        assertEquals(widgetBackdrop(StoredState(TestData.snapshot(hot, currentC = 44.0), false), hot), f.backdrop)
    }

    @Test fun `la descripcion dice sitio, temperatura, cielo, max y min, horas, el aviso y la edad`() {
        val s = withWarnings(warning(WarningLevel.ORANGE, "tormentas", expires = TestData.at(2025, 6, 10, 21, 0)))
        assertEquals(
            "Villa Ejemplo, 12°, Nublado, máxima 18° y mínima 9°. Próximas horas: 11:00, 10° y 20 % de lluvia; 12:00, 10° y 20 % de lluvia" +
                ". Aviso naranja: Tormentas hasta las 21:00. Datos de las 10:20",
            widgetDescription(frame(s), context, hoursShown = 2),
        )
        assertEquals("Villa Ejemplo, 12°, Nublado, máxima 18° y mínima 9°. Datos de las 10:20", widgetDescription(frame(), context, hoursShown = 0))
        val offline = StoredState(TestData.snapshot(now, fetchedAt = TestData.at(2025, 6, 10, 8, 15)), true)
        assertTrue(widgetDescription(frame(offline), context).endsWith("Sin conexión, datos de las 08:15"))
        // Reciente, la hora solo donde se ve (4×2 y el de días).
        assertFalse(widgetDescription(frame(layout = WidgetLayout.MEDIUM), context).contains("Datos de las"))
        assertTrue(widgetDescription(frame(layout = WidgetLayout.TALL), context).endsWith("Datos de las 10:20"))
    }

    @Test fun `el aviso se llama igual en todos los tamanos y TalkBack lo lee entero (025, hallazgos 8 y 9)`() {
        val s = withWarnings(warning(WarningLevel.ORANGE, "temperaturas máximas", expires = TestData.at(2025, 6, 10, 20, 0)))
        for (layout in WidgetLayout.entries) {
            assertEquals(layout.name, "Temperaturas máximas", frame(s, layout = layout).warning!!.text)
            assertTrue(layout.name, widgetDescription(frame(s, layout = layout), context).contains("Aviso naranja: Temperaturas máximas"))
        }
    }

    @Test fun `sin datos, todos los tamanos piden abrir la app con el fondo de sin datos`() {
        for (layout in WidgetLayout.entries) {
            val f = widgetFrame(StoredState(null, false), layout, now, context)
            assertNull(f.place)
            assertEquals(LOADING_BACKDROP, f.backdrop)
            assertEquals("Abre la app para empezar", widgetDescription(f, context))
        }
    }

    // ---------- 018 P3: la frase del parte ----------

    private fun reportOf(
        at: Long = now, snapshot: WeatherSnapshot = this.snapshot, widget: String? = "Sol toda la tarde; mañana, nubes", shift: Int = 0,
    ): AiReport {
        val basis = reportFacts(snapshot, at, ZoneId.of(snapshot.zoneId))!!.basis
        return AiReport(at, AiProvider.CLAUDE, basis.copy(maxC = basis.maxC + shift), today = "Hoy…", widget = widget)
    }

    @Test fun `la frase solo entra en el 4x2`() {
        val phrase = "Sol toda la tarde; mañana, nubes"
        assertEquals(phrase, widgetFrame(state, WidgetLayout.LARGE, now, context, phrase).phrase)
        assertNull(widgetFrame(state, WidgetLayout.MEDIUM, now, context, phrase).phrase)
        assertNull(widgetFrame(state, WidgetLayout.SMALL, now, context, phrase).phrase)
        assertEquals(phrase, widgetFrame(state, WidgetLayout.TALL, now, context, phrase).phrase)
        assertNull(frame().phrase)
        // Sin datos tampoco, aunque la pidan.
        assertNull(widgetFrame(StoredState(null, false), WidgetLayout.LARGE, now, context, phrase).phrase)
    }

    @Test fun `un parte de hoy con frase la da, tal cual`() {
        assertEquals("Sol toda la tarde; mañana, nubes", widgetPhrase(state, reportOf(), now))
    }

    @Test fun `sin parte, sin frase, en blanco o de mas de 55 caracteres no hay frase`() {
        assertNull(widgetPhrase(state, null, now))
        assertNull(widgetPhrase(state, reportOf(widget = null), now)) // parte viejo, de antes de este encargo
        assertNull(widgetPhrase(state, reportOf(widget = ""), now))
        assertNull(widgetPhrase(state, reportOf(widget = "   "), now))
        assertNull(widgetPhrase(state, reportOf(widget = "x".repeat(WIDGET_MAX + 1)), now))
        assertEquals("x".repeat(WIDGET_MAX), widgetPhrase(state, reportOf(widget = "x".repeat(WIDGET_MAX)), now))
    }

    @Test fun `sin snapshot no hay frase`() {
        assertNull(widgetPhrase(StoredState(null, false), reportOf(), now))
    }

    @Test fun `un parte de ayer no se ve pasada la medianoche local`() {
        val late = TestData.at(2025, 6, 10, 23, 30)
        val s = StoredState(TestData.snapshot(late), false)
        val report = reportOf(late, s.snapshot!!)
        assertEquals("Sol toda la tarde; mañana, nubes", widgetPhrase(s, report, late))
        val after = TestData.at(2025, 6, 11, 0, 1)
        assertNull(widgetPhrase(s, report, after))
        val frameAfter = widgetFrame(s, WidgetLayout.LARGE, after, context, widgetPhrase(s, report, after))
        assertNull(frameAfter.phrase)
    }

    @Test fun `un parte con la prevision cambiada de verdad no se ve`() {
        assertNull(widgetPhrase(state, reportOf(shift = 3), now))
        assertEquals("Sol toda la tarde; mañana, nubes", widgetPhrase(state, reportOf(shift = 0), now))
    }

    @Test fun `datos sin horas por delante no dan frase`() {
        val old = TestData.at(2025, 6, 20, 10, 0)
        assertNull(widgetPhrase(state, reportOf(), old))
    }

    @Test fun `TalkBack lee la frase entre el cielo y el aviso, y sin frase la descripcion es la de siempre`() {
        val f = widgetFrame(state, WidgetLayout.LARGE, now, context, "Sol toda la tarde; mañana, nubes")
        assertEquals(
            "Villa Ejemplo, 12°, Nublado, máxima 18° y mínima 9°. Sol toda la tarde; mañana, nubes. Datos de las 10:20",
            widgetDescription(f, context, hoursShown = 0),
        )
        assertEquals("Villa Ejemplo, 12°, Nublado, máxima 18° y mínima 9°. Datos de las 10:20", widgetDescription(frame(), context, hoursShown = 0))
        val m = widgetFrame(state, WidgetLayout.MEDIUM, now, context, "Sol toda la tarde; mañana, nubes")
        assertEquals(widgetDescription(frame(layout = WidgetLayout.MEDIUM), context), widgetDescription(m, context))
    }

    // ---------- 031 ----------

    @Test fun `la hora se ve como 11 h y TalkBack sigue leyendo 11 00 (031)`() {
        val h = frame().hours.first()
        assertEquals("11 h", h.shown)
        assertEquals("11:00", h.label)
        assertEquals("00 h", h.copy(label = "00:00").shown)
        // Una zona a media hora lleva la hora entera.
        assertEquals("11:30", h.copy(label = "11:30").shown)
        assertTrue(widgetDescription(frame(), context, hoursShown = 1).contains("11:00"))
    }

    @Test fun `el icono de la lluvia sale del episodio y no de leer el texto (031, C11)`() {
        fun wet(code: Int) = snapshot.copy(hourly = snapshot.hourly.map { if (it.time in now + 3 * 3600..now + 5 * 3600) it.copy(precipMm = 2.0, weatherCode = code) else it })
        val rain = frame(StoredState(wet(61), false))
        val snow = frame(StoredState(wet(73), false))
        assertEquals(weatherIcon(Sky.RAIN, true), rain.rainIcon)
        assertEquals(weatherIcon(Sky.SNOW, true), snow.rainIcon)
        assertTrue(snow.rain!!.snow && !rain.rain!!.snow)
        // El icono grande es el del cielo de ahora (nublado), no el de la lluvia que viene.
        assertEquals(weatherIcon(Sky.CLOUDY, true), rain.skyIcon)
    }

    @Test fun `el nombre corto del aviso es una palabra entera y TalkBack dice el oficial (031, W07)`() {
        val names = mapOf(
            "Temperaturas máximas" to "Calor", "Temperaturas mínimas" to "Frío", "Fenómenos costeros" to "Costa",
            "Polvo en suspensión" to "Polvo", "Acumulación de nieve en 24 h" to "Nieve", "Tormentas" to "Tormentas", "Rissagas" to "Rissagas",
        )
        names.forEach { (official, short) -> assertEquals(official, short, shortPhenomenon(official)) }
        val f = frame(withWarnings(warning(WarningLevel.RED, "temperaturas máximas")), layout = WidgetLayout.MEDIUM)
        assertEquals(listOf("Calor"), f.warning!!.shorter)
        assertTrue(widgetDescription(f, context).contains("Aviso rojo: Temperaturas máximas"))
        // El corto con hora de fin se queda antes sin la hora que sin su nombre.
        val storm = frame(withWarnings(warning(WarningLevel.RED, "tormentas", expires = TestData.at(2025, 6, 10, 21, 0))))
        assertEquals(listOf("Tormentas"), storm.warning!!.shorter)
    }
}
