package com.trastealabs.tiempo.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.domain.AiReport
import com.trastealabs.tiempo.domain.MoonShow
import com.trastealabs.tiempo.domain.RAIN_SHOWN_FROM
import com.trastealabs.tiempo.domain.RainSoon
import com.trastealabs.tiempo.domain.Sky
import com.trastealabs.tiempo.domain.StoredState
import com.trastealabs.tiempo.domain.WIDGET_MAX
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.domain.activeWarning
import com.trastealabs.tiempo.domain.clockAt
import com.trastealabs.tiempo.domain.dayIconSky
import com.trastealabs.tiempo.domain.daySkies
import com.trastealabs.tiempo.domain.daysFrom
import com.trastealabs.tiempo.domain.degreesText
import com.trastealabs.tiempo.domain.effectsNow
import com.trastealabs.tiempo.domain.isSouth
import com.trastealabs.tiempo.domain.moonIlluminatedPct
import com.trastealabs.tiempo.domain.moonPhaseToday
import com.trastealabs.tiempo.domain.next24Hours
import com.trastealabs.tiempo.domain.percentText
import com.trastealabs.tiempo.domain.rainSoon
import com.trastealabs.tiempo.domain.reportFacts
import com.trastealabs.tiempo.domain.shownDegrees
import com.trastealabs.tiempo.domain.shownMaxMin
import com.trastealabs.tiempo.domain.showsRainProbability
import com.trastealabs.tiempo.domain.skyOf
import com.trastealabs.tiempo.domain.today
import com.trastealabs.tiempo.domain.visibleReport
import com.trastealabs.tiempo.ui.MainActivity
import com.trastealabs.tiempo.ui.theme.skyLabel
import com.trastealabs.tiempo.ui.theme.weatherIcon
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Una hora de la fila: [label] «15:00», lo que lee TalkBack; [shown] «15 h», lo que se ve (031: «11:00 12:00 13:00» era una
 * tira de ceros; una zona a media hora sí lleva «11:30»); su icono, su temperatura y, desde el 20 % (la regla de la
 * gráfica de horas de la app, [RAIN_SHOWN_FROM]), su probabilidad de lluvia («60 %»).
 */
data class WidgetHour(val label: String, @DrawableRes val icon: Int, val temp: String, val rain: String? = null) {
    val shown: String get() = if (label.endsWith(":00")) label.removeSuffix(":00") + " h" else label
}

/** 025: un día de la fila de días: «Mié», su icono (el de la lista de la app), máxima, mínima y lluvia desde el 20 %. */
data class WidgetDay(
    val label: String, val spoken: String, @DrawableRes val icon: Int, val max: String, val min: String, val rain: String? = null,
)

/**
 * Lo que pinta el widget en un tamaño (010, P3; 025; 031): el fondo (026), los textos ya escritos, las horas, los días, el
 * aviso, la edad del dato y la luna. Sin dibujar nada: lo dibuja [paintWidget]. Sin datos ([place] = `null`), solo el
 * fondo de sin datos y «Abre la app…».
 */
