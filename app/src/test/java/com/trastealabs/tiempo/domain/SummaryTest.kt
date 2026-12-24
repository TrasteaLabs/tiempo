package com.trastealabs.tiempo.domain

import com.trastealabs.tiempo.TestData
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 009, H12: las frases del Resumen salen de reglas fijas, con `now` y la zona del dato. */
class SummaryTest {
    private val zone = TestData.zone
    private val now = TestData.at(2025, 6, 10, 10, 20) // martes

    /**
     * Previsión inventada: horas seguidas (instantes UTC) desde dos días antes de [now] hasta 11 días después, secas, a
     * 15 °C, cubierto y rachas de 20; [hour] cambia las que quiera. Días desde hoy, secos, 20/10 °C; [day] los cambia.
     */
    private fun snap(
        now: Long = this.now,
        fetchedAt: Long = now,
        currentC: Double = 10.0,
        day: (index: Int, DayPoint) -> DayPoint = { _, d -> d },
        hour: (ZonedDateTime, HourPoint) -> HourPoint = { _, h -> h },
    ): WeatherSnapshot {
        val start = Instant.ofEpochSecond(now).atZone(zone).toLocalDate().minusDays(2).atStartOfDay(zone)
        val hourly = (0 until 13 * 24).map { i ->
            val t = start.plusHours(i.toLong())
            hour(t, HourPoint(t.toEpochSecond(), 15.0, 10, 0.0, 3, true, windKmh = 10.0, windGustsKmh = 20.0))
        }
        val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val daily = (0 until 10).map { i -> day(i, DayPoint(today.plusDays(i.toLong()).toString(), 20.0, 10.0, 0, 0.0)) }
        return TestData.snapshot(now, currentC = currentC, fetchedAt = fetchedAt).copy(hourly = hourly, daily = daily)
    }

    private fun lines(s: WeatherSnapshot, at: Long = now) = summaryLines(s, at, zone)
    private fun texts(s: WeatherSnapshot, at: Long = now) = lines(s, at).map { it.text }

    /** Tarde de verano inventada: máxima de [top] a las 16:00 y mínima de 12° a las 06:00, todos los días. */
    private fun curve(top: Double) = { t: ZonedDateTime, h: HourPoint ->
        h.copy(temperatureC = if (t.hour in 6..16) 12 + (top - 12) * (t.hour - 6) / 10 else 12 + (top - 12) * ((30 - t.hour) % 24) / 14)
    }

    private fun ZonedDateTime.isAt(date: LocalDate, hours: IntRange) = toLocalDate() == date && hour in hours
    private val today = LocalDate.of(2025, 6, 10)
    private val tomorrow = today.plusDays(1)

    // ---------- 030 · la primera frase resuelve hoy y lo que viene ----------

    private val today1 = "Hoy, hasta 26° hacia las 16:00"

    @Test fun `un dia seco dice hasta cuando no llueve y la maxima de hoy con su hora`() {
        val s = snap(day = { i, d -> if (i == 3) d.copy(precipSumMm = 9.6, precipProbabilityMax = 85) else d }, hour = curve(26.0))
        assertEquals(listOf(SummaryLine(SummaryIcon.TODAY, "Sin lluvia hasta el viernes"), SummaryLine(null, today1)), lines(s))
        assertEquals(listOf("Sin lluvia en los próximos 10 días", today1), texts(snap(hour = curve(26.0))))
        // Un 20 % suelto antes del viernes no es lluvia (así está en la maqueta); llovizna o un 50 %, «casi».
        fun before(d1: (DayPoint) -> DayPoint) = texts(snap(day = { i, d -> if (i == 1) d1(d) else if (i == 3) d.copy(precipSumMm = 9.6) else d })).first()
        assertEquals("Sin lluvia hasta el viernes", before { it.copy(precipProbabilityMax = 20) })
        assertEquals("Casi sin lluvia hasta el viernes", before { it.copy(precipProbabilityMax = 50) })
        assertEquals("Casi sin lluvia hasta el viernes", before { it.copy(precipSumMm = 0.3) })
    }

    @Test fun `la lluvia de manana se dice desde hoy, con su hora`() {
        val soon = snap { t, h -> if (t.isAt(tomorrow, 8..9)) h.copy(precipMm = 0.6) else h }
        assertEquals(SummaryLine(SummaryIcon.TODAY, "Sin lluvia hasta mañana a las 08:00"), lines(soon).first())
        // Fuera de las 24 h también se sabe la hora.
        val late = snap(day = { i, d -> if (i == 1) d.copy(precipSumMm = 2.0) else d }) { t, h ->
            if (t.isAt(tomorrow, 20..21)) h.copy(precipMm = 1.0) else h
        }
        assertEquals("Sin lluvia hasta mañana a las 20:00", texts(late).first())
        val noHour = snap(day = { i, d -> if (i == 1) d.copy(precipSumMm = 2.0) else d })
        assertEquals("Sin lluvia hasta mañana", texts(noHour).first())
    }

