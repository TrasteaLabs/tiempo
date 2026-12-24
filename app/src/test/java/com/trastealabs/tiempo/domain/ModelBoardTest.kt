package com.trastealabs.tiempo.domain

import com.trastealabs.tiempo.domain.WeatherModel.ECMWF
import com.trastealabs.tiempo.domain.WeatherModel.GEM
import com.trastealabs.tiempo.domain.WeatherModel.GFS
import com.trastealabs.tiempo.domain.WeatherModel.ICON
import com.trastealabs.tiempo.domain.WeatherModel.METEO_FRANCE
import com.trastealabs.tiempo.domain.WeatherModel.UKMO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H9 de la 004 (atenuados) y la frase, el pie y la escala de la gráfica de modelos (030), con datos inventados (C5). */
class ModelBoardTest {
    private fun m(model: WeatherModel, maxC: Double, mm: Double = 0.0) = ModelDay(model, 2, maxC, mm)

    private fun day(models: List<ModelDay>, scenarios: Int = 122, wet: Int = 0) =
        DayReliability("2026-11-05", scenarios, wet, 19.0, 21.0, models)

    private fun dimmed(models: List<ModelDay>) = dimmedModels(models).filter { it.second }.map { it.first.day.model }

    private val agree = listOf(m(ECMWF, 21.0), m(ICON, 22.0), m(GFS, 21.0, 0.1), m(METEO_FRANCE, 20.0, 0.2), m(UKMO, 21.0), m(GEM, 22.0))

    /** El ejemplo de la spec: el francés ve lluvia y 17°. */
    private val oneApart = listOf(m(ECMWF, 20.0, 0.1), m(ICON, 21.0), m(GFS, 20.0, 0.2), m(METEO_FRANCE, 17.0, 2.8), m(UKMO, 20.0), m(GEM, 19.0, 0.4))

    /** GFS, ICON y GEM se apartan: tres o más → divididos. */
    private val split = listOf(m(ECMWF, 20.0, 3.4), m(ICON, 23.0, 0.2), m(GFS, 18.0, 6.1), m(UKMO, 21.0, 1.2), m(GEM, 22.0, 0.4))

    /** Mediana 17: los dos están a 3°. */
    private val twoOfTwo = listOf(m(ECMWF, 14.0), m(ICON, 20.0))

    // ---------- H9 · atenuados ----------

    @Test fun `si coinciden no se atenua ninguno (H9)`() {
        assertTrue(dimmed(agree).isEmpty())
        assertEquals(6, dimmedModels(agree).size)
    }

    @Test fun `si uno se aparta se atenua ese (H9)`() {
        assertEquals(listOf(METEO_FRANCE), dimmed(oneApart))
        assertFalse(modelsDivided(modelVerdicts(oneApart)))
    }

    @Test fun `si van divididos no se atenua ninguno (H9)`() {
        assertTrue(modelsDivided(modelVerdicts(split)))
        assertEquals(3, modelVerdicts(split).count { it.off })
        assertTrue(dimmed(split).isEmpty())
        // Lluvia empatada también es ir divididos.
        val tied = listOf(m(ECMWF, 20.0, 3.4), m(ICON, 21.0), m(GFS, 20.0, 6.1), m(GEM, 21.0))
        assertTrue(modelsDivided(modelVerdicts(tied)))
    }

    @Test fun `con 2 de 2 que se apartan no se atenua ninguno (H9)`() {
        assertEquals(2, modelVerdicts(twoOfTwo).count { it.off })
        assertTrue(dimmed(twoOfTwo).isEmpty())
    }

    @Test fun `el orden de los modelos se mantiene`() {
        assertEquals(oneApart.map { it.model }, dimmedModels(oneApart).map { it.first.day.model })
    }

    // ---------- 030 · la frase ----------

    @Test fun `si coinciden, lo que ven y de cuanto a cuanto`() {
        assertEquals("Los 6 modelos coinciden en un día seco, de 20 a 22°", modelsPhrase(agree))
        assertEquals("Los 6 modelos coinciden en un día con lluvia, de 20 a 22°", modelsPhrase(agree.map { it.copy(precipMm = 4.0) }))
        assertEquals("Los 2 modelos coinciden en un día seco, con 20°", modelsPhrase(listOf(m(ECMWF, 20.2), m(GFS, 19.8))))
        assertEquals("Los 2 modelos coinciden en un día seco, de −3 a −1°", modelsPhrase(listOf(m(ECMWF, -3.0), m(GFS, -1.0))))
    }

