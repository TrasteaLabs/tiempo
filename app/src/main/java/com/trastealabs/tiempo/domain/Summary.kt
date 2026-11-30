package com.trastealabs.tiempo.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

// 009, H12: el Resumen de la principal. Reglas fijas sobre la previsión guardada (sin IA); todo con `now` y la zona
// del dato, nunca con el reloj del móvil, para poder probar medianoche, cambio de hora y datos viejos.

enum class SummaryIcon { RAIN, RAIN_STOP, TEMP_UP, TEMP_DOWN, GUST, FOG, FROST, DRY }

data class SummaryLine(val icon: SummaryIcon, val text: String)

/** Una hora con lluvia (o nieve): desde 0,2 mm. */
internal const val WET_MM = 0.2

/** Desde 1 mm, la frase lleva la cantidad del episodio. */
private const val AMOUNT_MM = 1.0

/** Rachas que se cuentan. */
internal const val GUST_KMH = 50.0

/** Un día con lluvia, para «Lluvia el jueves». */
private const val DAY_RAIN_MM = 1.0

/** Cambio de la máxima de mañana que se cuenta, en grados de pantalla. */
private const val TEMP_STEP = 3

private const val HOUR = 3600L
private const val MAX_LINES = 3

/** «Esta noche» acaba a las 10:00 y, si es de día, empieza a las 18:00. */
private const val NIGHT_START = 18
private const val NIGHT_END = 10

/** Desde las 06:00, la helada que queda es «de esta mañana». */
private const val MORNING_START = 6

private val HourPoint.wet: Boolean get() = precipMm >= WET_MM
private val HourPoint.foggy: Boolean get() = weatherCode == 45 || weatherCode == 48

/**
 * Como mucho 3, por orden de importancia: lluvia en 24 h, rachas, helada, niebla, máxima de mañana y lluvia más
 * adelante. Solo cuentan las horas desde la que está en curso. Sin ninguna, «Sin lluvia en los próximos 10 días»; sin
 * horas desde ahora (datos muy viejos), nada.
 */
fun summaryLines(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): List<SummaryLine> {
    val window = snapshot.hourly.filter { it.time + HOUR > now }.take(24)
    if (window.isEmpty()) return emptyList()
    val rain = rainLine(window, now, zone)
    val lines = listOfNotNull(
        rain,
        gustLine(window, now, zone),
        frostLine(window, now, zone),
        fogLine(window, now, zone),
        tomorrowMaxLine(snapshot, now, zone),
        if (rain == null) laterRainLine(snapshot, now, zone) else null,
    )
    return lines.take(MAX_LINES).ifEmpty { listOf(quietLine(snapshot, now, zone)) }
}

/**
 * Sin nada que contar. 024: «Sin lluvia» solo si la lista de 10 días tampoco enseña lluvia (ni 20 % ni 0,05 mm en ningún
 * día, [showsRain]); si alguno la enseña sin llegar a 1 mm, se dice que puede caer algo ese día. Con datos viejos quedan
 * menos de 10 días de previsión: solo se promete lo que se sabe.
 */
private fun quietLine(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): SummaryLine {
    val today = local(now, zone).toLocalDate()
    val days = daysFrom(snapshot, now)
    // Lo que queda de hoy enseña lluvia en las 24 h (20 %, 0,05 mm) aunque no llegue a mojar: ni «sin lluvia» ni «sin más».
    val laterToday = snapshot.hourly.filter { it.time + HOUR > now && sameDay(it.time, now, zone) }
    if (laterToday.any { (it.precipProbability ?: 0) >= RAIN_PROB_SHOWN || it.precipMm >= RAIN_MM_SHOWN }) {
        return SummaryLine(SummaryIcon.RAIN, "Puede caer algo de lluvia hoy")
    }
    days.firstOrNull { it.date > today.toString() && it.showsRain() }?.let { day ->
        return SummaryLine(SummaryIcon.RAIN, "Puede caer algo de lluvia ${dayPhrase(LocalDate.parse(day.date), today)}")
    }
    // Hoy enseña lluvia en la lista, pero ya ha pasado (las 24 h que vienen están secas): «sin más lluvia».
    val more = if (days.any { it.date == today.toString() && it.showsRain() }) "más " else ""
    val text = when {
        days.size >= 10 -> "Sin ${more}lluvia en los próximos 10 días"
        days.size >= 2 -> "Sin ${more}lluvia en los próximos ${days.size} días"
        else -> "Sin ${more}lluvia hasta el final de la previsión"
    }
    return SummaryLine(SummaryIcon.DRY, text)
}

