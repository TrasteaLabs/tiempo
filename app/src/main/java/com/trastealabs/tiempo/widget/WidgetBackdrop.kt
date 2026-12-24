package com.trastealabs.tiempo.widget

import com.trastealabs.tiempo.domain.DayMoment
import com.trastealabs.tiempo.domain.Sky
import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.domain.momentNow
import com.trastealabs.tiempo.domain.shownDegrees
import com.trastealabs.tiempo.domain.skyOf
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * 026: la tinta de lo que va encima del fondo del widget. [color] para textos, iconos y luna; [primary] y [secondary] las
 * opacidades de los dos roles de texto (principal: sitio, cifra, cielo, horas; secundario: «Máx · Mín», etiquetas de hora,
 * hora del dato); [pill] el fondo de las píldoras propias («Sin conexión», «Abre la app») y [rim] el borde de las de aviso
 * cuando hace falta ([needsRim]). Colores ARGB en `Int`, sin Android, para probarlo en la JVM.
 */
enum class WidgetInk(val color: Int, val primary: Float, val secondary: Float, val pill: Int, val rim: Int) {
    /** Texto blanco, sobre los fondos oscuros. */
    LIGHT(0xFFFFFFFF.toInt(), 1f, 0.88f, argb(0.36f, 0x0A, 0x10, 0x28), argb(0.7f, 0xFF, 0xFF, 0xFF)),

    /** Texto tinta (`#151C2B`), sobre la niebla, el nublado y la nieve de día. */
    DARK(0xFF151C2B.toInt(), 1f, 0.74f, argb(0.10f, 0x15, 0x1C, 0x2B), argb(0.7f, 0x15, 0x1C, 0x2B)),
}

/**
 * 026: el fondo del widget, uno por tipo de tiempo (más el despejado de noche), en lugar de la foto y su velo. Cada uno es
 * un degradado en diagonal de [top] (arriba a la izquierda) a [bottom] (abajo a la derecha) con un brillo suave
 * ([glow] con opacidad [glowAlpha] en su centro, que se apaga en curva hasta [glowRadius] × el lado mayor; su centro en
 * ([glowX], [glowY]) × el tamaño, puede caer fuera). Sin ruido ni texturas. El contraste de cada rol de texto con su tinta
 * en el peor punto lo fija `WidgetBackdropTest`; [colorAt] es lo que pinta el pintor.
 */
