package com.trastealabs.tiempo.widget

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.ui.Header
import androidx.glance.testing.unit.hasContentDescription
import com.trastealabs.tiempo.domain.AiProvider
import com.trastealabs.tiempo.domain.AiReport
import com.trastealabs.tiempo.domain.SkyPhoto
import com.trastealabs.tiempo.domain.reportFacts
import com.trastealabs.tiempo.domain.skyPhotoNow
import com.trastealabs.tiempo.domain.visibleReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** H10 y H7: con el mismo snapshot, la cabecera de la app y el widget dan la misma temperatura, la misma hora y la misma foto. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetMatchesAppTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `widget y cabecera dan la misma temperatura y la misma hora`() {
        val now = TestData.at(2025, 6, 10, 10, 20)
        val snapshot = TestData.snapshot(now, currentC = 21.6, fetchedAt = TestData.at(2025, 6, 10, 9, 47))
        val temperature = "22°"
        val time = "09:47"

        // El móvil en la zona del sitio: si no, la cabecera añade «, hora de allí» (en GitHub el aparato está en UTC).
        rule.setContent { Header(snapshot, now, phoneZone = java.time.ZoneId.of(snapshot.zoneId)) }
        rule.onNode(androidx.compose.ui.test.hasText(temperature), useUnmergedTree = true).assertExists()
        rule.onNode(androidx.compose.ui.test.hasText("Martes, 10 de junio · $time")).assertExists()

        runGlanceAppWidgetUnitTest {
            setContext(ApplicationProvider.getApplicationContext<Context>())
            setAppWidgetSize(DpSize(328.dp, 146.dp))
            provideComposable { WidgetContent(StoredState(snapshot, false), now) }
            // El grande es una imagen (010, P3): lo que dice, la descripción que lee TalkBack.
            val description = widgetDescription(widgetFrame(StoredState(snapshot, false), WidgetLayout.LARGE, now, ApplicationProvider.getApplicationContext()), ApplicationProvider.getApplicationContext<android.content.Context>(), hoursShown = 0)
            onNode(description.split(". ").map { hasContentDescription(it) }.reduce { a, b -> a and b }).assertExists()
            assertTrue(description, description.contains(", $temperature,") && description.contains("Datos de las $time"))
        }
    }

    /** 018 P3: el widget enseña la frase del parte justo cuando la app enseña ese parte (`visibleReport`), y con la misma regla. */
    @Test fun `el widget ve la frase del parte cuando la app ve el parte y no cuando no`() {
        val now = TestData.at(2025, 6, 10, 10, 20)
        val snapshot = TestData.snapshot(now, currentC = 12.0)
        val state = StoredState(snapshot, false)
        val zone = java.time.ZoneId.of(snapshot.zoneId)
        val basis = reportFacts(snapshot, now, zone)!!.basis
        val phrase = "Sol toda la tarde; mañana, nubes"
        val cases = listOf(
            "de hoy" to AiReport(now, AiProvider.CLAUDE, basis, today = "Hoy…", widget = phrase),
            "cambiado de verdad" to AiReport(now, AiProvider.CLAUDE, basis.copy(maxC = basis.maxC + 5), today = "Hoy…", widget = phrase),
            "de otro día" to AiReport(now, AiProvider.CLAUDE, basis.copy(date = "2025-06-09"), today = "Hoy…", widget = phrase),
            "sin frase" to AiReport(now, AiProvider.CLAUDE, basis, today = "Hoy…"),
        )
        for ((label, report) in cases) {
            val appShows = visibleReport(report, basis) != null
            val widgetPhrase = widgetPhrase(state, report, now)
            assertEquals(label, appShows && report.widget != null, widgetPhrase != null)
            if (widgetPhrase != null) assertEquals(label, report.widget, widgetPhrase)
        }
    }

    @Test fun `el fondo del widget es la misma escena que la foto de la principal (026)`() {
        // La principal elige su foto con skyPhotoNow (MainScreen); el widget, su fondo con widgetBackdrop: el mismo cielo,
        // la misma noche y, con sol, el mismo escalón de temperatura (sin hora dorada en el widget).
        val photoToBackdrop = mapOf(
            SkyPhoto.CLEAR_COOL to WidgetBackdrop.CLEAR_COOL, SkyPhoto.CLEAR_MILD to WidgetBackdrop.CLEAR_MILD,
            SkyPhoto.CLEAR_HOT to WidgetBackdrop.CLEAR_HOT, SkyPhoto.SCORCHING to WidgetBackdrop.SCORCHING,
            SkyPhoto.NIGHT_CLEAR to WidgetBackdrop.NIGHT_CLEAR, SkyPhoto.FOG to WidgetBackdrop.FOG,
            SkyPhoto.STORM to WidgetBackdrop.STORM, SkyPhoto.SNOW to WidgetBackdrop.SNOW, SkyPhoto.RAIN to WidgetBackdrop.RAIN,
        )
        val day = TestData.at(2025, 6, 10, 10, 20)
        val night = TestData.at(2025, 6, 10, 22, 30)
        val codes = listOf(0, 2, 3, 45, 61, 95, 71)
        for (code in codes) for ((now, isDay) in listOf(day to true, night to false)) for (c in listOf(-5.0, 19.6, 21.6, 33.0, 44.0)) {
            val base = TestData.snapshot(now, currentC = c)
            val snapshot = base.copy(current = base.current.copy(weatherCode = code, isDay = isDay))
            val photo = skyPhotoNow(snapshot, now)
            val backdrop = widgetBackdrop(StoredState(snapshot, false), now)
            photoToBackdrop[photo]?.let { assertEquals("$code $isDay $c: $photo", it, backdrop) }
            assertEquals("$code $isDay $c", photo == SkyPhoto.NIGHT_CLEAR, backdrop == WidgetBackdrop.NIGHT_CLEAR)
        }
        assertEquals(LOADING_BACKDROP, widgetBackdrop(StoredState(null, false), day))
    }
}
