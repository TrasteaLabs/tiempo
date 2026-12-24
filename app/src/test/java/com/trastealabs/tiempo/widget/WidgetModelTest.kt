package com.trastealabs.tiempo.widget

import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.domain.Place
import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.Warning
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.domain.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetModelTest {
    private val now = TestData.at(2025, 6, 10, 10, 20)
    private val hour = 3600L
    private val snapshot = TestData.snapshot(now, currentC = 12.0)

    private fun warning(level: WarningLevel, phenomenon: String, onset: Long = now - hour, expires: Long = now + hour) =
        Warning("$level$phenomenon", level, phenomenon, "Llanura de Ejemplo", onset, expires, null, "", null, now - hour)

    private fun state(
        warnings: List<Warning> = emptyList(),
        offline: Boolean = false,
        snapshot: WeatherSnapshot = this.snapshot,
    ) = StoredState(snapshot.copy(warnings = warnings), lastAttemptFailed = offline)

    // ---------- tamaño ----------

    @Test fun `los tamanos del OPPO y del Pixel`() {
        assertEquals(WidgetLayout.SMALL, widgetLayout(152f, 82f))
        assertEquals(WidgetLayout.MEDIUM, widgetLayout(313f, 82f))
        assertEquals(WidgetLayout.MEDIUM, widgetLayout(328f, 90f))
        assertEquals(WidgetLayout.MEDIUM, widgetLayout(396f, 117f)) // 4×1 del launcher de Pixel
        assertEquals(WidgetLayout.LARGE, widgetLayout(328f, 146f))
        assertEquals(WidgetLayout.LARGE, widgetLayout(335.33f, 158f)) // lo que da Glance al 4×2 del OPPO
        assertEquals(WidgetLayout.TALL, widgetLayout(328f, 210f))
    }

    @Test fun `los umbrales, justo a cada lado (025)`() {
        assertEquals(WidgetLayout.SMALL, widgetLayout(WIDGET_SMALL_BELOW - 0.1f, 300f))
        assertEquals(WidgetLayout.MEDIUM, widgetLayout(WIDGET_SMALL_BELOW, 82f))
        assertEquals(WidgetLayout.MEDIUM, widgetLayout(300f, WIDGET_MEDIUM_BELOW - 0.1f))
        assertEquals(WidgetLayout.LARGE, widgetLayout(300f, WIDGET_MEDIUM_BELOW))
        assertEquals(WidgetLayout.LARGE, widgetLayout(300f, WIDGET_TALL_FROM - 0.1f))
        assertEquals(WidgetLayout.TALL, widgetLayout(300f, WIDGET_TALL_FROM))
    }

    @Test fun `un 3x1 y un 3x2 ya no caen en el pequeno (025, N2)`() {
        assertEquals(WidgetLayout.MEDIUM, widgetLayout(235f, 82f))
        assertEquals(WidgetLayout.LARGE, widgetLayout(235f, 146f))
    }

    @Test fun `el umbral del de dias deja margen sobre el 4x2 de Glance y bajo un 4x3`() {
        assertTrue(WIDGET_TALL_FROM - 158f >= 25f)
        assertTrue(210f - WIDGET_TALL_FROM >= 15f)
    }

    // ---------- aviso ----------

    @Test fun `el aviso es el fenomeno entero y en mayuscula, igual en todos los tamanos (025)`() {
        val s = state(listOf(warning(WarningLevel.YELLOW, "temperaturas máximas")))
        assertEquals(WidgetWarning(WarningLevel.YELLOW, "Temperaturas máximas", "Temperaturas máximas", listOf("Calor")), widgetWarning(s, now))
    }

    @Test fun `con dos avisos sale el de activeWarning, el de mas nivel`() {
        val s = state(listOf(warning(WarningLevel.YELLOW, "vientos"), warning(WarningLevel.ORANGE, "tormentas", onset = now + 2 * hour, expires = now + 6 * hour)))
        assertEquals(WarningLevel.ORANGE, widgetWarning(s, now)!!.level)
    }

    @Test fun `un aviso caducado, fuera de Espana o sin datos no da aviso`() {
        assertNull(widgetWarning(state(listOf(warning(WarningLevel.RED, "tormentas", onset = now - 5 * hour, expires = now - hour))), now))
        val abroad = TestData.snapshot(now, place = Place("Ville Exemple", "FR", TestData.place.position))
        assertNull(widgetWarning(state(snapshot = abroad), now))
        assertNull(widgetWarning(StoredState(null, true), now))
    }

    // ---------- edad del dato ----------

    @Test fun `dato reciente, no es viejo`() {
        assertEquals(WidgetAge(DataTime("10:20", "de las 10:20"), stale = false), widgetAge(state(), now))
    }

    @Test fun `sin conexion es viejo, con la hora del dato`() {
        val s = state(offline = true, snapshot = TestData.snapshot(now, fetchedAt = TestData.at(2025, 6, 10, 8, 15)))
        assertEquals(WidgetAge(DataTime("08:15", "de las 08:15"), stale = true), widgetAge(s, now))
    }

    @Test fun `sin fallo apuntado, un dato de mas de hora y media es viejo (024)`() {
        assertTrue(widgetAge(state(snapshot = TestData.snapshot(now, fetchedAt = now - 6 * hour)), now)!!.stale)
        assertFalse(widgetAge(state(snapshot = TestData.snapshot(now, fetchedAt = now - WIDGET_STALE_S)), now)!!.stale)
        assertTrue(widgetAge(state(snapshot = TestData.snapshot(now, fetchedAt = now - WIDGET_STALE_S - 1)), now)!!.stale)
    }

    @Test fun `un dato del futuro (reloj corregido) no se da por bueno, con un minuto de margen (029)`() {
        assertTrue(widgetAge(state(snapshot = TestData.snapshot(now, fetchedAt = now + hour)), now)!!.stale)
        assertFalse(widgetAge(state(snapshot = TestData.snapshot(now, fetchedAt = now + 30)), now)!!.stale)
    }

    @Test fun `un aviso ya no tapa el dato viejo (025, hallazgo 1)`() {
        val s = state(listOf(warning(WarningLevel.RED, "lluvias")), snapshot = TestData.snapshot(now, fetchedAt = now - 6 * hour))
        assertEquals(WarningLevel.RED, widgetWarning(s, now)!!.level)
        assertTrue(widgetAge(s, now)!!.stale)
    }

    @Test fun `dataTime con las formas de la app, hoy, ayer, esta semana y mas atras (025)`() {
        val zone = TestData.zone
        assertEquals(DataTime("10:20", "de las 10:20"), dataTime(now, now, zone))
        assertEquals(DataTime("ayer 23:59", "de ayer, 23:59"), dataTime(TestData.at(2025, 6, 9, 23, 59), now, zone))
        // El 10-6-2025 es martes. Se ve con `shortWhen` de la app («7/6 09:00», sin «sáb» ni «sept») y se lee con `dayWord`.
        assertEquals(DataTime("7/6 09:00", "del sábado, 09:00"), dataTime(TestData.at(2025, 6, 7, 9, 0), now, zone))
        assertEquals(DataTime("1/6 09:00", "del 1 de junio, 09:00"), dataTime(TestData.at(2025, 6, 1, 9, 0), now, zone))
        val september = TestData.at(2025, 9, 30, 10, 0)
        assertEquals("28/9 18:10", dataTime(TestData.at(2025, 9, 28, 18, 10), september, zone).shown)
    }

    @Test fun `sin snapshot no hay edad`() {
        assertNull(widgetAge(StoredState(null, lastAttemptFailed = true), now))
    }
}