    @Test fun `si lo que viene es nieve lo dice`() {
        val soon = snap { t, h -> if (t.isAt(tomorrow, 8..9)) h.copy(precipMm = 0.6, weatherCode = 73) else h }
        assertEquals("Sin nieve hasta mañana a las 08:00", texts(soon).first())
        val friday = snap(day = { i, d -> if (i == 3) d.copy(precipSumMm = 5.0) else d }) { t, h ->
            if (t.toLocalDate() == today.plusDays(3)) h.copy(weatherCode = 73) else h
        }
        assertEquals("Sin nieve hasta el viernes", texts(friday).first())
    }

    @Test fun `el dia dentro de una semana o mas lleva su numero`() {
        assertEquals("Sin lluvia hasta el jueves", texts(snap(day = { i, d -> if (i == 2) d.copy(precipSumMm = 3.0) else d })).first())
        assertEquals("Sin lluvia hasta el jueves 19", texts(snap(day = { i, d -> if (i == 9) d.copy(precipSumMm = 3.0) else d })).first())
        // Lo que llovió hoy ya no viene; menos de 1 mm no es «hasta el viernes».
        val little = snap(day = { i, d -> if (i == 0) d.copy(precipSumMm = 5.0) else if (i == 3) d.copy(precipSumMm = 0.8) else d })
        assertEquals("Casi sin lluvia en los próximos 10 días", texts(little).first())
    }

    @Test fun `sin ninguna hora desde ahora no hay frases (datos muy viejos)`() {
        val s = snap()
        assertEquals(emptyList<SummaryLine>(), lines(s, s.hourly.last().time + 7200))
    }

    @Test fun `sin datos de manana solo promete lo que sabe`() {
        val end = TestData.at(2025, 6, 11, 0)
        fun cutAtMidnight(s: WeatherSnapshot) = s.copy(hourly = s.hourly.filter { it.time < end }, daily = s.daily.take(1))
        assertEquals(listOf("Sin lluvia hasta el final de la previsión", today1), texts(cutAtMidnight(snap(hour = curve(26.0)))))
        // De noche, sin las horas del amanecer no hay mínima que dar.
        val night = TestData.at(2025, 6, 10, 21, 10)
        assertEquals(listOf("Sin lluvia hasta el final de la previsión"), texts(cutAtMidnight(snap(night, hour = curve(26.0))), night))
    }

    // ---------- 030 · calor y noche ----------

    @Test fun `con 35 grados o mas por delante manda el calor`() {
        val s = snap(day = { i, d -> if (i == 3) d.copy(precipSumMm = 9.6) else d }, hour = curve(43.0))
        assertEquals(
            listOf(SummaryLine(SummaryIcon.TODAY, "Hasta 43° hacia las 16:00"), SummaryLine(null, "Sin lluvia hasta el viernes")),
            lines(s),
        )
        assertEquals("Hasta 35° hacia las 16:00", texts(snap(hour = curve(34.6))).first())
        assertEquals(listOf("Sin lluvia en los próximos 10 días", "Hoy, hasta 34° hacia las 16:00"), texts(snap(hour = curve(34.4))))
        // Con lluvia hoy, primero la lluvia.
        val storm = snap { t, h -> curve(38.0)(t, h).let { if (t.isAt(today, 18..18)) it.copy(precipMm = 3.0, weatherCode = 95) else it } }
        assertEquals(listOf("Empieza a llover hoy a las 18:00", "Hoy, hasta 38° hacia las 16:00"), texts(storm))
    }

    @Test fun `pasada la maxima se habla de la noche`() {
        val afternoon = TestData.at(2025, 6, 10, 17, 20)
        assertEquals(
            listOf("Sin lluvia en los próximos 10 días", "Esta noche, mínima de 12°"),
            texts(snap(afternoon, hour = curve(26.0)), afternoon),
        )
        // Si ya hace más de lo que la previsión da para luego, tampoco «hasta 26°» bajo un 28°.
        assertEquals("Esta noche, mínima de 12°", texts(snap(currentC = 28.0, hour = curve(26.0)))[1])
    }

    @Test fun `desde las 20 manda la noche`() {
        val before = TestData.at(2025, 6, 10, 19, 59)
        assertEquals("Sin lluvia en los próximos 10 días", texts(snap(before, hour = curve(26.0)), before).first())
        val night = TestData.at(2025, 6, 10, 20, 0)
        val dry = snap(night, day = { i, d -> if (i == 3) d.copy(precipSumMm = 9.6) else d }, hour = curve(26.0))
        assertEquals(
            listOf(SummaryLine(SummaryIcon.TODAY, "Noche seca, mínima de 12°"), SummaryLine(null, "Sin lluvia hasta el viernes")),
            lines(dry, night),
        )
        val wet = snap(night) { t, h -> curve(26.0)(t, h).let { if (t.isAt(tomorrow, 2..3)) it.copy(precipMm = 1.0) else it } }
        assertEquals(listOf("Empieza a llover esta noche a las 02:00", "Mínima de 12°"), texts(wet, night))
        val maybe = snap(night) { t, h -> curve(26.0)(t, h).let { if (t.isAt(tomorrow, 2..3)) it.copy(precipProbability = 30) else it } }
        assertEquals(listOf("Puede caer algo de lluvia esta noche", "Mínima de 12°"), texts(maybe, night))
        // Lo de mañana a las 08:00 ya no es de la noche.
        val morning = snap(night) { t, h -> curve(26.0)(t, h).let { if (t.isAt(tomorrow, 8..9)) it.copy(precipMm = 1.0) else it } }
        assertEquals(listOf("Noche seca, mínima de 12°", "Sin lluvia hasta mañana a las 08:00"), texts(morning, night))
    }

