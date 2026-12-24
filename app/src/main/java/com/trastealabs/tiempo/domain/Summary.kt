package com.trastealabs.tiempo.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

// 009, H12: el Resumen de la principal. Reglas fijas sobre la previsión guardada (sin IA); todo con `now` y la zona
// del dato, nunca con el reloj del móvil, para poder probar medianoche, cambio de hora y datos viejos.

/** [TODAY] es el cielo de ahora mismo: lo pone la pantalla. */
enum class SummaryIcon { TODAY, RAIN, SNOW, RAIN_STOP, TEMP_UP, TEMP_DOWN, GUST, FOG, FROST }

/** Una frase; sin [icon], va debajo de la anterior como su segunda línea. */
data class SummaryLine(val icon: SummaryIcon?, val text: String)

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

/** 030: desde esta máxima, en grados de pantalla, el calor va el primero. */
private const val HOT = 35

/** 030: pasada esta hora se habla de la noche, no de lo que queda de hoy. */
private const val EVENING = 20

/** 030: con esta probabilidad o más, un día sin milímetros tampoco está «sin lluvia». */
private const val LIKELY = 50

/** «Esta noche» acaba a las 10:00 y, si es de día, empieza a las 18:00. */
private const val NIGHT_START = 18
private const val NIGHT_END = 10

/** Desde las 06:00, la helada que queda es «de esta mañana». */
private const val MORNING_START = 6

/** 030: la noche que viene acaba a las 06:00 para la lluvia, como en [whenWord]. */
private const val DAWN = 6

private val HourPoint.wet: Boolean get() = precipMm >= WET_MM

/** 030: sin llegar a mojar, la gráfica enseña lluvia (unas gotas o un 50 %): tampoco es una hora «sin lluvia». */
private val HourPoint.hints: Boolean get() = precipMm >= RAIN_MM_SHOWN || (precipProbability ?: 0) >= LIKELY

/** La gráfica de horas la enseña (desde el 20 % o 0,05 mm). */
private fun HourPoint.showsRain(): Boolean = (precipProbability ?: 0) >= RAIN_PROB_SHOWN || precipMm >= RAIN_MM_SHOWN
private val HourPoint.foggy: Boolean get() = weatherCode == 45 || weatherCode == 48

/**
 * 030: el Resumen contesta antes de enseñar la tabla. Como mucho 3 frases, y la primera resuelve hoy y lo que viene:
 * - con lluvia lo que queda de hoy (o esta noche), la lluvia ([rainLine]);
 * - con 35° o más por delante, el calor («Hasta 43° hacia las 17:00»);
 * - desde las 20:00, la noche («Noche seca, mínima de 12°»), o la helada si la hay;
 * - y si no, hasta cuándo no llueve ([dryLine]), nunca «Lluvia el viernes» bajo un cielo despejado.
 *
 * Debajo, lo que queda de esas mismas (sin icono, como segunda línea) y lo que además hay que saber, que es rachas, helada,
 * niebla y un cambio de 3° o más mañana. Ninguna repite el % ni los mm: esos los dan las horas y los días. Solo cuentan las
 * horas desde la que está en curso; sin ninguna (datos muy viejos), nada.
 */
