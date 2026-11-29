package com.trastealabs.tiempo.widget

import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.domain.activeWarning
import com.trastealabs.tiempo.domain.dayWord
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Las tres versiones de la maqueta (H13): 2×1, 4×1 y 4×2 en el OPPO. */
enum class WidgetLayout { SMALL, MEDIUM, LARGE }

/** Estrecho (< 250 dp) → pequeño; bajo (< 130 dp; un 4×1 del OPPO mide 90 y el de Pixel 117) → mediano; si no, grande. */
fun widgetLayout(widthDp: Float, heightDp: Float): WidgetLayout = when {
    widthDp < 250f -> WidgetLayout.SMALL
    heightDp < 130f -> WidgetLayout.MEDIUM
    else -> WidgetLayout.LARGE
}

/**
 * 024: con un dato de más de hora y media el widget lo dice como si no hubiera conexión, aunque el último intento no
 * fallara (sin red, la alarma de respaldo repinta pero el refresco no llega a correr). El refresco es cada 30 min y
 * ColorOS lo retrasa hasta unos 22 min: con hora y media no salta en un día normal.
 */
const val WIDGET_STALE_S = 90 * 60L

/**
 * De cuándo es el dato: [shown] va en la píldora («18:10», «ayer 18:10», «lun 18:10», «28 oct 18:10») y [spoken] lo lee
 * TalkBack detrás de «datos» («de las 18:10», «de ayer, 18:10»).
 */
data class DataTime(val shown: String, val spoken: String)

/** La etiqueta de la esquina (grande), junto al sitio (mediano) o bajo la temperatura (pequeño). */
sealed interface WidgetBadge {
    /** Grande: el fenómeno («Tormentas»); mediano: su primera palabra («Temperaturas»); pequeño: «Aviso». */
    data class Warning(val level: WarningLevel, val text: String) : WidgetBadge

    /** Nube tachada y de cuándo es el dato. */
    data class Offline(val time: DataTime) : WidgetBadge

    /** Solo el grande: de cuándo es el dato. */
    data class Updated(val time: DataTime) : WidgetBadge
}

/**
 * El aviso es el mismo que la franja de la app ([activeWarning]) y manda sobre el sin conexión (H15, H16). Sin aviso, la
 * nube tachada sale si falló el último intento o si el dato tiene más de [WIDGET_STALE_S] (024).
 */
fun widgetBadge(state: StoredState, layout: WidgetLayout, now: Long, shortWarning: String): WidgetBadge? {
    val snapshot = state.snapshot ?: return null
    val warning = activeWarning(snapshot.warnings, now)
    val time = dataTime(snapshot.fetchedAt, now, ZoneId.of(snapshot.zoneId))
    return when {
        warning != null -> WidgetBadge.Warning(
            warning.level,
            when (layout) {
                WidgetLayout.LARGE -> warning.phenomenon.capitalized()
                WidgetLayout.MEDIUM -> warning.phenomenon.substringBefore(' ').capitalized()
                WidgetLayout.SMALL -> shortWarning
            },
        )
        state.lastAttemptFailed || now - snapshot.fetchedAt > WIDGET_STALE_S -> WidgetBadge.Offline(time)
        layout == WidgetLayout.LARGE -> WidgetBadge.Updated(time)
        else -> null
    }
}

/** La hora del dato y, si no es de hoy en [zone], el día: corto en la píldora y entero para TalkBack (`dayWord`). */
fun dataTime(fetchedAt: Long, now: Long, zone: ZoneId): DataTime {
    val then = Instant.ofEpochSecond(fetchedAt).atZone(zone)
    val clock = HHMM.format(then)
    val long = dayWord(fetchedAt, now, zone) ?: return DataTime(clock, "de las $clock")
    val days = ChronoUnit.DAYS.between(then.toLocalDate(), Instant.ofEpochSecond(now).atZone(zone).toLocalDate())
    val short = when {
        days == 1L -> "ayer"
        days <= 6 -> WEEKDAYS[then.dayOfWeek.value - 1]
        else -> "${then.dayOfMonth} ${MONTHS[then.monthValue - 1]}"
    }
    return DataTime("$short $clock", "$long, $clock")
}

private val HHMM = DateTimeFormatter.ofPattern("HH:mm")

// Fijos y no los del Locale, como en `Warnings.kt`: salen igual en el móvil y en los tests.
private val WEEKDAYS = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")
private val MONTHS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sept", "oct", "nov", "dic")

private fun String.capitalized(): String = replaceFirstChar { it.uppercaseChar() }