    @Test fun `de noche, la helada hace de titular y no se repite la minima`() {
        val night = TestData.at(2025, 1, 10, 21, 0)
        val s = snap(night, currentC = 3.0) { t, h -> h.copy(temperatureC = if (t.hour in 5..7) -2.3 else 4.0) }
        assertEquals(
            listOf(SummaryLine(SummaryIcon.FROST, "Helada esta noche, −2°"), SummaryLine(null, "Sin lluvia en los próximos 10 días")),
            lines(s, night),
        )
    }

    @Test fun `ninguna frase repite el tanto por ciento ni los milimetros`() {
        val rainy = snap(day = { i, d -> d.copy(precipSumMm = 9.6, precipProbabilityMax = 85) }) { t, h -> if (t.hour in 14..18) h.copy(precipMm = 4.0, precipProbability = 85) else h }
        for (hour in 0..23) {
            val at = TestData.at(2025, 6, 10, hour, 20)
            assertTrue(texts(rainy, at).toString(), texts(rainy, at).none { "mm" in it || "%" in it })
        }
    }

    // ---------- 1 · lluvia lo que queda de hoy ----------

    @Test fun `empieza a llover hoy`() {
        val s = snap { t, h -> if (t.isAt(today, 16..18)) h.copy(precipMm = 2.0, weatherCode = 61) else h }
        assertEquals(SummaryLine(SummaryIcon.RAIN, "Empieza a llover hoy a las 16:00"), lines(s).first())
        val tonight = snap { t, h -> if (t.isAt(today, 22..22)) h.copy(precipMm = 0.5, weatherCode = 51) else h }
        assertEquals("Empieza a llover esta noche a las 22:00", texts(tonight).first())
        val snow = snap { t, h -> if (t.isAt(today, 18..19)) h.copy(precipMm = 0.8, weatherCode = 73) else h }
        assertEquals(SummaryLine(SummaryIcon.SNOW, "Empieza a nevar hoy a las 18:00"), lines(snow).first())
    }

    @Test fun `por debajo de 0,2 mm no cuenta como lluvia`() {
        val s = snap { t, h -> if (t.isAt(today, 16..18)) h.copy(precipMm = 0.1) else h }
        // Las 24 h la enseñan (desde 0,05 mm): tampoco «sin lluvia» (024).
        assertEquals("Puede caer algo de lluvia hoy", texts(s).first())
        val faint = snap { t, h -> if (t.isAt(today, 16..18)) h.copy(precipMm = 0.04) else h }
        assertEquals("Sin lluvia en los próximos 10 días", texts(faint).first())
    }

    @Test fun `llueve ahora y para`() {
        val s = snap { t, h -> if (t.isAt(today, 9..12)) h.copy(precipMm = 1.0, weatherCode = 61) else h }
        assertEquals(SummaryLine(SummaryIcon.RAIN_STOP, "Para de llover a las 13:00"), lines(s).first())
        val night = TestData.at(2025, 6, 10, 22, 30)
        val past = snap(night) { t, h ->
            if (t.isAt(today, 20..23) || t.isAt(tomorrow, 0..0)) h.copy(precipMm = 0.4, weatherCode = 61) else h
        }
        assertEquals("Lluvia hasta mañana a las 01:00", texts(past, night).first())
        val nine = TestData.at(2025, 6, 10, 21, 10)
        val midnight = snap(nine) { t, h -> if (t.isAt(today, 20..23)) h.copy(precipMm = 0.5, weatherCode = 61) else h }
        assertEquals("Para de llover a medianoche", texts(midnight, nine).first())
        val all = snap { _, h -> h.copy(precipMm = 1.0, weatherCode = 63) }
        assertEquals(SummaryLine(SummaryIcon.RAIN, "Lluvia todo el día"), lines(all).first())
        // Una hora seca suelta no es que pare: la gráfica enseña que sigue. Con tres seguidas, sí.
        fun wetHours(vararg hours: Int) = snap { t, h -> if (t.toLocalDate() == today && t.hour in hours) h.copy(precipMm = 0.5, weatherCode = 61) else h }
        assertEquals("Lluvia a ratos hasta las 17:00", texts(wetHours(10, 11, 13, 16)).first())
        assertEquals("Lluvia hasta las 17:00", soon(wetHours(10, 11, 13, 16)))
        assertEquals("Para de llover a las 12:00", texts(wetHours(10, 11, 15)).first())
        val onOff = snap { t, h -> if (t.hour % 2 == 0) h.copy(precipMm = 0.5, weatherCode = 73) else h }
        assertEquals("Nieve a ratos todo el día", texts(onOff).first())
    }