fun summaryLines(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): List<SummaryLine> {
    val window = snapshot.hourly.filter { it.time + HOUR > now }.take(24)
    if (window.isEmpty()) return emptyList()
    val evening = local(now, zone).hour >= EVENING
    val sure = rainLine(snapshot, now, zone)
    val rain = sure ?: maybeTodayLine(snapshot, now, zone)
    val frost = frostLine(window, now, zone)
    val peak = peakToday(snapshot, now, zone)
    val night = nightMin(window, now, zone)?.takeIf { frost == null && (evening || peak == null) }
    val dry = if (rain == null) dryLine(snapshot, window, now, zone) else null

    val head: SummaryLine
    val under: String?
    when {
        rain != null -> {
            head = rain
            under = when {
                peak != null && !evening -> "Hoy, hasta ${degreesText(peak.degrees)} hacia las ${peak.clock}"
                night == null -> null
                "esta noche" in rain.text -> "Mínima de ${degreesText(night)}"
                else -> "Esta noche, mínima de ${degreesText(night)}"
            }
        }
        !evening && peak != null && peak.degrees >= HOT -> {
            head = SummaryLine(SummaryIcon.TODAY, "Hasta ${degreesText(peak.degrees)} hacia las ${peak.clock}")
            under = dry
        }
        evening && frost != null -> {
            head = frost
            under = dry
        }
        evening && night != null -> {
            head = SummaryLine(SummaryIcon.TODAY, "Noche seca, mínima de ${degreesText(night)}")
            under = dry
        }
        else -> {
            head = SummaryLine(SummaryIcon.TODAY, dry!!)
            under = when {
                peak != null && !evening -> "Hoy, hasta ${degreesText(peak.degrees)} hacia las ${peak.clock}"
                night != null -> "Esta noche, mínima de ${degreesText(night)}"
                else -> null
            }
        }
    }
    val also = listOfNotNull(gustLine(window, now, zone), frost.takeIf { head != frost }, fogLine(window, now, zone))
        // Si la de hoy es solo un «puede», la que viene segura también se dice.
        .ifEmpty { listOfNotNull(if (rain != null && sure == null) laterRainLine(snapshot, now, zone) else null) }
        .ifEmpty { listOfNotNull(tomorrowLine(snapshot, now, zone)) }
    val room = MAX_LINES - 1 - also.size
    return (listOf(head) + listOfNotNull(under?.takeIf { room > 0 }?.let { SummaryLine(null, it) }) + also).take(MAX_LINES)
}

/** Lo que queda de hoy (de noche, hasta las 06:00) enseña lluvia en las 24 h (20 %, 0,05 mm) sin llegar a mojar: no se dice «sin lluvia». */
private fun maybeTodayLine(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): SummaryLine? {
    val evening = local(now, zone).hour >= EVENING
    val end = local(now, zone).toLocalDate().plusDays(1).atTime(if (evening) DAWN else 0, 0).atZone(zone).toEpochSecond()
    val some = snapshot.hourly.any {
        it.time + HOUR > now && it.time < end && it.showsRain()
    }
    return if (some) SummaryLine(SummaryIcon.RAIN, "Puede caer algo de lluvia ${if (evening) "esta noche" else "hoy"}") else null
}

/**
 * Hasta cuándo no llueve, con lo que queda de hoy seco: «Sin lluvia hasta mañana a las 08:00», «hasta el viernes» (el primer
 * día con 1 mm) o «en los próximos 10 días». Con llovizna o un 50 % antes de ese día, o con cualquier asomo si no lo hay,
 * «Casi sin lluvia» (024: «sin lluvia» solo si la lista de días no dice otra cosa). «Sin más» si la de hoy ya ha pasado. Con
 * datos viejos quedan menos de 10 días de previsión: solo se promete lo que se sabe.
 */
private fun dryLine(snapshot: WeatherSnapshot, window: List<HourPoint>, now: Long, zone: ZoneId): String {
    val today = local(now, zone).toLocalDate()
    val days = daysFrom(snapshot, now)
    val more = if (days.any { it.date == today.toString() && it.showsRain() }) "más " else ""
    window.firstOrNull { it.wet }?.let { start ->
        val noun = if (skyOf(start.weatherCode) == Sky.SNOW) "nieve" else "lluvia"
        val without = if (window.any { it.time < start.time && it.hints }) "Casi sin " else "Sin $more"
        return "$without$noun hasta mañana a las ${clockAt(start.time, zone)}"
    }
    val later = days.filter { it.date > today.toString() }
    later.firstOrNull { it.precipSumMm >= DAY_RAIN_MM }?.let { day ->
        val noun = if (dayIconSky(day.date, snapshot.hourly, zone) == Sky.SNOW) "nieve" else "lluvia"
        val before = later.takeWhile { it != day }
        val date = LocalDate.parse(day.date)
        // Mañana, con su hora si la hay: puede ser a última hora, ya fuera de las 24 h.
        val first = snapshot.hourly.firstOrNull { it.wet && local(it.time, zone).toLocalDate() == date }?.takeIf { date == today.plusDays(1) }
        val at = first?.let { " a las ${clockAt(it.time, zone)}" }.orEmpty()
        val almost = before.any { it.showsRainMm() || (it.precipProbabilityMax ?: 0) >= LIKELY } ||
            first != null && snapshot.hourly.any { it.time + HOUR > now && it.time < first.time && it.hints }
        val start = if (almost) "Casi sin" else "Sin ${more}".trimEnd()
        return "$start $noun hasta ${dayPhrase(date, today)}$at"
    }
    val start = if (later.any { it.showsRain() }) "Casi sin" else "Sin ${more}".trimEnd()
    return when {
        days.size >= 2 -> "$start lluvia en los próximos ${minOf(days.size, 10)} días"
        else -> "$start lluvia hasta el final de la previsión"
    }
}

