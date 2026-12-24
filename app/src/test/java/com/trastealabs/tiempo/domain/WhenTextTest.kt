package com.trastealabs.tiempo.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** 024: las horas y fechas se dicen igual en toda la app: «07:30», «8/6», «hoy a las 10:15». */
class WhenTextTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) = ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toEpochSecond()
    private val now = at(2025, 6, 10, 10, 20)

    @Test fun `la hora lleva siempre dos cifras`() {
        assertEquals("07:30", clockOf(7 * 60 + 30))
        assertEquals("00:05", clockOf(5))
        assertEquals("23:59", clockOf(23 * 60 + 59))
    }

    @Test fun `la fecha corta va sin ceros delante`() {
        assertEquals("8/6", shortDate(LocalDate.of(2025, 6, 8)))
        assertEquals("24/11", shortDate(LocalDate.of(2025, 11, 24)))
    }

    @Test fun `hoy, ayer y otro dia`() {
        assertEquals("hoy a las 09:05", whenText(at(2025, 6, 10, 9, 5), now, zone))
        assertEquals("ayer a las 22:40", whenText(at(2025, 6, 9, 22, 40), now, zone))
        assertEquals("el 8/6 a las 09:00", whenText(at(2025, 6, 8, 9, 0), now, zone))
        assertEquals("09:05", shortWhen(at(2025, 6, 10, 9, 5), now, zone))
        assertEquals("ayer 22:40", shortWhen(at(2025, 6, 9, 22, 40), now, zone))
        assertEquals("8/6 09:00", shortWhen(at(2025, 6, 8, 9, 0), now, zone))
    }

    @Test fun `pasada la medianoche lo de antes de las doce ya es ayer`() {
        val justAfter = at(2025, 6, 11, 0, 5)
        assertEquals("ayer a las 23:55", whenText(at(2025, 6, 10, 23, 55), justAfter, zone))
        assertEquals("hoy a las 00:01", whenText(at(2025, 6, 11, 0, 1), justAfter, zone))
    }

    @Test fun `el dia se cuenta en la zona del sitio`() {
        // 23:30 en Madrid ya es el día siguiente en Tokio.
        val tokyo = ZoneId.of("Asia/Tokyo")
        assertEquals("hoy a las 06:30", whenText(at(2025, 6, 9, 23, 30), now, tokyo))
    }

    // ---------- 024: un solo formato para cada cifra ----------

    @Test fun `el porcentaje lleva espacio y el rango una raya`() {
        assertEquals("40 %", percentText(40))
        assertEquals("40 %", com.trastealabs.tiempo.ui.theme.percent(40))
        assertEquals("–", com.trastealabs.tiempo.ui.theme.percent(null))
        assertEquals("40–70 %", tidyPercent("40%-70%"))
        assertEquals("10–40 %", tidyPercent("10% - 40%"))
        assertEquals("más del 70 %", tidyPercent("más del 70%"))
        assertEquals("Sin dato", tidyPercent("Sin dato"))
    }

    @Test fun `los mm con decimal solo si lo tienen`() {
        assertEquals("3,2 mm", mmText(3.2))
        assertEquals("3 mm", mmText(3.04))
        assertEquals("0 mm", mmText(0.0))
        assertEquals(mmText(1.25), com.trastealabs.tiempo.ui.theme.millimetres(1.25))
    }

    @Test fun `la maxima nunca es menor que la cifra grande ni la minima mayor`() {
        val day = DayPoint("2025-06-10", 21.0, 9.0, 0, 0.0)
        assertEquals(22 to 9, shownMaxMin(day, 22.3))
        assertEquals(21 to 9, shownMaxMin(day, 15.0))
        assertEquals(-3 to -5, shownMaxMin(DayPoint("2025-06-10", -3.0, -3.4, 0, 0.0), -5.1))
    }

    // 024: el título del aviso no deja la «h» sola en la línea de abajo.
    @Test fun `la cifra y su unidad van con espacio duro`() {
        assertEquals("Lluvias de 40 mm en 1 h", keepUnitsTogether("Lluvias de 40 mm en 1 h"))
        assertEquals("Rachas de 70 km/h", keepUnitsTogether("Rachas de 70 km/h"))
        assertEquals("Máximas de 39 °C", keepUnitsTogether("Máximas de 39 °C"))
        // AEMET pasa el fenómeno a minúsculas: «°c» también.
        assertEquals("temperaturas máximas de 39 °c", keepUnitsTogether("temperaturas máximas de 39 °c"))
        assertEquals("Costeros: olas de 3 m", keepUnitsTogether("Costeros: olas de 3 m"))
        // Una palabra que empieza como una unidad no se pega: «2 horas», «5 metros».
        assertEquals("En 2 horas y 5 metros", keepUnitsTogether("En 2 horas y 5 metros"))
    }

    @Test fun `el final de un tramo no repite el dia (031)`() {
        assertEquals("20:31", shortUntil(at(2025, 6, 9, 17, 1), at(2025, 6, 9, 20, 31), now, zone))
        assertEquals(clockAt(now, zone), shortUntil(at(2025, 6, 9, 21, 31), now, now, zone))
    }
}
