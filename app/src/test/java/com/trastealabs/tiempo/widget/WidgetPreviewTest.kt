package com.trastealabs.tiempo.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.demo.demoRain
import com.trastealabs.tiempo.demo.demoState
import com.trastealabs.tiempo.domain.Scene
import com.trastealabs.tiempo.ui.scene.PhotoCache
import com.trastealabs.tiempo.ui.scene.decodeBand
import com.trastealabs.tiempo.ui.scene.photoCrop
import org.junit.After
import org.junit.Assert.assertTrue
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
 * 025: las vistas previas del selector de widgets, una por entrada (4×1, 4×2 y el de días), pintadas con [paintWidget] y
 * los datos de la demo. Se regeneran con `./gradlew testDebugUnitTest --tests '*WidgetPreviewTest' -PwidgetPreviews=1`
 * (escribe en `app/src/main/res/drawable-nodpi/`); sin la propiedad solo comprueba que están y no pesan de más.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetPreviewTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val res = File("src/main/res/drawable-nodpi")
    private val previews = listOf(
        "widget_preview_medium" to (328f to 90f),
        "widget_preview_large" to (328f to 146f),
        "widget_preview_days" to (328f to 210f),
    )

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

    @Test fun `pinta las vistas previas`() {
        assumeTrue("solo con -PwidgetPreviews", !System.getProperty("widgetPreviews").isNullOrBlank())
        val zone = ZoneId.of("Europe/Madrid")
        val now = ZonedDateTime.of(2025, 6, 10, 10, 20, 0, 0, zone).toEpochSecond()
        val state = demoRain(demoState(Scene.SUN_MILD, null, now), "later", now)
        res.mkdirs()
        for ((name, size) in previews) {
            val (w, h) = size
            val frame = widgetFrame(state, widgetLayout(w, h), now, context)
            val image = paintWidget(context, frame, w, h, 2f, null)
            File(res, "$name.webp").outputStream().use { image.bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, it) }
            image.bitmap.recycle()
        }
    }

    @Test fun `cada entrada del selector nace en su tamano con su vista previa (025, N8 y N9)`() {
        val infos = listOf(
            "weather_widget_info" to ("medium" to "1"),
            "weather_widget_large_info" to ("large" to "2"),
            "weather_widget_days_info" to ("days" to "3"),
        )
        for ((file, expected) in infos) {
            val xml = File("src/main/res/xml/$file.xml").readText()
            fun attr(name: String) = Regex("android:$name=\"([^\"]*)\"").find(xml)!!.groupValues[1]
            val (preview, cells) = expected
            assertTrue(file, attr("previewLayout") == "@layout/widget_preview_$preview")
            assertTrue(file, attr("previewImage") == "@drawable/widget_preview_$preview")
            assertTrue(file, attr("targetCellHeight") == cells && attr("targetCellWidth") == "4")
            // El launcher de Pixel nace con minWidth: 4 celdas; y se puede bajar a 2×1.
            assertTrue(file, attr("minWidth").removeSuffix("dp").toInt() >= 250)
            assertTrue(file, attr("minResizeWidth").removeSuffix("dp").toInt() <= 110)
        }
    }

    @Test fun `las vistas previas estan y no pesan de mas`() {
        for ((name, _) in previews) {
            val f = File(res, "$name.webp")
            assertTrue("falta ${f.path}", f.exists())
            assertTrue("${f.path}: ${f.length()} B", f.length() <= 80_000)
        }
    }
}