/** El primer día, sin hoy, con 1 mm o más: «Lluvia el jueves». */
private fun laterRainLine(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): SummaryLine? {
    val today = local(now, zone).toLocalDate()
    val day = daysFrom(snapshot, now).firstOrNull { it.date > today.toString() && it.precipSumMm >= DAY_RAIN_MM } ?: return null
    val snow = dayIconSky(day.date, snapshot.hourly, zone) == Sky.SNOW
    val text = (if (snow) "Nieve " else "Lluvia ") + dayPhrase(LocalDate.parse(day.date), today)
    return SummaryLine(if (snow) SummaryIcon.SNOW else SummaryIcon.RAIN, text)
}

/** Con la máxima de hoy tantos grados por encima de lo que queda, ya ha pasado. */
private const val PEAK_PAST = 2

private class Peak(val degrees: Int, val clock: String)

/** Lo más alto que queda de hoy, si está por delante: ni en la hora en curso ni por debajo de lo que ya hay. */
private fun peakToday(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): Peak? {
    val hours = snapshot.hourly.filter { it.time + HOUR > now && sameDay(it.time, now, zone) }
    val top = hours.maxByOrNull { it.temperatureC } ?: return null
    val degrees = shownDegrees(top.temperatureC)
    if (top == hours.first() || degrees < shownDegrees(snapshot.current.temperatureC)) return null
    // La máxima del día ya ha pasado (una tormenta que enfría): «Hoy, hasta 20°» desmentiría el «Máx 26°» de la cabecera.
    val max = snapshot.daily.firstOrNull { it.date == local(now, zone).toLocalDate().toString() }?.maxC
    if (max != null && shownDegrees(max) - degrees >= PEAK_PAST) return null
    return Peak(degrees, clockAt(top.time, zone))
}

/** La mínima de la noche que viene, hasta las 10:00; `null` si la previsión no llega al amanecer. */
private fun nightMin(window: List<HourPoint>, now: Long, zone: ZoneId): Int? {
    val tomorrow = local(now, zone).toLocalDate().plusDays(1)
    if (window.last().time < tomorrow.atTime(DAWN, 0).atZone(zone).toEpochSecond()) return null
    // Desde las 18:00, como la helada: la de una tarde que se enfría no es la de «esta noche».
    val start = local(now, zone).toLocalDate().atTime(NIGHT_START, 0).atZone(zone).toEpochSecond()
    val end = tomorrow.atTime(NIGHT_END, 0).atZone(zone).toEpochSecond()
    return window.filter { it.time + HOUR > start && it.time < end }.minOfOrNull { it.temperatureC }?.let(::shownDegrees)
}

/** 030: «Desde hoy», «Desde mañana», «Desde el lunes» o, a una semana o más, «Desde el lunes 28». */
fun sinceDayText(date: String, today: String): String =
    if (date == today) "Desde hoy" else "Desde " + dayPhrase(LocalDate.parse(date), LocalDate.parse(today))

