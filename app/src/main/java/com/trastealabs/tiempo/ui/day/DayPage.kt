package com.trastealabs.tiempo.ui.day

import com.trastealabs.tiempo.ui.stacksColumns
import com.trastealabs.tiempo.domain.keepUnitsTogether
import com.trastealabs.tiempo.domain.openingColumn
import com.trastealabs.tiempo.domain.degreesText
import com.trastealabs.tiempo.domain.dayPhrase
import com.trastealabs.tiempo.domain.DayPhrase
import androidx.compose.foundation.layout.heightIn
import com.trastealabs.tiempo.ui.theme.OnSky
import com.trastealabs.tiempo.ui.theme.OnSheet
import com.trastealabs.tiempo.ui.theme.CristalType
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.domain.DayHumidity
import com.trastealabs.tiempo.domain.DayPoint
import com.trastealabs.tiempo.domain.DayReliability
import com.trastealabs.tiempo.domain.DayWind
import com.trastealabs.tiempo.domain.ReliabilityLevel
import com.trastealabs.tiempo.domain.SkyPhoto
import com.trastealabs.tiempo.domain.WeatherSnapshot
import com.trastealabs.tiempo.domain.clockFraction
import com.trastealabs.tiempo.domain.dayHumidity
import com.trastealabs.tiempo.domain.dayIconSky
import com.trastealabs.tiempo.domain.dayMoon
import com.trastealabs.tiempo.domain.daySun
import com.trastealabs.tiempo.domain.dayWind
import com.trastealabs.tiempo.domain.dstShift
import com.trastealabs.tiempo.domain.hoursOfDay
import com.trastealabs.tiempo.domain.level
import com.trastealabs.tiempo.domain.longDayLabel
import com.trastealabs.tiempo.domain.nowIndex
import com.trastealabs.tiempo.domain.relativeDayLabel
import com.trastealabs.tiempo.domain.shownDegrees
import com.trastealabs.tiempo.domain.shownMaxMin
import com.trastealabs.tiempo.domain.withCurrentAt
import com.trastealabs.tiempo.ui.HourlyChart
import com.trastealabs.tiempo.ui.HourlySheetKind
import com.trastealabs.tiempo.ui.TapHint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import com.trastealabs.tiempo.ui.ReliabilityIcon
import com.trastealabs.tiempo.ui.RainNote
import com.trastealabs.tiempo.ui.SectionTitle
import com.trastealabs.tiempo.ui.WindArrow
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.reliabilityLabel
import com.trastealabs.tiempo.ui.scene.PhotoCache
import com.trastealabs.tiempo.ui.theme.Tabular
import com.trastealabs.tiempo.ui.theme.WeatherIcon
import com.trastealabs.tiempo.ui.theme.skyLabel
import com.trastealabs.tiempo.ui.scene.DAY_BAND_SHADE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId
import kotlin.math.roundToInt

/** Lo que mide como poco la franja de la foto del día; crece con su texto (030). */
private val BandMinHeight = 196.dp

/** La foto de la franja: un 118 % de su ancho, centrada y subida un 8 % del alto de la franja (maqueta). */
private const val BAND_PHOTO_WIDTH = 1.18f
private const val BAND_PHOTO_LIFT = 0.08f

/** El oscurecido de la franja, para leer la fecha, las cifras y la frase encima. */
private val BandShade = Color(10, 16, 40)

/**
 * Alfa del oscurecido a la fracción [t] del alto de la franja (019): el de siempre (0 en el 30 %, 0,55 abajo) o, si la
 * foto lo pide, [k] (`DAY_BAND_SHADE`, medido por `tools/medir_niveles.py`), lo que sea más. Desde el 030 la fecha va arriba
 * del todo, así que [k] vale desde el borde. El texto blanco llega a 4,5:1 sobre el punto más claro de las 14 fotos.
 */
internal fun bandShadeAt(t: Float, k: Float): Float = maxOf(((t - 0.3f) / 0.7f).coerceIn(0f, 1f) * 0.55f, k)