enum class WidgetBackdrop(
    override val top: Int, override val bottom: Int, override val glow: Int, override val glowAlpha: Float,
    override val glowX: Float, override val glowY: Float, override val glowRadius: Float, val ink: WidgetInk,
) : SkyPaint {
    /** Despejado por debajo de 20°: azul frío, hacia el turquesa. */
    CLEAR_COOL(0xFF13709A.toInt(), 0xFF0B4A6E.toInt(), 0xFFA6E0F5.toInt(), 0.12f, 0.85f, -0.15f, 0.75f, WidgetInk.LIGHT),

    /** De 20 a 29°: azul de cielo limpio, con el brillo del sol arriba a la derecha. */
    CLEAR_MILD(0xFF2265B6.toInt(), 0xFF15448C.toInt(), 0xFFFFDC90.toInt(), 0.15f, 0.85f, -0.15f, 0.75f, WidgetInk.LIGHT),

    /** De 30 a 37°: el mismo azul, que llega a la brasa de abajo a la derecha por el malva (031: por el gris era ceniza). */
    CLEAR_HOT(0xFF2360A6.toInt(), 0xFF4A4474.toInt(), 0xFFD9702E.toInt(), 0.64f, 0.95f, 1.3f, 0.95f, WidgetInk.LIGHT),

    /** Desde 38°: ámbar tostado entero. */
    SCORCHING(0xFFA8461A.toInt(), 0xFF5E1E0E.toInt(), 0xFFFFA040.toInt(), 0.16f, 0.85f, -0.15f, 0.75f, WidgetInk.LIGHT),

    /** Poco nuboso: azul agrisado, con una nube clara que asoma arriba. */
    PARTLY_CLOUDY(0xFF406184.toInt(), 0xFF243957.toInt(), 0xFFE4ECF5.toInt(), 0.16f, 0.7f, -0.25f, 0.95f, WidgetInk.LIGHT),

    /** Nublado: gris plata, frío. */
    CLOUDY(0xFFD3DAE3.toInt(), 0xFFA9B5C4.toInt(), 0xFFFFFFFF.toInt(), 0.4f, 0.85f, -0.15f, 0.75f, WidgetInk.DARK),

    /** Niebla: gris perla, cálido y suave, con la luz en medio. */
    FOG(0xFFECE9E4.toInt(), 0xFFC9C5BF.toInt(), 0xFFFFFFFF.toInt(), 0.5f, 0.5f, 0.5f, 0.9f, WidgetInk.DARK),

    /** Llovizna y lluvia: azul pizarra. */
    RAIN(0xFF3B5366.toInt(), 0xFF1F3041.toInt(), 0xFF8FA8B8.toInt(), 0.15f, 0.85f, -0.15f, 0.75f, WidgetInk.LIGHT),

    /** Tormenta: violeta oscuro. */
    STORM(0xFF463566.toInt(), 0xFF1D1633.toInt(), 0xFF9A82D0.toInt(), 0.22f, 0.85f, -0.15f, 0.75f, WidgetInk.LIGHT),

    /** Nieve: blanco frío, azulado abajo. */
    SNOW(0xFFF6FAFF.toInt(), 0xFFC6DAEF.toInt(), 0xFFFFFFFF.toInt(), 0.6f, 0.85f, -0.15f, 0.75f, WidgetInk.DARK),

    /** Despejado de noche: azul tinta, con la luna. */
    NIGHT_CLEAR(0xFF1B2A5A.toInt(), 0xFF0A1130.toInt(), 0xFF3D5BA8.toInt(), 0.25f, 0.85f, -0.15f, 0.75f, WidgetInk.LIGHT),

    /** 031: nublado de noche, más gris que el despejado. Una placa clara a las 23:00 era lo más brillante del móvil. */
    NIGHT_CLOUDY(0xFF2F3B55.toInt(), 0xFF141B2E.toInt(), 0xFF8294BC.toInt(), 0.22f, 0.85f, -0.15f, 0.75f, WidgetInk.LIGHT),

    /** 031: niebla de noche, con la luz en medio, como la de día. */
    NIGHT_FOG(0xFF36405A.toInt(), 0xFF1A2033.toInt(), 0xFF9AA3B5.toInt(), 0.2f, 0.5f, 0.5f, 0.9f, WidgetInk.LIGHT),

    /** 031: nieve de noche, azul frío. */
    NIGHT_SNOW(0xFF3B4F70.toInt(), 0xFF1A2740.toInt(), 0xFFB9CBE6.toInt(), 0.2f, 0.85f, -0.15f, 0.75f, WidgetInk.LIGHT),
}

/** 031: un fondo de color del tiempo, el mismo en el widget ([WidgetBackdrop]) y en las postales de Sitios (`PostalTone`). */
interface SkyPaint {
    val top: Int
    val bottom: Int
    val glow: Int
    val glowAlpha: Float
    val glowX: Float
    val glowY: Float
    val glowRadius: Float

    /** El color (opaco, ARGB) en (x, y) de un widget de [w] × [h], en las unidades que sean. */
    fun colorAt(x: Float, y: Float, w: Float, h: Float): Int {
        val f = gradientAt(x, y, w, h)
        val base = mix(top, bottom, f)
        val k = glowAt(x, y, w, h)
        return if (k <= 0f) base else mix(base, glow, k)
    }

    /** Lo avanzado del degradado (0 arriba a la izquierda, 1 abajo a la derecha): 35 % a lo ancho y 65 % a lo alto. */
    fun gradientAt(x: Float, y: Float, w: Float, h: Float): Float =
        (GRADIENT_X * x / w + GRADIENT_Y * y / h).coerceIn(0f, 1f)