    @Test fun `030 con gotas o un 50 por ciento antes de la lluvia de mañana, casi`() {
        fun s(drops: (HourPoint) -> HourPoint) = snap { t, h ->
            if (t.isAt(tomorrow, 8..9)) h.copy(precipMm = 1.0, weatherCode = 61) else if (t.isAt(tomorrow, 1..7)) drops(h) else h
        }
        assertEquals("Casi sin lluvia hasta mañana a las 08:00", texts(s { it.copy(precipMm = 0.1) }).first())
        assertEquals("Casi sin lluvia hasta mañana a las 08:00", texts(s { it.copy(precipProbability = 60) }).first())
        assertEquals("Sin lluvia hasta mañana a las 08:00", texts(s { it.copy(precipProbability = 20) }).first())
        // También con las dos pasadas las 24 h.
        val far = snap(day = { i, d -> if (i == 1) d.copy(precipSumMm = 4.0) else d }) { t, h ->
            if (t.isAt(tomorrow, 20..21)) h.copy(precipMm = 2.0, weatherCode = 61) else if (t.isAt(tomorrow, 14..19)) h.copy(precipProbability = 60) else h
        }
        assertEquals("Casi sin lluvia hasta mañana a las 20:00", texts(far).first())
    }

    @Test fun `030 con la maxima ya pasada no se promete, y la minima de la noche es la de la noche`() {
        val afternoon = TestData.at(2025, 6, 10, 15, 20)
        // Tormenta que enfría: 6° a las 15:00, 20° a las 19:00 y 11° de madrugada, con 26° de máxima.
        val s = snap(afternoon, day = { i, d -> if (i == 0) d.copy(maxC = 26.0) else d }, currentC = 10.0) { t, h ->
            h.copy(temperatureC = if (t.isAt(today, 15..16)) 6.0 else if (t.isAt(today, 19..19)) 20.0 else if (t.isAt(tomorrow, 3..3)) 11.0 else 15.0)
        }
        assertEquals("Esta noche, mínima de 11°", texts(s, afternoon)[1])
    }

    // ---------- 025 · la línea corta del widget, con la misma regla ----------

    private fun soon(s: WeatherSnapshot, at: Long = now) = rainSoon(s, at, zone)?.text

    @Test fun `la linea corta del widget dice lo mismo que la regla 1, sin cantidad (025)`() {
        assertEquals("Lluvia a las 16:00", soon(snap { t, h -> if (t.isAt(today, 16..18)) h.copy(precipMm = 2.0, weatherCode = 61) else h }))
        assertEquals("Lluvia esta noche a las 22:00", soon(snap { t, h -> if (t.isAt(today, 22..22)) h.copy(precipMm = 0.5, weatherCode = 51) else h }))
        assertEquals("Lluvia mañana a las 08:00", soon(snap { t, h -> if (t.isAt(tomorrow, 8..9)) h.copy(precipMm = 0.6) else h }))
        assertEquals("Lluvia hasta las 13:00", soon(snap { t, h -> if (t.isAt(today, 9..12)) h.copy(precipMm = 1.0, weatherCode = 61) else h }))
        assertEquals("Lluvia todo el día", soon(snap { _, h -> h.copy(precipMm = 1.0, weatherCode = 63) }))
        assertEquals("Nieve a las 18:00", soon(snap { t, h -> if (t.isAt(today, 18..19)) h.copy(precipMm = 0.8, weatherCode = 73) else h }))
    }

    @Test fun `la linea corta tras la medianoche, a medianoche y al final de la prevision (025)`() {
        val late = TestData.at(2025, 6, 10, 22, 30)
        val pastMidnight = snap(late) { t, h -> if (t.isAt(today, 20..23) || t.isAt(tomorrow, 0..0)) h.copy(precipMm = 0.4, weatherCode = 61) else h }
        assertEquals("Lluvia hasta mañana a las 01:00", soon(pastMidnight, late))
        val nine = TestData.at(2025, 6, 10, 21, 10)
        assertEquals("Lluvia hasta medianoche", soon(snap(nine) { t, h -> if (t.isAt(today, 20..23)) h.copy(precipMm = 0.5, weatherCode = 61) else h }, nine))
        val all = snap { _, h -> h.copy(precipMm = 1.0, weatherCode = 63) }
        val nearEnd = all.hourly.last().time - 5 * 3600
        assertEquals("Lluvia hasta el final de la previsión", soon(all, nearEnd))
    }

    @Test fun `sin lluvia de 0,2 mm en 24 h, o sin horas, no hay linea corta (025)`() {
        assertNull(soon(snap()))
        assertNull(soon(snap { t, h -> if (t.isAt(today, 16..18)) h.copy(precipMm = 0.1) else h }))
        val s = snap()
        assertNull(soon(s, s.hourly.last().time + 7200))
        // Lluvia pasado mañana: fuera de las 24 h.
        assertNull(soon(snap { t, h -> if (t.isAt(tomorrow.plusDays(1), 12..14)) h.copy(precipMm = 3.0) else h }))
    }

    @Test fun `datos viejos - las horas pasadas no cuentan`() {
        // Llovió anoche y esta mañana a las 08:00; el dato es de ayer y ahora son las 10:20: nada que contar.
        val s = snap(fetchedAt = TestData.at(2025, 6, 9, 20)) { t, h ->
            if (t.isAt(today.minusDays(1), 21..23) || t.isAt(today, 8..8)) h.copy(precipMm = 3.0) else h
        }
        assertEquals("Sin lluvia en los próximos 10 días", texts(s).first())
    }

