package com.trastealabs.tiempo.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

// La respuesta que abre cada hoja (031, HOJ-01): una frase con reglas fijas y los mismos datos de su tabla.

/** Por debajo de esta racha (km/h, en la cifra que se ve) el viento es flojo. */
private const val LIGHT_GUST = 20

/** Humedad: desde aquí es alta, y por debajo de [DRY_PCT] el aire es seco. */
private const val HUMID_PCT = 60
private const val DRY_PCT = 40

private val blockHours = Regex("""(\d\d)–(\d\d)""")

/**
 * Cuándo sopla lo más fuerte, de la primera a la última de las filas seguidas que empatan: «ahora», «de 15 a 18», «de ahora a
 * las 21», «de 15 a 21», «desde las 9» si acaba en lo de ahora (la ventana del día) o, tras la raya del día nuevo, «mañana de
 * 3 a 6». Si cruza la medianoche y pasa de la madrugada, dice «mañana»: «de ahora a mañana a las 9».
 */
private fun blockWhen(first: String, last: String, firstTomorrow: Boolean, lastTomorrow: Boolean): String {
    val from = blockHours.matchEntire(first)?.groupValues?.get(1)?.toInt()
    val to = blockHours.matchEntire(last)?.groupValues?.get(2)?.toInt()
    val crosses = lastTomorrow && !firstTomorrow && to != null && to > DAWN_END
    return when {
        from != null && to != null && crosses -> "de $from a mañana a las $to"
        from != null && to != null -> (if (firstTomorrow) "mañana " else "") + "de $from a $to"
        from != null -> "desde las $from"
        crosses -> "de ahora a mañana a las $to"
        to == 24 -> "de ahora a medianoche"
        to != null -> "de ahora a las $to"
        else -> first.lowercase()
    }
}

/** Hasta esta hora, «a las 3» se entiende de la noche que viene; más tarde hay que decir que es de mañana. */
private const val DAWN_END = 6

/** Las filas de verdad con si van detrás de la raya del día nuevo. */
private inline fun <reified T : SheetRow> List<SheetRow>.withDay(): List<Pair<T, Boolean>> {
    val split = indexOfFirst { it is SheetRow.DayBreak }
    return mapIndexedNotNull { i, row -> (row as? T)?.let { it to (split in 0 until i) } }
}

/**
 * «Rachas de hasta 26 km/h, de 15 a 18, del oeste»: el tramo de la racha más fuerte, con los que le siguen si
 * empatan (031: «ahora» a secas, con la misma racha hasta la noche, engañaba). Flojo, lo dice:
 * «Viento flojo, con rachas de 12 km/h como mucho». Sin rachas en los datos, con el viento. null sin ningún dato.
 */
fun windAnswer(rows: List<SheetRow>): String? {
    val winds = rows.withDay<SheetRow.Wind>()
    val gusts = winds.any { it.first.gustKmh != null }
    fun top(row: SheetRow.Wind) = (if (gusts) row.gustKmh else row.windKmh) ?: -1
    val start = winds.indices.maxByOrNull { top(winds[it].first) }?.takeIf { top(winds[it].first) >= 0 } ?: return null
    val (row, tomorrow) = winds[start]
    val kmh = top(row)
    if (kmh < LIGHT_GUST) {
        return if (gusts) "Viento flojo, con rachas de $kmh km/h como mucho" else "Viento flojo, de $kmh km/h como mucho"
    }
    val run = winds.drop(start).takeWhile { top(it.first) == kmh }
    val strongest = run.map { it.first }
    val hours = if (strongest.size == winds.size && winds.size > 1) "todo el día" else blockWhen(row.label, run.last().first.label, tomorrow, run.last().second)
    // El rumbo, solo si es el mismo en todas.
    val from = strongest.map { r -> r.fromDeg?.takeIf { (r.windKmh ?: 0) > 0 }?.let(::fromCompass) }.distinct().singleOrNull()
    return (if (gusts) "Rachas" else "Viento") + " de hasta $kmh km/h, $hours" + from?.let { ", " + it.lowercase() }.orEmpty()
}

/**
 * «Humedad alta de madrugada, 60 %»: la parte del día con más humedad (la primera si empatan). Si todas son altas, «Humedad
 * alta todo el día, del 62 al 95 %»; si no llega a normal en ninguna, «Aire seco, 35 % como mucho». null sin ningún dato.
 */