/** El oscurecido de la franja de [photo], con una parada cada 5 % (sin escalones a la vista). Uno por foto, hecho una vez. */
private val bandBrushes: Map<SkyPhoto, Brush> by lazy {
    SkyPhoto.entries.associateWith { photo ->
        val k = DAY_BAND_SHADE.getValue(photo)
        Brush.verticalGradient(*Array(21) { i -> (i / 20f).let { t -> t to BandShade.copy(alpha = bandShadeAt(t, k)) } })
    }
}

private fun bandShadeBrush(photo: SkyPhoto): Brush = bandBrushes.getValue(photo)

/** Las tarjetas de la ventana oscura (`.dsheet.dark .dcard`): blanco al 7 % con un borde al 8 %. */
private val CardFill = Color.White.copy(alpha = 0.07f)
private val CardBorder = Color.White.copy(alpha = 0.08f)

/** Los tramos de una página que se prepara por adelantado (P5, H9): nada, la franja, la gráfica, el resto. */
private const val STAGES = 3

private val HumidityLow = Color(0xFFB5DBFF)
private val HumidityHigh = Color(0xFF6FAEF0)

/**
 * Una página de la ventana del día (009, H8 y H13; antes, la página del día de la 004), de arriba abajo: la franja con
 * la foto del día ([photo], quieta, de [photos]) y encima la fecha, la máxima, la mínima y la frase del día; luego
 * «Hora a hora», «Viento y humedad», «Sol y luna» y «Modelos», en tarjetas oscuras.
 * [today] es la fecha de hoy en la zona de la previsión; [reliability], la fiabilidad válida de ese día (con nivel)
 * o null. [bottomInset], lo que tapa abajo la barra de navegación.
 *
 * [ahead] (P5, H9): la página está compuesta por adelantado, sin verse. Con [ahead] la página empieza vacía y compone
 * su contenido en tramos, un fotograma cada uno, mientras [prepare]; sin [prepare] se queda vacía. Así, al empezar a
 * deslizar, la página de al lado ya está hecha y la siguiente no compone nada en ese fotograma.
 */
