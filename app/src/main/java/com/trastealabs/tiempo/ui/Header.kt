package com.trastealabs.tiempo.ui

import androidx.compose.ui.text.style.LineBreak
import com.trastealabs.tiempo.ui.scene.moonSpot
import com.trastealabs.tiempo.ui.scene.MOON_X
import com.trastealabs.tiempo.domain.degreesText
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import kotlin.math.abs
import kotlin.math.max
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.height
import com.trastealabs.tiempo.ui.theme.AppFigures
import com.trastealabs.tiempo.ui.theme.CristalType
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.domain.ReliabilityLevel
import com.trastealabs.tiempo.domain.WeatherSnapshot
import com.trastealabs.tiempo.domain.dateTimeLabel
import com.trastealabs.tiempo.domain.otherOffset
import com.trastealabs.tiempo.domain.skyOf
import com.trastealabs.tiempo.domain.today
import com.trastealabs.tiempo.domain.yesterdayPhrase
import com.trastealabs.tiempo.domain.shownMaxMin
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.theme.OnSky
import com.trastealabs.tiempo.ui.theme.skyLabel
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Cabecera sin tarjeta de la pantalla D (009, H11), centrada sobre el cielo: «Donde estoy» o «Sitio guardado» con el
 * nombre, que se toca para ir a Sitios ([onPlaceClick]); debajo, la fecha y hora del dato (o, en su lugar, [status]: la
 * píldora de sin conexión o «Actualizando…»; si el sitio tiene otro desfase que el móvil, acaba en «, hora de allí»).
 * Luego la temperatura grande y tres renglones sin píldoras (030): el cielo, «Máx · Mín» (con la sensación solo si se
 * aparta 2° o más de la cifra) y la referencia de ayer, donde sale la fiabilidad de hoy ([todayLevel]) solo si es media o
 * baja. Desde la temperatura hasta abajo es un solo botón que abre la página de hoy ([onPanelClick]).
 * [lastSeenTemp] y [travel] (la entrada en marcha) hacen que la temperatura cuente desde la última vista al abrir en frío.
 * El astro va en el cielo (`SceneBackdrop`) y el velo de lectura detrás, en [HeaderVeil]; con [moonBeside], la fecha y la
 * píldora no pasan del hueco que deja la luna. [onFigureBottom] dice dónde acaba la cifra, en píxeles desde arriba de la
 * cabecera: al pasar de ahí entra la barra plegada.
 */
@Composable
fun Header(
    snapshot: WeatherSnapshot,
    now: Long,
    modifier: Modifier = Modifier,
    status: String? = null,
    offline: Boolean = false,
    todayLevel: ReliabilityLevel? = null,
    onPanelClick: () -> Unit = {},
    placeName: String = snapshot.place.name,
    saved: Boolean = false,
    onPlaceClick: () -> Unit = {},
    phoneZone: ZoneId = ZoneId.systemDefault(),
    lastSeenTemp: Int? = null,
    travel: IntroState? = null,
    moonBeside: Boolean = false,
    onFigureBottom: (Int) -> Unit = {},
) {
    val zone = ZoneId.of(snapshot.zoneId)
    // Sin estado: solo pasa las coordenadas del padre, colocado antes, al hijo.
    val here = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val beside = if (moonBeside) Modifier.widthIn(max = besideMoon(LocalConfiguration.current.screenWidthDp.dp)) else Modifier
    Column(
        modifier.fillMaxWidth().onPlaced { here[0] = it }.padding(top = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HeaderPlace(placeName, saved, onPlaceClick)
        if (status != null) {
            StatusBanner(status, Modifier.padding(top = 4.dp).then(beside), icon = if (offline) R.drawable.ic_wx_cloud_off else null)
        } else {
            val date = dateTimeLabel(snapshot.fetchedAt, zone)
            Text(
                text = if (otherOffset(now, zone, phoneZone)) stringResource(R.string.local_time_suffix, date) else date,
                color = OnSky.Secondary,
                // Repartida, para que «hora de allí» no deje una palabra suelta abajo.
                style = sceneText(CristalType.bodySmall.copy(textAlign = TextAlign.Center, lineBreak = LineBreak.Heading)),
                modifier = beside,
            )
        }
        MainPanel(snapshot, now, todayLevel, onPanelClick, lastSeenTemp, travel) { figure ->
            here[0]?.takeIf { it.isAttached }?.let { onFigureBottom(it.localPositionOf(figure, Offset(0f, figure.size.height.toFloat())).y.roundToInt()) }
        }
    }
}

/** El nombre que se toca, centrado (`.place` de la maqueta D): la línea de encima sin versalitas y el nombre a 28 sp, entero. */
@Composable
private fun HeaderPlace(name: String, saved: Boolean, onClick: () -> Unit) {
    val said = stringResource(if (saved) R.string.place_button_saved else R.string.place_button_here, name)
    val press = remember { MutableInteractionSource() }
    Column(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = press, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = said }
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Image(
                painterResource(if (saved) R.drawable.ic_wx_bookmark else R.drawable.ic_wx_location),
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                colorFilter = ColorFilter.tint(Color.White),
            )
            Text(
                text = stringResource(if (saved) R.string.place_saved else R.string.place_here),
                color = OnSky.Text,
                style = sceneText(CristalType.labelMedium),
            )
        }
        // La flecha va pegada a la última palabra, también si el nombre ocupa dos líneas («Sanlúcar de Barrameda»).
        Text(
            text = buildAnnotatedString {
                append(name)
                append(" ")
                appendInlineContent(CHEVRON, "⌄")
            },
            color = Color.White,
            style = sceneText(CristalType.headlineMedium.copy(textAlign = TextAlign.Center)),
            // Para TalkBack y los tests, solo el nombre (la flecha es adorno).
            modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(name) },
            inlineContent = mapOf(
                CHEVRON to InlineTextContent(Placeholder(22.sp, 22.sp, PlaceholderVerticalAlign.TextCenter)) {
                    Image(
                        painterResource(R.drawable.ic_wx_expand),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        colorFilter = ColorFilter.tint(OnSky.Text),
                    )
                },
            ),
        )
    }
}

