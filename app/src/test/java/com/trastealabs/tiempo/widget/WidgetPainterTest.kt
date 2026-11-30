package com.trastealabs.tiempo.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.domain.MoonShow
import com.trastealabs.tiempo.domain.Place
import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.Warning
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.ui.scene.MoonLook
import com.trastealabs.tiempo.ui.scene.decodeBand
import com.trastealabs.tiempo.ui.theme.CristalType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * El 4×2 pintado (010, P3). Tamaños medidos en el OPPO por cable (2026-11-10), a 3 px/dp (xxhdpi):
 * - `adb shell dumpsys appwidget`: el 4×2 es `WeatherWidgetLargeReceiver` (id 35, `views_bitmap_memory` = 848.144 B con la
 *   imagen vieja a 2 px/dp, 656 × 292) y el 4×1 `WeatherWidgetReceiver` (id 36, 419.328 B = 626 × 164). No da los dp.
 * - Los dp que da el escritorio a Glance (`LocalSize`, anotado al pintar): **335,3 × 158** el 4×2. La vista que se ve mide
 *   930 × 438 px = **310 × 146 dp** (`uiautomator dump`): Android pinta la imagen algo más pequeña (×0,92) con `Crop`.
 * - CLAUDE.md: el 4×2 «≈ 328 × 146 dp» y el 4×1 313 × 82 (Android dice 328 × 90). El 2×1 (P4): 152 × 82 dp.
 * El P4 añade el 4×1 y el 2×1 (al final, «P4»).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetPainterTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val now = TestData.at(2025, 6, 10, 10, 20)
    private val density = 3f
    private val large = 328f to 146f
    private val oppoSizes = listOf(328f to 146f, 310f to 146f, 335.33f to 158f)

    /**
     * 026: el peor contraste de [t] sobre el fondo solo ([bare], la misma imagen sin textos) bajo su caja, con su color y su
     * opacidad; si va en una píldora, sobre esa píldora puesta encima del fondo. Mide del 18 al 82 % de la altura, cada 1,5 px.
     */
    private fun worstUnder(t: PaintedText, bare: Bitmap): Float {
        val pill = t.pill
        var worst = 99f
        var y = t.rect.top + t.rect.height() * 0.18f
        while (y < t.rect.top + t.rect.height() * 0.82f) {
            var x = t.rect.left + 1f
            while (x < t.rect.right - 1f) {
                val p = bare.getPixel(x.toInt().coerceIn(0, bare.width - 1), y.toInt().coerceIn(0, bare.height - 1))
                if (Color.alpha(p) == 255) {
                    val bg = if (pill == null) p else over(pill, p)
                    worst = minOf(worst, contrast(over(t.color, bg, t.alpha), bg))
                }
                x += 1.5f
            }
            y += 1.5f
        }
        return worst
    }

    private fun frameOf(
        snapshot: com.trastealabs.tiempo.domain.WeatherSnapshot = TestData.snapshot(now, currentC = 12.0),
        failed: Boolean = false,
        at: Long = now,
        layout: WidgetLayout = WidgetLayout.LARGE,
        phrase: String? = null,
    ) = widgetFrame(StoredState(snapshot, failed), layout, at, context, phrase)

    private fun paint(
        frame: WidgetFrame = frameOf(), size: Pair<Float, Float> = large, moon: MoonLook? = null, bare: Boolean = false,
    ) = paintWidget(context, frame, size.first, size.second, density, moon, bare)

    private fun warned(
        level: WarningLevel, phenomenon: String, place: Place = TestData.place, layout: WidgetLayout = WidgetLayout.LARGE,
    ): WidgetFrame {
        val w = Warning("a", level, phenomenon, "Zona", now - 3600, now + 3 * 3600, null, "", null, now - 7200)
        return frameOf(TestData.snapshot(now, place = place).let { it.copy(warnings = listOf(w)) }, layout = layout)
    }

    private fun WidgetImage.text(t: String) = texts.first { it.text == t }

    // ---------- tamaño y letra (H2) ----------

    @Test fun `el 4x2 a 328 x 146 dp y 3 px por dp da 984 x 438 px`() {
        val image = paint()
        assertEquals(984, image.bitmap.width)
        assertEquals(438, image.bitmap.height)
    }

    @Test fun `todos los textos llevan una letra de R font, un tamano de un rol y un peso de 300 a 700`() {
        val roles = listOf(
            CristalType.displayLarge, CristalType.displayMedium, CristalType.displaySmall, CristalType.headlineLarge,
            CristalType.headlineMedium, CristalType.headlineSmall, CristalType.titleLarge, CristalType.titleMedium,
            CristalType.titleSmall, CristalType.bodyLarge, CristalType.bodyMedium, CristalType.bodySmall,
            CristalType.labelLarge, CristalType.labelMedium, CristalType.labelSmall,
        ).map { it.fontSize.value to it.fontWeight!!.weight }.toSet()
        val fonts = mapOf(
            300 to R.font.google_sans_flex_300, 400 to R.font.google_sans_flex_400, 500 to R.font.google_sans_flex_500,
            600 to R.font.google_sans_flex_600, 700 to R.font.google_sans_flex_700,
        )
        val frames = listOf(frameOf(), warned(WarningLevel.RED, "temperaturas máximas"), frameOf(failed = true))
        for (f in frames) {
            for (t in paint(f).texts) {
                val key = t.sizePx / density to t.weight
                assertTrue("«${t.text}» $key no es un rol de CristalType", key in roles)
                assertTrue("«${t.text}»: peso ${t.weight}", t.weight in fonts)
                assertEquals("«${t.text}»: la letra del peso ${t.weight}", ResourcesCompat.getFont(context, fonts.getValue(t.weight)), t.typeface)
            }
        }
        val empty = paint(widgetFrame(StoredState(null, false), WidgetLayout.LARGE, now, context))
        assertTrue(empty.texts.isNotEmpty())
        empty.texts.forEach { assertTrue(it.sizePx / density to it.weight in roles) }
    }

    @Test fun `la temperatura es displayLarge de 57 y baja a displayMedium de 45 si no cabe`() {
        assertEquals(57f * density, paint().text("12°").sizePx, 0.01f)
        assertEquals(45f * density, paint(size = 328f to 120f).text("12°").sizePx, 0.01f)
    }

    // ---------- lo que hay y dónde (H8) ----------

    @Test fun `sitio, temperatura, cielo y max y min arriba, y cinco horas con su lluvia abajo, sin Ahora (025)`() {
        val image = paint()
        val hoursTop = (146f - 8f - 52f) * density
        val place = image.text("Villa Ejemplo")
        val temp = image.text("12°")
        val sky = image.text("Nublado")
        val range = image.text("Máx 18° · Mín 9°")
        listOf(place, temp, sky, range).forEach { assertTrue("«${it.text}» arriba", it.rect.centerY() < hoursTop) }
        val hourTemps = image.texts.filter { it.rect.top >= hoursTop - 1f && it.text.endsWith("°") }
        assertTrue("horas: ${hourTemps.map { it.text }}", hourTemps.size >= 5)
        val labels = image.texts.filter { it.rect.top >= hoursTop - 1f && it.text.matches(clock) }.map { it.text }
        assertEquals(listOf("11:00", "12:00", "13:00", "14:00", "15:00"), labels)
        // TestData: 20 % en todas las horas; con el porcentaje junto al icono, cada celda pide 58 dp y caben 5.
        assertEquals(5, image.texts.count { it.rect.top >= hoursTop - 1f && it.text == "20 %" })
        assertEquals(5, image.hoursShown)
    }

    @Test fun `el cielo y el max y min van a la derecha de la temperatura`() {
        val image = paint()
        val temp = image.text("12°")
        assertTrue(image.text("Nublado").rect.left > temp.rect.right)
        assertTrue(image.text("Máx 18° · Mín 9°").rect.left > temp.rect.right)
        assertEquals(328f * density - 14f * density, image.text("Nublado").rect.right, 1f)
    }

    @Test fun `cinco horas caben en el ancho sin pisarse`() {
        val image = paint(frameOf(TestData.snapshot(now, currentC = -12.0)))
        val hoursTop = (146f - 8f - 52f) * density
        val labels = image.texts
            .filter { it.rect.top >= hoursTop - 1f && (it.text.matches(Regex("\\d\\d:\\d\\d")) || it.text == "Ahora") }
            .sortedBy { it.rect.left }
        labels.zipWithNext().forEach { (a, b) -> assertTrue("${a.text} / ${b.text}", a.rect.right <= b.rect.left) }
    }

    // ---------- fondo y contraste (026) ----------

    /** Cada texto de [image], medido en los píxeles del fondo solo, llega a 4,5 (con su color, su opacidad y su píldora). */
    private fun assertReadable(label: String, frame: WidgetFrame, size: Pair<Float, Float>) {
        val image = paint(frame, size)
        val bare = paint(frame, size, bare = true).bitmap
        for (t in image.texts) {
            val r = worstUnder(t, bare)
            assertTrue("$label ${frame.backdrop} $size «${t.text}»: $r", r >= 4.5f)
        }
    }

    @Test fun `el fondo pintado es el de colorAt, sin foto`() {
        for (b in WidgetBackdrop.entries) for (size in listOf(large, 152f to 82f, 328f to 280f)) {
            val bare = paint(frameOf().copy(backdrop = b), size, bare = true).bitmap
            val w = bare.width.toFloat()
            val h = bare.height.toFloat()
            for (i in 1..9) for (j in 1..5) {
                val x = w * i / 10
                val y = h * j / 6
                val p = bare.getPixel(x.toInt(), y.toInt())
                val e = b.colorAt(x.toInt() + 0.5f, y.toInt() + 0.5f, w, h)
                for (sh in listOf(16, 8, 0)) {
                    val d = kotlin.math.abs(((p shr sh) and 0xFF) - ((e shr sh) and 0xFF))
                    assertTrue("$b $size ($x, $y): ${Integer.toHexString(p)} / ${Integer.toHexString(e)}", d <= 4)
                }
            }
        }
    }

    @Test fun `cada texto llega a 4,5 sobre cada fondo en el 4x2, el 4x1, el 2x1 y el de dias`() {
        val cases = listOf(
            Triple(WidgetLayout.LARGE, large, false), Triple(WidgetLayout.MEDIUM, 313f to 82f, false),
            Triple(WidgetLayout.SMALL, 152f to 82f, false), Triple(WidgetLayout.TALL, 328f to 210f, false),
            Triple(WidgetLayout.LARGE, large, true), Triple(WidgetLayout.SMALL, 152f to 82f, true),
        )
        for (b in WidgetBackdrop.entries) for ((layout, size, failed) in cases) {
            assertReadable("$layout${if (failed) " sin conexión" else ""}", frameOf(failed = failed, layout = layout).copy(backdrop = b), size)
        }
    }

    @Test fun `con aviso amarillo, naranja y rojo el texto se lee y la pildora se distingue en cada fondo`() {
        for (b in WidgetBackdrop.entries) for (level in WarningLevel.entries) {
            for ((layout, size) in listOf(WidgetLayout.LARGE to large, WidgetLayout.SMALL to (152f to 82f))) {
                assertReadable("$level $layout", warned(level, "tormentas", layout = layout).copy(backdrop = b), size)
            }
        }
    }

    @Test fun `antes de abrir la app, el texto de la pildora llega a 4,5 en cada fondo`() {
        val empty = widgetFrame(StoredState(null, false), WidgetLayout.LARGE, now, context)
        assertEquals(LOADING_BACKDROP, empty.backdrop)
        for (b in WidgetBackdrop.entries) {
            val frame = empty.copy(backdrop = b)
            assertEquals("Abre la app para empezar", paint(frame).texts.single().text)
            assertReadable("sin datos", frame, large)
        }
    }

    @Test fun `todo lo de encima sigue a la tinta - en un fondo claro no queda nada blanco`() {
        for (b in WidgetBackdrop.entries.filter { it.ink == WidgetInk.DARK }) {
            val frame = frameOf(failed = true).copy(backdrop = b)
            val image = paint(frame)
            assertTrue(image.texts.filter { it.pill == null }.all { it.color == WidgetInk.DARK.color })
            // El punto más claro del fondo solo, y ningún píxel (textos, iconos, píldoras) más claro que él.
            val bare = paint(frame, bare = true).bitmap
            var brightest = 0f
            for (y in 0 until bare.height step 3) for (x in 0 until bare.width step 3) {
                val p = bare.getPixel(x, y)
                if (Color.alpha(p) == 255) brightest = maxOf(brightest, luminance(p))
            }
            for (y in 0 until image.bitmap.height) for (x in 0 until image.bitmap.width) {
                val p = image.bitmap.getPixel(x, y)
                if (Color.alpha(p) == 255) assertTrue("$b ($x, $y) ${Integer.toHexString(p)}", luminance(p) <= brightest + 0.02f)
            }
        }
    }

    @Test fun `el widget ya no decodifica fotos ni mide velo`() {
        val dir = java.io.File("src/main/java/com/trastealabs/tiempo/widget")
        assertTrue(dir.absolutePath, dir.isDirectory)
        assertFalse(java.io.File(dir, "WidgetVeil.kt").exists())
        val banned = Regex("\\b(decodeBand|bandDecoder|SkyPhoto|PhotoCache|skyPhotoNow|solveVeil|solvePill|drawVeil|VEIL_[A-Z]+)\\b")
        dir.listFiles()!!.filter { it.extension == "kt" }.forEach { f ->
            val hit = banned.find(f.readText())
            assertTrue("${f.name}: ${hit?.value}", hit == null)
        }
        // Y la expresión caza lo que promete.
        assertTrue(banned.containsMatchIn("val band = bandDecoder.decode(ctx, SkyPhoto.FOG)"))
    }

    // ---------- etiqueta y nombre largo ----------

    @Test fun `un nombre largo se corta con puntos suspensivos y no pisa la pildora`() {
        val long = Place("Sanlúcar de Barrameda", "ES", TestData.place.position)
        val image = paint(warned(WarningLevel.RED, "temperaturas máximas", long))
        val all = image.texts.map { it.text }
        val place = image.texts.firstOrNull { it.text.startsWith("Sanl") } ?: error("sin sitio: $all")
        val chip = image.texts.firstOrNull { it.text.startsWith("Te") } ?: error("sin etiqueta: $all")
        assertTrue("«${place.text}» (${place.rect.right}) pisa «${chip.text}» (${chip.rect.left})", place.rect.right <= chip.rect.left)
        val extreme = paint(warned(WarningLevel.ORANGE, "tormentas", Place("San Bartolomé de Pinares del Monte Ejemplo", "ES", TestData.place.position)))
        val name = extreme.texts.first { it.text.startsWith("San ") }
        assertTrue(name.text, name.text.endsWith("…"))
        val tormentas = extreme.texts.first { it.text.startsWith("To") }
        assertTrue(name.rect.right <= tormentas.rect.left)
    }

    @Test fun `la etiqueta siempre cabe dentro del widget`() {
        val image = paint(warned(WarningLevel.RED, "temperaturas máximas", Place("Sanlúcar de Barrameda", "ES", TestData.place.position)))
        image.texts.forEach { assertTrue("«${it.text}» ${it.rect}", it.rect.left >= 0f && it.rect.right <= 984f) }
    }

    // ---------- bare, determinismo, luna ----------

    @Test fun `bare no pinta textos y deja el mismo fondo`() {
        val frame = frameOf()
        val full = paint(frame)
        val bare = paint(frame, bare = true)
        assertTrue(bare.texts.isEmpty())
        assertEquals(full.backdrop, bare.backdrop)
        assertFalse(full.bitmap.sameAs(bare.bitmap))
    }

    @Test fun `el mismo frame da el mismo bitmap`() {
        assertTrue(paint().bitmap.sameAs(paint().bitmap))
    }

    @Test fun `la luna se pinta si el frame la trae`() {
        val night = TestData.at(2025, 6, 10, 23, 30)
        val frame = frameOf(TestData.snapshot(night).let { it.copy(current = it.current.copy(weatherCode = 0, isDay = false)) }, at = night)
        assertTrue(frame.moon != MoonShow.NONE)
        val lit = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val withMoon = paint(frame, moon = MoonLook(frame.moonPhase!!, false, lit))
        val without = paint(frame)
        assertFalse(withMoon.bitmap.sameAs(without.bitmap))
    }

    @Test fun `la luna va en el despejado de noche y no en un fondo claro, donde seria un disco gris (026)`() {
        val night = TestData.at(2025, 6, 10, 23, 30)
        val lit = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        fun frame(code: Int) = frameOf(TestData.snapshot(night).let { it.copy(current = it.current.copy(weatherCode = code, isDay = false)) }, at = night)
        val clear = frame(0)
        assertEquals(WidgetBackdrop.NIGHT_CLEAR, clear.backdrop)
        assertFalse(paint(clear, moon = MoonLook(clear.moonPhase!!, false, lit)).bitmap.sameAs(paint(clear).bitmap))
        val fog = frame(45)
        assertEquals(WidgetBackdrop.FOG, fog.backdrop)
        // Sin luna en el frame: ni se pinta ni se le guarda sitio en la fila del sitio (revisión del 026).
        assertEquals(MoonShow.NONE, fog.moon)
        assertEquals(null, fog.moonPhase)
        assertTrue(paint(fog, moon = MoonLook(0.5, false, lit)).bitmap.sameAs(paint(fog).bitmap))
        val long = Place("Sanlúcar de Barrameda", "ES", TestData.place.position)
        val fogLong = frameOf(TestData.snapshot(night, place = long).let { it.copy(current = it.current.copy(weatherCode = 45, isDay = false)) }, at = night)
        assertTrue(paint(fogLong).texts.any { it.text == "Sanlúcar de Barrameda" })
    }

    @Test fun `la pildora de aviso lleva su borde donde no se distingue del fondo y no donde si (026)`() {
        // El borde es de 1 dp por dentro: a medio dp del borde izquierdo de la píldora, a la altura de su texto.
        fun edge(b: WidgetBackdrop): Int {
            val image = paint(warned(WarningLevel.YELLOW, "vientos").copy(backdrop = b))
            val chip = image.texts.first { it.pill == warningColor(WarningLevel.YELLOW) }
            val x = chip.rect.left - (6f + 13f + 3f) * density + 0.5f * density
            return image.bitmap.getPixel(x.toInt(), chip.rect.centerY().toInt())
        }
        assertTrue(needsRim(WarningLevel.YELLOW, WidgetBackdrop.FOG))
        val rimmed = edge(WidgetBackdrop.FOG)
        assertTrue(Integer.toHexString(rimmed), contrast(rimmed, WidgetBackdrop.FOG.colorAt(300f, 20f, 328f, 146f)) >= 3f)
        assertFalse(needsRim(WarningLevel.YELLOW, WidgetBackdrop.STORM))
        assertTrue(contrast(edge(WidgetBackdrop.STORM), warningColor(WarningLevel.YELLOW)) < 1.2f)
    }

    // ---------- memoria (H11) ----------

    @Test fun `la memoria con los tamanos del OPPO no pasa de la mitad de una pantalla de 1080 x 2400`() {
        val limit = 1080L * 2400 * 4 * 3 / 2 / 2 // la mitad de 1080 × 2400 × 4 × 1,5 bytes
        // Dos imágenes del tamaño que da Glance al 4×2 (SizeMode.Exact puede generar una por orientación; en horizontal no se midió).
        val sizes = listOf(335.33f to 158f, 335.33f to 158f)
        val total = sizes.sumOf { paint(size = it).bitmap.allocationByteCount.toLong() }
        assertTrue("$total B > $limit B", total <= limit)
        // Y aun con un 4×2 mucho mayor que el del OPPO (una tableta).
        assertTrue(paint(size = 600f to 300f).bitmap.allocationByteCount.toLong() <= limit)
    }

    // ---------- P4: el 4×1 y el 2×1 ----------

    private val medium = 328f to 90f
    private val mediumOppo = 313f to 82f
    private val small = 152f to 82f
    private val mediumSizes = listOf(medium, mediumOppo, 300f to 120f)
    private val roleKeys = listOf(
        CristalType.displayLarge, CristalType.displayMedium, CristalType.displaySmall, CristalType.headlineLarge,
        CristalType.headlineMedium, CristalType.headlineSmall, CristalType.titleLarge, CristalType.titleMedium,
        CristalType.titleSmall, CristalType.bodyLarge, CristalType.bodyMedium, CristalType.bodySmall,
        CristalType.labelLarge, CristalType.labelMedium, CristalType.labelSmall,
    ).map { it.fontSize.value to it.fontWeight!!.weight }.toSet()
    private val clock = Regex("\\d\\d:\\d\\d")

    /** El rol que le toca a cada texto del 4×1 y del 2×1, por lo que dice y dónde está (017 H9): no basta con que sea uno de los roles. */
    private fun expectedRole(layout: WidgetLayout, t: PaintedText): List<androidx.compose.ui.text.TextStyle> = when {
        t.text.startsWith("Villa") -> listOf(CristalType.titleMedium)
        t.text == "Nublado" -> listOf(CristalType.titleSmall)
        t.text.startsWith("Abre la app") -> listOf(CristalType.labelLarge)
        t.text.matches(Regex("-?\\d+°")) -> listOf(if (t.rect.left / density < 100f) CristalType.displaySmall else CristalType.labelMedium)
        // 025: el máx · mín es el de la app; en el 2×1 va en la línea de abajo, y en el 4×1 baja a bodySmall si no cabe.
        t.text.startsWith("Máx") -> if (layout == WidgetLayout.SMALL) listOf(CristalType.labelMedium) else listOf(CristalType.bodyMedium, CristalType.bodySmall)
        t.text.endsWith(" %") -> listOf(CristalType.labelSmall)
        t.text.matches(clock) || t.text.startsWith("Te") || t.text.startsWith("Sin conexión") -> listOf(CristalType.labelMedium)
        else -> error("«${t.text}» sin rol esperado")
    }

    private fun mediumFrame() = frameOf(layout = WidgetLayout.MEDIUM)
    private fun smallFrame() = frameOf(layout = WidgetLayout.SMALL)
    private fun paintAt(frame: WidgetFrame, size: Pair<Float, Float>, bare: Boolean = false) = paint(frame, size, bare = bare)

    @Test fun `el 4x1 a 328 x 90 y a 313 x 82 lleva sitio, temperatura, cielo, Max y Min y tres horas (025)`() {
        for (size in listOf(medium, mediumOppo)) {
            val image = paintAt(mediumFrame(), size)
            assertEquals((size.first * density).toInt(), image.bitmap.width)
            assertEquals((size.second * density).toInt(), image.bitmap.height)
            val place = image.text("Villa Ejemplo")
            val temp = image.text("12°")
            val sky = image.text("Nublado")
            val range = image.text("Máx 18° · Mín 9°")
            val hoursLeft = (size.first - 10f - 120f) * density
            listOf(place, temp, sky, range).forEach { assertTrue("«${it.text}» a la izquierda de las horas", it.rect.right <= hoursLeft) }
            assertTrue(sky.rect.left > temp.rect.right)
            val labels = image.texts.filter { it.rect.left >= hoursLeft - 1f && it.text.matches(clock) }.sortedBy { it.rect.left }
            assertEquals(listOf("11:00", "12:00", "13:00"), labels.map { it.text })
            labels.zipWithNext().forEach { (a, b) -> assertTrue("horas pegadas (025)", a.rect.right + 2f * density <= b.rect.left) }
            assertEquals(3, image.texts.count { it.rect.left >= hoursLeft - 1f && it.text.endsWith("°") })
        }
    }

    @Test fun `el 2x1 a 152 x 82 lleva icono, temperatura y debajo el Max y Min de la app, sin sitio (025)`() {
        val image = paintAt(smallFrame(), small)
        assertEquals(456, image.bitmap.width)
        assertEquals(246, image.bitmap.height)
        val temp = image.text("12°")
        val line = image.text("Máx 18° · Mín 9°")
        assertTrue(image.texts.none { it.text.startsWith("Villa") })
        assertTrue(line.rect.top >= temp.rect.bottom - 1f)
        assertTrue(line.rect.right <= (152f - 10f) * density + 1f)
        assertTrue(image.texts.none { it.text.matches(clock) })
    }

    @Test fun `en el 2x1 con la cifra mas ancha el Max y Min sigue entero, y nunca recortado (025)`() {
        val long = Place("Puerto de Navacerrada", "ES", TestData.place.position)
        val state = TestData.snapshot(now, currentC = -12.0, place = long)
        val image = paintAt(frameOf(state, layout = WidgetLayout.SMALL), small)
        val line = image.texts.first { it.text.startsWith("Máx") }
        assertEquals("Máx 18° · Mín -12°", line.text)
        assertTrue(line.rect.right <= (152f - 10f) * density + 1f)
        assertTrue(image.texts.none { it.text.contains("…") })
    }

    @Test fun `en el 4x1 y el 2x1 todos los textos son de un rol, con la letra de R font y peso de 300 a 700`() {
        val fonts = mapOf(
            300 to R.font.google_sans_flex_300, 400 to R.font.google_sans_flex_400, 500 to R.font.google_sans_flex_500,
            600 to R.font.google_sans_flex_600, 700 to R.font.google_sans_flex_700,
        )
        val cases = listOf(WidgetLayout.MEDIUM to mediumSizes, WidgetLayout.SMALL to listOf(small))
        for ((layout, sizes) in cases) for (size in sizes) {
            val frames = listOf(
                frameOf(layout = layout), warned(WarningLevel.RED, "temperaturas máximas", layout = layout),
                frameOf(failed = true, layout = layout), widgetFrame(StoredState(null, false), layout, now, context),
            )
            for (f in frames) for (t in paintAt(f, size).texts) {
                val key = t.sizePx / density to t.weight
                val roles = expectedRole(layout, t).map { it.fontSize.value to it.fontWeight!!.weight }
                assertTrue("$layout «${t.text}» $key", key in roles)
                assertEquals(ResourcesCompat.getFont(context, fonts.getValue(t.weight)), t.typeface)
            }
        }
    }

    @Test fun `la temperatura del 4x1 y del 2x1 es displaySmall de 36`() {
        assertEquals(36f * density, paintAt(mediumFrame(), medium).text("12°").sizePx, 0.01f)
        assertEquals(36f * density, paintAt(smallFrame(), small).text("12°").sizePx, 0.01f)
    }

    @Test fun `el 4x1 llega a 4,5 en cada fondo y en los tres tamanos`() {
        for (b in WidgetBackdrop.entries) for (size in mediumSizes) assertReadable("4×1", mediumFrame().copy(backdrop = b), size)
    }

    @Test fun `un tamano intermedio elige su version y no saca textos fuera`() {
        for (size in listOf(300f to 120f, 260f to 110f, 330f to 129f)) {
            val layout = widgetLayout(size.first, size.second)
            val image = paintAt(frameOf(layout = layout), size)
            val w = size.first * density
            val h = size.second * density
            image.texts.forEach {
                assertTrue("$layout $size «${it.text}» ${it.rect}", it.rect.left >= 0f && it.rect.right <= w && it.rect.top >= 0f && it.rect.bottom <= h)
            }
        }
    }

    @Test fun `con Crop a 313 x 82 ningun texto queda a menos de 2 dp del borde de arriba ni del de abajo`() {
        val sanlucar = Place("Sanlúcar de Barrameda", "ES", TestData.place.position)
        val frames = listOf(mediumFrame(), warned(WarningLevel.RED, "temperaturas máximas", sanlucar, WidgetLayout.MEDIUM))
        for (f in frames) {
            // Glance da 328 × 90 y el móvil enseña 313 × 82: Crop recorta el exceso de alto repartido arriba y abajo.
            val image = paintAt(f, medium)
            val keepH = medium.first / (313f / 82f) * density
            val cut = (medium.second * density - keepH) / 2
            image.texts.forEach {
                assertTrue("«${it.text}» ${it.rect}", it.rect.top - cut >= 2f * density && it.rect.bottom <= medium.second * density - cut - 2f * density)
            }
        }
        val s = paintAt(smallFrame(), small)
        s.texts.forEach { assertTrue("«${it.text}»", it.rect.top >= 2f * density && it.rect.bottom <= 82f * density - 2f * density) }
    }

    @Test fun `con un nombre largo y aviso, el 4x1 corta el nombre y la etiqueta no lo pisa`() {
        val long = Place("Sanlúcar de Barrameda", "ES", TestData.place.position)
        val image = paintAt(warned(WarningLevel.ORANGE, "temperaturas máximas", long, WidgetLayout.MEDIUM), mediumOppo)
        val place = image.texts.first { it.text.startsWith("S") }
        assertTrue(place.text, place.text.endsWith("…"))
        val chip = image.texts.first { it.text.startsWith("Te") }
        assertTrue(place.rect.right <= chip.rect.left)
        image.texts.forEach { assertTrue("«${it.text}»", it.rect.left >= 0f && it.rect.right <= 313f * density) }
    }

    @Test fun `en el 2x1 el aviso es una pildora con el fenomeno y sin conexion la hora del dato (025)`() {
        val warn = paintAt(warned(WarningLevel.RED, "tormentas", layout = WidgetLayout.SMALL), small)
        assertTrue(warn.texts.map { it.text }.toString(), warn.texts.any { it.text == "Tormentas" })
        assertTrue(warn.texts.none { it.text.startsWith("Villa") })
        val snapshot = TestData.snapshot(now, fetchedAt = TestData.at(2025, 6, 10, 8, 15))
        val offline = paintAt(frameOf(snapshot, failed = true, layout = WidgetLayout.SMALL), small)
        assertTrue(offline.texts.map { it.text }.toString(), offline.texts.any { it.text.endsWith("08:15") })
        // Con aviso y dato viejo, la hora del dato va detrás de la píldora: el aviso no la tapa (hallazgo 1).
        val w = Warning("a", WarningLevel.RED, "tormentas", "Zona", now - 3600, now + 3 * 3600, null, "", null, now - 7200)
        val both = paintAt(frameOf(snapshot.copy(warnings = listOf(w)), failed = true, layout = WidgetLayout.SMALL), small)
        val pill = both.texts.first { it.text.startsWith("Torm") }
        val time = both.texts.first { it.text == "08:15" }
        assertTrue(time.rect.left >= pill.rect.right)
        assertTrue(time.rect.right <= (152f - 10f) * density + 1f)
    }

    @Test fun `en el 2x1 la lluvia pierde el las antes que la hora (025)`() {
        val image = paintAt(smallFrame().let { it.copy(rain = "Nieve hasta las 12:00", rainIcon = it.skyIcon) }, small)
        assertTrue(image.texts.map { it.text }.toString(), image.texts.any { it.text == "Nieve hasta 12:00" })
        val fits = paintAt(smallFrame().let { it.copy(rain = "Lluvia a las 16:00", rainIcon = it.skyIcon) }, small)
        assertTrue(fits.texts.any { it.text == "Lluvia a las 16:00" })
    }

    @Test fun `en el 4x1 la hora de un dato viejo nunca se recorta, ni con aviso (025, hallazgo 1)`() {
        val yesterday = TestData.snapshot(now, fetchedAt = TestData.at(2025, 6, 9, 8, 20))
        for (size in listOf(mediumOppo, medium)) {
            val offline = paintAt(frameOf(yesterday, failed = true, layout = WidgetLayout.MEDIUM), size)
            assertTrue(offline.texts.map { it.text }.toString(), offline.texts.any { it.text.endsWith("ayer 08:20") })
            val w = Warning("a", WarningLevel.YELLOW, "vientos", "Zona", now - 3600, now + 3 * 3600, null, "", null, now - 7200)
            val both = paintAt(frameOf(yesterday.copy(warnings = listOf(w)), failed = true, layout = WidgetLayout.MEDIUM), size)
            val texts = both.texts.map { it.text }
            assertTrue(texts.toString(), texts.any { it.endsWith("ayer 08:20") })
            assertTrue(texts.toString(), texts.contains("Vientos"))
            assertTrue(texts.toString(), texts.none { it.contains("…") })
        }
    }

    @Test fun `en el 4x1 estrecho con luna, aviso y dato viejo, el aviso se lee y nada se sale (025, revision)`() {
        val yesterday = TestData.snapshot(now, fetchedAt = TestData.at(2025, 6, 9, 8, 20))
        val w = Warning("a", WarningLevel.ORANGE, "temperaturas máximas", "Zona", now - 3600, now + 3 * 3600, null, "", null, now - 7200)
        for (size in listOf(210f to 129f, 235f to 82f, 200f to 82f, 313f to 82f)) {
            val layout = widgetLayout(size.first, size.second)
            val base = frameOf(yesterday.copy(warnings = listOf(w)), failed = true, layout = layout).copy(moon = MoonShow.CLEAR)
            val image = paintAt(base, size)
            val texts = image.texts.map { it.text }
            val pill = image.texts.firstOrNull { it.text.startsWith("Tem") } ?: error("$size sin aviso: $texts")
            assertTrue("$size: «${pill.text}»", pill.text.removeSuffix("…").length >= 3)
            // Las horas empiezan donde acaba la fila de arriba: nada del sitio ni de la etiqueta entra en ellas.
            val firstHour = image.texts.filter { it.text.matches(clock) }.minOf { it.rect.left }
            image.texts.filter { it.rect.top < 30f * density && !it.text.matches(clock) }.forEach {
                assertTrue("$size «${it.text}» pisa las horas", it.rect.right <= firstHour)
            }
            // Y sin aviso, la píldora de sin conexión dice la hora entera.
            val offline = paintAt(frameOf(yesterday, failed = true, layout = layout).copy(moon = MoonShow.CLEAR), size)
            assertTrue("$size ${offline.texts.map { it.text }}", offline.texts.any { it.text.endsWith("ayer 08:20") })
        }
    }

    @Test fun `antes de abrir la app, Abre la app en el 2x1 y la frase entera en el 4x1`() {
        val s = paintAt(widgetFrame(StoredState(null, false), WidgetLayout.SMALL, now, context), small)
        assertEquals("Abre la app", s.texts.single().text)
        val m = paintAt(widgetFrame(StoredState(null, false), WidgetLayout.MEDIUM, now, context), medium)
        assertEquals("Abre la app para empezar", m.texts.single().text)
    }

    @Test fun `bare en el 4x1 y el 2x1 no pinta textos`() {
        assertTrue(paintAt(mediumFrame(), medium, bare = true).texts.isEmpty())
        assertTrue(paintAt(smallFrame(), small, bare = true).texts.isEmpty())
    }

    @Test fun `la memoria de los tres tamanos juntos sigue bajo la mitad de una pantalla`() {
        val limit = 1080L * 2400 * 4 * 3 / 2 / 2
        val total = paintAt(mediumFrame(), medium).bitmap.allocationByteCount.toLong() +
            paintAt(smallFrame(), small).bitmap.allocationByteCount.toLong() +
            paint(size = 335.33f to 158f).bitmap.allocationByteCount.toLong()
        assertTrue("$total B > $limit B", total <= limit)
    }

    // ---------- 025 · el de días (4×3) ----------

    private val tall = 328f to 210f

    @Test fun `el de dias lleva las horas y debajo una fila de dias, sin pisarse y dentro (025)`() {
        val image = paint(frameOf(layout = WidgetLayout.TALL), tall)
        val hours = image.texts.filter { it.text.matches(clock) }
        val days = image.texts.filter { it.text in listOf("Mié", "Jue", "Vie", "Sáb", "Dom") }
        assertEquals(5, image.daysShown)
        assertEquals(5, days.size)
        assertTrue(days.minOf { it.rect.top } >= hours.maxOf { it.rect.bottom })
        // Máxima y mínima en la misma línea, la mínima más apagada.
        val max = image.text("19°").let { image.texts.first { t -> t.text == "19°" && t.rect.top > days.first().rect.top } }
        val min = image.texts.first { it.text == "10°" && it.rect.top == max.rect.top }
        assertTrue(min.rect.left >= max.rect.right && min.alpha < max.alpha)
        image.texts.forEach {
            assertTrue("«${it.text}» ${it.rect}", it.rect.left >= 0f && it.rect.right <= 328f * density && it.rect.bottom <= 210f * density)
        }
    }

    @Test fun `la memoria del de dias cabe (025)`() {
        val limit = 1080L * 2400 * 4 / 2
        assertTrue(paint(frameOf(layout = WidgetLayout.TALL), 328f to 280f).bitmap.allocationByteCount <= limit)
    }

    // ---------- 017 P1 ----------

    @Test fun `con 1, 3 y 5 horas las horas se reparten por todo el ancho sin hueco a la derecha (017 H4)`() {
        for (n in listOf(1, 3, 5)) {
            val base = frameOf()
            val image = paint(base.copy(hours = base.hours.take(n)))
            val hoursTop = (146f - 8f - 52f) * density
            val labels = image.texts.filter { it.rect.top >= hoursTop - 1f && (it.text.matches(clock) || it.text == "Ahora") }.sortedBy { it.rect.left }
            assertEquals(n, labels.size)
            val share = (328f - 28f) / n * density
            val last = labels.last().rect
            assertEquals("$n horas: la última celda acaba en el borde", (328f - 14f) * density, (last.left + last.right) / 2 + share / 2, 1.5f)
            labels.zipWithNext().forEach { (a, b) -> assertTrue("horas pegadas (025)", a.rect.right + 2f * density <= b.rect.left) }
        }
    }

    @Test fun `con 1 y 2 horas el 4x1 las reparte por el ancho de las horas`() {
        for (n in listOf(1, 2)) {
            val base = mediumFrame()
            val image = paintAt(base.copy(hours = base.hours.take(n)), mediumOppo)
            val labels = image.texts.filter { it.text.matches(clock) || it.text == "Ahora" }.sortedBy { it.rect.left }
            assertEquals(n, labels.size)
            val right = (313f - 10f) * density
            val last = labels.last().rect
            assertEquals(right, (last.left + last.right) / 2 + (120f / n / 2) * density, 1.5f)
        }
    }

    @Test fun `el texto de la pildora de sin conexion llega a 4,5 en cada fondo (017 H4, 026)`() {
        for (size in listOf(large, mediumOppo)) for (b in WidgetBackdrop.entries) {
            val layout = if (size == large) WidgetLayout.LARGE else WidgetLayout.MEDIUM
            val frame = frameOf(failed = true, layout = layout).copy(backdrop = b)
            val image = paint(frame, size)
            val chip = image.texts.firstOrNull { it.text.endsWith("10:20") } ?: error("$layout $b: ${image.texts.map { it.text }}")
            assertEquals(b.ink.pill, chip.pill)
            assertTrue("$layout $b", worstUnder(chip, paint(frame, size, bare = true).bitmap) >= 4.5f)
        }
    }

    @Test fun `el 4x1 a 280 dp deja el nombre con 6 letras o mas, el cielo entero y dos horas dentro (017 H3, 025)`() {
        val narrow = 280f to 82f
        val long = Place("Villanueva de la Serena", "ES", TestData.place.position)
        for (level in listOf(WarningLevel.RED, WarningLevel.YELLOW)) {
            val image = paintAt(warned(level, "temperaturas máximas", long, WidgetLayout.MEDIUM), narrow)
            val name = image.texts.first { it.text.startsWith("Villa") }
            assertTrue("«${name.text}» tiene menos de 6 letras", name.text.removeSuffix("…").length >= 6)
            val chip = image.texts.first { it.text.startsWith("Te") }
            assertTrue(name.rect.right <= chip.rect.left)
        }
        val image = paintAt(mediumFrame(), narrow)
        val wide = paintAt(mediumFrame(), mediumOppo)
        assertEquals("Nublado", image.text("Nublado").text)
        assertEquals("Villa Ejemplo", image.text("Villa Ejemplo").text)
        val hours = image.texts.filter { it.text.matches(clock) }.sortedBy { it.rect.left }
        assertEquals(2, hours.size) // 025: por debajo de 300 dp, dos horas (las celdas de 40 dp ya no se pegan)
        hours.zipWithNext().forEach { (a, b) -> assertTrue(a.rect.right <= b.rect.left) }
        assertTrue(hours.last().rect.right <= (280f - 10f) * density)
        // El cielo y la temperatura quedan donde estaban a 313 dp.
        assertEquals(wide.text("12°").rect.left, image.text("12°").rect.left, 0.5f)
        assertEquals(wide.text("Nublado").rect.left, image.text("Nublado").rect.left, 0.5f)
    }

    // ---------- 018 P3: la frase del parte en el 4×2 ----------

    private val shortPhrase = "Sol toda la tarde"
    private val longPhrase = "Mañana fresca, de 12°; sol y viento fuerte por la tarde"
    private val stormPhrase = "Tormentas desde las 17:00 y chubascos fuertes de noche."
    private val phraseSizeDp = CristalType.bodySmall.fontSize.value
    private val hoursTopPx = (146f - 8f - 52f) * density
    private val topRowBottomPx = 30f * density

    private fun PaintedText.isPhrase() = sizePx / density == phraseSizeDp && weight == 400
    private fun WidgetImage.phraseLines() = texts.filter { it.isPhrase() }.sortedBy { it.rect.top }

    /** Ningún texto se sale del widget ni de la zona de en medio (entre la fila de arriba y las horas), y ninguno pisa a otro. */
    private fun assertPhraseClean(image: WidgetImage, label: String, size: Pair<Float, Float> = large) {
        val widthPx = size.first * density
        val heightPx = size.second * density
        val hoursTopPx = (size.second - 8f - 52f) * density
        val lines = image.phraseLines()
        assertTrue("$label: sin líneas de frase", lines.isNotEmpty())
        for (t in image.texts) {
            assertTrue("$label «${t.text}» fuera: ${t.rect}", t.rect.left >= 0f && t.rect.right <= widthPx && t.rect.top >= 0f && t.rect.bottom <= heightPx)
        }
        for (l in lines) {
            assertTrue("$label «${l.text}» sube a la fila de arriba", l.rect.top >= topRowBottomPx - 1f)
            assertTrue("$label «${l.text}» baja a las horas", l.rect.bottom <= hoursTopPx + 1f)
        }
        // Las líneas de la frase y el máx/mín no pisan a nadie (la caja de línea de la cifra grande es más alta que sus dígitos, no cuenta).
        val mine = lines + image.texts.filter { it.text.startsWith("Máx ") }
        for (a in mine) for (b in image.texts) {
            if (a === b || (b.text.startsWith("Máx ") && a.text.startsWith("Máx "))) continue
            if (b.text.matches(Regex("-?\\d+°")) && b.rect.height() > 40f * density) continue
            assertFalse("$label «${a.text}» ${a.rect} pisa «${b.text}» ${b.rect}", android.graphics.RectF.intersects(a.rect, b.rect))
        }
        val temp = image.texts.first { it.rect.height() > 40f * density }
        for (a in mine) assertTrue("$label «${a.text}» pisa la cifra ${temp.rect}", a.rect.left >= temp.rect.right)
    }

    @Test fun `la frase demo de 55 mide 55 caracteres y lleva n con tilde, tilde y grados`() {
        assertEquals(55, com.trastealabs.tiempo.demo.demoPhrase("long")!!.length)
        assertEquals(longPhrase, com.trastealabs.tiempo.demo.demoPhrase("long"))
        assertTrue(longPhrase.any { it == 'ñ' } && longPhrase.contains('°'))
        assertEquals(55, stormPhrase.length)
        assertTrue(shortPhrase.length < 40)
    }

    @Test fun `con frase corta va en una linea, en lugar de la palabra del cielo, con el max y min debajo`() {
        val image = paint(frameOf(phrase = shortPhrase))
        val lines = image.phraseLines()
        assertEquals(listOf(shortPhrase), lines.map { it.text })
        assertTrue("no hay palabra del cielo", image.texts.none { it.text == "Nublado" })
        val range = image.text("Máx 18° · Mín 9°")
        assertTrue(range.rect.top >= lines.last().rect.bottom - 1f)
        // Alineada a la derecha, en el borde de 314 dp.
        assertEquals((328f - 14f) * density, lines.single().rect.right, 1f)
        assertEquals((328f - 14f) * density, range.rect.right, 1f)
        assertTrue(lines.single().rect.left > image.text("12°").rect.right)
        assertPhraseClean(image, "corta")
    }

    @Test fun `la frase va a 12 sp de peso 400 con la tinta principal del fondo, la letra de R font`() {
        val image = paint(frameOf(phrase = longPhrase))
        for (l in image.phraseLines()) {
            assertEquals(12f * density, l.sizePx, 0.01f)
            assertEquals(400, l.weight)
            assertEquals(image.backdrop.ink.primary, l.alpha, 0.001f)
            assertEquals(image.backdrop.ink.color, l.color)
            assertEquals(ResourcesCompat.getFont(context, R.font.google_sans_flex_400), l.typeface)
        }
    }

    @Test fun `con la de 55 caracteres va en dos lineas enteras, sin puntos suspensivos, y nada se sale ni se pisa`() {
        for (phrase in listOf(longPhrase, stormPhrase)) for (size in oppoSizes) {
            val image = paint(frameOf(phrase = phrase), size = size)
            val lines = image.phraseLines()
            assertTrue(image.texts.none { it.text.contains("…") })
            if (size.first >= 328f) {
                // A 328 dp y más (lo que da Glance al 4×2 del OPPO) las dos de 55 caben en dos líneas.
                assertEquals("$phrase a $size", 2, lines.size)
                assertEquals(phrase, lines.joinToString(" ") { it.text })
                // Cada línea cabe entre la cifra y el borde derecho, con el icono del cielo.
                val temp = image.text("12°")
                for (l in lines) assertTrue("«${l.text}»", l.rect.left >= temp.rect.right + (10f + 22f) * density - 1f)
                assertPhraseClean(image, "55 ${phrase.take(8)} a $size", size)
            } else if (lines.isEmpty()) {
                // A 310 dp puede no caber: entonces es el widget de hoy, con la palabra del cielo, nunca a medias.
                assertTrue("$phrase a $size", image.texts.any { it.text == "Nublado" })
            } else {
                assertEquals(phrase, lines.joinToString(" ") { it.text })
            }
        }
    }

    @Test fun `con frase la palabra del cielo no sale y la cifra y las horas no se mueven`() {
        val frame = frameOf(phrase = longPhrase)
        val image = paint(frame)
        val plain = paint(frameOf())
        assertEquals(plain.text("12°").rect, image.text("12°").rect)
        assertTrue(image.texts.none { it.text == frame.skyText })
        val hours = { i: WidgetImage -> i.texts.filter { it.rect.top >= hoursTopPx - 1f }.map { it.text to it.rect } }
        assertEquals(hours(plain), hours(image))
        assertFalse(plain.bitmap.sameAs(image.bitmap))
    }

    @Test fun `el bloque de la frase y el max y min se centra entre la fila de arriba y las horas`() {
        for ((phrase, lines) in listOf(shortPhrase to 1, longPhrase to 2)) {
            val image = paint(frameOf(phrase = phrase))
            val ls = image.phraseLines()
            assertEquals(lines, ls.size)
            val range = image.text("Máx 18° · Mín 9°")
            val top = ls.first().rect.top
            val bottom = range.rect.bottom
            assertEquals("alto del bloque", (lines * 16f + 20f) * density, bottom - top, 1f)
            assertEquals("centrado", (topRowBottomPx + hoursTopPx) / 2, (top + bottom) / 2, 1.5f)
        }
    }

    @Test fun `con aviso o sin conexion la etiqueta sigue arriba y la frase debajo, sin pisarse`() {
        val withWarning = warned(WarningLevel.RED, "temperaturas máximas").copy(phrase = longPhrase)
        val offline = frameOf(failed = true, phrase = longPhrase)
        val sanlucar = Place("Sanlúcar de Barrameda", "ES", TestData.place.position)
        val both = warned(WarningLevel.ORANGE, "tormentas", sanlucar).copy(phrase = stormPhrase)
        for ((label, frame) in listOf("aviso" to withWarning, "sin conexión" to offline, "aviso y nombre largo" to both)) {
            val image = paint(frame)
            assertPhraseClean(image, label)
            val chip = image.texts.first { it.text.startsWith("Te") || it.text.startsWith("To") || it.text.endsWith("10:20") }
            for (l in image.phraseLines()) assertTrue("$label: «${chip.text}» sobre «${l.text}»", chip.rect.bottom <= l.rect.top)
        }
    }

    @Test fun `con la cifra mas ancha y la frase de 55 que no cabe, se pinta la palabra del cielo y nunca la frase a medias`() {
        // «-12°» ocupa más y deja menos ancho a la frase; si en dos líneas no entera, el widget queda como el de hoy.
        val wide = TestData.snapshot(now, currentC = -12.0)
        val tight = "Intervalos de nubes y claros, probables chubascos hoy"
        val fits = paint(frameOf(wide, phrase = longPhrase))
        val noFit = paint(frameOf(wide, phrase = "Sin precipitaciones apreciables ni nubosidad relevante"))
        assertTrue("sin frase", noFit.phraseLines().isEmpty())
        assertTrue("palabra del cielo", noFit.texts.any { it.text == "Nublado" })
        assertTrue(noFit.texts.none { it.text.contains("…") })
        assertTrue(noFit.bitmap.sameAs(paint(frameOf(wide)).bitmap))
        assertFalse(noFit.phraseShown)
        assertTrue(fits.phraseShown)
        // Y la misma frase en un widget estrecho tampoco cabe, nunca recortada.
        val narrow = paint(frameOf(phrase = tight), size = 200f to 146f)
        assertTrue(narrow.texts.map { it.text }.toString(), narrow.texts.none { it.text.contains("…") && (it.isPhrase() || it.text.startsWith("Máx")) })
        assertTrue(fits.phraseLines().all { !it.text.contains("…") })
    }

    @Test fun `una palabra mas ancha que la linea tampoco se pinta recortada`() {
        val image = paint(frameOf(phrase = "Supercalifragilisticoespialidosoextraordinariamente"))
        assertTrue(image.phraseLines().isEmpty())
        assertTrue(image.texts.any { it.text == "Nublado" })
    }

    @Test fun `sin frase, o con una en blanco, la imagen es identica a la de hoy pixel a pixel`() {
        val plain = paint(frameOf())
        assertTrue(plain.bitmap.sameAs(paint(frameOf(phrase = null)).bitmap))
        assertTrue(plain.bitmap.sameAs(paint(frameOf(phrase = "")).bitmap))
        assertTrue(plain.bitmap.sameAs(paint(frameOf(phrase = "   ")).bitmap))
        assertEquals(plain.texts.map { it.text }, paint(frameOf(phrase = null)).texts.map { it.text })
        assertTrue(plain.texts.any { it.text == "Nublado" })
    }

    @Test fun `en el 4x1 y el 2x1 la frase no cambia nada`() {
        for ((layout, size) in listOf(WidgetLayout.MEDIUM to mediumOppo, WidgetLayout.SMALL to small)) {
            val plain = paintAt(frameOf(layout = layout), size)
            val with = paintAt(frameOf(layout = layout, phrase = longPhrase), size)
            assertTrue("$layout", plain.bitmap.sameAs(with.bitmap))
        }
        // Aunque el frame traiga la frase a la fuerza, el pintor del 4×1 y del 2×1 no la dibuja.
        val forced = frameOf(layout = WidgetLayout.MEDIUM).copy(phrase = longPhrase)
        assertTrue(paintAt(forced, mediumOppo).texts.none { it.text.contains("Mañana fresca") })
    }

    @Test fun `con menos de 6 horas las horas se reparten como hoy y la frase no se toca`() {
        for (n in listOf(1, 3, 5)) {
            val base = frameOf(phrase = longPhrase)
            val frame = base.copy(hours = base.hours.take(n))
            val image = paint(frame)
            val noPhrase = paint(frame.copy(phrase = null))
            val labels = { i: WidgetImage -> i.texts.filter { it.rect.top >= hoursTopPx - 1f }.map { it.text to it.rect } }
            assertEquals("$n horas", labels(noPhrase), labels(image))
            assertEquals(2, image.phraseLines().size)
            assertPhraseClean(image, "$n horas")
        }
    }

    @Test fun `el texto de la frase llega a 4,5 en cada fondo, de dia y de noche, con aviso y con la mas larga`() {
        val night = TestData.at(2025, 6, 10, 23, 30)
        val nightSnapshot = TestData.snapshot(night, currentC = 14.0).let { it.copy(current = it.current.copy(isDay = false)) }
        val cases = listOf(
            "corta" to frameOf(phrase = shortPhrase),
            "55" to frameOf(phrase = longPhrase),
            "tormentas" to frameOf(phrase = stormPhrase),
            "aviso" to warned(WarningLevel.ORANGE, "tormentas").copy(phrase = stormPhrase),
            "sin conexión" to frameOf(failed = true, phrase = stormPhrase),
            "noche" to frameOf(nightSnapshot, at = night, phrase = longPhrase),
        )
        for ((label, base) in cases) for (b in WidgetBackdrop.entries) for (size in oppoSizes) {
            assertReadable(label, base.copy(backdrop = b), size)
        }
    }

    @Test fun `la frase con n con tilde, tilde y grados se pinta entera`() {
        val image = paint(frameOf(phrase = "Mañana, más frío: 5° a las 08:00; después, sol"))
        assertEquals("Mañana, más frío: 5° a las 08:00; después, sol", image.phraseLines().joinToString(" ") { it.text })
    }
}