/** «mañana», «el jueves» o, a una semana o más, «el jueves 12». */
private fun dayPhrase(date: LocalDate, today: LocalDate): String {
    val ahead = ChronoUnit.DAYS.between(today, date)
    return when {
        ahead == 1L -> "mañana"
        ahead < 7 -> "el ${WEEKDAYS[date.dayOfWeek.value - 1]}"
        else -> "el ${WEEKDAYS[date.dayOfWeek.value - 1]} ${date.dayOfMonth}"
    }
}

/** 031: qué hace la lluvia en las 24 h: empieza, para, no para o llega al final de la previsión sin parar. */
enum class RainTurn { STARTS, STOPS, ALL_DAY, TO_END }

/**
 * 031: el episodio de lluvia o nieve ([snow]) de las 24 h desde la hora en curso, con la única regla de cuándo empieza y
 * cuándo para (desde 0,2 mm). De aquí salen la línea del Resumen, la del widget y su icono: nadie lo deduce del texto.
 * [at]: la hora del cambio, solo con [RainTurn.STARTS] y [RainTurn.STOPS]. [gaps]: lloviendo ya, con horas secas en medio.
 */
data class RainEpisode(val snow: Boolean, val turn: RainTurn, val at: Long? = null, val gaps: Boolean = false)

/** El episodio que viene o el que está cayendo; `null` si las 24 h están secas o no quedan horas. */
fun rainEpisode(snapshot: WeatherSnapshot, now: Long): RainEpisode? {
    val window = snapshot.hourly.filter { it.time + HOUR > now }.take(24)
    val current = window.firstOrNull() ?: return null
    fun snows(hour: HourPoint) = skyOf(hour.weatherCode) == Sky.SNOW
    if (!current.wet) {
        val start = window.firstOrNull { it.wet } ?: return null
        return RainEpisode(snows(start), RainTurn.STARTS, start.time)
    }
    val stop = rainStop(snapshot, window)
    // Con horas secas sueltas en medio no «para» en la primera: la gráfica de debajo enseña que sigue.
    val gaps = window.any { !it.wet && (stop == null || it.time < stop.time) }
    val turn = if (stop != null) RainTurn.STOPS else if (window.size < 24) RainTurn.TO_END else RainTurn.ALL_DAY
    return RainEpisode(snows(current), turn, stop?.time, gaps)
}

/**
 * La lluvia dicha corta, para el widget (025; en dos partes desde el 031): [noun] «Lluvia» o «Nieve» y [details], lo mismo
 * dicho de más largo a más corto («esta noche a las 22:00», «a las 22:00»). En 24 h la hora no tiene dos lecturas.
 * [starts], si aún no cae: entonces el widget enseña el cielo de ahora siempre que quepa, para que no parezca que ya llueve.
 */
data class RainSoon(val snow: Boolean, val noun: String, val details: List<String>, val starts: Boolean = false) {
    /** Entera, en una línea: «Lluvia a las 16:00». Es la que lee TalkBack. */
    val text: String get() = "$noun ${details.first()}"
}

/**
 * [rainEpisode] en palabras: «Lluvia a las 16:00», «Lluvia esta noche a las 22:00», «Lluvia mañana a las 08:00», «Lluvia
 * hasta las 13:00», «Lluvia hasta medianoche», «Lluvia hasta mañana a las 01:00», «Lluvia todo el día» (o «Nieve…»).
 */
fun rainSoon(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): RainSoon? {
    val rain = rainEpisode(snapshot, now) ?: return null
    val clock = rain.at?.let { clockAt(it, zone) }
    val details = when (rain.turn) {
        RainTurn.TO_END -> listOf("hasta el final de la previsión", "hasta el final")
        RainTurn.ALL_DAY -> listOf("todo el día")
        RainTurn.STOPS -> when {
            atMidnight(rain.at!!, zone) -> listOf("hasta medianoche", "hasta las $clock")
            sameDay(rain.at, now, zone) -> listOf("hasta las $clock")
            else -> listOf("hasta mañana a las $clock", "hasta las $clock")
        }
        RainTurn.STARTS -> when (val word = whenWord(rain.at!!, now, zone)) {
            "hoy" -> listOf("a las $clock")
            else -> listOf("$word a las $clock", "a las $clock")
        }
    }
    return RainSoon(rain.snow, if (rain.snow) "Nieve" else "Lluvia", details, starts = rain.turn == RainTurn.STARTS)
}

