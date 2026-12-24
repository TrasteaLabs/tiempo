package com.trastealabs.tiempo.ui

import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.BoxWithConstraints
import com.trastealabs.tiempo.domain.showsRainMm
import com.trastealabs.tiempo.domain.showsRainProbability
import androidx.compose.runtime.remember
import com.trastealabs.tiempo.ui.theme.CristalType
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.domain.DayPoint
import com.trastealabs.tiempo.domain.Reliability
import com.trastealabs.tiempo.domain.ReliabilityLevel
import com.trastealabs.tiempo.domain.HourPoint
import com.trastealabs.tiempo.domain.Sky
import com.trastealabs.tiempo.domain.daySkies
import com.trastealabs.tiempo.domain.level
import com.trastealabs.tiempo.domain.longDayLabel
import com.trastealabs.tiempo.domain.shownDegrees
import com.trastealabs.tiempo.domain.shownMaxMin
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.theme.Tabular
import com.trastealabs.tiempo.ui.theme.WeatherIcon
import com.trastealabs.tiempo.ui.theme.millimetres
import com.trastealabs.tiempo.ui.theme.percent
import com.trastealabs.tiempo.ui.theme.tempColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.trastealabs.tiempo.domain.degreesText
import com.trastealabs.tiempo.domain.lessSureFrom
import com.trastealabs.tiempo.domain.mmFigure
import com.trastealabs.tiempo.domain.sinceDayText
import com.trastealabs.tiempo.ui.theme.OnCard
import com.trastealabs.tiempo.ui.theme.skyLabel
import java.time.LocalDate
import java.time.ZoneId

/** Temperatura actual que marca el punto de la barra de «Hoy» (H6 del 002): así los tests la ven sin pintar. */
val NowTemperatureKey = SemanticsPropertyKey<Double>("NowTemperature")
private var SemanticsPropertyReceiver.nowTemperature by NowTemperatureKey

/**
 * Próximos días (H4; 030): día con su número, icono (06:00–18:00), lluvia, mínima, barra de rango y máxima, en filas de 48 dp
 * sin rayas. Las barras comparten la escala de todos los días, así se ve qué día es más frío o más cálido; cada una va del
 * color de su mínima al de su máxima y, en «Hoy», un punto marca [nowC] (H6 del 002).
 *
 * Con [reliability] válida (003), una sola marca donde la previsión deja de ser segura («Desde el lunes, menos seguro»,
 * [lessSureFrom]) en vez de un anillo por fila; el nivel de cada día lo sigue leyendo TalkBack, y está en «Modelos».
 * Tocar cualquier fila llama a [onDayClick] con su fecha (004, H4: abre la página de ese día).
 */
@Composable
fun DailyList(
    days: List<DayPoint>,
    hourly: List<HourPoint>,
    zone: ZoneId,
    today: String,
    modifier: Modifier = Modifier,
    nowC: Double? = null,
    reliability: Reliability? = null,
    onDayClick: (date: String) -> Unit = {},
) {
    if (days.isEmpty()) return
    val levels = remember(reliability) { reliability?.days?.associate { it.date to it.level() }.orEmpty() }
    val lessSure = remember(days, levels) { lessSureFrom(days.map { it.date }, levels) }
    val skies = remember(hourly, zone) { daySkies(hourly, zone) }
    val low = minOf(days.minOf { it.minC }, nowC ?: Double.MAX_VALUE)
    val high = maxOf(days.maxOf { it.maxC }, nowC ?: -Double.MAX_VALUE, low + 1.0)
    // Las columnas de texto crecen lo que crece de verdad la letra de 14 (al 200 %, menos del doble).
    val k = with(LocalDensity.current) { (CristalType.bodyMedium.fontSize.toDp() / 14.dp).coerceIn(1f, 2f) }
    // «100 % · 12,5» no cabe en el ancho de siempre: la columna crece con el texto más largo de la lista, igual en todas las filas.
    val rains = days.map { rainText(it) }
    val rainStyle = sceneText(RainText)
    val measurer = rememberTextMeasurer()
    val widest = with(LocalDensity.current) { rains.maxOf { measurer.measure(it, rainStyle, softWrap = false).size.width }.toDp() }
    val rainWidth = maxOf(RainColumn * k, widest + 1.dp)
    BoxWithConstraints(modifier) {
        val rainBelow = rainGoesBelow(maxWidth, k, rainWidth)
        Column {
            days.forEach { day ->
                if (day.date == lessSure) LessSureMark(sinceDayText(day.date, today))
                DayRow(day, day.date == today, skies[day.date] ?: Sky.CLOUDY, low, high, nowC.takeIf { day.date == today }, levels[day.date], k, rainWidth.takeUnless { rainBelow }, onDayClick)
            }
        }
    }
}

/** «Desde el lunes, menos seguro» y una raya fina hasta el borde, entre dos filas. */
@Composable
private fun LessSureMark(since: String) {
    Row(
        Modifier.testTag("less_sure").fillMaxWidth().padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.less_sure, since), color = OnCard.Secondary, style = sceneText(CristalType.labelMedium))
        Box(Modifier.weight(1f).height(1.dp).background(Color.White.copy(alpha = 0.2f)))
    }
}

/** Menos que esto y la barra de temperaturas no se lee como barra. */
private val MinBar = 44.dp

/**
 * Si la lluvia baja a una segunda línea (PLAT-01): cuando, en una lista de [width] y con la letra a [k], la barra se
 * quedaría en menos de [MinBar]. Pasa al 130 % en un móvil de 360 dp y al 200 % en casi todos. [rain] es lo que ocupa la lluvia.
 */
