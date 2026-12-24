package com.trastealabs.tiempo.widget

import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.domain.CurrentConditions
import com.trastealabs.tiempo.domain.Sky
import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.WarningLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/** 026: la regla del fondo del widget y su contraste, sin Android. */
class WidgetBackdropTest {

    // ---------- la regla ----------

    @Test fun `cada cielo de dia tiene su fondo`() {
        val expected = mapOf(
            Sky.PARTLY_CLOUDY to WidgetBackdrop.PARTLY_CLOUDY,
            Sky.CLOUDY to WidgetBackdrop.CLOUDY,
            Sky.FOG to WidgetBackdrop.FOG,
            Sky.DRIZZLE to WidgetBackdrop.RAIN,
            Sky.RAIN to WidgetBackdrop.RAIN,
            Sky.STORM to WidgetBackdrop.STORM,
            Sky.SNOW to WidgetBackdrop.SNOW,
        )
        expected.forEach { (sky, b) -> assertEquals("$sky", b, widgetBackdropOf(sky, night = false, shownC = 15.0)) }
    }

    @Test fun `de noche, el despejado, el nublado, la niebla y la nieve llevan el suyo y los oscuros valen igual (031)`() {
        val own = mapOf(
            Sky.CLOUDY to WidgetBackdrop.NIGHT_CLOUDY, Sky.FOG to WidgetBackdrop.NIGHT_FOG, Sky.SNOW to WidgetBackdrop.NIGHT_SNOW,
        )
        Sky.entries.filter { it != Sky.CLEAR }.forEach { sky ->
            val day = widgetBackdropOf(sky, night = false, shownC = 15.0)
            assertEquals("$sky", own[sky] ?: day, widgetBackdropOf(sky, night = true, shownC = 15.0))
        }
        listOf(-5.0, 15.0, 25.0, 33.0, 41.0).forEach { c ->
            assertEquals("$c", WidgetBackdrop.NIGHT_CLEAR, widgetBackdropOf(Sky.CLEAR, night = true, shownC = c))
        }
    }

    @Test fun `de noche nunca hay una placa clara (031, W06)`() {
        for (sky in Sky.entries) {
            val b = widgetBackdropOf(sky, night = true, shownC = 15.0)
            assertEquals("$sky", WidgetInk.LIGHT, b.ink)
            // El punto más claro, por debajo del 15 % de luz (el nublado de día pasa del 45 %).
            assertTrue("$sky: ${luminance(backdropExtremes(b).first())}", luminance(backdropExtremes(b).first()) < 0.15f)
        }
    }

    @Test fun `el despejado de dia va por los escalones de la app, con la temperatura que se ve`() {
        val cases = listOf(
            -12.0 to WidgetBackdrop.CLEAR_COOL, 19.0 to WidgetBackdrop.CLEAR_COOL, 19.49 to WidgetBackdrop.CLEAR_COOL,
            19.5 to WidgetBackdrop.CLEAR_MILD, 20.0 to WidgetBackdrop.CLEAR_MILD, 29.4 to WidgetBackdrop.CLEAR_MILD,
            29.5 to WidgetBackdrop.CLEAR_HOT, 30.0 to WidgetBackdrop.CLEAR_HOT, 37.4 to WidgetBackdrop.CLEAR_HOT,
            37.5 to WidgetBackdrop.SCORCHING, 38.0 to WidgetBackdrop.SCORCHING, 45.0 to WidgetBackdrop.SCORCHING,
        )
        cases.forEach { (c, b) -> assertEquals("$c", b, widgetBackdropOf(Sky.CLEAR, night = false, shownC = c)) }
    }

    @Test fun `sin cielo, el de sin datos`() {
        assertEquals(LOADING_BACKDROP, widgetBackdropOf(null, night = false, shownC = 0.0))
        assertEquals(LOADING_BACKDROP, widgetBackdrop(StoredState(null, false), TestData.at(2025, 6, 10, 10)))
    }

    @Test fun `con lo guardado, el cielo y la noche de ahora`() {
        val now = TestData.at(2025, 6, 10, 23)
        val base = TestData.snapshot(now, currentC = 24.0)
        fun state(code: Int, isDay: Boolean) = StoredState(base.copy(current = CurrentConditions(24.0, 22.0, code, isDay)), false)
        assertEquals(WidgetBackdrop.NIGHT_CLEAR, widgetBackdrop(state(0, false), now))
        assertEquals(WidgetBackdrop.CLEAR_MILD, widgetBackdrop(state(0, true), now))
        assertEquals(WidgetBackdrop.NIGHT_FOG, widgetBackdrop(state(45, false), now))
        assertEquals(WidgetBackdrop.STORM, widgetBackdrop(state(95, true), now))
    }

    @Test fun `claras con tinta oscura, oscuras con tinta clara`() {
        val dark = WidgetBackdrop.entries.filter { it.ink == WidgetInk.DARK }.toSet()
        assertEquals(setOf(WidgetBackdrop.CLOUDY, WidgetBackdrop.FOG, WidgetBackdrop.SNOW), dark)
    }

    // ---------- contraste ----------

