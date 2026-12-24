package com.trastealabs.tiempo.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

// Hojas de viento y humedad de la principal (H6 de la 004). Acotadas el 2026-11-04, a petición del usuario («el
// desglose hora por hora es demasiado»): el viento en tramos de 3 horas en punto y la humedad por partes del día.

/** Una fila de la hoja: un tramo de viento, una parte del día de humedad, o la raya del día nuevo. */
sealed interface SheetRow {
    /**
     * Un tramo de 3 horas («Ahora» el primero, luego «18–21»…), con el viento y la racha más fuertes, en la cifra que
     * se ve, y de dónde sopla en la hora del viento más fuerte. null si ninguna hora del tramo trae ese dato.
     */
    data class Wind(val label: String, val windKmh: Int?, val gustKmh: Int?, val fromDeg: Int?) : SheetRow

    /**
     * Una parte del día («Madrugada», «Mañana», «Tarde», «Noche») con su humedad mínima y máxima y el rocío más alto.
     * [dayPart] es la misma en una frase, «Por la mañana»: la que oye TalkBack y la que va en la respuesta de la hoja.
     */
    data class Humidity(val label: String, val dayPart: String, val minPct: Int, val maxPct: Int, val dewC: Double?) : SheetRow

    /** "MIÉRCOLES, 4 DE NOVIEMBRE". */
    data class DayBreak(val label: String) : SheetRow
}


/** Tramos del viento: 8 de 3 horas (unas 24 h), en punto (00–03, 03–06…), así ninguno cruza la medianoche. */
private const val WIND_BLOCK_H = 3
private const val WIND_BLOCKS = 8

/** Partes del día de la humedad: 4 de 6 horas. */
private const val PART_H = 6
private const val PARTS = 4
// 031: en la tabla, una palabra, que en columna con «Tarde» y «Noche» no se confunde con el día de mañana. En una frase, entera.
private val partLabels = listOf("Madrugada", "Mañana", "Tarde", "Noche")
private val partNames = listOf("De madrugada", "Por la mañana", "Por la tarde", "Por la noche")

/**
 * Las horas desde la de [now] (como `next24Hours`), agrupadas por fecha local y tramo de [size] horas en punto, en
 * orden, hasta [count] grupos. El primero empieza en la hora de ahora, así que puede ser más corto. El día que se
 * atrasa la hora, la hora repetida cae en su mismo tramo.
 */
private fun groups(hourly: List<HourPoint>, now: Long, zone: ZoneId, size: Int, count: Int): List<Pair<Pair<LocalDate, Int>, List<HourPoint>>> {
    val start = hourly.indexOfLast { it.time <= now }.coerceAtLeast(0)
    return groupsOf(hourly.drop(start), zone, size, count)
}

/** [points] (ya en orden) agrupadas por fecha local y tramo de [size] horas en punto, hasta [count] grupos. */
private fun groupsOf(points: List<HourPoint>, zone: ZoneId, size: Int, count: Int): List<Pair<Pair<LocalDate, Int>, List<HourPoint>>> {
    val result = mutableListOf<Pair<Pair<LocalDate, Int>, MutableList<HourPoint>>>()
    for (point in points) {
        val local = Instant.ofEpochSecond(point.time).atZone(zone)
        val key = local.toLocalDate() to local.hour / size
        if (result.lastOrNull()?.first != key) {
            if (result.size == count) break
            result.add(key to mutableListOf())
        }
        result.last().second.add(point)
    }
    return result
}

/** La raya va delante de la primera fila de cada fecha nueva (no delante de la primera fila). */
private fun <T> MutableList<SheetRow>.addWithBreaks(groups: List<Pair<Pair<LocalDate, Int>, T>>, row: (Int, Pair<LocalDate, Int>, T) -> SheetRow?) {
    var lastDate: LocalDate? = null
    groups.forEachIndexed { i, (key, value) ->
        val r = row(i, key, value) ?: return@forEachIndexed
        if (lastDate != null && key.first != lastDate) add(SheetRow.DayBreak(longDayLabel(key.first.toString())))
        lastDate = key.first
        add(r)
    }
}

private fun windRow(label: String, hours: List<HourPoint>): SheetRow.Wind {
    val strongest = hours.filter { it.windKmh != null }.maxByOrNull { it.windKmh!! }
    return SheetRow.Wind(
        label = label,
        windKmh = strongest?.windKmh?.roundToInt(),
        gustKmh = hours.mapNotNull { it.windGustsKmh }.maxOrNull()?.roundToInt(),
        fromDeg = strongest?.windDirectionDeg,
    )
}

