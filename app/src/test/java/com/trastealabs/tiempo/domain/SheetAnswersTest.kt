package com.trastealabs.tiempo.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** HOJ-01 (031): la frase que contesta en cada hoja, con sus casos. Datos inventados. */
class SheetAnswersTest {
    private val today = "2026-11-03"   // martes

    private fun wind(label: String, wind: Int?, gust: Int?, from: Int? = 270) = SheetRow.Wind(label, wind, gust, from)

    @Test fun `el viento dice la racha mas fuerte, cuando y de donde`() {
        assertEquals(
            "Rachas de hasta 26 km/h, de 15 a 18, del oeste",
            windAnswer(listOf(wind("Ahora", 8, 20), wind("15–18", 14, 26), wind("18–21", 10, 22, 90), wind("21–24", 10, 26))),
        )
        assertEquals("Rachas de hasta 41 km/h, ahora, del oeste", windAnswer(listOf(wind("Ahora", 20, 41), wind("15–18", 14, 26))))
    }

    @Test fun `si la racha se repite dice todo el rato que dura, y el rumbo solo si no cambia`() {
        val rows = listOf(wind("Ahora", 13, 26), wind("15–18", 13, 26), wind("18–21", 13, 26), wind("21–24", 9, 18))
        assertEquals("Rachas de hasta 26 km/h, de ahora a las 21, del oeste", windAnswer(rows))
        assertEquals("Rachas de hasta 26 km/h, de 15 a 21, del oeste", windAnswer(listOf(wind("Ahora", 9, 18)) + rows.drop(1)))
        assertEquals("Rachas de hasta 26 km/h, de ahora a medianoche", windAnswer(rows.take(3) + wind("21–24", 13, 26, 90) + wind("00–03", 5, 9)))
        assertEquals("Rachas de hasta 26 km/h, todo el día, del oeste", windAnswer(rows.take(3)))
    }

    @Test fun `un empate que acaba en lo de ahora o que pasa de la madrugada se dice con palabras`() {
        val day = listOf(wind("06–09", 5, 9), wind("09–12", 13, 40), wind("Ahora", 13, 40), wind("15–18", 9, 18))
        assertEquals("Rachas de hasta 40 km/h, desde las 9, del oeste", windAnswer(day))
        val night = listOf(wind("Ahora", 13, 40), wind("21–24", 13, 40), SheetRow.DayBreak("x"), wind("00–03", 13, 40))
        assertEquals("Rachas de hasta 40 km/h, de ahora a las 3, del oeste", windAnswer(night + wind("03–06", 5, 9)))
        assertEquals("Rachas de hasta 40 km/h, de ahora a mañana a las 9, del oeste", windAnswer(night + wind("03–06", 13, 40) + wind("06–09", 13, 40) + wind("09–12", 5, 9)))
        assertEquals("Rachas de hasta 40 km/h, de 21 a mañana a las 9, del oeste", windAnswer(listOf(wind("Ahora", 5, 9)) + night.drop(1) + wind("03–06", 13, 40) + wind("06–09", 13, 40)))
    }

    @Test fun `el polen avisa si sube la otra planta`() {
        assertEquals("Olivo bajo hoy, gramíneas en nivel alto mañana", pollenAnswer(pollen(low to none, low to high), today))
        assertEquals("Olivo bajo hoy, alto mañana", pollenAnswer(pollen(low to none, high to high), today))
    }

    @Test fun `tras la raya del dia nuevo el tramo es de mañana`() {
        val rows = listOf(wind("21–24", 8, 20), SheetRow.DayBreak("Miércoles, 4 de noviembre"), wind("00–03", 8, 20), wind("03–06", 14, 38))
        assertEquals("Rachas de hasta 38 km/h, mañana de 3 a 6, del oeste", windAnswer(rows))
    }

    @Test fun `con viento flojo no hay hora ni rumbo que valga`() {
        assertEquals("Viento flojo, con rachas de 19 km/h como mucho", windAnswer(listOf(wind("Ahora", 5, 12), wind("15–18", 6, 19))))
        assertEquals("Rachas de hasta 20 km/h, de 15 a 18, del oeste", windAnswer(listOf(wind("15–18", 6, 20))))
    }

