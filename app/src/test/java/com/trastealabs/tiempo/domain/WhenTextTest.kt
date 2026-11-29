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
}