    @Test fun `con la prevision acabando pronto no dice todo el dia ni 10 dias`() {
        val end = TestData.at(2025, 6, 10, 20)
        val wet = snap { _, h -> h.copy(precipMm = 1.0) }.let { it.copy(hourly = it.hourly.filter { h -> h.time < end }) }
        assertEquals("Lluvia hasta el final de la previsión", texts(wet).first())
        // Datos viejos: quedan tres días de previsión desde hoy.
        val dry = snap().let { it.copy(daily = it.daily.take(3)) }
        assertEquals("Sin lluvia en los próximos 3 días", texts(dry).first())
    }

    // ---------- lo que además hay que saber ----------

    private fun has(s: WeatherSnapshot, line: SummaryLine) = assertTrue("${texts(s)}", line in lines(s))
    private fun quiet(s: WeatherSnapshot) = assertTrue("${lines(s)}", lines(s).all { it.icon == SummaryIcon.TODAY || it.icon == null })

    @Test fun `rachas desde 50 km h con la hora de la mayor`() {
        has(
            snap { t, h ->
                when {
                    t.isAt(today, 15..15) -> h.copy(windGustsKmh = 62.0)
                    t.isAt(today, 16..16) -> h.copy(windGustsKmh = 55.0)
                    else -> h
                }
            },
            SummaryLine(SummaryIcon.GUST, "Rachas de 62 km/h hoy hacia las 15:00"),
        )
        quiet(snap { t, h -> if (t.isAt(today, 15..15)) h.copy(windGustsKmh = 49.0) else h })
    }

    @Test fun `helada justo en 0 grados`() {
        has(snap { t, h -> if (t.isAt(tomorrow, 6..6)) h.copy(temperatureC = 0.0) else h }, SummaryLine(SummaryIcon.FROST, "Helada esta noche, 0°"))
        quiet(snap { t, h -> if (t.isAt(tomorrow, 6..6)) h.copy(temperatureC = 0.6) else h })
        has(snap { t, h -> if (t.isAt(tomorrow, 5..6)) h.copy(temperatureC = -2.3) else h }, SummaryLine(SummaryIcon.FROST, "Helada esta noche, −2°"))
        // El frío de mañana a mediodía no es helada de esta noche.
        quiet(snap { t, h -> if (t.isAt(tomorrow, 10..10)) h.copy(temperatureC = -1.0) else h })
    }

    @Test fun `niebla en las proximas 24 h`() {
        has(snap { t, h -> if (t.isAt(tomorrow, 7..8)) h.copy(weatherCode = 45) else h }, SummaryLine(SummaryIcon.FOG, "Niebla mañana hacia las 07:00"))
        has(snap { t, h -> if (t.isAt(today, 6..11)) h.copy(weatherCode = 48) else h }, SummaryLine(SummaryIcon.FOG, "Niebla hasta las 12:00"))
    }

    @Test fun `el cambio de manana, desde 3 grados y sin repetir la maxima`() {
        // 20,0 → 22,9: en pantalla 20° y 23°, 3° más; 20,0 → 22,4: 20° y 22°, no sale.
        has(snap(day = { i, d -> if (i == 1) d.copy(maxC = 22.9) else d }), SummaryLine(SummaryIcon.TEMP_UP, "Mañana, 3° más que hoy"))
        quiet(snap(day = { i, d -> if (i == 1) d.copy(maxC = 22.4) else d }))
        has(snap(day = { i, d -> if (i == 1) d.copy(maxC = 16.0) else d }), SummaryLine(SummaryIcon.TEMP_DOWN, "Mañana, 4° menos que hoy"))
    }

    // ---------- orden y tope ----------

    @Test fun `como mucho tres, y lo de peligro va antes que la maxima de hoy`() {
        val s = snap(day = { i, d -> if (i == 1) d.copy(maxC = 26.0) else d }) { t, h ->
            when {
                t.isAt(today, 18..18) -> h.copy(precipMm = 0.5, windGustsKmh = 70.0, temperatureC = 18.0)
                t.isAt(tomorrow, 4..4) -> h.copy(temperatureC = -1.0, weatherCode = 45)
                else -> h
            }
        }
        assertEquals(listOf(SummaryIcon.RAIN, SummaryIcon.GUST, SummaryIcon.FROST), lines(s).map { it.icon })
        // Con sitio, la segunda línea va pegada al titular.
        val windy = snap { t, h -> curve(26.0)(t, h).let { if (t.isAt(today, 18..18)) it.copy(windGustsKmh = 70.0) else it } }
        assertEquals(listOf(SummaryIcon.TODAY, null, SummaryIcon.GUST), lines(windy).map { it.icon })
    }

    // ---------- medianoche y cambio de hora ----------

    @Test fun `a medianoche, esta noche y manana dependen de now`() {
        val s = snap { t, h -> if (t.isAt(tomorrow, 1..1)) h.copy(precipMm = 0.5) else h }
        assertEquals("Empieza a llover esta noche a las 01:00", texts(s, TestData.at(2025, 6, 10, 23, 59)).first())
        assertEquals("Empieza a llover esta noche a las 01:00", texts(s, TestData.at(2025, 6, 11, 0, 1)).first())
        assertEquals("Sin lluvia hasta mañana a las 01:00", texts(s, TestData.at(2025, 6, 10, 10, 0)).first())
    }

