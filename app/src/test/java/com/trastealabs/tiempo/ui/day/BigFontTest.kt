package com.trastealabs.tiempo.ui.day

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.domain.AirDay
import com.trastealabs.tiempo.domain.AirLevel
import com.trastealabs.tiempo.domain.PollenDay
import com.trastealabs.tiempo.domain.PollenLevel
import com.trastealabs.tiempo.ui.AirSheet
import com.trastealabs.tiempo.ui.PollenSheet
import com.trastealabs.tiempo.domain.DayPoint
import com.trastealabs.tiempo.domain.DayReliability
import com.trastealabs.tiempo.domain.ModelDay
import com.trastealabs.tiempo.ui.UiState
import com.trastealabs.tiempo.domain.Warning
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.domain.WeatherModel
import com.trastealabs.tiempo.ui.HourlySheet
import com.trastealabs.tiempo.ui.HourlySheetKind
import com.trastealabs.tiempo.ui.MainScreen
import com.trastealabs.tiempo.ui.WarningSheet
import com.trastealabs.tiempo.ui.theme.WeatherTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** PLAT-02 y LET-01 (030): las hojas, la franja del día y «Modelos» con la letra al 200 % en un móvil de 360 dp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h2400dp-xhdpi")
class BigFontTest {
    @get:Rule val rule = createComposeRule()

    private val now = TestData.at(2025, 6, 10, 10, 20)
    private val hourly = TestData.snapshot(now).hourly.map { it.copy(windKmh = 14.0, windGustsKmh = 128.0, windDirectionDeg = 225, humidityPct = 100, dewPointC = -11.0) }

    private fun show(content: @Composable () -> Unit) {
        RuntimeEnvironment.setFontScale(2f)
        rule.setContent { WeatherTheme { content() } }
        rule.waitForIdle()
    }

    /** Cuánto queda, en dp, entre lo último pintado y el canto derecho. Con el texto cortado, 0. */
    private fun freeRight(node: SemanticsNodeInteraction): Float {
        val image = node.captureToImage()
        val pixels = IntArray(image.width * image.height).also { image.readPixels(it) }
        // Solo la primera mitad de la fila: debajo va la barra, que llega al canto.
        val rows = (image.height / 10) until (image.height / 2)
        val background = pixels[rows.first * image.width]
        val last = (0 until image.width).last { x -> rows.any { y -> pixels[y * image.width + x] != background } }
        return (image.width - 1 - last) / 2f
    }

    @Test fun `en las hojas de viento y humedad la etiqueta va encima y las cifras caben`() {
        show { HourlySheet(HourlySheetKind.WIND, hourly, now, TestData.zone, {}) }
        val row = rule.onAllNodesWithTag("sheet_row")[1]
        // En una sola fila mediría unos 45 dp; con la barra debajo, más de 55.
        assertTrue(row.getUnclippedBoundsInRoot().let { it.bottom - it.top } > 55.dp)
        assertTrue("las cifras acaban a ${freeRight(row)} dp del canto", freeRight(row) >= 1.5f)
    }

    @Test fun `HOJ-01 la hoja del polen pasa a una lista por planta`() {
        val days = listOf(PollenLevel.HIGH, PollenLevel.MODERATE, PollenLevel.LOW, PollenLevel.NONE).mapIndexed { i, l -> PollenDay("2025-06-1$i", l, PollenLevel.MODERATE) }
        show { PollenSheet(days, "2025-06-10", {}) }
        val cells = rule.onAllNodesWithTag("days_sheet_day").fetchSemanticsNodes().map { it.boundsInRoot }
        assertEquals(8, cells.size)
        assertEquals("cada día, en su línea", 1, cells.map { it.left }.distinct().size)
    }

    @Test fun `HOJ-01 en la hoja del aire el nivel mas largo baja de linea y cabe`() {
        show { AirSheet(listOf(AirDay("2025-06-10", 134, AirLevel.EXTREMELY_POOR), AirDay("2025-06-11", 20, AirLevel.GOOD)), "2025-06-10", {}) }
        val rows = rule.onAllNodesWithTag("days_sheet_day")
        assertTrue(rows[0].getUnclippedBoundsInRoot().let { it.bottom - it.top } > 100.dp)
        assertTrue(freeRight(rows[0]) >= 1f)
    }

    @Test fun `en la hoja del aviso la etiqueta va encima de su valor`() {
        val warning = Warning("x", WarningLevel.ORANGE, "lluvias", "Zona de ejemplo", now, now + 30_000, "40%-70%", "", null, now)
        show { WarningSheet(warning, now, TestData.zone, {}) }
        val label = rule.onNodeWithText("Probabilidad").getUnclippedBoundsInRoot()
        val value = rule.onNodeWithText("40–70 %").getUnclippedBoundsInRoot()
        assertEquals(label.left, value.left)
        assertTrue(value.top >= label.bottom)
    }

    @Test fun `Modelos baja la pista a su linea`() {
        val models = WeatherModel.entries.map { ModelDay(it, 61, 21.0, 12.4) }
        show { Box(Modifier.width(304.dp)) { ModelsSection(DayReliability("2025-06-12", 122, 100, 17.0, 21.0, models), DayPoint("2025-06-12", 21.0, 9.0, 90, 12.4)) } }
        val row = rule.onAllNodesWithTag("model_row")[3].getUnclippedBoundsInRoot()
        assertTrue(row.right - row.left <= 304.dp)
        assertTrue("${row.bottom - row.top}", row.bottom - row.top > 80.dp)
    }

    @Test fun `la franja del dia crece con la letra`() {
        show {
            MainScreen(UiState.Content(TestData.snapshot(now).copy(hourly = hourly), now, offline = false, refreshing = false), {}, {}, {}, initialDayDate = "2025-06-12")
        }
        val band = rule.onAllNodesWithTag("day_band")[0].getUnclippedBoundsInRoot()
        assertTrue("${band.bottom - band.top}", band.bottom - band.top > 200.dp)
        // Viento y humedad, uno debajo del otro: en dos columnas «Humedad» se partía.
        val wind = rule.onAllNodesWithTag("day_wind", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val humidity = rule.onAllNodesWithTag("day_humidity", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        assertEquals(wind.left, humidity.left)
        assertTrue(humidity.top >= wind.bottom)
        rule.onNodeWithTag("day_window").assertExists()
    }
}