    @Test fun `sin rachas cuenta el viento, sin rumbo se calla y sin nada no hay frase`() {
        assertEquals("Viento de hasta 24 km/h, de 15 a 18", windAnswer(listOf(wind("Ahora", 5, null), wind("15–18", 24, null, null))))
        assertNull(windAnswer(listOf(wind("Ahora", null, null, null))))
        assertNull(windAnswer(emptyList()))
    }

    private val names = mapOf("Madrugada" to "De madrugada", "Mañana" to "Por la mañana", "Tarde" to "Por la tarde", "Noche" to "Por la noche")

    private fun humidity(label: String, min: Int, max: Int) = SheetRow.Humidity(label, names.getValue(label), min, max, 8.0)

    @Test fun `la humedad dice la parte mas humeda`() {
        val rows = listOf(humidity("Tarde", 30, 42), humidity("Noche", 45, 55), SheetRow.DayBreak("x"), humidity("Madrugada", 52, 60), humidity("Mañana", 40, 58))
        assertEquals("Humedad alta de madrugada, 60 %", humidityAnswer(rows))
        assertEquals("Humedad normal por la noche, 55 %", humidityAnswer(rows.take(2)))
    }

    @Test fun `de otro dia dice mañana, salvo la madrugada que viene`() {
        val rows = listOf(humidity("Noche", 45, 55), SheetRow.DayBreak("x"), humidity("Madrugada", 40, 50), humidity("Tarde", 52, 71))
        assertEquals("Humedad alta mañana por la tarde, 71 %", humidityAnswer(rows))
    }

    @Test fun `todo el dia alta, aire seco y sin datos`() {
        assertEquals("Humedad alta todo el día, del 62 al 95 %", humidityAnswer(listOf(humidity("Tarde", 62, 70), humidity("Noche", 80, 95))))
        assertEquals("Aire seco, 35 % como mucho", humidityAnswer(listOf(humidity("Tarde", 18, 25), humidity("Noche", 22, 35))))
        assertNull(humidityAnswer(emptyList()))
    }

    private fun air(vararg aqi: Int) = aqi.mapIndexed { i, it -> AirDay("2026-11-0${3 + i}", it, airLevel(it)) }

    @Test fun `el aire dice el nivel de hoy y el primer dia en que cambia`() {
        assertEquals("Aire desfavorable hoy, mejora el viernes", airAnswer(air(75, 78, 79, 50), today))
        assertEquals("Aire bueno hoy, empeora mañana", airAnswer(air(12, 30, 10, 10), today))
        assertEquals("Aire razonablemente bueno hoy y los próximos días", airAnswer(air(30, 32, 38, 21), today))
    }

    @Test fun `el aire con un solo dia y sin ninguno`() {
        assertEquals("Aire regular hoy", airAnswer(air(50), today))
        assertNull(airAnswer(emptyList(), today))
    }

    private fun pollen(vararg levels: Pair<PollenLevel, PollenLevel>) = levels.mapIndexed { i, (o, g) -> PollenDay("2026-11-0${3 + i}", o, g) }

    private val none = PollenLevel.NONE
    private val low = PollenLevel.LOW
    private val high = PollenLevel.HIGH

    @Test fun `el polen dice la planta mas alta de hoy y cuando cambia`() {
        assertEquals("Olivo alto hoy, nada el viernes", pollenAnswer(pollen(high to low, high to low, high to low, none to low), today))
        assertEquals("Gramíneas en nivel alto hoy, bajo mañana", pollenAnswer(pollen(low to high, low to low), today))
        assertEquals("Olivo alto hoy y los próximos días", pollenAnswer(pollen(high to none, high to none), today))
    }

    @Test fun `el polen que hoy no hay y mañana si, un solo dia y nada de nada`() {
        assertEquals("Nada hoy, olivo bajo mañana", pollenAnswer(pollen(none to none, low to none), today))
        assertEquals("Olivo bajo hoy", pollenAnswer(pollen(low to none), today))
        assertNull(pollenAnswer(pollen(none to none, none to none), today))
        assertNull(pollenAnswer(emptyList(), today))
    }
}
