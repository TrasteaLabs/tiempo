package com.trastealabs.tiempo.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

private fun zoneOf(snapshot: WeatherSnapshot): ZoneId = ZoneId.of(snapshot.zoneId)

/** El día local de [now] (a medianoche pasa al siguiente). */
fun today(snapshot: WeatherSnapshot, now: Long): DayPoint? {
    val date = Instant.ofEpochSecond(now).atZone(zoneOf(snapshot)).toLocalDate().toString()
    return snapshot.daily.firstOrNull { it.date == date }
}

/**
 * Las 24 horas desde la hora en curso (H3). Las horas son instantes UTC seguidos, así que en el
 * cambio de hora no se repite ni se salta ninguna: solo cambia la etiqueta local.
 */
fun next24Hours(hourly: List<HourPoint>, now: Long): List<HourPoint> {
    val start = hourly.indexOfLast { it.time <= now }.coerceAtLeast(0)
    return hourly.drop(start).take(24)
}

/**
 * La columna [index] («Ahora») enseña la temperatura y el cielo actuales, los de la cabecera. 024: siempre, también con
 * datos de otra hora (sin conexión): la cabecera enseña esa cifra y la columna de al lado no puede decir otra.
 */
fun withCurrentAt(hours: List<HourPoint>, index: Int?, snapshot: WeatherSnapshot): List<HourPoint> {
    val hour = index?.let { hours.getOrNull(it) } ?: return hours
    val current = snapshot.current
    return hours.toMutableList().also {
        it[index] = hour.copy(temperatureC = current.temperatureC, weatherCode = current.weatherCode, isDay = current.isDay)
    }
}

/** 024: la fecha local ("2026-11-30") de la hora que empieza en [time], en la zona de la previsión: las 03:00 de la madrugada ya son mañana. */
fun dateOfHour(time: Long, zone: ZoneId): String = Instant.ofEpochSecond(time).atZone(zone).toLocalDate().toString()

/** Los días desde hoy en la zona de la previsión (a medianoche empieza el siguiente), como mucho 10. */
fun daysFrom(snapshot: WeatherSnapshot, now: Long): List<DayPoint> {
    val date = Instant.ofEpochSecond(now).atZone(zoneOf(snapshot)).toLocalDate().toString()
    return snapshot.daily.filter { it.date >= date }.take(10)
}

/**
 * Icono de un día (H4) con sus horas de 06:00 a 17:59: si hay precipitación en al menos dos de ellas,
 * la más grave; si no, el cielo más frecuente (a igualdad, el más grave).
 */
fun dayIconSky(date: String, hourly: List<HourPoint>, zone: ZoneId): Sky = daySkies(hourly, zone)[date] ?: Sky.CLOUDY

/** [dayIconSky] de todos los días de una vez (029): las listas recorren las horas una sola vez. Sin horas de día, no sale. */
fun daySkies(hourly: List<HourPoint>, zone: ZoneId): Map<String, Sky> {
    val byDay = LinkedHashMap<LocalDate, MutableList<Sky>>()
    for (hour in hourly) {
        val local = Instant.ofEpochSecond(hour.time).atZone(zone)
        if (local.hour in 6..17) byDay.getOrPut(local.toLocalDate()) { ArrayList() } += skyOf(hour.weatherCode)
    }
    return byDay.entries.associate { (date, skies) -> date.toString() to daySky(skies) }
}

private fun daySky(skies: List<Sky>): Sky {
    val wet = skies.filter { it.isPrecipitation }
    if (wet.size >= 2) return wet.max()
    return skies.groupingBy { it }.eachCount()
        .maxWith(compareBy<Map.Entry<Sky, Int>> { it.value }.thenBy { it.key })
        .key
}

/**
 * Compara la temperatura actual con la de la misma hora local de ayer.
 * `null` si la fuente no dio esa hora (H2).
 */
fun yesterdayPhrase(snapshot: WeatherSnapshot, now: Long): String? {
    val zone = zoneOf(snapshot)
    val yesterdayHour = Instant.ofEpochSecond(now).atZone(zone)
        .withMinute(0).withSecond(0).withNano(0)
        .minusDays(1)
        .toEpochSecond()
    val before = snapshot.hourly.firstOrNull { it.time == yesterdayHour } ?: return null
    val diff = snapshot.current.temperatureC - before.temperatureC
    if (abs(diff) < 1.0) return "Igual que ayer"
    // 024: corto, con el «°» de todas las cifras: «3° más que ayer».
    val degrees = abs(diff).roundToInt()
    return "$degrees° ${if (diff < 0) "menos" else "más"} que ayer"
}

/**
 * 024: la máxima y la mínima de hoy en las cifras que se ven, con la temperatura de ahora dentro: Open-Meteo da la diaria de
 * otro cálculo y a veces la de ahora la pasa («22°» con «Máx 21°»). Nunca se enseña una máxima menor que la cifra grande.
 */
fun shownMaxMin(day: DayPoint, currentC: Double): Pair<Int, Int> {
    val now = shownDegrees(currentC)
    return maxOf(shownDegrees(day.maxC), now) to minOf(shownDegrees(day.minC), now)
}
