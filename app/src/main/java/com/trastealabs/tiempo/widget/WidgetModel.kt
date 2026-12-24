package com.trastealabs.tiempo.widget

import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.domain.activeWarning
import com.trastealabs.tiempo.domain.dayWord
import com.trastealabs.tiempo.domain.clockAt
import com.trastealabs.tiempo.domain.shortWhen
import java.time.ZoneId

/**
 * Las versiones del widget (025): 2×1 (pequeño), 4×1 (bajo), 4×2 (grande) y 4×3 (con días). La versión sale del tamaño,
 * no del receptor: al estirar un widget cambia sola.
 */
enum class WidgetLayout { SMALL, MEDIUM, LARGE, TALL }

/** Por debajo de este ancho (dp), el pequeño. Un 3×1 del OPPO (≈ 235 dp) ya es bajo, con dos horas (025, N2). */
const val WIDGET_SMALL_BELOW = 200f

/** Por debajo de este alto (dp), el bajo: un 4×1 del OPPO mide 82–90 y el de Pixel 117; un 4×2, 146–158. */
const val WIDGET_MEDIUM_BELOW = 130f

/** Desde este alto (dp), el de días: un 4×2 llega a 158 y un 4×3 del OPPO pasa de 200 (margen de unos 30 dp a cada lado). */
const val WIDGET_TALL_FROM = 190f

/** Estrecho → pequeño; bajo → 4×1; alto → con días; si no, 4×2. */
fun widgetLayout(widthDp: Float, heightDp: Float): WidgetLayout = when {
    widthDp < WIDGET_SMALL_BELOW -> WidgetLayout.SMALL
    heightDp < WIDGET_MEDIUM_BELOW -> WidgetLayout.MEDIUM
    heightDp >= WIDGET_TALL_FROM -> WidgetLayout.TALL
    else -> WidgetLayout.LARGE
}

/**
 * 024: con un dato de más de hora y media el widget lo dice como si no hubiera conexión, aunque el último intento no
 * fallara (sin red, la alarma de respaldo repinta pero el refresco no llega a correr). El refresco es cada 30 min y
 * ColorOS lo retrasa hasta unos 22 min: con hora y media no salta en un día normal.
 */
const val WIDGET_STALE_S = 90 * 60L

/**
 * De cuándo es el dato: [shown] es la forma corta de la app (`shortWhen`: «18:10», «ayer 18:10», «24/11 18:10») y
 * [spoken] lo lee TalkBack detrás de «datos» («de las 18:10», «de ayer, 18:10», «del lunes, 18:10»).
 */
data class DataTime(val shown: String, val spoken: String)

/**
 * El aviso de hoy (el de la franja de la app): [text] el que se ve, [spoken] el fenómeno entero para TalkBack. 031: [shorter],
 * lo que se ve si [text] no cabe entero, de más largo a más corto y siempre en palabras completas («Calor»).
 */
data class WidgetWarning(val level: WarningLevel, val text: String, val spoken: String, val shorter: List<String> = emptyList())

/** De cuándo es el dato y si es viejo (falló el último intento o tiene más de [WIDGET_STALE_S]). */
data class WidgetAge(val time: DataTime, val stale: Boolean)

/**
 * 025: el aviso es el mismo que la franja de la app ([activeWarning]), con el fenómeno entero y en mayúscula en todos
 * los tamaños («Temperaturas máximas»; 031: si no cabe, su nombre corto, [shortPhenomenon]). `null` sin aviso o sin datos.
 */
fun widgetWarning(state: StoredState, now: Long): WidgetWarning? {
    val snapshot = state.snapshot ?: return null
    val warning = activeWarning(snapshot.warnings, now) ?: return null
    val text = warning.phenomenon.capitalized()
    return WidgetWarning(warning.level, text, text, listOf(shortPhenomenon(text)).filter { it != text })
}

/**
 * 031: el fenómeno de AEMET en una palabra, para cuando el nombre oficial no cabe entero: «Calor» antes que «Tempe…».
 * TalkBack y la app dicen siempre el oficial.
 */
fun shortPhenomenon(name: String): String {
    val low = name.lowercase()
    return when {
        "máxima" in low -> "Calor"
        "mínima" in low -> "Frío"
        "costero" in low -> "Costa"
        "polvo" in low -> "Polvo"
        "nieve" in low || "nevada" in low -> "Nieve"
        else -> name.substringBefore(' ')
    }
}

/** 025: la edad del dato, aparte del aviso: un aviso ya no la tapa (hallazgo 1). `null` sin datos. */
fun widgetAge(state: StoredState, now: Long): WidgetAge? {
    val snapshot = state.snapshot ?: return null
    val time = dataTime(snapshot.fetchedAt, now, ZoneId.of(snapshot.zoneId))
    val age = now - snapshot.fetchedAt
    // 029: un dato «del futuro» (reloj adelantado y corregido) tampoco es de fiar; un minuto de margen por el redondeo.
    return WidgetAge(time, state.lastAttemptFailed || age > WIDGET_STALE_S || age < -60)
}

/** La hora del dato y, si no es de hoy en [zone], el día: con las formas de la app (`shortWhen` y `dayWord`). */
fun dataTime(fetchedAt: Long, now: Long, zone: ZoneId): DataTime {
    val clock = clockAt(fetchedAt, zone)
    val long = dayWord(fetchedAt, now, zone)
    return DataTime(shortWhen(fetchedAt, now, zone), if (long == null) "de las $clock" else "$long, $clock")
}

private fun String.capitalized(): String = replaceFirstChar { it.uppercaseChar() }
