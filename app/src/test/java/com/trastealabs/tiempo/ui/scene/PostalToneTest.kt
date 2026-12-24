package com.trastealabs.tiempo.ui.scene

import com.trastealabs.tiempo.domain.Sky
import com.trastealabs.tiempo.ui.theme.OnPostal
import com.trastealabs.tiempo.widget.WidgetBackdrop
import com.trastealabs.tiempo.widget.WidgetInk
import com.trastealabs.tiempo.widget.contrast
import com.trastealabs.tiempo.widget.over
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 031 (SIT-02) · El color de las postales de día: uno por tiempo, distinto, y con la letra blanca legible en todas. */
class PostalToneTest {
    private val paints = Sky.entries.flatMap { sky -> listOf(8, 24, 33, 41).map { postalPaint(sky, it) } }.distinct()

    @Test fun `el texto secundario llega a 4,5 en el peor punto, en el movil, con letra grande y en la tablet`() {
        for (p in paints) for ((w, h) in listOf(379f to 112f, 379f to 148f, 320f to 112f, 379f to 280f, 608f to 148f)) {
            for (i in 0..60) for (j in 0..30) {
                val bg = p.colorAt(w * i / 60, h * j / 30, w, h)
                val r = contrast(over(0xFFFFFFFF.toInt(), bg, OnPostal.Secondary.alpha), bg)
                assertTrue("$p ${w}×$h: $r", r >= 4.5f)
            }
        }
    }

    @Test fun `despejado, lluvia, tormenta y calor son los del widget, y siempre con letra blanca`() {
        assertEquals(WidgetBackdrop.CLEAR_MILD, postalPaint(Sky.CLEAR, 24))
        assertEquals(WidgetBackdrop.SCORCHING, postalPaint(Sky.CLEAR, 40))
        assertEquals(WidgetBackdrop.RAIN, postalPaint(Sky.DRIZZLE, 12))
        assertEquals(WidgetBackdrop.STORM, postalPaint(Sky.STORM, 12))
        assertTrue(paints.filterIsInstance<WidgetBackdrop>().all { it.ink == WidgetInk.LIGHT })
    }

    @Test fun `nublado, niebla, nieve, lluvia y tormenta se distinguen de un vistazo`() {
        val grey = listOf(Sky.CLOUDY, Sky.FOG, Sky.SNOW, Sky.RAIN, Sky.STORM).map { postalPaint(it, 10) }
        for (i in grey.indices) for (j in i + 1 until grey.size) {
            val a = grey[i].colorAt(190f, 56f, 379f, 112f)
            val b = grey[j].colorAt(190f, 56f, 379f, 112f)
            val d = listOf(16, 8, 0).sumOf { abs(((a shr it) and 0xFF) - ((b shr it) and 0xFF)) }
            assertTrue("${grey[i]} y ${grey[j]}: $d", d >= 30)
        }
    }
}