/** «mañana», «el jueves» o, a una semana o más, «el jueves 12». */
private fun dayPhrase(date: LocalDate, today: LocalDate): String {
    val ahead = ChronoUnit.DAYS.between(today, date)
    return when {
        ahead == 1L -> "mañana"
        ahead < 7 -> "el ${WEEKDAYS[date.dayOfWeek.value - 1]}"
        else -> "el ${WEEKDAYS[date.dayOfWeek.value - 1]} ${date.dayOfMonth}"
    }
}

/**
 * 025: la lluvia de la regla 1 dicha corta, para el widget: la misma regla (desde 0,2 mm, en las 24 h desde la hora en
 * curso) y las mismas horas que la línea del Resumen, sin la cantidad. «Lluvia a las 16:00», «Lluvia esta noche a las
 * 22:00», «Lluvia mañana a las 08:00», «Lluvia hasta las 13:00», «Lluvia hasta medianoche», «Lluvia hasta mañana a las
 * 01:00», «Lluvia todo el día» (o «Nieve…»). `null` si las 24 h están secas o no quedan horas.
 */
fun rainSoonText(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): String? {
    val window = snapshot.hourly.filter { it.time + HOUR > now }.take(24)
    val current = window.firstOrNull() ?: return null
    if (current.wet) {
        val noun = if (skyOf(current.weatherCode) == Sky.SNOW) "Nieve" else "Lluvia"
        val stop = window.firstOrNull { !it.wet }
        return when {
            stop == null && window.size < 24 -> "$noun hasta el final de la previsión"
            stop == null -> "$noun todo el día"
            atMidnight(stop.time, zone) -> "$noun hasta medianoche"
            sameDay(stop.time, now, zone) -> "$noun hasta las ${hhmm(stop.time, zone)}"
            else -> "$noun hasta mañana a las ${hhmm(stop.time, zone)}"
        }
    }
    val start = window.firstOrNull { it.wet } ?: return null
    val noun = if (skyOf(start.weatherCode) == Sky.SNOW) "Nieve" else "Lluvia"
    val word = whenWord(start.time, now, zone).let { if (it == "hoy") "" else "$it " }
    return "$noun ${word}a las ${hhmm(start.time, zone)}"
}

/** Regla 1. Llueve ahora: cuándo para; si no, cuándo empieza. Con la cantidad del episodio desde ahora. */
private fun rainLine(window: List<HourPoint>, now: Long, zone: ZoneId): SummaryLine? {
    val current = window.first()
    if (current.wet) {
        val snow = skyOf(current.weatherCode) == Sky.SNOW
        val stop = window.firstOrNull { !it.wet }
        val episode = window.takeWhile { it.wet }
        val text = when {
            stop == null && window.size < 24 -> (if (snow) "Nieve" else "Lluvia") + " hasta el final de la previsión"
            stop == null -> if (snow) "Nieve todo el día" else "Lluvia todo el día"
            atMidnight(stop.time, zone) -> (if (snow) "Para de nevar" else "Para de llover") + " a medianoche"
            sameDay(stop.time, now, zone) -> (if (snow) "Para de nevar" else "Para de llover") + " a las ${hhmm(stop.time, zone)}"
            // En 24 h, otro día solo puede ser mañana (también de madrugada: «hasta mañana a las 01:00»).
            else -> (if (snow) "Nieve" else "Lluvia") + " hasta mañana a las ${hhmm(stop.time, zone)}"
        }
        return SummaryLine(if (stop == null) SummaryIcon.RAIN else SummaryIcon.RAIN_STOP, text + amount(episode))
    }
    val start = window.firstOrNull { it.wet } ?: return null
    // La cantidad, dentro de las 24 h de las que habla la frase.
    val episode = window.dropWhile { it.time < start.time }.takeWhile { it.wet }
    val verb = if (skyOf(start.weatherCode) == Sky.SNOW) "Empieza a nevar" else "Empieza a llover"
    return SummaryLine(SummaryIcon.RAIN, "$verb ${whenWord(start.time, now, zone)} a las ${hhmm(start.time, zone)}" + amount(episode))
}

/** Regla 2: la racha mayor desde 50 km/h y su hora (la primera, si se repite). */
private fun gustLine(window: List<HourPoint>, now: Long, zone: ZoneId): SummaryLine? {
    val top = window.filter { it.windGustsKmh != null }.maxByOrNull { it.windGustsKmh!! } ?: return null
    val gust = top.windGustsKmh!!
    if (gust < GUST_KMH) return null
    return SummaryLine(
        SummaryIcon.GUST,
        "Rachas de ${gust.roundToInt()} km/h ${whenWord(top.time, now, zone)} hacia las ${hhmm(top.time, zone)}",
    )
}