@Composable
private fun MainPanel(
    snapshot: WeatherSnapshot,
    now: Long,
    todayLevel: ReliabilityLevel?,
    onClick: () -> Unit,
    lastSeenTemp: Int?,
    travel: IntroState?,
    onFigurePlaced: (LayoutCoordinates) -> Unit,
) {
    val day = today(snapshot, now)
    val sky = skyOf(snapshot.current.weatherCode)
    val temp = snapshot.current.temperatureC.roundToInt()
    val feels = snapshot.current.apparentC.roundToInt()
    val panelPress = remember { MutableInteractionSource() }
    Column(
        Modifier
            .testTag("main_panel")
            .clip(RoundedCornerShape(30.dp))
            // Todo el bloque es el botón (semántica unida: TalkBack lo lee junto y añade «Abre el día de hoy»).
            .clickable(interactionSource = panelPress, role = Role.Button, onClickLabel = stringResource(R.string.open_today), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Al abrir en frío cuenta desde la última cifra vista (012 P9, H12); en cualquier otro momento, la de ahora, quieta.
        TravelingTemp(
            to = temp,
            from = lastSeenTemp,
            travel = travel,
            color = Color.White,
            modifier = Modifier.padding(top = 4.dp).onPlaced(onFigurePlaced),
            style = sceneText(AppFigures.mainTemp),
        )
        Text(text = stringResource(skyLabel(sky)), color = Color.White, style = sceneText(CristalType.titleLarge))
        val differs = abs(feels - temp) >= FEELS_SHOWN
        val line = when {
            day != null -> {
                // 024: la máxima que se ve nunca es menor que la cifra grande, ni la mínima mayor (la diaria es de otra fuente).
                val (max, min) = shownMaxMin(day, snapshot.current.temperatureC)
                if (differs) {
                    stringResource(R.string.max_min_feels, degreesText(max), degreesText(min), degreesText(feels))
                } else {
                    stringResource(R.string.max_min, degreesText(max), degreesText(min))
                }
            }
            differs -> stringResource(R.string.feels_like, degreesText(feels))
            else -> null
        }
        if (line != null) {
            Text(
                text = line,
                color = OnSky.Text,
                style = sceneText(CristalType.bodyLarge.copy(textAlign = TextAlign.Center)),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        ReferenceLine(yesterdayPhrase(snapshot, now), todayLevel.takeIf { it == ReliabilityLevel.MEDIUM || it == ReliabilityLevel.LOW })
    }
}

/** La sensación se dice solo si se aparta de la cifra al menos esto, en grados de pantalla (030). */
private const val FEELS_SHOWN = 2

/** El último renglón de la cabecera (030): la referencia de ayer con su flecha y, si hoy la previsión no es de fiar, que lo diga. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReferenceLine(phrase: String?, doubt: ReliabilityLevel?) {
    if (phrase == null && doubt == null) return
    FlowRow(
        Modifier.padding(top = 8.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (phrase != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                trendAngle(phrase)?.let {
                    Image(painterResource(R.drawable.ic_wx_back), contentDescription = null, Modifier.size(16.dp).rotate(it))
                }
                Text(text = phrase, color = OnSky.Text, style = sceneText(CristalType.bodyMedium))
            }
        }
        if (doubt != null) {
            Row(
                Modifier.testTag("header_doubt"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ReliabilityIcon(doubt, size = 14.dp, contentDescription = null)
                Text(
                    text = stringResource(if (doubt == ReliabilityLevel.LOW) R.string.header_doubt_low else R.string.header_doubt_medium),
                    color = OnSky.Text,
                    style = sceneText(CristalType.bodyMedium),
                )
            }
        }
    }
}

/**
 * La frase la escribe `yesterdayPhrase` (024): «3° menos que ayer» lleva la flecha que baja y «3° más que ayer», la que
 * sube. «Igual que ayer» va sin flecha. Es el giro, en grados, de la flecha de volver, que apunta a la izquierda.
 */
internal fun trendAngle(phrase: String): Float? = when {
    "menos" in phrase -> 225f
    "más" in phrase -> 135f
    else -> null
}

/** Lo ancha que puede ser una línea centrada en una pantalla de [screen] sin meterse en la luna (`moonSpot`). */
private fun besideMoon(screen: Dp): Dp = moonSpot(screen.value).let { ((screen.value * MOON_X - it.d / 2 - screen.value / 2) * 2 - 8f).dp }

/**
 * El velo de lectura de la cabecera (009, H5): la tinta de la foto ([ink], 030) con la fuerza [alpha] que pide
 * (`PhotoLook.headerVeil`), pareja de arriba hasta el 42 % del alto de la pantalla (toda la zona del texto) y que se
 * desvanece hasta el 56 %; con el móvil en horizontal la cabecera ([headerBottom], en píxeles) baja más y el velo con ella. Pareja y no en óvalo como `.heroveil` de la maqueta: el óvalo se apagaba en los bordes de la
 * zona y no llegaba a 4,5:1 en el OPPO (P3); `tools/build_skies.py` calcula la fuerza con este velo y con el resplandor
 * del sol encima. Va con la cabecera al desplazar ([scroll], en píxeles; solo se repinta). Con [alpha] 0 no pinta nada.
 */
@Composable
fun HeaderVeil(alpha: Float, ink: Color, scroll: () -> Int, modifier: Modifier = Modifier, headerBottom: () -> Int = { 0 }) {
    if (alpha <= 0f) return
    Box(
        modifier
            .fillMaxSize()
            .testTag("header_veil")
            .drawBehind {
                val top = -scroll().toFloat()
                val full = max(size.height * VEIL_FULL, headerBottom().toFloat())
                val end = full + size.height * (VEIL_FADE_END - VEIL_FULL)
                if (top + end <= 0f) return@drawBehind
                val brush = Brush.verticalGradient(
                    0f to ink.copy(alpha = alpha),
                    full / end to ink.copy(alpha = alpha),
                    1f to ink.copy(alpha = 0f),
                    startY = top,
                    endY = top + end,
                )
                drawRect(brush, topLeft = Offset(0f, top), size = Size(size.width, end))
            },
    )
}

/** Hasta dónde llega el velo entero y dónde acaba de desvanecerse, en fracción del alto de la pantalla. */
private const val VEIL_FULL = 0.42f
private const val VEIL_FADE_END = 0.56f

private const val CHEVRON = "chevron"

/**
 * El velo quieto de detrás de la hora y la batería (030): la tinta de la foto del 55 al 0 % en el alto de la barra de
 * estado y 16 dp más. Solo existe con la pantalla desplazada ([scroll], en píxeles, leído al dibujar): arriba del todo no
 * hay nada que tapar.
 */
@Composable
fun StatusVeil(ink: Color, height: Dp, scroll: () -> Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .testTag("status_veil")
            .drawBehind {
                val shown = (scroll() / STATUS_VEIL_IN_DP.toPx()).coerceIn(0f, 1f)
                if (shown > 0f) drawRect(Brush.verticalGradient(listOf(ink.copy(alpha = STATUS_VEIL * shown), ink.copy(alpha = 0f))))
            },
    )
}

private const val STATUS_VEIL = 0.55f
private val STATUS_VEIL_IN_DP = 24.dp