private fun blockLabel(block: Int): String = (block * WIND_BLOCK_H).let { "%02d–%02d".format(it, it + WIND_BLOCK_H) }

/** La hora en curso (time ≤ now < time + 1 h) está en [hours]. */
private fun holdsNow(hours: List<HourPoint>, now: Long): Boolean = hours.any { it.time <= now && now < it.time + 3600 }

private fun humidityRow(part: Int, hours: List<HourPoint>): SheetRow.Humidity? {
    val values = hours.mapNotNull { it.humidityPct }
    if (values.isEmpty()) return null
    return SheetRow.Humidity(partLabels[part], partNames[part], values.min(), values.max(), hours.mapNotNull { it.dewPointC }.maxOrNull())
}

/** El viento de la hoja: tramos de 3 horas desde el de [now], con la raya del día nuevo. */
fun windRows(hourly: List<HourPoint>, now: Long, zone: ZoneId): List<SheetRow> = buildList {
    addWithBreaks(groups(hourly, now, zone, WIND_BLOCK_H, WIND_BLOCKS)) { i, (_, block), hours ->
        windRow(if (i == 0) "Ahora" else blockLabel(block), hours)
    }
}

/** La humedad de la hoja: 4 partes del día desde la de [now]. Una parte sin ninguna humedad no sale. */
fun humidityRows(hourly: List<HourPoint>, now: Long, zone: ZoneId): List<SheetRow> = buildList {
    addWithBreaks(groups(hourly, now, zone, PART_H, PARTS)) { _, (_, part), hours -> humidityRow(part, hours) }
}

/**
 * 024: el viento de un día ([date], en hora local) para la hoja que se abre desde la ventana del día: sus tramos de 3 horas
 * de las 00 a las 24, sin raya de día nuevo. «Ahora» solo en el tramo de la hora en curso, si cae en ese día.
 */
fun windRowsOfDay(hourly: List<HourPoint>, date: String, now: Long, zone: ZoneId): List<SheetRow> =
    groupsOf(hoursOfDay(hourly, date, zone), zone, WIND_BLOCK_H, Int.MAX_VALUE).map { (key, hours) ->
        windRow(if (holdsNow(hours, now)) "Ahora" else blockLabel(key.second), hours)
    }

/** 024: la humedad de un día ([date]) por sus cuatro partes, de la madrugada a la noche. Una parte sin humedad no sale. */
fun humidityRowsOfDay(hourly: List<HourPoint>, date: String, zone: ZoneId): List<SheetRow> =
    groupsOf(hoursOfDay(hourly, date, zone), zone, PART_H, Int.MAX_VALUE).mapNotNull { (key, hours) -> humidityRow(key.second, hours) }

/** La racha (o, sin ella, el viento) más fuerte de los tramos, hacia arriba a la decena; como poco, 10. */
fun windScaleKmh(rows: List<SheetRow>): Int {
    val top = rows.filterIsInstance<SheetRow.Wind>().mapNotNull { it.gustKmh ?: it.windKmh }.maxOrNull() ?: 0
    return maxOf(10, (top + 9) / 10 * 10)
}

/** Una fila de viento como la lee TalkBack (030): «De 14 a 17, viento del noroeste de 14 km/h, rachas de 28». */
fun windRowSpoken(row: SheetRow.Wind): String {
    val hours = Regex("""(\d\d)–(\d\d)""").matchEntire(row.label)
    val whenText = hours?.destructured?.let { (from, to) -> "De ${from.toInt()} a ${to.toInt()}" } ?: row.label
    val kmh = row.windKmh ?: return "$whenText, sin datos de viento"
    val from = row.fromDeg?.takeIf { kmh > 0 }?.let { " " + fromCompass(it).lowercase() }.orEmpty()
    return "$whenText, viento$from de $kmh km/h" + (row.gustKmh?.let { ", rachas de $it" } ?: "")
}

/** Una fila de humedad como la lee TalkBack (030): «Por la tarde, humedad del 45 al 78 %, rocío de 11 grados». */
fun humidityRowSpoken(row: SheetRow.Humidity): String {
    val range = if (row.minPct == row.maxPct) "del ${row.maxPct} %" else "del ${row.minPct} al ${row.maxPct} %"
    return "${row.dayPart}, humedad $range" + (row.dewC?.let { ", rocío de ${shownDegrees(it)} grados" } ?: "")
}
