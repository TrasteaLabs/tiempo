package com.trastealabs.tiempo.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.demo.DemoBadge
import com.trastealabs.tiempo.demo.demoLongPlace
import com.trastealabs.tiempo.demo.demoRain
import com.trastealabs.tiempo.demo.demoState
import com.trastealabs.tiempo.demo.demoWidgetReport
import com.trastealabs.tiempo.domain.AiReport
import com.trastealabs.tiempo.domain.MoonShow
import com.trastealabs.tiempo.domain.Scene
import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.ui.scene.MoonLook
import com.trastealabs.tiempo.ui.scene.PhotoCache
import com.trastealabs.tiempo.ui.scene.decodeBand
import com.trastealabs.tiempo.ui.scene.photoCrop
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 025: la hoja de contactos de los widgets. Pinta con [paintWidget] cada tamaño × cada situación (datos de la demo) en
 * `app/build/widget-sheet/<nombre>/`: un PNG por tamaño y `descripciones.txt` con lo que lee TalkBack. No comprueba nada:
 * es para mirar (antes y después). Solo corre con `-PwidgetSheet=<nombre>`:
 * `./gradlew testDebugUnitTest --tests '*WidgetSheetTest' -PwidgetSheet=antes`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetSheetTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val zone = ZoneId.of("Europe/Madrid")
    private fun at(h: Int, m: Int = 0) = ZonedDateTime.of(2025, 6, 10, h, m, 0, 0, zone).toEpochSecond()

    @Before fun realPhotos() {
        bandDecoder = BandDecoder { ctx, photo, w, h, sample ->
            val full = ctx.resources.openRawResource(PhotoCache.resOf(photo)).use { BitmapFactory.decodeStream(it) }
            val r = photoCrop(photo, w, h)
            val cut = Bitmap.createBitmap(full, r.left, r.top, r.width(), r.height())
            Bitmap.createScaledBitmap(cut, (r.width() + sample - 1) / sample, (r.height() + sample - 1) / sample, true)
        }
    }

    @After fun restoreDecoder() {
        bandDecoder = BandDecoder { ctx, photo, w, h, sample -> decodeBand(ctx, photo, w, h, sample) }
    }

    /** Una situación: su nombre, lo guardado, la hora a la que se mira y el parte de la IA (si lo hay). */
    private class Case(val name: String, val state: StoredState, val now: Long, val report: AiReport? = null)

    private fun withWarning(state: StoredState, level: WarningLevel? = null, phenomenon: String? = null): StoredState {
        val s = state.snapshot ?: return state
        return state.copy(snapshot = s.copy(warnings = s.warnings.map { it.copy(level = level ?: it.level, phenomenon = phenomenon ?: it.phenomenon) }))
    }

    private fun withTemp(state: StoredState, c: Double): StoredState =
        state.copy(snapshot = state.snapshot?.let { it.copy(current = it.current.copy(temperatureC = c)) })

    private fun withReport(name: String, state: StoredState, now: Long, phrase: String) =
        Case(name, state, now, demoWidgetReport(phrase, state.snapshot!!, now))

    private fun cases(): List<Case> {
        val day = at(10, 20)
        val night = at(23, 30)
        fun demo(scene: Scene, badge: DemoBadge? = null, now: Long = day, place: com.trastealabs.tiempo.domain.Place? = null) =
            if (place != null) demoState(scene, badge, now, place = place) else demoState(scene, badge, now)
        val phraseLong = "Mañana fresca, de 12°; sol y viento fuerte por la tarde"
        val sun = demo(Scene.SUN_MILD)
        return listOf(
            Case("Sol", demoRain(sun, "none", day), day),
            Case("Noche despejada", demo(Scene.NIGHT_CLEAR, now = night), night),
            Case("Tormenta, aviso naranja", demo(Scene.STORM, DemoBadge.WARNING), day),
            Case("Aviso amarillo", demo(Scene.CLOUDS, DemoBadge.WARNING), day),
            Case("Aviso rojo largo y sitio largo", withWarning(demo(Scene.SUN_SCORCHING, DemoBadge.WARNING, place = demoLongPlace), WarningLevel.RED), day),
            Case("Aviso y dato de hace 6 h", demo(Scene.CLOUDS, DemoBadge.WARNING, now = day - 6 * 3600).let { s ->
                s.copy(snapshot = s.snapshot!!.copy(warnings = s.snapshot!!.warnings.map { it.copy(expires = day + 3 * 3600) }))
            }, day),
            Case("Sin conexión (2 h)", demo(Scene.CLOUDS, DemoBadge.OFFLINE), day),
            Case("Dato de ayer", demo(Scene.SUN_MILD, now = day - 26 * 3600), day),
            Case("Sin datos", StoredState(null, false), day),
            Case("−12° y nieve", withTemp(demo(Scene.SNOW), -12.0), day),
            Case("41°", demo(Scene.SUN_SCORCHING), day),
            Case("Lluvia a las 16:00", demoRain(sun, "later", day), day),
            Case("Lloviendo, para a las 13:00", demoRain(demo(Scene.RAIN), "now", day), day),
            Case("Lluvia todo el día", demoRain(demo(Scene.RAIN), "allday", day), day),
            Case("40 % sin mm", demoRain(sun, "chance", day), day),
            Case("100 %, 4 mm/h", demoRain(demo(Scene.CLOUDS), "full", day), day),
            Case("Niebla", demo(Scene.FOG), day),
            withReport("Frase IA de 55", demoRain(sun, "none", day), day, phraseLong),
            withReport("Frase IA y lluvia", demoRain(sun, "later", day), day, "Sol toda la mañana"),
            Case("Sitio largo", demoRain(demo(Scene.SUN_MILD, place = demoLongPlace), "none", day), day),
        )
    }

    /** Los tamaños que se miran (dp): los medidos en el OPPO y los de Android, más los anchos de 3 celdas sin medir. */
    private val sizes = listOf(
        "2x1 OPPO 152x82" to (152f to 82f),
        "3x1 235x82" to (235f to 82f),
        "4x1 OPPO 313x82" to (313f to 82f),
        "4x1 Android 328x90" to (328f to 90f),
        "3x2 235x146" to (235f to 146f),
        "4x2 OPPO 328x146" to (328f to 146f),
        "4x2 Glance 335x158" to (335.33f to 158f),
        "4x3 328x210" to (328f to 210f),
        "4x4 328x280" to (328f to 280f),
    )

    @Test fun `pinta la hoja de contactos`() {
        val name = System.getProperty("widgetSheet")
        assumeTrue("solo con -PwidgetSheet", !name.isNullOrBlank())
        val out = File("build/widget-sheet/$name").apply { mkdirs() }
        val density = 2f
        val cases = cases()
        val lit = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(0xE8, 0xE4, 0xD8)) }
        val descriptions = StringBuilder()
        for ((label, size) in sizes) {
            val (w, h) = size
            val layout = widgetLayout(w, h)
            val cols = if (w < 200f) 4 else if (w < 300f) 3 else 2
            val labelH = 34
            val gap = 16
            val cellW = (w * density).toInt()
            val cellH = (h * density).toInt()
            val rows = (cases.size + cols - 1) / cols
            val sheet = Bitmap.createBitmap(cols * (cellW + gap) + gap, 60 + rows * (cellH + labelH + gap) + gap, Bitmap.Config.ARGB_8888)
            sheet.density = (density * 160).toInt() // la misma que la imagen pintada: si no, Canvas la escala
            val canvas = Canvas(sheet)
            canvas.drawColor(Color.rgb(0x5A, 0x60, 0x6E))
            val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22f; typeface = Typeface.DEFAULT_BOLD }
            canvas.drawText("$label · $layout", gap.toFloat(), 40f, ink.apply { textSize = 30f })
            ink.textSize = 20f
            descriptions.append("== $label ($layout)\n")
            cases.forEachIndexed { i, c ->
                val x = gap + (i % cols) * (cellW + gap)
                val y = 60 + (i / cols) * (cellH + labelH + gap)
                val frame = widgetFrame(c.state, layout, c.now, context, widgetPhrase(c.state, c.report, c.now))
                val moon = frame.moonPhase?.takeIf { frame.moon != MoonShow.NONE }?.let { MoonLook(it, frame.south, lit) }
                val image = paintWidget(context, frame, w, h, density, moon)
                canvas.drawText(c.name, x.toFloat(), (y + 24).toFloat(), ink)
                canvas.drawBitmap(image.bitmap, x.toFloat(), (y + labelH).toFloat(), null)
                val shown = if (image.phraseShown) frame else frame.copy(phrase = null)
                descriptions.append("${c.name}: ${widgetDescription(shown, context, image.hoursShown, image.daysShown)}  [contraste ${"%.1f".format(image.veil.minContrast)}]\n")
                image.bitmap.recycle()
            }
            File(out, label.replace(' ', '_') + ".png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            sheet.recycle()
        }
        File(out, "descripciones.txt").writeText(descriptions.toString())
    }
}