@Composable
fun DayPage(
    snapshot: WeatherSnapshot,
    day: DayPoint,
    today: String,
    now: Long,
    reliability: DayReliability?,
    scroll: ScrollState,
    photo: SkyPhoto,
    photos: PhotoCache,
    bottomInset: Dp = 0.dp,
    ahead: Boolean = false,
    prepare: Boolean = true,
    aiText: String? = null,
    /** 024: viento y humedad abren su hoja hora a hora con las horas de este día (null: no se tocan). */
    onHourlySheet: ((HourlySheetKind) -> Unit)? = null,
    /** 024: el nombre del sitio, el mismo que en la principal (el guardado); sin él, el de la previsión. */
    placeName: String = snapshot.place.name,
) {
    var stage by remember { mutableIntStateOf(if (ahead) 0 else STAGES) }
    LaunchedEffect(prepare) {
        while (prepare && stage < STAGES) {
            withFrameNanos { }
            stage++
        }
    }
    val zone = ZoneId.of(snapshot.zoneId)
    val hours = hoursOfDay(snapshot.hourly, day.date, zone)
    val isToday = day.date == today
    val level = reliability?.level()
    Column(
        Modifier
            .testTag("day_page_${day.date}")
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(start = 12.dp, end = 12.dp, bottom = 18.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (stage < 1) return@Column
        val sky = remember(snapshot, day.date) { dayIconSky(day.date, snapshot.hourly, zone) }
        val skyName = stringResource(skyLabel(sky))
        // 016 (H2): la frase de la IA de ese día; sin ella, la de reglas.
        val phrase = remember(snapshot, day, aiText, now, skyName) { dayPhrase(snapshot, day, sky, skyName, aiText, now, zone) }
        DayBand(photo, photos) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.testTag("day_date").weight(1f)) {
                    Text(longDayLabel(day.date), color = Color.White, style = sceneText(CristalType.titleMedium))
                    Text(
                        stringResource(R.string.day_place, relativeDayLabel(day.date, today), placeName),
                        color = OnSky.Secondary,  // va sobre la franja de la foto, no sobre la hoja
                        style = sceneText(CristalType.bodySmall),
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
                // El cielo lo dice la frase: el icono no se lee otra vez.
                WeatherIcon(sky, isDay = true, size = 36.dp, modifier = Modifier.testTag("day_sky").clearAndSetSemantics { })
            }
            DayPanel(day, phrase, nowC = if (isToday) snapshot.current.temperatureC else null)
        }
        if (stage < 2) return@Column
        DayCard(
            stringResource(R.string.hour_by_hour),
            Modifier.testTag("day_hours"),
            trailing = { RainNote(hours, stringResource(R.string.hours_dry_day)) },
        ) {
            // «Ahora» y las horas pasadas solo en hoy, y siguen a `now` (también pasada la medianoche).
            val nowColumn = if (isToday) nowIndex(hours, now) else null
            val dst = dstShift(hours, zone)
            // La gráfica en su propia capa: deslizar entre días no la vuelve a grabar (plan, Z1-01).
            Box(Modifier.graphicsLayer()) {
                HourlyChart(
                    withCurrentAt(hours, nowColumn, snapshot), zone, nowIndex = nowColumn, dst = dst,
                    openAt = if (isToday) 0 else openingColumn(hours, zone),
                )
            }
            if (dst != null) {
                // 024: según el día: otro día «de madrugada»; hoy, «esta madrugada» antes del cambio y en pasado después.
                val changeAt = hours[dst.index].time
                val text = when {
                    !isToday -> if (dst.backward) R.string.dst_backward else R.string.dst_forward
                    now < changeAt -> if (dst.backward) R.string.dst_backward_tonight else R.string.dst_forward_tonight
                    else -> if (dst.backward) R.string.dst_backward_past else R.string.dst_forward_past
                }
                Text(
                    text = if (dst.backward) stringResource(text, dst.before) else stringResource(text, dst.before, dst.after),
                    color = OnSheet.Secondary,
                    style = sceneText(CristalType.bodySmall),
                    modifier = Modifier.testTag("day_dst_note").padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                )
            }
        }
        if (stage < 3) return@Column
        val wind = dayWind(hours, zone)
        val humidity = dayHumidity(hours)
        if (wind != null || humidity != null) {
            WindHumidityCard(
                wind, humidity,
                onWind = onHourlySheet?.let { open -> { open(HourlySheetKind.WIND) } },
                onHumidity = onHourlySheet?.let { open -> { open(HourlySheetKind.HUMIDITY) } },
            )
        }
        val sun = daySun(day, zone)
        val moon = dayMoon(day, zone)
        if (sun != null || moon != null) {
            DayCard(stringResource(R.string.sun_and_moon), Modifier.testTag("day_sun_moon")) {
                // La raya de «ahora», solo hoy y siguiendo a `now`.
                DayLine(sun, moon, nowFraction = if (isToday) clockFraction(now, zone) else null)
            }
        }
        if (reliability != null && level != null) {
            DayCard(stringResource(R.string.models), Modifier.testTag("day_models"), trailing = { LevelPill(level) }) {
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 6.dp)) {
                    ModelsSection(reliability, day, snapshot.current.temperatureC.takeIf { isToday })
                }
            }
        }
    }
}

/**
 * La franja de arriba (H8): la foto del día, quieta y sin capa de luz, con su oscurecido y [content] encima, lo primero
 * arriba y lo último abajo. Crece con el texto (030: la letra grande o una frase larga). La foto se lee fuera del hilo
 * principal (a un cuarto de sus píxeles); hasta que llega, se ve el cristal oscuro.
 */
@Composable
private fun DayBand(photo: SkyPhoto, photos: PhotoCache, content: @Composable ColumnScope.() -> Unit) {
    val image by produceState<ImageBitmap?>(null, photo, photos) {
        value = withContext(Dispatchers.IO) { photos.get(photo, PhotoCache.PHOTO_WIDTH / 2, PhotoCache.PHOTO_HEIGHT / 2) }
    }
    Box(
        Modifier
            .testTag("day_band")
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp)),
    ) {
        Box(
            Modifier
                .testTag("day_band_photo_${photo.file}")
                .matchParentSize()
                .drawBehind {
                    // 024: mientras la foto se lee (hasta 1,5 s al cambiar de día), un cielo liso en vez de la tarjeta vacía.
                    if (image == null) drawRect(BandWaiting)
                    image?.let { img ->
                        val w = size.width * BAND_PHOTO_WIDTH
                        val h = w * img.height / img.width
                        drawImage(
                            img,
                            dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), (-size.height * BAND_PHOTO_LIFT).roundToInt()),
                            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                        )
                    }
                    drawRect(bandShadeBrush(photo))
                },
        )
        Column(
            Modifier.fillMaxWidth().heightIn(min = BandMinHeight).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            content = content,
        )
    }
}