/**
 * Regla 3: la mínima de esta noche (hasta las 10:00; de día, desde las 18:00) en 0° o menos, la cifra de pantalla. 024: de
 * las 06:00 a las 10:00 ya no es «esta noche» sino «esta mañana».
 */
private fun frostLine(window: List<HourPoint>, now: Long, zone: ZoneId): SummaryLine? {
    val local = local(now, zone)
    val (from, to) = if (local.hour < NIGHT_END) {
        now to local.toLocalDate().atTime(NIGHT_END, 0).atZone(zone).toEpochSecond()
    } else {
        local.toLocalDate().atTime(NIGHT_START, 0).atZone(zone).toEpochSecond() to
            local.toLocalDate().plusDays(1).atTime(NIGHT_END, 0).atZone(zone).toEpochSecond()
    }
    val min = window.filter { it.time + HOUR > from && it.time < to }.minOfOrNull { it.temperatureC } ?: return null
    if (shownDegrees(min) > 0) return null
    val word = if (local.hour in MORNING_START until NIGHT_END) "esta mañana" else "esta noche"
    return SummaryLine(SummaryIcon.FROST, "Helada $word: ${shownDegrees(min)}°")
}

/** Regla 4: niebla ahora (hasta cuándo) o más tarde (hacia cuándo). */
private fun fogLine(window: List<HourPoint>, now: Long, zone: ZoneId): SummaryLine? {
    if (window.first().foggy) {
        val stop = window.firstOrNull { !it.foggy }
        val text = when {
            stop == null && window.size < 24 -> "Niebla hasta el final de la previsión"
            stop == null -> "Niebla todo el día"
            atMidnight(stop.time, zone) -> "Niebla hasta medianoche"
            sameDay(stop.time, now, zone) -> "Niebla hasta las ${hhmm(stop.time, zone)}"
            else -> "Niebla hasta mañana a las ${hhmm(stop.time, zone)}"
        }
        return SummaryLine(SummaryIcon.FOG, text)
    }
    val start = window.firstOrNull { it.foggy } ?: return null
    return SummaryLine(SummaryIcon.FOG, "Niebla ${whenWord(start.time, now, zone)} hacia las ${hhmm(start.time, zone)}")
}

/** Regla 5: la máxima de mañana frente a la de hoy, en las cifras que se ven, si cambia 3° o más. */
private fun tomorrowMaxLine(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): SummaryLine? {
    val date = local(now, zone).toLocalDate()
    val today = snapshot.daily.firstOrNull { it.date == date.toString() } ?: return null
    val tomorrow = snapshot.daily.firstOrNull { it.date == date.plusDays(1).toString() } ?: return null
    val max = shownDegrees(tomorrow.maxC)
    val diff = max - shownDegrees(today.maxC)
    return when {
        diff >= TEMP_STEP -> SummaryLine(SummaryIcon.TEMP_UP, "Mañana, máxima de $max°: $diff° más que hoy")
        diff <= -TEMP_STEP -> SummaryLine(SummaryIcon.TEMP_DOWN, "Mañana, máxima de $max°: ${-diff}° menos que hoy")
        else -> null
    }
}

/** Regla 6: sin lluvia en 24 h, el primer día de los próximos (sin hoy) con 1 mm o más. */
private fun laterRainLine(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): SummaryLine? {
    val today = local(now, zone).toLocalDate()
    val day = daysFrom(snapshot, now).firstOrNull { it.date > today.toString() && it.precipSumMm >= DAY_RAIN_MM } ?: return null
    val date = LocalDate.parse(day.date)
    return SummaryLine(SummaryIcon.RAIN, "Lluvia ${dayPhrase(date, today)}")
}

/**
 * «Resumen del día» de la ventana del día (P4): una frase. Con lluvia, de cuándo a cuándo y cuánto; seco, la máxima y
 * su hora. Hoy cuenta desde la hora en curso. Sin horas de ese día, la máxima y la mínima; sin el día, "".
 *
 * 024: hoy, con horas ya pasadas, habla «del resto del día» y no llama «máxima» a lo más alto que queda (la máxima del día
 * puede haber sido antes). Un día entero dice la lluvia con la cifra de la lista y la franja (`precipSumMm`, con su
 * decimal), y no dice «sin lluvia» si la lista enseña lluvia ese día.
 */