/** Con menos horas secas seguidas que estas, no ha parado: es lluvia «a ratos» (030). */
private const val DRY_BREAK = 3

/**
 * 030: la hora de las 24 en que para de verdad la lluvia en curso, con [DRY_BREAK] horas secas seguidas (o las que queden de
 * previsión, que se miran también pasadas las 24 h); null si no para.
 */
private fun rainStop(snapshot: WeatherSnapshot, window: List<HourPoint>): HourPoint? {
    val ahead = snapshot.hourly.filter { it.time >= window.first().time }
    return window.indices.firstOrNull { i -> ahead.subList(i, minOf(i + DRY_BREAK, ahead.size)).none { it.wet } }?.let(window::get)
}

/** Llueve ahora: cuándo para; si no, cuándo empieza, solo si es hoy o esta noche (030: la de mañana la dice [dryLine]). */
private fun rainLine(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): SummaryLine? {
    val rain = rainEpisode(snapshot, now) ?: return null
    val snow = rain.snow
    val falling = if (snow) SummaryIcon.SNOW else SummaryIcon.RAIN
    if (rain.turn == RainTurn.STARTS) {
        val word = whenWord(rain.at!!, now, zone)
        if (word != "hoy" && word != "esta noche") return null
        return SummaryLine(falling, "${if (snow) "Empieza a nevar" else "Empieza a llover"} $word a las ${clockAt(rain.at, zone)}")
    }
    val noun = (if (snow) "Nieve" else "Lluvia") + if (rain.gaps) " a ratos" else ""
    val stops = if (snow) "Para de nevar" else "Para de llover"
    val text = when {
        rain.turn == RainTurn.TO_END -> "$noun hasta el final de la previsión"
        rain.at == null -> "$noun todo el día"
        atMidnight(rain.at, zone) -> if (rain.gaps) "$noun hasta medianoche" else "$stops a medianoche"
        sameDay(rain.at, now, zone) -> if (rain.gaps) "$noun hasta las ${clockAt(rain.at, zone)}" else "$stops a las ${clockAt(rain.at, zone)}"
        // En 24 h, otro día solo puede ser mañana (también de madrugada: «hasta mañana a las 01:00»).
        else -> "$noun hasta mañana a las ${clockAt(rain.at, zone)}"
    }
    return SummaryLine(if (rain.turn == RainTurn.STOPS) SummaryIcon.RAIN_STOP else falling, text)
}

/** La racha mayor desde 50 km/h y su hora (la primera, si se repite). */
private fun gustLine(window: List<HourPoint>, now: Long, zone: ZoneId): SummaryLine? {
    val top = window.filter { it.windGustsKmh != null }.maxByOrNull { it.windGustsKmh!! } ?: return null
    val gust = top.windGustsKmh!!
    if (gust < GUST_KMH) return null
    return SummaryLine(
        SummaryIcon.GUST,
        "Rachas de ${gust.roundToInt()} km/h ${whenWord(top.time, now, zone)} hacia las ${clockAt(top.time, zone)}",
    )
}

/**
 * La mínima de esta noche (hasta las 10:00; de día, desde las 18:00) en 0° o menos, la cifra de pantalla. 024: de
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
    return SummaryLine(SummaryIcon.FROST, "Helada $word, ${degreesText(shownDegrees(min))}")
}

/** Niebla ahora (hasta cuándo) o más tarde (hacia cuándo). */
private fun fogLine(window: List<HourPoint>, now: Long, zone: ZoneId): SummaryLine? {
    if (window.first().foggy) {
        val stop = window.firstOrNull { !it.foggy }
        val text = when {
            stop == null && window.size < 24 -> "Niebla hasta el final de la previsión"
            stop == null -> "Niebla todo el día"
            atMidnight(stop.time, zone) -> "Niebla hasta medianoche"
            sameDay(stop.time, now, zone) -> "Niebla hasta las ${clockAt(stop.time, zone)}"
            else -> "Niebla hasta mañana a las ${clockAt(stop.time, zone)}"
        }
        return SummaryLine(SummaryIcon.FOG, text)
    }
    val start = window.firstOrNull { it.foggy } ?: return null
    return SummaryLine(SummaryIcon.FOG, "Niebla ${whenWord(start.time, now, zone)} hacia las ${clockAt(start.time, zone)}")
}