/** El fondo de la franja mientras llega su foto: un azul de cielo apagado que baja a la superficie de la hoja. */
private val BandWaiting = androidx.compose.ui.graphics.Brush.verticalGradient(
    listOf(Color(0xFF3B4C70), com.trastealabs.tiempo.ui.theme.CristalColors.SheetSurface),
)

/** La máxima y la mínima, apoyadas en la misma línea, y debajo la frase del día a todo el ancho (030). */
@Composable
private fun DayPanel(day: DayPoint, phrase: DayPhrase, nowC: Double?) {
    // Hoy, la misma máxima y mínima que la cabecera y la lista: nunca por debajo (o encima) de la cifra de ahora.
    val (max, min) = if (nowC != null) shownMaxMin(day, nowC) else shownDegrees(day.maxC) to shownDegrees(day.minC)
    val minLabel = stringResource(R.string.day_min, degreesText(min))
    val maxLabel = stringResource(R.string.day_max, degreesText(max))
    Column(Modifier.testTag("day_panel").fillMaxWidth().padding(top = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = degreesText(max),
                color = Color.White,
                style = sceneText(CristalType.displayLarge),
                modifier = Modifier.alignByBaseline().semantics { contentDescription = maxLabel },
            )
            Text(
                text = degreesText(min),
                color = OnSky.Secondary,
                style = sceneText(CristalType.headlineSmall),
                modifier = Modifier.alignByBaseline().semantics { contentDescription = minLabel },
            )
        }
        Text(keepUnitsTogether(phrase.text), Modifier.testTag("day_phrase"), color = OnSky.Text, style = sceneText(CristalType.bodyLarge))
        // Con la frase de la IA, la lluvia que ella no cuenta.
        phrase.rain?.let {
            Text(it, Modifier.testTag("day_rain").padding(top = 2.dp), color = OnSky.Text, style = sceneText(CristalType.bodySmall).merge(Tabular))
        }
    }
}

/** El anillo y «Fiabilidad media», junto al título. 024: sin fondo de píldora: no se toca y no debe parecer un botón. */
@Composable
private fun LevelPill(level: ReliabilityLevel) {
    Row(
        Modifier
            .testTag("day_level")
            .padding(start = 9.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ReliabilityIcon(level, size = 16.dp, contentDescription = null)
        Text(text = reliabilityLabel(level), color = Color.White, style = sceneText(CristalType.bodySmall))
    }
}

/** Tarjeta oscura de la ventana, con su título tal cual (009, H11) y, a la derecha, [trailing]. */
@Composable
private fun DayCard(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, CardBorder, shape)
            .padding(top = 12.dp, bottom = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = title, color = Color.White, style = sceneText(SectionTitle), modifier = Modifier.semantics { heading() })
            trailing?.invoke()
        }
        content()
    }
}

/**
 * 024: una columna de «Viento y humedad» que se toca y abre su hoja: toda la columna es el botón, con la › junto a su
 * etiqueta. Sin [onClick], no se toca ni lleva la ›.
 */
@Composable
private fun columnClick(onClick: (() -> Unit)?, label: String): Modifier {
    if (onClick == null) return Modifier
    return Modifier
        .clip(RoundedCornerShape(14.dp))
        .clickable(interactionSource = remember { MutableInteractionSource() }, role = Role.Button, onClickLabel = label, onClick = onClick)
}

