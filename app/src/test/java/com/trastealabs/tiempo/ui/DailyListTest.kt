package com.trastealabs.tiempo.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.domain.DayPoint
import com.trastealabs.tiempo.domain.HourRainKind
import com.trastealabs.tiempo.domain.ReliabilityLevel
import com.trastealabs.tiempo.domain.ReliabilityLevel.HIGH
import com.trastealabs.tiempo.domain.ReliabilityLevel.LOW
import com.trastealabs.tiempo.domain.ReliabilityLevel.MEDIUM
import com.trastealabs.tiempo.domain.ReliabilityLevel.VERY_HIGH
import com.trastealabs.tiempo.domain.lessSureFrom
import com.trastealabs.tiempo.domain.sinceDayText
import com.trastealabs.tiempo.ui.theme.WeatherTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 030: la lista de días (la marca de «menos seguro», la letra grande) y las medidas de la gráfica de horas. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp")
class DailyListTest {
    @get:Rule val rule = createComposeRule()

    // ---------- desde cuándo es menos segura ----------

    private fun from(vararg levels: ReliabilityLevel?): Int? {
        val dates = levels.indices.map { "2025-06-${10 + it}" }
        return lessSureFrom(dates, dates.zip(levels).toMap())?.let(dates::indexOf)
    }

    @Test fun `la marca - nunca, desde hoy, solo el ultimo dia y sube y baja`() {
        assertNull(from())
        assertNull(from(null, null, null))
        assertNull(from(VERY_HIGH, HIGH, HIGH))
        assertEquals(0, from(MEDIUM, LOW, MEDIUM))
        assertEquals(3, from(VERY_HIGH, VERY_HIGH, HIGH, MEDIUM))
        // Sube y baja: cuenta desde donde ya no vuelve a ser segura.
        assertEquals(4, from(HIGH, MEDIUM, HIGH, HIGH, MEDIUM, LOW))
        assertNull(from(HIGH, MEDIUM, LOW, HIGH))
        // Un día sin nivel ni corta ni cuenta.
        assertEquals(1, from(HIGH, MEDIUM, null, LOW, null))
        assertNull(from(HIGH, null, null))
    }

    @Test fun `desde cuando, dicho`() {
        val today = "2025-06-10" // martes
        assertEquals("Desde hoy", sinceDayText(today, today))
        assertEquals("Desde mañana", sinceDayText("2025-06-11", today))
        assertEquals("Desde el lunes", sinceDayText("2025-06-16", today))
        assertEquals("Desde el jueves 19", sinceDayText("2025-06-19", today))
    }

    // ---------- la letra al 200 % en un móvil de 360 dp (PLAT-01) ----------

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `con la letra al 200 por ciento en 360 dp la maxima se ve entera`() {
        val days = (0 until 3).map { DayPoint("2025-06-${10 + it}", 44.0, -12.0, 100, 12.5) }
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                WeatherTheme { DailyList(days, emptyList(), TestData.zone, "2025-06-10", Modifier.width(328.dp)) }
            }
        }
        val image = rule.onAllNodesWithTag("day")[1].captureToImage()
        val pixels = IntArray(image.width * image.height).also { image.readPixels(it) }
        val background = pixels[0]
        // Columnas con algo pintado, de derecha a izquierda: la máxima acaba en los 16 dp de margen y no antes ni después.
        val inked = (0 until image.width).filter { x -> (0 until image.height).any { y -> pixels[y * image.width + x] != background } }
        val density = image.width / 328f
        val right = (image.width - 1 - inked.last()) / density
        assertTrue("acaba a $right dp del canto", right in 14f..22f)
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `la lluvia mas larga cabe entera en su columna`() {
        val days = (0 until 3).map { DayPoint("2025-06-${10 + it}", 24.0, 12.0, 100, 12.5) }
        rule.setContent { WeatherTheme { DailyList(days, emptyList(), TestData.zone, "2025-06-10", Modifier.width(416.dp)) } }
        val image = rule.onAllNodesWithTag("day")[1].captureToImage()
        val pixels = IntArray(image.width * image.height).also { image.readPixels(it) }
        val density = image.width / 416f
        // Empieza a 110 dp; en los 66 de siempre se cortaba a 176 y se leía «100 % · 12,».
        val inked = ((177 * density).toInt()..(184 * density).toInt()).any { x -> (0 until image.height).any { y -> pixels[y * image.width + x] != pixels[0] } }
        assertTrue(inked)
    }

    @Test fun `la lluvia baja al segundo renglon solo si la barra se queda sin sitio`() {
        assertEquals(false, rainGoesBelow(328.dp, 1f))
        assertEquals(true, rainGoesBelow(328.dp, 1f, rain = 75.dp))
        assertEquals(true, rainGoesBelow(328.dp, 1.3f))
        assertEquals(false, rainGoesBelow(416.dp, 1.3f))
        assertEquals(true, rainGoesBelow(416.dp, 2f))
    }

    // ---------- la gráfica de horas ----------

    @Test fun `la grafica mide lo que ensena`() {
        assertEquals(194.dp, chartHeight(HourRainKind.BARS))
        assertEquals(152.dp, chartHeight(HourRainKind.PERCENT))
        assertEquals(136.dp, chartHeight(HourRainKind.DRY))
    }

    @Test fun `siempre asoma media hora por la derecha`() {
        for (width in listOf(296, 328, 379, 416, 700, 900)) for (k in listOf(1f, 1.3f, 2f)) {
            val column = hourColumnWidth(width.dp, k)
            val shown = (width - 4) / column.value
            assertEquals("$width dp al $k", 0.5f, shown - kotlin.math.floor(shown), 0.02f)
            assertTrue("$width dp al $k: $column", column.value >= 50f)
        }
        // El móvil de referencia, siete horas y media.
        assertEquals(7.5f, 412 / hourColumnWidth(416.dp, 1f).value, 0.01f)
    }
}