data class WidgetFrame(
    val layout: WidgetLayout,
    /** 026: el fondo de color de la escena de ahora ([widgetBackdrop]), en lugar de la foto. */
    val backdrop: WidgetBackdrop,
    val place: String?,
    val temp: String,
    /** El cielo de ahora: el del hueco grande junto a la cifra, llueva luego o no (031). */
    @DrawableRes val skyIcon: Int,
    val skyText: String,
    val max: String,
    val min: String,
    /** «Máx 26° · Mín 12°», la misma cadena que la cabecera de la app (`R.string.max_min`). */
    val range: String,
    /** 025: la lluvia de las próximas 24 h dicha corta ([rainSoon]): «Lluvia a las 16:00». `null` si no llueve. */
    val rain: RainSoon? = null,
    /** El icono que va con [rain]: lluvia o nieve. */
    @DrawableRes val rainIcon: Int = 0,
    /** Las próximas horas (sin «Ahora», que repetía la cifra grande): el pintor enseña las que caben. 2×1: ninguna. */
    val hours: List<WidgetHour>,
    /** 025: los próximos días (desde mañana), solo en el de días. */
    val days: List<WidgetDay> = emptyList(),
    /** El aviso de hoy, si lo hay; en el 4×2 y el de días, con su hora de fin si acaba hoy y cabe. */
    val warning: WidgetWarning?,
    /** De cuándo es el dato y si es viejo: se ve aunque haya aviso (025, hallazgo 1). */
    val age: WidgetAge?,
    /**
     * 031: la fase de la luna real cuando ocupa el sitio del icono del cielo ([showsMoon]); si no, `null` y va [skyIcon].
     * Nunca las dos.
     */
    val moonPhase: Double?,
    val south: Boolean,
    /**
     * 018 P3: la frase del parte de hoy, solo en el 4×2 y el de días, y solo si no hay [rain]: la lluvia manda (sale de las
     * mismas horas que se ven debajo). El pintor la enseña en lugar de la palabra del cielo si cabe entera en dos líneas.
     */
    val phrase: String? = null,
    /** 031: [skyText] en corto, para cuando no cabe entero («Poco nuboso»); vacío si ya es corto. */
    val skyShort: String = "",
)

private fun deg(c: Double): String = degreesText(shownDegrees(c))

/** 031: por debajo de esta parte iluminada (%), el disco no se ve sobre el azul de la noche y va el creciente. */
private const val MOON_SEEN_FROM = 5

/**
 * 031: la luna real va en lugar del icono solo con la noche despejada, si se ve, y donde hay sitio para apreciar su fase:
 * a los 18 dp del 4×1 es una mota, y ahí sigue el creciente.
 */
private fun showsMoon(layout: WidgetLayout, moon: MoonShow, phase: Double): Boolean =
    moon == MoonShow.CLEAR && layout != WidgetLayout.MEDIUM && moonIlluminatedPct(phase) >= MOON_SEEN_FROM

/** Los nombres largos de fenómeno van solos en la píldora; los cortos llevan «· hasta las 21:00» (maqueta). */
private const val SHORT_PHENOMENON = 12

/** Cuántas horas y cuántos días prepara el marco (el pintor enseña las que caben en el ancho). */
private const val MAX_HOURS = 8
private const val MAX_DAYS = 7

/**
 * 018 P3: la frase que enseña el 4×2, de [report] (lo guardado, sin red: C6). Solo si la app enseñaría ese parte
 * ([visibleReport]: de hoy y con la previsión sin cambios de verdad), con frase y de [WIDGET_MAX] caracteres como mucho.
 * Sin datos, sin horas por delante, sin parte, parte de ayer o viejo (sin `widget`): `null` y el widget de siempre.
 */
fun widgetPhrase(state: StoredState, report: AiReport?, now: Long): String? {
    val snapshot = state.snapshot ?: return null
    val facts = reportFacts(snapshot, now, ZoneId.of(snapshot.zoneId)) ?: return null
    return visibleReport(report, facts.basis)?.widget?.trim()?.takeIf { it.isNotEmpty() && it.length <= WIDGET_MAX }
}