fun daySummary(snapshot: WeatherSnapshot, date: String, now: Long, zone: ZoneId): String {
    val ofDay = snapshot.hourly.filter { local(it.time, zone).toLocalDate().toString() == date }
    val hours = ofDay.filter { it.time + HOUR > now }
    val day = snapshot.daily.firstOrNull { it.date == date }
    if (hours.isEmpty()) {
        day ?: return ""
        return "Máxima de ${shownDegrees(day.maxC)}° y mínima de ${shownDegrees(day.minC)}°"
    }
    // Quedan menos horas que las del día: es hoy y ya ha pasado una parte.
    val rest = hours.size < ofDay.size
    val wet = hours.filter { it.wet }
    if (wet.isEmpty()) {
        val top = hours.maxBy { it.temperatureC }
        val at = hhmm(top.time, zone)
        return when {
            rest -> "Sin lluvia el resto del día; hasta ${shownDegrees(top.temperatureC)}° hacia las $at"
            day != null && day.showsRain() -> "Poca lluvia o ninguna; máxima de ${shownDegrees(top.temperatureC)}° hacia las $at"
            else -> "Sin lluvia; máxima de ${shownDegrees(top.temperatureC)}° hacia las $at"
        }
    }
    val noun = if (wet.count { skyOf(it.weatherCode) == Sky.SNOW } * 2 > wet.size) "Nieve" else "Lluvia"
    val text = when {
        wet.size == hours.size -> if (rest) "$noun el resto del día" else "$noun todo el día"
        else -> {
            // Si hay horas secas en medio, «a ratos»: no se dice que llueve seguido de la primera a la última.
            val first = hours.indexOf(wet.first())
            val last = hours.indexOf(wet.last())
            val gaps = last - first + 1 > wet.size
            // 024: lo que acaba con el día dice «a medianoche», no «de 01:00 a 00:00».
            val end = hhmm(wet.last().time + HOUR, zone).let { if (it == "00:00") "medianoche" else it }
            "$noun ${if (gaps) "a ratos " else ""}de ${hhmm(wet.first().time, zone)} a $end"
        }
    }
    // El día entero, con la cifra de la lista; el resto de hoy, lo que suman sus horas.
    val mm = if (!rest && day != null) day.precipSumMm else wet.sumOf { it.precipMm }
    return text + if (mm >= AMOUNT_MM) " · ${mmText(mm)}" else ""
}

/** Avisos en vigor o que empiezan en 24 h, el más grave arriba y, a igualdad, el que empieza antes. */
fun activeWarnings(warnings: List<Warning>, now: Long): List<Warning> =
    warnings
        .filter { it.expires > now && it.onset <= now + 24 * HOUR }
        .sortedWith(compareByDescending<Warning> { it.level }.thenBy { it.onset })

/** Sin conexión, de cuándo son los avisos guardados: «Avisos guardados · datos de las 08:15» (o «de ayer, 08:15»). */
fun savedWarningsLabel(fetchedAt: Long, now: Long, zone: ZoneId): String {
    val time = hhmm(fetchedAt, zone)
    return when (val day = dayWord(fetchedAt, now, zone)) {
        null -> "Avisos guardados · datos de las $time"
        else -> "Avisos guardados · datos $day, $time"
    }
}

private fun amount(hours: List<HourPoint>): String {
    val mm = hours.sumOf { it.precipMm }
    return if (mm >= AMOUNT_MM) " · ${mm.roundToInt()} mm" else ""
}

/** «hoy», «esta noche» (de 21:00 a 05:59 de la noche que viene o la que está en curso), «mañana» o el día. */
private fun whenWord(t: Long, now: Long, zone: ZoneId): String {
    val at = local(t, zone)
    val n = local(now, zone)
    return when (ChronoUnit.DAYS.between(n.toLocalDate(), at.toLocalDate())) {
        0L -> if (at.hour >= 21 || (at.hour < 6 && n.hour < 6)) "esta noche" else "hoy"
        1L -> if (at.hour < 6 && n.hour >= 12) "esta noche" else "mañana"
        else -> "el " + WEEKDAYS[at.dayOfWeek.value - 1]
    }
}

/** Las 00:00 locales: «a medianoche» se entiende mejor que «hasta mañana a las 00:00». */
private fun atMidnight(t: Long, zone: ZoneId) = local(t, zone).let { it.hour == 0 && it.minute == 0 }

private fun sameDay(a: Long, b: Long, zone: ZoneId) = local(a, zone).toLocalDate() == local(b, zone).toLocalDate()

private val WEEKDAYS = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")
private val HHMM = DateTimeFormatter.ofPattern("HH:mm")

private fun local(epochSeconds: Long, zone: ZoneId): ZonedDateTime = Instant.ofEpochSecond(epochSeconds).atZone(zone)

private fun hhmm(epochSeconds: Long, zone: ZoneId): String = HHMM.format(local(epochSeconds, zone))