internal fun rainGoesBelow(width: Dp, k: Float, rain: Dp = RainColumn * k): Boolean =
    width - 32.dp - 24.dp - 40.dp - rain - (DayColumn + TempColumn * 2) * k < MinBar

/** «85 % · 9,6», solo si merece la pena mirarla (20 % o más, 0,05 mm). La unidad la dice el título (030). */
private fun rainText(day: DayPoint): String = listOfNotNull(
    percent(day.precipProbabilityMax).takeIf { day.showsRainProbability() },
    mmFigure(day.precipSumMm).takeIf { day.showsRainMm() },
).joinToString(" · ")

@Composable
private fun DayRow(
    day: DayPoint,
    isToday: Boolean,
    sky: Sky,
    low: Double,
    high: Double,
    nowC: Double?,
    level: ReliabilityLevel?,
    k: Float,
    /** El ancho de la columna de la lluvia; null, va en una segunda línea. */
    rainWidth: Dp?,
    onDayClick: (date: String) -> Unit,
) {
    // Hoy, la misma máxima y mínima que la cabecera: nunca por debajo (o encima) de la cifra de ahora.
    val (max, min) = if (nowC != null) shownMaxMin(day, nowC) else shownDegrees(day.maxC) to shownDegrees(day.minC)
    val date = remember(day.date) { LocalDate.parse(day.date) }
    val weekday = stringArrayResource(R.array.weekdays_short)[date.dayOfWeek.value - 1]
    val today = stringResource(R.string.today)
    val name = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(if (isToday) today else weekday) }
        if (!isToday) append(" ${date.dayOfMonth}")
    }
    val rain = rainText(day)
    // TalkBack (PLAT-05): la fila entera como una frase, con la lluvia y la fiabilidad, que a la vista van aparte.
    val spoken = listOfNotNull(
        stringResource(R.string.day_row_spoken, if (isToday) today else longDayLabel(day.date), stringResource(skyLabel(sky)).lowercase(), max, min),
        stringResource(R.string.hour_spoken_rain, day.precipProbabilityMax ?: 0).takeIf { day.showsRainProbability() },
        millimetres(day.precipSumMm).takeIf { day.showsRainMm() },
        level?.let { reliabilityLabel(it).lowercase() },
    ).joinToString(", ")
    Column(
        Modifier
            .fillMaxWidth()
            .testTag("day")
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.open_day)) { onDayClick(day.date) }
            .clearAndSetSemantics {
                contentDescription = spoken
                if (nowC != null) nowTemperature = nowC
            }
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, Modifier.width(DayColumn * k), color = OnCard.Text, style = sceneText(CristalType.bodyMedium.merge(Tabular)), maxLines = 1, softWrap = false)
            WeatherIcon(sky, isDay = true, size = 24.dp)
            if (rainWidth != null) {
                Text(rain, Modifier.testTag("day_rain_column").width(rainWidth), color = OnCard.Secondary, style = sceneText(RainText), maxLines = 1, softWrap = false)
            }
            Text(
                degreesText(min),
                Modifier.width(TempColumn * k),
                color = OnCard.Secondary,
                textAlign = TextAlign.End,
                style = sceneText(CristalType.bodyMedium.merge(Tabular)),
                maxLines = 1,
                softWrap = false,
            )
            RangeBar(day.minC, day.maxC, low, high, nowC, Modifier.weight(1f))
            Text(
                degreesText(max),
                Modifier.width(TempColumn * k),
                color = OnCard.Text,
                textAlign = TextAlign.End,
                style = sceneText(CristalType.titleSmall.merge(Tabular)),
                maxLines = 1,
                softWrap = false,
            )
        }
        if (rainWidth == null && rain.isNotEmpty()) {
            Text(rain, Modifier.padding(start = DayColumn * k + 8.dp), color = OnCard.Secondary, style = sceneText(RainText), maxLines = 1)
        }
    }
}

/** «Dom 27». */
private val DayColumn = 54.dp
/** «85 % · 9,6»; lo más largo («100 % · 12,5») la ensancha. */
private val RainColumn = 66.dp
/** «−12°». */
private val TempColumn = 32.dp
private val RainText = CristalType.labelMedium.merge(Tabular)

/** Mínima→máxima del día sobre la escala [low]–[high], del color de cada temperatura, y el punto de [nowC]. */
@Composable
private fun RangeBar(min: Double, max: Double, low: Double, high: Double, nowC: Double?, modifier: Modifier = Modifier) {
    Canvas(modifier.height(10.dp)) {
        val bar = 6.dp.toPx()
        val top = (size.height - bar) / 2
        val radius = CornerRadius(bar / 2)
        fun x(t: Double) = ((t - low) / (high - low)).toFloat() * size.width
        drawRoundRect(Color.White.copy(alpha = 0.18f), topLeft = Offset(0f, top), size = Size(size.width, bar), cornerRadius = radius)
        val start = x(min)
        val end = x(max)
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(tempColor(min)), Color(tempColor(max))), startX = start, endX = end),
            topLeft = Offset(start, top),
            size = Size(maxOf(end - start, bar), bar),
            cornerRadius = radius,
        )
        if (nowC != null) {
            val center = Offset(x(nowC), size.height / 2)
            drawCircle(Color.Black.copy(alpha = 0.15f), radius = 7.dp.toPx(), center = center)
            drawCircle(Color.White, radius = 5.dp.toPx(), center = center)
        }
    }
}