/** [context] resuelve los textos de la app (cielo, «Máx · Mín», días). [phrase] (018 P3) solo se guarda en el 4×2 y el de días. */
fun widgetFrame(state: StoredState, layout: WidgetLayout, now: Long, context: Context, phrase: String? = null): WidgetFrame {
    val snapshot = state.snapshot
        ?: return WidgetFrame(
            layout, widgetBackdrop(state, now), place = null, temp = "", skyIcon = 0, skyText = "", max = "", min = "", range = "",
            hours = emptyList(), warning = null, age = null, moonPhase = null, south = false,
        )
    val zone = ZoneId.of(snapshot.zoneId)
    val sky = skyOf(snapshot.current.weatherCode)
    // 025 (N1): la máxima y la mínima de la cabecera de la app, con la cifra de ahora dentro.
    val maxMin = today(snapshot, now)?.let { shownMaxMin(it, snapshot.current.temperatureC) }
    val hours = if (layout == WidgetLayout.SMALL) emptyList() else next24Hours(snapshot.hourly, now).drop(1).take(MAX_HOURS).map {
        WidgetHour(
            clockAt(it.time, zone), weatherIcon(skyOf(it.weatherCode), it.isDay), deg(it.temperatureC),
            // El % solo donde se pinta (4×2 y el de días): TalkBack no debe decir lo que no se ve.
            it.precipProbability?.takeIf { p -> p >= RAIN_SHOWN_FROM && layout != WidgetLayout.MEDIUM }?.let(::percentText),
        )
    }
    val rain = rainSoon(snapshot, now, zone)
    val wide = layout == WidgetLayout.LARGE || layout == WidgetLayout.TALL
    val phase = moonPhaseToday(snapshot, now)
    return WidgetFrame(
        layout = layout,
        backdrop = widgetBackdrop(state, now),
        place = snapshot.place.name,
        temp = deg(snapshot.current.temperatureC),
        skyIcon = weatherIcon(sky, snapshot.current.isDay),
        skyText = context.getString(skyLabel(sky)),
        skyShort = if (sky == Sky.PARTLY_CLOUDY) context.getString(R.string.sky_partly_cloudy_short) else "",
        max = maxMin?.let { degreesText(it.first) }.orEmpty(),
        min = maxMin?.let { degreesText(it.second) }.orEmpty(),
        range = maxMin?.let { context.getString(R.string.max_min, degreesText(it.first), degreesText(it.second)) }.orEmpty(),
        rain = rain,
        rainIcon = if (rain == null) 0 else weatherIcon(if (rain.snow) Sky.SNOW else Sky.RAIN, true),
        hours = hours,
        days = if (layout == WidgetLayout.TALL) widgetDays(state, now, context) else emptyList(),
        warning = widgetWarning(state, now)?.let { if (wide) withUntil(it, state, now, context) else it },
        age = widgetAge(state, now),
        moonPhase = phase.takeIf { showsMoon(layout, effectsNow(snapshot, now).moon, it) },
        south = isSouth(snapshot),
        phrase = phrase?.takeIf { wide && rain == null },
    )
}

/**
 * 025: los próximos días, desde mañana en la zona del dato, como la lista de 10 días de la app: «Mié», el icono de
 * [dayIconSky], máxima y mínima y la probabilidad de lluvia desde el 20 % ([showsRainProbability]). Un día que falta en
 * la previsión no se inventa: salen los que hay.
 */
fun widgetDays(state: StoredState, now: Long, context: Context): List<WidgetDay> {
    val snapshot = state.snapshot ?: return emptyList()
    val zone = ZoneId.of(snapshot.zoneId)
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate().toString()
    val short = context.resources.getStringArray(R.array.weekdays_short)
    val long = context.resources.getStringArray(R.array.weekdays_long)
    val skies = daySkies(snapshot.hourly, zone)
    return daysFrom(snapshot, now).filter { it.date > today }.take(MAX_DAYS).map { day ->
        val weekday = LocalDate.parse(day.date).dayOfWeek.value - 1
        WidgetDay(
            label = short[weekday],
            spoken = long[weekday],
            icon = weatherIcon(skies[day.date] ?: Sky.CLOUDY, true),
            max = deg(day.maxC),
            min = deg(day.minC),
            rain = if (day.showsRainProbability()) percentText(day.precipProbabilityMax!!) else null,
        )
    }
}