/** La máxima de mañana frente a la de hoy, si cambia 3° o más; la cifra ya está en la lista (030). */
private fun tomorrowLine(snapshot: WeatherSnapshot, now: Long, zone: ZoneId): SummaryLine? {
    val date = local(now, zone).toLocalDate()
    val today = snapshot.daily.firstOrNull { it.date == date.toString() } ?: return null
    val tomorrow = snapshot.daily.firstOrNull { it.date == date.plusDays(1).toString() } ?: return null
    val diff = shownDegrees(tomorrow.maxC) - shownDegrees(today.maxC)
    return when {
        diff >= TEMP_STEP -> SummaryLine(SummaryIcon.TEMP_UP, "Mañana, $diff° más que hoy")
        diff <= -TEMP_STEP -> SummaryLine(SummaryIcon.TEMP_DOWN, "Mañana, ${-diff}° menos que hoy")
        else -> null
    }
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
        return "Máxima de ${degreesText(shownDegrees(day.maxC))} y mínima de ${degreesText(shownDegrees(day.minC))}"
    }
    // Quedan menos horas que las del día: es hoy y ya ha pasado una parte.
    val rest = hours.size < ofDay.size
    val wet = hours.filter { it.wet }
    if (wet.isEmpty()) {
        val top = hours.maxBy { it.temperatureC }
        val upTo = "hasta ${degreesText(shownDegrees(top.temperatureC))} hacia las ${clockAt(top.time, zone)}"
        return when {
            // 030: si lo más alto es la hora en curso, ya está pasando y no se promete.
            rest -> (if (hours.any { it.showsRain() }) "Poca lluvia o ninguna" else "Sin lluvia") + " el resto del día" +
                if (top == hours.first()) "" else ", $upTo"
            day != null && day.showsRain() -> "Poca lluvia o ninguna, $upTo"
            else -> "Sin lluvia, $upTo"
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
            val end = clockAt(wet.last().time + HOUR, zone).let { if (it == "00:00") "medianoche" else it }
            "$noun ${if (gaps) "a ratos " else ""}de ${clockAt(wet.first().time, zone)} a $end"
        }
    }
    // El día entero, con la cifra de la lista; el resto de hoy, lo que suman sus horas.
    val mm = if (!rest && day != null) day.precipSumMm else wet.sumOf { it.precipMm }
    return text + if (mm >= AMOUNT_MM) " · ${mmText(mm)}" else ""
}

/** Lo que lleva la franja de la ventana del día (030): la frase y, si a ella le falta, la lluvia en su propia línea. */
data class DayPhrase(val text: String, val rain: String?)

private val wetSkies = setOf(Sky.DRIZZLE, Sky.RAIN, Sky.SNOW, Sky.STORM)

/** Las palabras con las que una frase ya dice el cielo. */
private fun saysSky(text: String, sky: Sky): Boolean {
    val said = text.lowercase().replace(Regex("sin (más )?(lluvias?|nieve|tormentas?|niebla|nubes)"), "")
    val words = when (sky) {
        Sky.CLEAR -> "despejad|\\bsol\\b|solead"
        Sky.PARTLY_CLOUDY, Sky.CLOUDY -> "nub|cubiert"
        Sky.FOG -> "niebla"
        Sky.DRIZZLE -> "lloviz|lluvi|llov|lluev"
        Sky.RAIN -> "lluvi|llov|lluev|chubasc"
        Sky.SNOW -> "nieve|neva|nevad"
        Sky.STORM -> "torment"
    }
    return Regex(words).containsMatchIn(said)
}