    /** La opacidad del brillo en (x, y): [glowAlpha] en el centro y `(1 − d)²` hasta el radio. */
    fun glowAt(x: Float, y: Float, w: Float, h: Float): Float {
        val r = glowRadius * max(w, h)
        val d = sqrt((x - glowX * w).pow(2) + (y - glowY * h).pow(2)) / r
        return if (d >= 1f) 0f else glowAlpha * glowFade(d)
    }
}

/** Cuánto pesan el ancho y el alto en el degradado (suman 1). */
const val GRADIENT_X = 0.35f
const val GRADIENT_Y = 0.65f

/** La curva del brillo, de 1 en el centro a 0 en el radio. */
fun glowFade(d: Float): Float {
    val t = 1f - d.coerceIn(0f, 1f)
    return t * t
}

/**
 * El fondo del widget sin datos: el azul de cielo (031; el nublado parecía desactivado), con «Abre la app» en su píldora. Con `get()`: un valor guardado en este
 * fichero se inicializa a medias (null) si lo pide primero el enum, que usa [argb] de aquí.
 */
val LOADING_BACKDROP: WidgetBackdrop get() = WidgetBackdrop.CLEAR_MILD

/**
 * 026: la regla del fondo. Un fondo por tipo de tiempo. De noche (031), el despejado, el nublado, la niebla y la nieve
 * llevan el suyo, oscuro; los demás ya lo son y valen igual. El despejado de día (también en la hora dorada, que el widget
 * no tiene) va por la temperatura que se enseña, con los escalones de la app (20, 30 y 38). Sin datos, [LOADING_BACKDROP].
 */
fun widgetBackdropOf(sky: Sky?, night: Boolean, shownC: Double): WidgetBackdrop = when (sky) {
    null -> LOADING_BACKDROP
    Sky.CLEAR -> if (night) {
        WidgetBackdrop.NIGHT_CLEAR
    } else {
        val shown = shownDegrees(shownC)
        when {
            shown < 20 -> WidgetBackdrop.CLEAR_COOL
            shown < 30 -> WidgetBackdrop.CLEAR_MILD
            shown < 38 -> WidgetBackdrop.CLEAR_HOT
            else -> WidgetBackdrop.SCORCHING
        }
    }
    Sky.PARTLY_CLOUDY -> WidgetBackdrop.PARTLY_CLOUDY
    Sky.CLOUDY -> if (night) WidgetBackdrop.NIGHT_CLOUDY else WidgetBackdrop.CLOUDY
    Sky.FOG -> if (night) WidgetBackdrop.NIGHT_FOG else WidgetBackdrop.FOG
    Sky.DRIZZLE, Sky.RAIN -> WidgetBackdrop.RAIN
    Sky.STORM -> WidgetBackdrop.STORM
    Sky.SNOW -> if (night) WidgetBackdrop.NIGHT_SNOW else WidgetBackdrop.SNOW
}

/** El fondo de ahora para lo guardado: el cielo de ahora, de noche con la misma regla que la foto de la app ([momentNow]). */
fun widgetBackdrop(state: StoredState, now: Long): WidgetBackdrop {
    val snapshot = state.snapshot ?: return LOADING_BACKDROP
    val current = snapshot.current
    return widgetBackdropOf(skyOf(current.weatherCode), momentNow(snapshot, now) == DayMoment.NIGHT, current.temperatureC)
}

/** El color de la píldora de un aviso de ese nivel. */
fun warningColor(level: WarningLevel): Int = when (level) {
    WarningLevel.YELLOW -> 0xFFF4C20D.toInt()
    WarningLevel.ORANGE -> 0xFFF28C28.toInt()
    WarningLevel.RED -> 0xFFD93025.toInt()
}

/** Texto sobre la píldora de ese nivel: oscuro en amarillo y naranja, blanco en rojo (maqueta). */
fun warningTextColor(level: WarningLevel): Int = if (level == WarningLevel.RED) 0xFFFFFFFF.toInt() else 0xFF2A1804.toInt()

/**
 * 031: el rojo sobre el teja de 38° o más solo se salvaba por el filo: ahí la píldora se da la vuelta, crema con la letra
 * roja. En los demás fondos el rojo destaca y sigue rojo, para que el color oficial no cambie según el día.
 */
