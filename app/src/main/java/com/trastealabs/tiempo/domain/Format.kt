package com.trastealabs.tiempo.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

internal val HHMM = DateTimeFormatter.ofPattern("HH:mm")
private val longDate = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM · HH:mm", Locale.forLanguageTag("es-ES"))

/**
 * La franja sin conexión. Si el dato es de hoy, solo la hora («Sin conexión · datos de las 09:12»); si no, también el
 * día, en la zona del sitio: «datos de ayer, 09:12», «datos del lunes, 09:12» o «datos del 28 de octubre, 09:12» (006).
 */
fun offlineLabel(fetchedAt: Long, zone: ZoneId, now: Long): String {
    val time = clockAt(fetchedAt, zone)
    return when (val day = dayWord(fetchedAt, now, zone)) {
        null -> "Sin conexión · datos de las $time"
        else -> "Sin conexión · datos $day, $time"
    }
}

/** «de ayer», «del lunes» (2–6 días) o «del 28 de octubre»; null si [fetchedAt] es del mismo día local que [now]. */
internal fun dayWord(fetchedAt: Long, now: Long, zone: ZoneId): String? {
    val then = Instant.ofEpochSecond(fetchedAt).atZone(zone).toLocalDate()
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(then, today)
    return when {
        days <= 0 -> null
        days == 1L -> "de ayer"
        days <= 6 -> "del " + weekday.format(then)
        else -> "del " + dayMonth.format(then)
    }
}

private val weekday = DateTimeFormatter.ofPattern("EEEE", Locale.forLanguageTag("es-ES"))
private val dayMonth = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es-ES"))

/** La cifra que se ve en pantalla (19,6 → 20). La usan [sceneOf] y todos los «°». */
fun shownDegrees(c: Double): Int = c.roundToInt()

/** Fecha y hora del dato bajo el sitio: "Martes, 3 de noviembre · 15:02". */
fun dateTimeLabel(fetchedAt: Long, zone: ZoneId): String =
    longDate.format(Instant.ofEpochSecond(fetchedAt).atZone(zone)).replaceFirstChar { it.uppercase() }

/** "15:10" en la zona del sitio (postales y edad del dato, 006). */
fun clockAt(epochSeconds: Long, zone: ZoneId): String = HHMM.format(Instant.ofEpochSecond(epochSeconds).atZone(zone))

/** «07:30»: la hora de 24 h con dos cifras siempre (024: una sola forma en toda la app). */
fun clockOf(minuteOfDay: Int): String = "%02d:%02d".format(Locale.ROOT, minuteOfDay / 60, minuteOfDay % 60)

/** «8/6»: el día y el mes cortos, sin ceros delante (024: una sola forma en toda la app). */
fun shortDate(date: LocalDate): String = "${date.dayOfMonth}/${date.monthValue}"

/**
 * Cuándo pasó algo, dicho igual en toda la app (024): «hoy a las 10:15», «ayer a las 22:40» o «el 24/11 a las 09:00».
 * Lo de otro día que no sea ayer lleva también la hora: sin ella «Último intento el 24/11» no dice si fue de mañana.
 */
fun whenText(at: Long, now: Long, zone: ZoneId): String {
    val time = Instant.ofEpochSecond(at).atZone(zone)
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val clock = HHMM.format(time)
    return when (time.toLocalDate()) {
        today -> "hoy a las $clock"
        today.minusDays(1) -> "ayer a las $clock"
        else -> "el ${shortDate(time.toLocalDate())} a las $clock"
    }
}

/** [whenText] detrás de «desde»: «las 14:22», «ayer a las 22:40» o «el 24/11 a las 09:00» (031). */
fun sinceText(at: Long, now: Long, zone: ZoneId): String = whenText(at, now, zone).removePrefix("hoy a ")

/** «24°» y, bajo cero, con el signo menos de verdad («−3°», no un guion) (030). */
fun degreesText(value: Int): String = if (value < 0) "−${-value}°" else "$value°"