/** «Viento y humedad»: dos columnas con una raya fina entre ellas (solo la que tenga datos); con letra muy grande, una encima de otra. */
@Composable
private fun WindHumidityCard(wind: DayWind?, humidity: DayHumidity?, onWind: (() -> Unit)?, onHumidity: (() -> Unit)?) {
    // 024: cada columna se lee como una frase («Viento: 22 km/h. Del suroeste…»), sin cifras sueltas; el clic se queda.
    val windSpoken = if (wind == null) "" else stringResource(
        R.string.day_column_description, stringResource(R.string.card_wind), listOfNotNull(wind.speed, wind.detail, wind.peak).joinToString(". "),
    )
    val humiditySpoken = if (humidity == null) "" else stringResource(
        R.string.day_column_description, stringResource(R.string.card_humidity), humidity.label,
    )
    DayCard(stringResource(R.string.wind_and_humidity), Modifier.testTag("day_wind_humidity")) {
        val windColumn = @Composable { modifier: Modifier ->
            if (wind != null) {
                Column(
                    modifier.testTag("day_wind")
                        .then(columnClick(onWind, stringResource(R.string.open_wind_day)))
                        .clearAndSetSemantics { contentDescription = windSpoken }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Label(R.drawable.ic_wx_wind, stringResource(R.string.card_wind), tappable = onWind != null)
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (wind.towardsDeg != null) WindArrow(wind.towardsDeg, 20.dp, Modifier.testTag("wind_arrow"))
                        Text(wind.speed, color = Color.White, style = sceneText(BigValue))
                    }
                    wind.detail?.let { Small(it) }
                    wind.peak?.let { Small(it) }
                }
            }
        }
        val humidityColumn = @Composable { modifier: Modifier ->
            if (humidity != null) {
                Column(
                    modifier.testTag("day_humidity")
                        .then(columnClick(onHumidity, stringResource(R.string.open_humidity_day)))
                        .clearAndSetSemantics { contentDescription = humiditySpoken }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Label(R.drawable.ic_wx_humidity, stringResource(R.string.card_humidity), tappable = onHumidity != null)
                    Text(humidity.label, color = Color.White, style = sceneText(BigValue), modifier = Modifier.padding(top = 6.dp))
                    HumidityBar(humidity, Modifier.padding(top = 11.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.humidity_axis_min), color = OnSheet.Tertiary, style = sceneText(CristalType.labelSmall))
                        Text(stringResource(R.string.humidity_axis_max), color = OnSheet.Tertiary, style = sceneText(CristalType.labelSmall))
                    }
                }
            }
        }
        val both = wind != null && humidity != null
        val line = Modifier.background(Color.White.copy(alpha = 0.18f))
        val inset = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 4.dp)
        if (stacksColumns()) {
            Column(inset, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                windColumn(Modifier.fillMaxWidth())
                if (both) Box(line.fillMaxWidth().height(1.dp))
                humidityColumn(Modifier.fillMaxWidth())
            }
        } else {
            Row(inset.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (wind != null) windColumn(Modifier.weight(1f).fillMaxHeight())
                if (both) Box(Modifier.padding(vertical = 4.dp).then(line).width(1.dp).fillMaxHeight())
                if (humidity != null) humidityColumn(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

private val BigValue = CristalType.headlineSmall.merge(Tabular)

@Composable
private fun Label(icon: Int, text: String, tappable: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Image(painterResource(icon), contentDescription = null, Modifier.size(15.dp))
        Text(text, color = OnSheet.Secondary, style = sceneText(CristalType.bodySmall), modifier = Modifier.weight(1f))
        if (tappable) TapHint(tint = OnSheet.Secondary)
    }
}

@Composable
private fun Small(text: String) {
    Text(text, color = OnSheet.Secondary, style = sceneText(CristalType.bodySmall.merge(Tabular)), modifier = Modifier.padding(top = 3.dp))
}

/** Barra de 0 a 100 % con el tramo de la mínima a la máxima. */
@Composable
private fun HumidityBar(humidity: DayHumidity, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(Color.White.copy(alpha = 0.18f), size = size, cornerRadius = radius)
        val start = size.width * humidity.minPct.coerceIn(0, 100) / 100f
        val end = maxOf(size.width * humidity.maxPct.coerceIn(0, 100) / 100f, start + size.height)
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(HumidityLow, HumidityHigh), startX = start, endX = end),
            topLeft = Offset(start, 0f),
            size = Size(end - start, size.height),
            cornerRadius = radius,
        )
    }
}

