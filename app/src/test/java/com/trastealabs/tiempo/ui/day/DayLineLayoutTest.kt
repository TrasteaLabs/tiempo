package com.trastealabs.tiempo.ui.day

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 024: «ahora» en la línea del día no se sale por la izquierda ni se monta sobre las horas. */
class DayLineLayoutTest {
    @Test fun `ahora va a la izquierda de la raya si cabe`() {
        assertEquals(60f, nowLabelLeft(lineX = 100f, labelWidth = 36f, gap = 4f), 0f)
    }

    @Test fun `antes de la una se pasa a la derecha de la raya`() {
        // A las 00:30 la raya está a 10 px del borde: a la izquierda empezaría en −30.
        assertEquals(14f, nowLabelLeft(lineX = 10f, labelWidth = 36f, gap = 4f), 0f)
    }

    @Test fun `una hora que pisa ahora se calla`() {
        // «ahora» de 260 a 296 y «12» centrado en 300 (de 292 a 308): se pisan.
        assertTrue(overlaps(260f, 296f, 292f, 308f, pad = 3f))
        // «18» de 442 a 458: lejos.
        assertFalse(overlaps(260f, 296f, 442f, 458f, pad = 3f))
        // Juntos sin pisarse, pero a menos del margen: también se calla.
        assertTrue(overlaps(260f, 296f, 298f, 314f, pad = 3f))
    }
}