    @Test fun `cada rol de texto llega a 4,5 en el peor punto de cada fondo, y el principal a 5`() {
        for (b in WidgetBackdrop.entries) for (bg in backdropExtremes(b)) {
            val ink = b.ink
            val primary = contrast(over(ink.color, bg, ink.primary), bg)
            val secondary = contrast(over(ink.color, bg, ink.secondary), bg)
            assertTrue("$b principal $primary", primary >= 5f)
            assertTrue("$b secundario $secondary", secondary >= 4.5f)
        }
    }

    @Test fun `en todos los tamanos el peor punto es el mismo de la medida`() {
        for (b in WidgetBackdrop.entries) for ((w, h) in listOf(152f to 82f, 328f to 90f, 328f to 146f, 328f to 280f)) {
            for (bg in backdropExtremes(b, w, h)) {
                assertTrue("$b $w×$h", contrast(over(b.ink.color, bg, b.ink.secondary), bg) >= 4.5f)
            }
        }
    }

    @Test fun `el texto de Sin conexion y de Abre la app llega a 4,5 sobre su pildora en cada fondo`() {
        for (b in WidgetBackdrop.entries) for (bg in backdropExtremes(b)) {
            val pill = over(b.ink.pill, bg)
            val r = contrast(over(b.ink.color, pill, b.ink.primary), pill)
            assertTrue("$b $r", r >= 4.5f)
        }
        // 031: la de «Abre la app» es blanca con la tinta oscura, y se distingue de su fondo.
        assertTrue(contrast(WidgetInk.DARK.color, 0xFFFFFFFF.toInt()) >= 4.5f)
        backdropExtremes(LOADING_BACKDROP).forEach { assertTrue(contrast(0xFFFFFFFF.toInt(), it) >= 3f) }
    }

    @Test fun `el texto de cada aviso llega a 4,5 sobre su pildora`() {
        for (l in WarningLevel.entries) for (b in WidgetBackdrop.entries) {
            assertTrue("$l $b", contrast(warningPillText(l, b), warningPill(l, b)) >= 4.5f)
        }
    }

    @Test fun `el rojo solo se da la vuelta en el fondo de 38 o mas (031, W07)`() {
        for (l in WarningLevel.entries) for (b in WidgetBackdrop.entries) {
            val flips = l == WarningLevel.RED && b == WidgetBackdrop.SCORCHING
            assertEquals("$l $b", flips, warningPill(l, b) != warningColor(l))
        }
        for (bg in backdropExtremes(WidgetBackdrop.SCORCHING)) assertTrue(contrast(warningPill(WarningLevel.RED, WidgetBackdrop.SCORCHING), bg) >= 4.5f)
    }

    @Test fun `cada pildora de aviso se distingue del fondo a 3, sola o con su borde`() {
        for (b in WidgetBackdrop.entries) for (l in WarningLevel.entries) {
            val pill = warningPill(l, b)
            val edge = if (needsRim(l, b)) over(b.ink.rim, pill) else pill
            for (bg in backdropExtremes(b)) assertTrue("$b $l", contrast(edge, bg) >= 3f)
        }
    }

    @Test fun `el amarillo lleva borde en la niebla y la nieve`() {
        assertTrue(needsRim(WarningLevel.YELLOW, WidgetBackdrop.FOG))
        assertTrue(needsRim(WarningLevel.YELLOW, WidgetBackdrop.SNOW))
    }

    // ---------- que se distingan ----------

    @Test fun `no hay dos fondos que se confundan`() {
        // La diferencia media punto a punto (en una rejilla de 9 × 5): un fondo que solo cambia en una esquina cuenta poco.
        fun dist(a: Int, c: Int): Float {
            fun d(s: Int) = (((a shr s) and 0xFF) - ((c shr s) and 0xFF)).toFloat()
            return sqrt(d(16) * d(16) + d(8) * d(8) + d(0) * d(0))
        }
        fun apart(a: WidgetBackdrop, b: WidgetBackdrop): Float {
            var sum = 0f
            for (i in 0..8) for (j in 0..4) {
                val x = 328f * i / 8
                val y = 146f * j / 4
                sum += dist(a.colorAt(x, y, 328f, 146f), b.colorAt(x, y, 328f, 146f))
            }
            return sum / 45
        }
        val all = WidgetBackdrop.entries
        val dimNights = listOf(WidgetBackdrop.NIGHT_CLOUDY, WidgetBackdrop.NIGHT_FOG, WidgetBackdrop.NIGHT_SNOW)
        for (i in all.indices) for (j in i + 1 until all.size) {
            val d = apart(all[i], all[j])
            // 031: las noches con nubes, niebla o nieve son oscuras las tres y se acercan entre ellas y a la lluvia; ahí lo
            // que distingue es el icono y la palabra, y solo se pide que no sean el mismo fondo.
            assertTrue("${all[i]} y ${all[j]}: $d", d >= if (all[i] in dimNights || all[j] in dimNights) 9f else 24f)
        }
    }

    @Test fun `colorAt es el degradado en las esquinas lejos del brillo`() {
        val b = WidgetBackdrop.RAIN
        assertEquals(0f, b.glowAt(0f, 146f, 328f, 146f), 0f)
        assertEquals(mix(b.top, b.bottom, GRADIENT_Y), b.colorAt(0f, 146f, 328f, 146f))
        assertEquals(0f, b.gradientAt(0f, 0f, 328f, 146f), 0f)
        assertEquals(1f, b.gradientAt(328f, 146f, 328f, 146f), 1e-6f)
    }
}
