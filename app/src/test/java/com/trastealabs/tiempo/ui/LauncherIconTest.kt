package com.trastealabs.tiempo.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.R
import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 031 · El icono: el sol asoma detrás de la nube (antes quedaba tapado entero) y hay capa de un solo color. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherIconTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val px = 432 // el lienzo de 108, a 4 px por dp

    private fun draw(d: Drawable, size: Int = px): Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
        d.setBounds(0, 0, size, size)
        d.draw(Canvas(it))
    }

    private fun Bitmap.at(x: Float, y: Float) = getPixel((x * width / 108).toInt(), (y * height / 108).toInt())
    private val icon get() = context.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable

    @Test fun `el sol se ve y la nube va delante (W01)`() {
        val front = draw(icon.foreground)
        val sun = front.at(42f, 42f)
        assertTrue(Integer.toHexString(sun), Color.red(sun) > 230 && Color.blue(sun) < 150)
        val cloud = front.at(58f, 60f)
        assertTrue(Integer.toHexString(cloud), Color.red(cloud) > 230 && Color.blue(cloud) > 200)
        assertEquals("el fondo tapa todo el lienzo", 255, Color.alpha(draw(icon.background).at(1f, 1f)))
    }

    @Test fun `la capa de un color deja un hueco entre el sol y la nube, y todo cabe en la zona segura (PLAT-14)`() {
        val mono = draw(checkNotNull(icon.monochrome))
        assertEquals(255, Color.alpha(mono.at(42f, 42f)))
        assertEquals(255, Color.alpha(mono.at(58f, 60f)))
        // Entre los dos, por la línea que une sus centros, hay un tramo vacío.
        val gap = (0..100).map { mono.at(47f + 11f * it / 100, 47f + 12f * it / 100) }.count { Color.alpha(it) == 0 }
        assertTrue("$gap", gap >= 10)
        for (layer in listOf(mono, draw(icon.foreground))) for (x in 0 until 108) for (y in 0 until 108) {
            if (Color.alpha(layer.at(x.toFloat(), y.toFloat())) > 40) assertTrue("($x, $y)", hypot(x - 54.0, y - 54.0) <= 33.5)
        }
    }

    /** Con `-PwidgetSheet=<nombre>`, el icono a varios tamaños en `app/build/widget-sheet/<nombre>/icono.png`, para verlo. */
    @Test fun `pinta el icono`() {
        val name = System.getProperty("widgetSheet")
        org.junit.Assume.assumeTrue(!name.isNullOrBlank())
        val sheet = Bitmap.createBitmap(1300, 560, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet).apply { drawColor(0xFF20262F.toInt()) }
        fun circle(size: Int, x: Float, y: Float, vararg layers: Drawable) {
            c.save()
            c.translate(x, y)
            c.clipPath(Path().apply { addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW) })
            // Se ven los 72 dp de en medio de los 108.
            val full = (size * 1.5f).toInt()
            c.translate(-(full - size) / 2f, -(full - size) / 2f)
            layers.forEach { c.drawBitmap(draw(it, full), 0f, 0f, null) }
            c.restore()
        }
        val tinted = checkNotNull(icon.monochrome).mutate().apply { setTint(0xFF1D3B5C.toInt()) }
        circle(480, 30f, 40f, icon.background, icon.foreground)
        circle(144, 540f, 40f, icon.background, icon.foreground)
        circle(72, 710f, 40f, icon.background, icon.foreground)
        circle(300, 540f, 220f, android.graphics.drawable.ColorDrawable(0xFFD3E4F7.toInt()), tinted)
        c.drawBitmap(draw(checkNotNull(ContextCompat.getDrawable(context, R.drawable.ic_notification)), 300), 900f, 40f, null)
        c.drawBitmap(draw(checkNotNull(ContextCompat.getDrawable(context, R.drawable.ic_notification)), 72), 900f, 400f, null)
        File("build/widget-sheet/$name").apply { mkdirs() }.resolve("icono.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