/** En el 4×2 y el de días, el aviso corto lleva su hora de fin si acaba hoy: «Tormentas · hasta las 21:00». */
private fun withUntil(warning: WidgetWarning, state: StoredState, now: Long, context: Context): WidgetWarning {
    val snapshot = state.snapshot ?: return warning
    val active = activeWarning(snapshot.warnings, now) ?: return warning
    val zone = ZoneId.of(snapshot.zoneId)
    val end = Instant.ofEpochSecond(active.expires).atZone(zone)
    val sameDay = end.toLocalDate() == Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    if (warning.text.length > SHORT_PHENOMENON || !sameDay) return warning
    val clock = clockAt(active.expires, zone)
    // Se ve «Tormentas · hasta las 21:00» y se lee «Tormentas hasta las 21:00» (TalkBack no lee bien el punto medio).
    return warning.copy(
        text = context.getString(R.string.widget_until, warning.text, clock),
        shorter = listOf(warning.text) + warning.shorter,
        spoken = context.getString(R.string.widget_until_spoken, warning.spoken, clock),
    )
}

private fun levelWord(context: Context, level: WarningLevel): String = context.getString(
    when (level) {
        WarningLevel.YELLOW -> R.string.widget_level_yellow
        WarningLevel.ORANGE -> R.string.widget_level_orange
        WarningLevel.RED -> R.string.widget_level_red
    },
)

/**
 * Lo que lee TalkBack del widget entero (025: todo lo que se ve, en el orden en que se mira): sitio, temperatura, cielo,
 * máxima y mínima; la lluvia que viene o la frase; las horas y los días que se ven ([hoursShown], [daysShown]); el aviso;
 * y la edad del dato: si es viejo siempre, aunque haya aviso; reciente, solo donde se ve la hora (4×2 y de días).
 */
fun widgetDescription(frame: WidgetFrame, context: Context, hoursShown: Int = frame.hours.size, daysShown: Int = frame.days.size): String {
    val place = frame.place ?: return context.getString(R.string.widget_open_app)
    return buildString {
        append("$place, ${frame.temp}, ${frame.skyText}")
        if (frame.max.isNotEmpty() && frame.min.isNotEmpty()) append(context.getString(R.string.widget_desc_range, frame.max, frame.min))
        frame.rain?.let { append(". ").append(it.text) }
        frame.phrase?.let { append(". ").append(it) } // la frase ya viene escrita por el parte: solo el punto que la separa
        val hours = frame.hours.take(hoursShown)
        if (hours.isNotEmpty()) {
            append(context.getString(R.string.widget_desc_hours))
            append(hours.joinToString("; ") { h -> "${h.label}, ${h.temp}" + (h.rain?.let { context.getString(R.string.widget_desc_rain, it) } ?: "") })
        }
        val days = frame.days.take(daysShown)
        if (days.isNotEmpty()) {
            append(context.getString(R.string.widget_desc_days))
            append(days.joinToString("; ") { d ->
                context.getString(R.string.widget_desc_day, d.spoken, d.max, d.min) + (d.rain?.let { context.getString(R.string.widget_desc_day_rain, it) } ?: "")
            })
        }
        frame.warning?.let { append(context.getString(R.string.widget_desc_warning, levelWord(context, it.level), it.spoken)) }
        val age = frame.age
        when {
            age == null -> Unit
            age.stale -> append(context.getString(R.string.widget_desc_offline, age.time.spoken))
            frame.layout == WidgetLayout.LARGE || frame.layout == WidgetLayout.TALL ->
                append(context.getString(R.string.widget_desc_updated, age.time.spoken))
        }
    }
}

/**
 * 025 (hallazgo 3): tocar el widget abre la app en «donde estoy», que es lo que enseña el widget, aunque la app estuviera
 * abierta en un sitio guardado (`MainActivity.onNewIntent` lee [MainActivity.EXTRA_OPEN_HERE]).
 */
fun widgetOpenIntent(context: Context): Intent =
    Intent().setComponent(ComponentName(context, MainActivity::class.java))
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .putExtra(MainActivity.EXTRA_OPEN_HERE, true)