    @Test fun `cambio de hora de marzo - la hora que se salta no existe`() {
        val at = TestData.at(2025, 3, 29, 23, 10) // la noche del último domingo de marzo
        val s = snap(at) { t, h -> if (t.isAt(LocalDate.of(2025, 3, 30), 3..4)) h.copy(precipMm = 0.6) else h }
        assertEquals("Empieza a llover esta noche a las 03:00", texts(s, at).first())
    }

    @Test fun `cambio de hora de octubre - la hora repetida cuenta dos veces`() {
        val at = TestData.at(2025, 10, 26, 0, 30)
        val day = LocalDate.of(2025, 10, 26)
        // De 00:00 a 02:59 locales: cuatro horas de verdad (las 02:00 salen dos veces); para a las 03:00.
        val s = snap(at) { t, h -> if (t.isAt(day, 0..2)) h.copy(precipMm = 1.0) else h }
        assertEquals(4, s.hourly.count { it.precipMm > 0 })
        assertEquals("Para de llover a las 03:00", texts(s, at).first())
    }

    // ---------- Resumen del día (P4) ----------

    @Test fun `resumen de hoy cuenta desde ahora`() {
        val s = snap { t, h -> if (t.isAt(today, 8..8) || t.isAt(today, 16..18)) h.copy(precipMm = 2.0) else h }
        assertEquals("Lluvia de 16:00 a 19:00 · 6 mm", daySummary(s, today.toString(), now, zone))
    }

    @Test fun `resumen con lluvia a ratos`() {
        val date = today.plusDays(2)
        // 024: un día entero dice la cifra de la lista (la del día), no lo que suman sus horas.
        val s = snap(day = { i, d -> if (i == 2) d.copy(precipSumMm = 3.0) else d }) { t, h -> if (t.isAt(date, 6..6) || t.isAt(date, 21..21)) h.copy(precipMm = 1.5) else h }
        assertEquals("Lluvia a ratos de 06:00 a 22:00 · 3 mm", daySummary(s, date.toString(), now, zone))
    }

    // 024: la lluvia que llega hasta la última hora acaba «a medianoche», no «a 00:00».
    @Test fun `resumen con lluvia hasta el final del dia dice medianoche`() {
        val date = today.plusDays(2)
        val s = snap(day = { i, d -> if (i == 2) d.copy(precipSumMm = 3.0) else d }) { t, h -> if (t.isAt(date, 6..6) || t.isAt(date, 23..23)) h.copy(precipMm = 1.5) else h }
        assertEquals("Lluvia a ratos de 06:00 a medianoche · 3 mm", daySummary(s, date.toString(), now, zone))
    }

    @Test fun `resumen de manana con lluvia todo el dia`() {
        val s = snap(day = { i, d -> if (i == 1) d.copy(precipSumMm = 24.0, precipProbabilityMax = 90) else d }) { t, h ->
            if (t.toLocalDate() == tomorrow) h.copy(precipMm = 1.0, weatherCode = 63) else h
        }
        assertEquals("Lluvia todo el día · 24 mm", daySummary(s, tomorrow.toString(), now, zone))
    }

    @Test fun `resumen de un dia seco dice la maxima y su hora`() {
        val date = today.plusDays(3)
        val s = snap { t, h -> if (t.isAt(date, 16..16)) h.copy(temperatureC = 25.2) else h }
        assertEquals("Sin lluvia, hasta 25° hacia las 16:00", daySummary(s, date.toString(), now, zone))
    }

    @Test fun `resumen de un dia sin horas usa el dia`() {
        val s = snap().let { it.copy(hourly = it.hourly.filter { h -> Instant.ofEpochSecond(h.time).atZone(zone).toLocalDate() < today.plusDays(5) }) }
        val text = daySummary(s, today.plusDays(7).toString(), now, zone)
        assertEquals("Máxima de 20° y mínima de 10°", text)
        assertTrue(daySummary(s, "2030-01-01", now, zone).isEmpty())
    }

    // ---------- 030: la frase de la franja del día ----------

    private fun phrase(s: com.trastealabs.tiempo.domain.WeatherSnapshot, date: LocalDate, sky: Sky, name: String, ai: String? = null, at: Long = now) =
        dayPhrase(s, s.daily.first { it.date == date.toString() }, sky, name, ai, at, zone)

    @Test fun `030 la franja dice el cielo delante solo si la frase no lo dice`() {
        val date = today.plusDays(3)
        val dry = snap(day = { i, d -> if (i == 3) d.copy(precipProbabilityMax = 5, precipSumMm = 0.0) else d }) { t, h -> if (t.isAt(date, 16..16)) h.copy(temperatureC = 25.2) else h }
        assertEquals(DayPhrase("Despejado. Sin lluvia, hasta 25° hacia las 16:00", null), phrase(dry, date, Sky.CLEAR, "Despejado"))
        assertEquals("Un día de sol y calor.", phrase(dry, date, Sky.CLEAR, "Despejado", ai = "Un día de sol y calor.").text)
        assertEquals("Nublado. Entre 9° y 21°. Sin lluvia.", phrase(dry, date, Sky.CLOUDY, "Nublado", ai = "Entre 9° y 21°. Sin lluvia.").text)
        // «Sin niebla» no es decir que la hay; y con el icono de lluvia y ya sin ella, no se contradice.
        assertEquals("Niebla. Tarde sin niebla.", phrase(dry, date, Sky.FOG, "Niebla", ai = "Tarde sin niebla.").text)
        assertEquals("Sin lluvia, hasta 25° hacia las 16:00", phrase(dry, date, Sky.DRIZZLE, "Llovizna").text)
    }