/** «40 %»: el único porcentaje de la app (024), con espacio antes del signo, como manda la RAE. */
fun percentText(value: Int): String = "$value %"

private val percentRange = Regex("""(\d+)\s*%\s*[-–]\s*(\d+)\s*%""")
private val percentAlone = Regex("""(\d+)\s*%""")

/** Un porcentaje que llega escrito de fuera (AEMET: «40%-70%») a la forma de la app: «40–70 %»; «10%», «10 %». */
fun tidyPercent(text: String): String =
    text.replace(percentRange) { "${it.groupValues[1]}–${it.groupValues[2]} %" }
        .replace(percentAlone) { "${it.groupValues[1]} %" }

private val numberThenUnit = Regex("""(\d)\s+(?=(?:km/h|mm|cm|h|m|%|°[Cc]|°)(?!\p{L}))""")

/**
 * Un espacio duro entre la cifra y su unidad (024): «40 mm en 1 h» no se parte dejando la «h» sola en la línea de
 * abajo. Para lo que llega escrito de fuera (los avisos de AEMET).
 */
fun keepUnitsTogether(text: String): String = text.replace(numberThenUnit) { "${it.groupValues[1]} " }

private val spanish = Locale.forLanguageTag("es-ES")

/** "0 mm", "2 mm", "1,2 mm": la única cifra de lluvia (024), la misma en la lista, la franja del día y su resumen. */
fun mmText(mm: Double): String = "${mmFigure(mm)} mm"

/** La misma cifra sin la unidad, donde el título ya dice «lluvia en mm» (030). */
fun mmFigure(mm: Double): String {
    val whole = mm.roundToInt()
    return if (kotlin.math.abs(mm - whole) < 0.05) whole.toString() else String.format(spanish, "%.1f", mm)
}

/** 024: lo que la lista de 10 días enseña de la lluvia de un día: la probabilidad desde el 20 %, los mm desde 0,05. */
const val RAIN_PROB_SHOWN = 20
const val RAIN_MM_SHOWN = 0.05

fun DayPoint.showsRainProbability(): Boolean = (precipProbabilityMax ?: 0) >= RAIN_PROB_SHOWN

fun DayPoint.showsRainMm(): Boolean = precipSumMm >= RAIN_MM_SHOWN

/** El día tiene algo de lluvia que se ve en la lista: si no, en ningún sitio se dice que llueve ese día. */
fun DayPoint.showsRain(): Boolean = showsRainProbability() || showsRainMm()

/** «10 h 23 min de luz» y, en la hora justa, «10 h de luz» (024). */
fun daylightText(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60} h de luz" else "${minutes / 60} h ${minutes % 60} min de luz"

/** De dónde viene el viento, como frase: «Del suroeste» (024: la flecha dice hacia dónde va; el texto, de dónde viene). */
fun fromCompass(deg: Int): String = "Del " + compassName(deg).lowercase()

/** La forma corta de [whenText] para las filas de una lista: «10:15», «ayer 22:40» o «24/11 09:00». */
fun shortWhen(at: Long, now: Long, zone: ZoneId): String {
    val time = Instant.ofEpochSecond(at).atZone(zone)
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val clock = HHMM.format(time)
    return when (time.toLocalDate()) {
        today -> clock
        today.minusDays(1) -> "ayer $clock"
        else -> "${shortDate(time.toLocalDate())} $clock"
    }
}


/** El final de un tramo que empezó en [from] (031): sin repetir el día si es el mismo, «De ayer 17:01 a 20:31». */
fun shortUntil(from: Long, to: Long, now: Long, zone: ZoneId): String {
    fun day(at: Long) = Instant.ofEpochSecond(at).atZone(zone).toLocalDate()
    return if (day(from) == day(to)) clockAt(to, zone) else shortWhen(to, now, zone)
}