    @Test fun `el que se aparta por la lluvia, con sus milimetros`() {
        assertEquals("5 de 6 no ven lluvia; el francés sí, 2,8 mm", modelsPhrase(oneApart))
        // Las filas enseñan 0,8 mm: ni «no ven» ni «seco».
        assertEquals("5 de 6 apenas ven lluvia; el francés sí, 2,8 mm", modelsPhrase(oneApart.map { if (it.model == GEM) it.copy(precipMm = 0.8) else it }))
        assertEquals("Los 6 modelos coinciden en un día casi seco, de 20 a 22°", modelsPhrase(agree.map { if (it.model == GEM) it.copy(precipMm = 0.8) else it }))
        val oneDry = agree.map { if (it.model == METEO_FRANCE) it else it.copy(precipMm = 4.0) }
        assertEquals("5 de 6 ven lluvia; el francés no", modelsPhrase(oneDry))
        assertEquals("5 de 6 ven lluvia; el francés apenas", modelsPhrase(oneDry.map { if (it.model == METEO_FRANCE) it.copy(precipMm = 0.8) else it }))
        val two = agree.map { if (it.model == METEO_FRANCE || it.model == GEM) it.copy(precipMm = 4.0) else it }
        assertEquals("4 de 6 no ven lluvia; el francés y el canadiense sí", modelsPhrase(two))
    }

    @Test fun `el que se aparta solo por la maxima`() {
        fun french(c: Double) = agree.map { if (it.model == METEO_FRANCE) it.copy(maxC = c) else it }
        assertEquals("Los 6 modelos ven un día seco; el francés se queda en 17°", modelsPhrase(french(17.0)))
        assertEquals("Los 6 modelos ven un día seco; el francés sube a 26°", modelsPhrase(french(26.0)))
        val two = french(17.0).map { if (it.model == GEM) it.copy(maxC = 26.0) else it }
        assertEquals("Los 6 modelos ven un día seco; el francés y el canadiense se apartan en la máxima", modelsPhrase(two))
    }

    @Test fun `si van divididos lo dice`() {
        assertEquals("Los modelos van divididos, 3 ven lluvia y 2 no, de 18 a 23°", modelsPhrase(split))
        assertEquals("Los modelos van divididos, 1 ve lluvia y 1 no, con 20°", modelsPhrase(listOf(m(ECMWF, 20.0, 3.0), m(GFS, 20.0))))
        assertEquals("Los 2 modelos ven un día seco, pero van de 14 a 20°", modelsPhrase(twoOfTwo))
    }

    @Test fun `un solo modelo o ninguno`() {
        assertEquals("Solo llega un modelo, el americano, con lluvia y 18°", modelsPhrase(listOf(m(GFS, 18.0, 4.0))))
        assertEquals(null, modelsPhrase(emptyList()))
    }

    // ---------- 030 · el pie, la escala y TalkBack ----------

    @Test fun `las simulaciones, truncadas y al 50 sin lluvia`() {
        assertEquals("Y de 122 simulaciones, el 100 % sin lluvia", simulationsText(day(agree)))
        assertEquals("Y de 122 simulaciones, el 72 % sin lluvia", simulationsText(day(oneApart, wet = 34)))
        assertEquals("Y de 122 simulaciones, el 54 % con lluvia", simulationsText(day(split, wet = 66)))
        assertEquals("Y de 100 simulaciones, el 50 % sin lluvia", simulationsText(day(agree, scenarios = 100, wet = 50)))
        assertEquals("Y de 125 simulaciones, el 89 % sin lluvia", simulationsText(day(agree, scenarios = 125, wet = 13)))
        assertEquals("De 122 simulaciones, el 80 % sin lluvia", simulationsText(day(emptyList(), wet = 24)))
        assertEquals(null, simulationsText(day(agree, scenarios = 0)))
    }

    @Test fun `la escala mide como poco 8 grados y coge todas las maximas`() {
        val tight = modelScale(listOf(20.0, 21.0, 21.0))
        assertEquals(16.5, tight.start, 1e-9)
        assertEquals(24.5, tight.endInclusive, 1e-9)
        val wide = modelScale(listOf(10.0, 25.0))
        assertEquals(9.0, wide.start, 1e-9)
        assertEquals(26.0, wide.endInclusive, 1e-9)
        assertEquals(8.0, modelScale(listOf(-4.0)).let { it.endInclusive - it.start }, 1e-9)
    }

    @Test fun `TalkBack lee cada fila como una frase`() {
        assertEquals("Francés, 17 grados, 2,8 mm, se aparta del resto", modelSpoken(m(METEO_FRANCE, 17.0, 2.8), dimmed = true))
        assertEquals("Europeo, 21 grados, sin lluvia", modelSpoken(m(ECMWF, 21.0), dimmed = false))
    }
}