    @Test fun `030 con lluvia la franja lleva una vez el porcentaje y los milimetros`() {
        val date = today.plusDays(2)
        val s = snap(day = { i, d -> if (i == 2) d.copy(precipSumMm = 3.2, precipProbabilityMax = 85) else d }) { t, h ->
            if (t.isAt(date, 10..12)) h.copy(precipMm = 1.0, weatherCode = 61) else h
        }
        assertEquals(DayPhrase("Lluvia de 10:00 a 13:00 · 85 %, 3,2 mm", null), phrase(s, date, Sky.RAIN, "Lluvia"))
        assertEquals("Tormenta. Lluvia de 10:00 a 13:00 · 85 %, 3,2 mm", phrase(s, date, Sky.STORM, "Tormenta").text)
        // La de la IA, con la lluvia que ella no cuenta en su línea.
        assertEquals(DayPhrase("Lluvia por la mañana.", "Lluvia, 85 % · 3,2 mm"), phrase(s, date, Sky.RAIN, "Lluvia", ai = "Lluvia por la mañana."))
        assertEquals("Lluvia, 85 %", phrase(s, date, Sky.RAIN, "Lluvia", ai = "Caen 3 mm de lluvia.").rain)
        assertNull(phrase(s, date, Sky.RAIN, "Lluvia", ai = "Lluvia al 85 %, unos 3 mm.").rain)
    }

    @Test fun `030 hoy a medio pasar la lluvia es la que queda, no la del dia entero`() {
        val evening = TestData.at(2025, 6, 10, 20, 20)
        fun s(left: (ZonedDateTime, HourPoint) -> HourPoint) = snap(evening, day = { i, d -> if (i == 0) d.copy(precipSumMm = 9.6, precipProbabilityMax = 85) else d }) { t, h ->
            if (t.isAt(today, 8..15)) h.copy(precipMm = 1.2, precipProbability = 85, weatherCode = 61) else left(t, h)
        }
        fun of(s: com.trastealabs.tiempo.domain.WeatherSnapshot, ai: String? = null) = phrase(s, today, Sky.RAIN, "Lluvia", ai, evening)
        assertEquals(DayPhrase("Sin lluvia el resto del día", null), of(s { _, h -> h.copy(precipProbability = 0) }))
        val late = s { t, h -> if (t.isAt(today, 22..22)) h.copy(precipMm = 0.6, precipProbability = 40, weatherCode = 61) else h.copy(precipProbability = 0) }
        assertEquals(DayPhrase("Lluvia de 22:00 a 23:00 · 40 %, 0,6 mm", null), of(late))
        // Una tormenta que ya ha pasado no se anuncia; la que queda, sí.
        assertEquals("Lluvia de 22:00 a 23:00 · 40 %, 0,6 mm", phrase(late, today, Sky.STORM, "Tormenta", at = evening).text)
        val storm = late.copy(hourly = late.hourly.map { if (it.weatherCode == 61 && it.time > evening) it.copy(weatherCode = 95) else it })
        assertEquals("Tormenta. Lluvia de 22:00 a 23:00 · 40 %, 0,6 mm", phrase(storm, today, Sky.STORM, "Tormenta", at = evening).text)
        val maybe = s { t, h -> h.copy(precipProbability = if (t.isAt(today, 22..22)) 30 else 0) }
        assertEquals(DayPhrase("Poca lluvia o ninguna (30 %) el resto del día", null), of(maybe))
        // La de la IA habla del día: su línea, también.
        assertEquals("Lluvia, 85 % · 9,6 mm", of(late, ai = "Tarde de lluvia.").rain)
    }

    @Test fun `030 un dia con probabilidad y sin milimetros la dice, y sin horas no repite las cifras`() {
        val date = today.plusDays(3)
        val maybe = snap(day = { i, d -> if (i == 3) d.copy(precipProbabilityMax = 60, precipSumMm = 0.0) else d })
        assertEquals("Nublado. Poca lluvia o ninguna (60 %), hasta 15° hacia las 00:00", phrase(maybe, date, Sky.CLOUDY, "Nublado").text)
        val noHours = maybe.copy(hourly = emptyList())
        assertEquals("Nublado. Con lluvia · 60 %", phrase(noHours, date, Sky.CLOUDY, "Nublado").text)
        val dry = noHours.copy(daily = noHours.daily.map { it.copy(precipProbabilityMax = 0, precipSumMm = 0.0) })
        assertEquals("Nublado. Sin lluvia", phrase(dry, date, Sky.CLOUDY, "Nublado").text)
    }

    // ---------- la hora de los avisos guardados ----------

    @Test fun `hora de los avisos guardados`() {
        assertEquals("Avisos guardados · datos de las 08:15", savedWarningsLabel(TestData.at(2025, 6, 10, 8, 15), now, zone))
        assertEquals("Avisos guardados · datos de ayer, 21:40", savedWarningsLabel(TestData.at(2025, 6, 9, 21, 40), now, zone))
    }