/**
 * 030: la frase de la franja, que cuenta el día una sola vez. Es la de la IA ([ai]) o la de reglas ([daySummary]); delante
 * va el cielo ([skyName]) solo si ella no lo dice («Despejado. Sin lluvia, hasta 26° hacia las 16:00»). La lluvia del día,
 * con la regla de la lista (desde el 20 % y 0,05 mm), se añade sin repetir lo que la frase ya cuenta. Hoy, con horas ya
 * pasadas, la frase de reglas habla del resto del día y la lluvia es también la del resto, no la del día entero. En la de reglas,
 * detrás («Lluvia de 10:00 a 13:00 · 85 %, 3,2 mm»); en la de la IA, en su línea ([DayPhrase.rain]).
 */
fun dayPhrase(snapshot: WeatherSnapshot, day: DayPoint, sky: Sky, skyName: String, ai: String?, now: Long, zone: ZoneId): DayPhrase {
    // Sin horas, la frase de reglas solo repetiría la máxima y la mínima que la franja lleva en grande.
    val ofDay = snapshot.hourly.filter { local(it.time, zone).toLocalDate().toString() == day.date }
    val left = ofDay.filter { it.time + HOUR > now }
    val rules = when {
        left.isNotEmpty() -> daySummary(snapshot, day.date, now, zone)
        day.showsRain() -> "Con lluvia"
        else -> "Sin lluvia"
    }
    val body = ai ?: rules
    // Con el icono de lluvia y ya sin ella («Sin lluvia el resto del día»), «Lluvia. Sin lluvia…» se contradiría.
    // Y hoy, lo mismo si el icono es de una tormenta o una nevada que ya ha pasado.
    val rest = ai == null && left.isNotEmpty() && left.size < ofDay.size
    val over = sky in wetSkies && (rest && left.none { skyOf(it.weatherCode) == sky } || Regex("sin (más )?lluvia|ninguna el resto").containsMatchIn(body.lowercase()))
    val text = if (over || saysSky(body, sky)) body else "$skyName. $body"
    val rain = if (rest) day.copy(precipProbabilityMax = left.mapNotNull { it.precipProbability }.maxOrNull(), precipSumMm = left.sumOf { it.precipMm }) else day
    val data = listOfNotNull(
        rain.precipProbabilityMax?.takeIf { rain.showsRainProbability() && "%" !in text }?.let(::percentText),
        rain.precipSumMm.takeIf { rain.showsRainMm() && "mm" !in text }?.let(::mmText),
    )
    return when {
        data.isEmpty() -> DayPhrase(text, null)
        ai != null -> DayPhrase(text, "Lluvia, ${data.joinToString(" · ")}")
        "ninguna" in text -> DayPhrase(text.replace("ninguna", "ninguna (${data.joinToString(", ")})"), null)
        " · " in text -> DayPhrase(text.replace(" · ", " · ${data.joinToString(", ")}, "), null)
        else -> DayPhrase("$text · ${data.joinToString(", ")}", null)
    }
}

/** Avisos en vigor o que empiezan en 24 h, el más grave arriba y, a igualdad, el que empieza antes. */
fun activeWarnings(warnings: List<Warning>, now: Long): List<Warning> =
    warnings
        .filter { it.expires > now && it.onset <= now + 24 * HOUR }
        .sortedWith(compareByDescending<Warning> { it.level }.thenBy { it.onset })

/** Sin conexión, de cuándo son los avisos guardados: «Avisos guardados · datos de las 08:15» (o «de ayer, 08:15»). */
fun savedWarningsLabel(fetchedAt: Long, now: Long, zone: ZoneId): String {
    val time = clockAt(fetchedAt, zone)
    return when (val day = dayWord(fetchedAt, now, zone)) {
        null -> "Avisos guardados · datos de las $time"
        else -> "Avisos guardados · datos $day, $time"
    }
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

private fun local(epochSeconds: Long, zone: ZoneId): ZonedDateTime = Instant.ofEpochSecond(epochSeconds).atZone(zone)
