package com.trastealabs.tiempo.ui.scene

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.trastealabs.tiempo.domain.Sky
import com.trastealabs.tiempo.widget.GRADIENT_X
import com.trastealabs.tiempo.widget.GRADIENT_Y
import com.trastealabs.tiempo.widget.SkyPaint
import com.trastealabs.tiempo.widget.glowFade
import com.trastealabs.tiempo.widget.widgetBackdropOf

/**
 * 031 (SIT-02): los tres tiempos que en el widget son placas claras con letra oscura. En Sitios, que es una pantalla oscura,
 * llevan un color propio y la letra blanca de siempre. Los demás usan el fondo del widget tal cual ([postalPaint]). El
 * contraste del texto secundario en el peor punto lo fija `PostalToneTest`.
 */
enum class PostalTone(
    override val top: Int, override val bottom: Int, override val glow: Int, override val glowAlpha: Float,
    override val glowX: Float, override val glowY: Float, override val glowRadius: Float,
) : SkyPaint {
    /** Nublado: gris azulado. */
    CLOUDY(0xFF5A6880.toInt(), 0xFF3C485E.toInt(), 0xFFDCE4F0.toInt(), 0.08f, 0.85f, -0.15f, 0.75f),

    /** Niebla: gris cálido, con la luz en medio. */
    FOG(0xFF6A6864.toInt(), 0xFF484745.toInt(), 0xFFF2EEE6.toInt(), 0.05f, 0.5f, 0.5f, 0.9f),

    /** Nieve: azul hielo. */
    SNOW(0xFF467488.toInt(), 0xFF2D5268.toInt(), 0xFFE6F4FF.toInt(), 0.08f, 0.85f, -0.15f, 0.75f),
}

/** El color de una postal de día, por su tiempo y su temperatura. */
fun postalPaint(sky: Sky, tempC: Int): SkyPaint = when (sky) {
    Sky.CLOUDY -> PostalTone.CLOUDY
    Sky.FOG -> PostalTone.FOG
    Sky.SNOW -> PostalTone.SNOW
    else -> widgetBackdropOf(sky, night = false, shownC = tempC.toDouble())
}

/** Las paradas del brillo, para que su curva no deje escalones (las del pintor del widget). */
private const val GLOW_STOPS = 16

/** Pinta [paint] detrás de este elemento, igual que [SkyPaint.colorAt]: el degradado en diagonal y encima el brillo. */
fun Modifier.skyPaint(paint: SkyPaint): Modifier = drawWithCache {
    val a = GRADIENT_X / size.width
    val b = GRADIENT_Y / size.height
    val n = a * a + b * b
    val base = Brush.linearGradient(listOf(Color(paint.top), Color(paint.bottom)), Offset.Zero, Offset(a / n, b / n))
    val glow = Brush.radialGradient(
        colorStops = Array(GLOW_STOPS + 1) { i ->
            val at = i / GLOW_STOPS.toFloat()
            at to Color(paint.glow).copy(alpha = paint.glowAlpha * glowFade(at))
        },
        center = Offset(paint.glowX * size.width, paint.glowY * size.height),
        radius = paint.glowRadius * maxOf(size.width, size.height),
    )
    onDrawBehind {
        drawRect(base)
        drawRect(glow)
    }
}