fun humidityAnswer(rows: List<SheetRow>): String? {
    val parts = rows.withDay<SheetRow.Humidity>()
    val (top, tomorrow) = parts.maxByOrNull { it.first.maxPct } ?: return null
    val low = parts.minOf { it.first.minPct }
    return when {
        top.maxPct < DRY_PCT -> "Aire seco, ${percentText(top.maxPct)} como mucho"
        parts.size > 1 && low >= HUMID_PCT ->
            "Humedad alta todo el día, " + if (low == top.maxPct) "del ${percentText(low)}" else "del $low al ${percentText(top.maxPct)}"
        else -> {
            // «Mañana de madrugada» se lee como otra noche: la que viene es, sin más, «de madrugada».
            val day = if (tomorrow && top.label != "Madrugada") "mañana " else ""
            val word = if (top.maxPct >= HUMID_PCT) "alta" else "normal"
            "Humedad $word $day${top.dayPart.lowercase()}, ${percentText(top.maxPct)}"
        }
    }
}

/** «hoy», «mañana» o «el viernes» (la hoja llega a hoy y los 3 días siguientes: no se repite el nombre). */
private fun dayWhen(date: String, today: String): String {
    val day = LocalDate.parse(date)
    return when (ChronoUnit.DAYS.between(LocalDate.parse(today), day)) {
        0L -> "hoy"
        else -> nextDayLabel(day, LocalDate.parse(today)).replaceFirstChar { it.lowercase() }
    }
}

/** «El aire» es masculino y los niveles van con «calidad»: «Buena» → «bueno». */
private fun AirLevel.ofAir(): String = when (this) {
    AirLevel.GOOD -> "bueno"
    AirLevel.FAIR -> "razonablemente bueno"
    else -> label.lowercase()
}

/**
 * «Aire desfavorable hoy, mejora el viernes»: el nivel del primer día y el primero en que cambia; si no cambia, «Aire bueno
 * hoy y los próximos días». null sin días.
 */
fun airAnswer(days: List<AirDay>, today: String): String? {
    val first = days.firstOrNull() ?: return null
    val base = "Aire ${first.level.ofAir()} ${dayWhen(first.date, today)}"
    val change = days.firstOrNull { it.level != first.level }
    return when {
        days.size == 1 -> base
        change == null -> "$base y los próximos días"
        else -> "$base, ${if (change.level < first.level) "mejora" else "empeora"} ${dayWhen(change.date, today)}"
    }
}

/**
 * «Olivo alto hoy, nada el sábado»: el polen más alto del primer día (el olivo si empatan) y el primer día en que cambia. Si
 * ese día no hay, «Nada hoy, olivo bajo mañana». Si otro día sube por encima de lo de hoy, manda ese, aunque sea la otra
 * planta: «Olivo bajo hoy, gramíneas en nivel alto mañana». null sin días o sin polen en ninguno.
 */
fun pollenAnswer(days: List<PollenDay>, today: String): String? {
    fun PollenDay.level(type: PollenType) = if (type == PollenType.OLIVE) olive else grass
    val first = days.firstOrNull() ?: return null
    // «Gramíneas» es plural y el nivel va con «polen»: «gramíneas, nivel alto».
    fun said(type: PollenType, level: PollenLevel) =
        if (type == PollenType.OLIVE) "olivo ${level.label.lowercase()}" else "gramíneas en nivel ${level.label.lowercase()}"
    fun highest(day: PollenDay) = PollenType.entries.maxByOrNull { day.level(it) }!!
    val type = highest(first)
    val level = first.level(type)
    val on = dayWhen(first.date, today)
    if (level == PollenLevel.NONE) {
        val next = days.firstOrNull { day -> PollenType.entries.any { day.level(it) != PollenLevel.NONE } } ?: return null
        val nextType = highest(next)
        return "Nada $on, ${said(nextType, next.level(nextType))} ${dayWhen(next.date, today)}"
    }
    val base = said(type, level).replaceFirstChar { it.uppercase() } + " $on"
    val rise = days.firstOrNull { it.level(highest(it)) > level }
    val change = rise ?: days.firstOrNull { it.level(type) != level }
    return when {
        days.size == 1 -> base
        rise != null && rise.level(type) < rise.level(highest(rise)) ->
            "$base, ${said(highest(rise), rise.level(highest(rise)))} ${dayWhen(rise.date, today)}"
        change == null -> "$base y los próximos días"
        else -> "$base, ${change.level(type).label.lowercase()} ${dayWhen(change.date, today)}"
    }
}