    // ---------- 024: cifras y textos coherentes ----------

    @Test fun `024 hoy por la tarde habla del resto del dia y no llama maxima a lo que queda`() {
        val afternoon = TestData.at(2025, 6, 10, 17, 20)
        val s = snap(afternoon) { t, h -> if (t.isAt(today, 18..18)) h.copy(temperatureC = 19.4) else h }
        assertEquals("Sin lluvia el resto del día, hasta 19° hacia las 18:00", daySummary(s, today.toString(), afternoon, zone))
        // 030: con lo más alto en la hora en curso, no se promete.
        val falling = snap(afternoon) { t, h -> if (t.isAt(today, 17..17)) h.copy(temperatureC = 24.0) else h }
        assertEquals("Sin lluvia el resto del día", daySummary(falling, today.toString(), afternoon, zone))
        val rainy = snap(afternoon) { t, h -> if (t.toLocalDate() == today) h.copy(precipMm = 0.5) else h }
        assertEquals("Lluvia el resto del día · 3,5 mm", daySummary(rainy, today.toString(), afternoon, zone))
    }

    @Test fun `024 un dia entero dice la lluvia con el decimal de la lista`() {
        val date = today.plusDays(2)
        val s = snap(day = { i, d -> if (i == 2) d.copy(precipSumMm = 3.2, precipProbabilityMax = 80) else d }) { t, h ->
            if (t.isAt(date, 10..12)) h.copy(precipMm = 1.0) else h
        }
        assertEquals("Lluvia de 10:00 a 13:00 · 3,2 mm", daySummary(s, date.toString(), now, zone))
    }

    @Test fun `024 un dia sin horas mojadas pero con lluvia en la lista no dice sin lluvia`() {
        val date = today.plusDays(3)
        val s = snap(day = { i, d -> if (i == 3) d.copy(precipProbabilityMax = 60) else d })
        assertEquals("Poca lluvia o ninguna, hasta 15° hacia las 00:00", daySummary(s, date.toString(), now, zone))
    }

    @Test fun `024 con llovizna por debajo de 1 mm en la lista no sale sin lluvia en 10 dias`() {
        val almost = "Casi sin lluvia en los próximos 10 días"
        assertEquals(almost, texts(snap(day = { i, d -> if (i == 2) d.copy(precipSumMm = 0.4) else d })).first())
        assertEquals(almost, texts(snap(day = { i, d -> if (i == 1) d.copy(precipProbabilityMax = 60) else d })).first())
        // Por debajo de lo que enseña la lista (19 %, 0,04 mm), sigue sin lluvia.
        val faint = snap(day = { i, d -> if (i == 4) d.copy(precipProbabilityMax = 19, precipSumMm = 0.04) else d })
        assertEquals("Sin lluvia en los próximos 10 días", texts(faint).first())
    }

    @Test fun `024 si la lluvia de hoy ya paso dice sin mas lluvia`() {
        val s = snap(day = { i, d -> if (i == 0) d.copy(precipSumMm = 2.0, precipProbabilityMax = 70) else d })
        assertEquals("Sin más lluvia en los próximos 10 días", texts(s).first())
        val friday = snap(day = { i, d -> if (i == 0 || i == 3) d.copy(precipSumMm = 2.0, precipProbabilityMax = 70) else d })
        assertEquals("Sin más lluvia hasta el viernes", texts(friday).first())
    }

    @Test fun `024 con un 40 por ciento esta tarde no dice sin mas lluvia`() {
        val s = snap(
            day = { i, d -> if (i == 0 || i == 3) d.copy(precipSumMm = 2.0, precipProbabilityMax = 70) else d },
            hour = { t, h -> if (t.isAt(today, 20..20)) h.copy(precipProbability = 40) else h },
        )
        assertEquals(SummaryLine(SummaryIcon.RAIN, "Puede caer algo de lluvia hoy"), lines(s).first())
        // Lo de hoy es un «puede»; la que viene segura también se dice.
        has(s, SummaryLine(SummaryIcon.RAIN, "Lluvia el viernes"))
        // La llovizna de esta mañana, ya pasada, no cuenta.
        val past = snap(
            day = { i, d -> if (i == 0) d.copy(precipSumMm = 2.0, precipProbabilityMax = 70) else d },
            hour = { t, h -> if (t.isAt(today, 6..8)) h.copy(precipProbability = 60, precipMm = 0.1) else h },
        )
        assertEquals("Sin más lluvia en los próximos 10 días", texts(past).first())
    }

    @Test fun `024 la helada a las 08 30 es de esta manana`() {
        val morning = TestData.at(2025, 6, 10, 8, 30)
        val s = snap(morning) { t, h -> if (t.isAt(today, 8..9)) h.copy(temperatureC = -1.2) else h }
        assertTrue("Helada esta mañana, −1°" in texts(s, morning))
        val dawn = TestData.at(2025, 6, 10, 5, 30)
        val early = snap(dawn) { t, h -> if (t.isAt(today, 6..7)) h.copy(temperatureC = -1.2) else h }
        assertTrue("Helada esta noche, −1°" in texts(early, dawn))
    }
}