private fun flips(level: WarningLevel, backdrop: WidgetBackdrop) = level == WarningLevel.RED && backdrop == WidgetBackdrop.SCORCHING

/** El fondo de la píldora de un aviso de [level] sobre [backdrop]. */
fun warningPill(level: WarningLevel, backdrop: WidgetBackdrop): Int = if (flips(level, backdrop)) 0xFFFFF4EE.toInt() else warningColor(level)

/** El texto y el icono de esa píldora. */
fun warningPillText(level: WarningLevel, backdrop: WidgetBackdrop): Int = if (flips(level, backdrop)) 0xFFB3261E.toInt() else warningTextColor(level)

/**
 * Si la píldora de aviso de [level] necesita borde sobre [backdrop]: cuando, en algún punto del fondo, el color de la
 * píldora no llega a 3:1 con lo de alrededor (WCAG 1.4.11). El amarillo sobre la niebla o el rojo sobre el calor fuerte
 * se confundían con el fondo.
 */
fun needsRim(level: WarningLevel, backdrop: WidgetBackdrop): Boolean =
    backdropExtremes(backdrop).any { contrast(warningPill(level, backdrop), it) < 3f }

/** El color más claro y el más oscuro de [backdrop] (muestreado en una rejilla): los peores puntos para cada tinta. */
fun backdropExtremes(backdrop: WidgetBackdrop, w: Float = 328f, h: Float = 146f): List<Int> {
    var light = 0
    var dark = 0
    var lMax = -1f
    var lMin = 2f
    val steps = 40
    for (i in 0..steps) for (j in 0..steps) {
        val c = backdrop.colorAt(w * i / steps, h * j / steps, w, h)
        val l = luminance(c)
        if (l > lMax) { lMax = l; light = c }
        if (l < lMin) { lMin = l; dark = c }
    }
    return listOf(light, dark)
}

// ---------- color y contraste (WCAG), sin Android ----------

fun argb(alpha: Float, r: Int, g: Int, b: Int): Int =
    ((alpha * 255).toInt().coerceIn(0, 255) shl 24) or (r shl 16) or (g shl 8) or b

private fun ch(c: Int, shift: Int): Int = (c shr shift) and 0xFF

/** [a] y [b] mezclados (opacos): `b` con peso [t]. */
fun mix(a: Int, b: Int, t: Float): Int {
    fun m(s: Int) = (ch(a, s) + (ch(b, s) - ch(a, s)) * t).let { Math.round(it).coerceIn(0, 255) }
    return (0xFF shl 24) or (m(16) shl 16) or (m(8) shl 8) or m(0)
}

/** [fg] con su alfa (o con [alpha] si se da) sobre [bg] opaco. */
fun over(fg: Int, bg: Int, alpha: Float = ch(fg, 24) / 255f): Int = mix(bg, fg or (0xFF shl 24), alpha)

private fun lum(r: Float, g: Float, b: Float): Float {
    fun c(v: Float): Float {
        val s = v / 255f
        return if (s <= 0.03928f) s / 12.92f else ((s + 0.055f) / 1.055f).pow(2.4f)
    }
    return 0.2126f * c(r) + 0.7152f * c(g) + 0.0722f * c(b)
}

/** Luminancia relativa (WCAG) de un color ARGB opaco. */
fun luminance(c: Int): Float = lum(ch(c, 16).toFloat(), ch(c, 8).toFloat(), ch(c, 0).toFloat())

/** Contraste entre dos colores opacos. */
fun contrast(a: Int, b: Int): Float {
    val la = luminance(a)
    val lb = luminance(b)
    return (max(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** Contraste de un texto blanco con opacidad [a] sobre el color (r, g, b), 0–255 (lo usa también `TextLevelsTest`). */
fun ratioAt(r: Float, g: Float, b: Float, a: Float): Float {
    val lb = lum(r, g, b)
    val lt = lum(255f * a + r * (1 - a), 255f * a + g * (1 - a), 255f * a + b * (1 - a))
    return (maxOf(lb, lt) + 0.05f) / (minOf(lb, lt) + 0.05f)
}
