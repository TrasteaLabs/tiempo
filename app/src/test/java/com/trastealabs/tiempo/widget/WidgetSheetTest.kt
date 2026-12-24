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
import com.trastealabs.tiempo.domain.Scene
import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.ui.scene.MoonCache
import com.trastealabs.tiempo.ui.scene.MoonLook
import org.junit.Assume.assumeTrue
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

    /** Una situación: su nombre, lo guardado, la hora a la que se mira y el parte de la IA (si lo hay). */
    private class Case(val name: String, val state: StoredState, val now: Long, val report: AiReport? = null)

    private fun withWarning(state: StoredState, level: WarningLevel? = null, phenomenon: String? = null): StoredState {
        val s = state.snapshot ?: return state
        return state.copy(snapshot = s.copy(warnings = s.warnings.map { it.copy(level = level ?: it.level, phenomenon = phenomenon ?: it.phenomenon) }))
    }

    private fun withTemp(state: StoredState, c: Double): StoredState =
        state.copy(snapshot = state.snapshot?.let { it.copy(current = it.current.copy(temperatureC = c)) })

    private fun sky(state: StoredState, code: Int): StoredState =
        state.copy(snapshot = state.snapshot?.let { it.copy(current = it.current.copy(weatherCode = code)) })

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
            // 031: las noches con nubes, niebla y nieve, el calor de 30 a 37°, las lunas y lo que más aprieta.
            Case("Calor, 33°", demoRain(withTemp(demo(Scene.SUN_HOT), 33.0), "none", day), day),
            Case("Noche nublada", sky(demoRain(demo(Scene.NIGHT_CLEAR, now = night), "chance", night), 3), night),
            Case("Noche de niebla", sky(demo(Scene.NIGHT_CLEAR, now = night), 45), night),
            Case("Noche de nieve", sky(withTemp(demo(Scene.NIGHT_CLEAR, now = night), -2.0), 73), night),
            Case("Noche de lluvia, sitio largo", demo(Scene.NIGHT_RAIN, now = night, place = demoLongPlace), night),
            Case("Noche, luna llena", demoState(Scene.NIGHT_CLEAR, null, night, moonPhase = 0.5), night),
            Case("Noche, luna creciente", demoState(Scene.NIGHT_CLEAR, null, night, moonPhase = 0.2), night),
            Case("Noche, luna nueva", demoState(Scene.NIGHT_CLEAR, null, night, moonPhase = 0.01), night),
            Case("−12°, aviso de frío y dato de ayer", withWarning(withTemp(demo(Scene.SNOW, DemoBadge.WARNING, now = day - 26 * 3600), -12.0), WarningLevel.ORANGE, "temperaturas mínimas").let { s ->
                s.copy(snapshot = s.snapshot!!.copy(warnings = s.snapshot!!.warnings.map { it.copy(expires = day + 3 * 3600) }))
            }, day),
            Case("41°, aviso rojo y lluvia", withWarning(demoRain(demo(Scene.SUN_SCORCHING, DemoBadge.WARNING), "full", day), WarningLevel.RED, "temperaturas máximas"), day),
            Case("Poco nuboso", sky(demo(Scene.CLOUDS), 2), day),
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

    /**
     * 026: la hoja de solo fondos, para elegir y afinar la paleta: cada fondo a 328 × 146 con texto de muestra en sus dos
     * opacidades, la píldora de «Sin conexión» y la de aviso amarillo y roja (con su borde si lo lleva).
     */
    @Test fun `pinta la hoja de fondos`() {
        val name = System.getProperty("widgetSheet")
        assumeTrue("solo con -PwidgetSheet", !name.isNullOrBlank())
        val out = File("build/widget-sheet/$name").apply { mkdirs() }
        val d = 2f
        val w = 328f
        val h = 146f
        val cols = 3
        val all = WidgetBackdrop.entries
        val cellW = (w * d).toInt()
        val cellH = (h * d).toInt()
        val gap = 16
        val labelH = 34
        val rows = (all.size + cols - 1) / cols
        val sheet = Bitmap.createBitmap(cols * (cellW + gap) + gap, rows * (cellH + labelH + gap) + gap, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.rgb(0x5A, 0x60, 0x6E))
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 20f; typeface = Typeface.DEFAULT_BOLD }
        fun face(res: Int) = androidx.core.content.res.ResourcesCompat.getFont(context, res)
        all.forEachIndexed { i, b ->
            val x0 = gap + (i % cols) * (cellW + gap).toFloat()
            val y0 = gap + (i / cols) * (cellH + labelH + gap).toFloat()
            canvas.drawText("${b.name} · ${b.ink.name}", x0, y0 + 24f, label)
            val cell = Bitmap.createBitmap(cellW, cellH, Bitmap.Config.ARGB_8888)
            val c = Canvas(cell)
            drawBackdrop(c, b, cellW.toFloat(), cellH.toFloat())
            fun text(t: String, x: Float, y: Float, size: Float, weight: Int, alpha: Float) = c.drawText(t, x * d, y * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = face(if (weight <= 300) com.trastealabs.tiempo.R.font.google_sans_flex_300 else if (weight <= 400) com.trastealabs.tiempo.R.font.google_sans_flex_400 else com.trastealabs.tiempo.R.font.google_sans_flex_500)
                textSize = size * d
                color = b.ink.color
                this.alpha = (alpha * 255).toInt()
            })
            text("Madrid", 14f, 24f, 16f, 500, b.ink.primary)
            text("24°", 14f, 82f, 57f, 300, b.ink.primary)
            text("Despejado", 210f, 60f, 14f, 500, b.ink.primary)
            text("Máx 26° · Mín 12°", 196f, 80f, 14f, 400, b.ink.secondary)
            listOf("11:00", "12:00", "13:00", "14:00", "15:00").forEachIndexed { k, t -> text(t, 18f + k * 62f, 112f, 12f, 500, b.ink.secondary) }
            listOf("21°", "23°", "24°", "25°", "26°").forEachIndexed { k, t -> text(t, 24f + k * 62f, 136f, 12f, 500, b.ink.primary) }
            fun pill(left: Float, top: Float, wDp: Float, color: Int, rim: Int?) {
                val r = android.graphics.RectF(left * d, top * d, (left + wDp) * d, (top + 20f) * d)
                c.drawRoundRect(r, 10f * d, 10f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
                if (rim != null) c.drawRoundRect(r.apply { inset(0.5f * d, 0.5f * d) }, 9.5f * d, 9.5f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = d; this.color = rim
                })
            }
            pill(150f, 10f, 70f, b.ink.pill, null)
            text("Sin conexión", 158f, 24f, 12f, 500, 1f)
            pill(226f, 10f, 44f, warningColor(WarningLevel.YELLOW), if (needsRim(WarningLevel.YELLOW, b)) b.ink.rim else null)
            pill(276f, 10f, 40f, warningColor(WarningLevel.RED), if (needsRim(WarningLevel.RED, b)) b.ink.rim else null)
            clearCornersForSheet(c, cellW.toFloat(), cellH.toFloat(), WIDGET_CORNER * d)
            canvas.drawBitmap(cell, x0, y0 + labelH, null)
            cell.recycle()
        }
        File(out, "fondos.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        sheet.recycle()
    }

    private fun clearCornersForSheet(canvas: Canvas, w: Float, h: Float, radius: Float) {
        val outside = android.graphics.Path().apply {
            fillType = android.graphics.Path.FillType.EVEN_ODD
            addRect(0f, 0f, w, h, android.graphics.Path.Direction.CW)
            addRoundRect(0f, 0f, w, h, radius, radius, android.graphics.Path.Direction.CW)
        }
        canvas.drawPath(outside, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR) })
    }

    @Test fun `pinta la hoja de contactos`() {
        val name = System.getProperty("widgetSheet")
        assumeTrue("solo con -PwidgetSheet", !name.isNullOrBlank())
        val out = File("build/widget-sheet/$name").apply { mkdirs() }
        val density = 2f
        val cases = cases()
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
                val moon = frame.moonPhase?.let { MoonLook(it, frame.south, MoonCache.litNow(context, it, frame.south)) }
                val image = paintWidget(context, frame, w, h, density, moon)
                canvas.drawText(c.name, x.toFloat(), (y + 24).toFloat(), ink)
                canvas.drawBitmap(image.bitmap, x.toFloat(), (y + labelH).toFloat(), null)
                val shown = if (image.phraseShown) frame else frame.copy(phrase = null)
                descriptions.append("${c.name}: ${widgetDescription(shown, context, image.hoursShown, image.daysShown)}  [fondo ${image.backdrop}]\n")
                image.bitmap.recycle()
            }
            File(out, label.replace(' ', '_') + ".png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            sheet.recycle()
        }
        File(out, "descripciones.txt").writeText(descriptions.toString())
    }
}
