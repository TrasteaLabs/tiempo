package com.trastealabs.tiempo.ui

import com.trastealabs.tiempo.domain.degreesText
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.domain.PlaceCardModel
import com.trastealabs.tiempo.domain.PlaceRef
import com.trastealabs.tiempo.domain.SkyPhoto
import com.trastealabs.tiempo.ui.glass.translucent
import com.trastealabs.tiempo.ui.scene.PhotoBands
import com.trastealabs.tiempo.ui.scene.SCREEN_LOOKS
import com.trastealabs.tiempo.ui.scene.postalPaint
import com.trastealabs.tiempo.ui.scene.skyPaint
import com.trastealabs.tiempo.ui.theme.OnScreen
import com.trastealabs.tiempo.ui.theme.AppFigures
import com.trastealabs.tiempo.ui.theme.CristalRippleInk
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.OnPostal
import com.trastealabs.tiempo.ui.theme.Tabular
import com.trastealabs.tiempo.ui.theme.WhiteInk
import com.trastealabs.tiempo.ui.theme.weatherIcon
import com.trastealabs.tiempo.ui.theme.skyLabel

private val CardShape = RoundedCornerShape(28.dp)

/** Lo que mide como poco la postal de un guardado y la de «Donde estoy» (`.pcA` de la maqueta); con letra grande, crece (031). */
val PostalHeight = 112.dp

/** Lo menos que baja la letra de un nombre largo (024): con la letra del sistema a 1,3, «Las Palmas de Gran Canaria» cabe. */
private val NameMinSize = 13.sp
val HerePostalHeight = 148.dp

/** La tinta del velo (`INK` de la maqueta, #0A1028). */
private val Ink = Color(10, 16, 40)

/** Márgenes (031): la postal en el canto, a 16 dp, y su texto a 32 dp, como en toda la app; con la papelera, a 78. */
private val TextStart = 16.dp
private val TextStartEditing = 62.dp

/** Desde esta escala de letra (031, LET-01) el nombre va en dos líneas a su tamaño y cada dato en su renglón. */
private const val PLACE_STACK_FROM = 1.3f

/** El icono que acompaña a un texto crece con la letra (031): su medida va en sp. */
@Composable
internal fun textIcon(size: androidx.compose.ui.unit.Dp) = with(LocalDensity.current) { size.value.sp.toDp() }

/**
 * La postal de un sitio en la pantalla Sitios. De día (031), el color de su tiempo, el mismo del widget ([postalPaint]); de
 * noche y en la hora dorada, el trozo de la foto que le toca ([PlaceCardModel.photo], la misma regla que la principal), con
 * su centro en la tabla `FRANJA` y un velo uniforme medido por foto. Encima, el nombre, el cielo con su icono, de cuándo es
 * el dato, y la temperatura con la máxima y la mínima. Sin datos, de cristal con «Aún sin datos»; sin permiso, con su
 * píldora «Dar permiso» ([onGrant]). La del sitio que se ve lleva un borde de 2 dp. Con [onDelete] (modo «Editar») el texto se aparta con el muelle rápido, sale la papelera a la izquierda y la
 * postal no se abre. La franja llega con un fundido corto: hasta entonces, la postal sale ya con su velo.
 */
@Composable
fun PlaceCard(
    card: PlaceCardModel,
    /** Null: la postal no se toca (024: la de «donde estoy» mientras se borran sitios). */
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
    onGrant: (() -> Unit)? = null,
    bands: PhotoBands,
    /** Solo la demo: sin textos, solo la foto y su velo, para medir el contraste. */
    bare: Boolean = false,
) {
    val here = card.ref == PlaceRef.Here
    val photo = card.photo.takeIf { !card.noPermission }
    val name = if (here && photo == null) stringResource(R.string.place_here) else card.name
    val skyText = card.sky?.let { stringResource(skyLabel(it)) }
    val said = when {
        photo == null || skyText == null || card.temp == null -> listOfNotNull(
            name,
            stringResource(if (card.noPermission) R.string.card_no_permission else R.string.card_no_data).lowercase(),
        ).joinToString(", ")
        else -> buildList {
            val max = card.max ?: card.temp
            val min = card.min ?: card.temp
            add(
                if (here) {
                    stringResource(R.string.card_talkback_here, name, skyText.lowercase(), card.temp, max, min)
                } else {
                    stringResource(R.string.card_talkback, name, skyText.lowercase(), card.temp, max, min)
                },
            )
            card.localTime?.let { add(stringResource(R.string.card_talkback_local, it)) }
            card.ageLabel?.let { add(it.replaceFirstChar(Char::lowercase)) }
        }.joinToString(", ")
    }
    val openLabel = stringResource(R.string.card_open, name)
    val deleteLabel = stringResource(R.string.delete_place, name)
    val height = if (here && photo != null) HerePostalHeight else PostalHeight
    val stacked = LocalDensity.current.fontScale >= PLACE_STACK_FROM
    val editing = onDelete != null
    // El texto se aparta en su capa (011, H9): la caja ya está en su sitio final y solo se mueve el dibujo, sin volver a medir
    // la postal en cada fotograma.
    val textStart = if (editing && !here) TextStartEditing else TextStart
    val trash by animateFloatAsState(if (editing && !here) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "trash")
    val border = when {
        card.isShown -> Modifier.border(2.dp, OnScreen.Text, CardShape)
        photo != null -> Modifier.border(1.dp, Color.White.copy(alpha = 0.28f), CardShape)
        else -> Modifier
    }
    val press = remember { MutableInteractionSource() }
    Box(
        modifier
            .testTag("place_card")
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .heightIn(min = height)
            // Sin foto, translúcida; con foto, su franja y un borde fino: sin sombra (012 P4, D24).
            .then(if (photo == null) Modifier.translucent(CardShape) else Modifier)
            .clip(CardShape)
            .then(if (photo != null) Modifier.postalFill(card, photo, here, bands) else Modifier)
            .then(border)
            // Una sola frase para TalkBack. 024: borrando sitios, tocar la postal entera hace lo mismo que la papelera (abre
            // la hoja de borrar), y la de «donde estoy» no hace nada.
            .then(
                when {
                    onDelete != null ->
                        Modifier.clickable(interactionSource = press, role = Role.Button, onClickLabel = deleteLabel, onClick = onDelete)
                    onClick != null ->
                        Modifier.clickable(interactionSource = press, role = Role.Button, onClickLabel = openLabel, onClick = onClick)
                    else -> Modifier
                },
            )
            .semantics(mergeDescendants = true) { contentDescription = said },
    ) {
        // Sobre la foto el velo ya da la lectura: sin la sombra de la escena.
        val style = if (photo != null) LocalTextStyle.current.copy(shadow = null) else LocalTextStyle.current
        if (!bare) CompositionLocalProvider(LocalTextStyle provides style) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = height)
                    .graphicsLayer { translationX = (TextStart + (TextStartEditing - TextStart) * trash - textStart).toPx() }
                    .padding(start = textStart, end = TextStart, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val temp = card.temp.takeIf { photo != null }
                val range = if (temp != null && card.max != null && card.min != null) {
                    stringResource(R.string.max_min, degreesText(card.max), degreesText(card.min))
                } else {
                    null
                }
                Column(Modifier.weight(1f)) {
                    if (here && photo != null) HereLabel()
                    // Con letra grande, la temperatura va junto al nombre y todo lo demás a lo ancho.
                    if (stacked && temp != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Name(name, here, lines = 2, Modifier.weight(1f))
                            Temperature(temp, here)
                        }
                    } else {
                        Name(name, here, lines = if (stacked) 2 else 1)
                    }
                    when {
                        card.noPermission -> Line(stringResource(R.string.card_no_permission), lines = 2)
                        photo == null || card.sky == null || skyText == null -> Line(stringResource(R.string.card_no_data))
                        stacked -> {
                            Line(skyText, weatherIcon(card.sky, isDay = !card.night), lines = 2)
                            if (card.localTime != null) Line(stringResource(R.string.card_talkback_local, card.localTime))
                        }
                        card.localTime != null ->
                            Line(stringResource(R.string.card_local_time, skyText, card.localTime), weatherIcon(card.sky, isDay = !card.night))
                        else -> Line(skyText, weatherIcon(card.sky, isDay = !card.night))
                    }
                    if (stacked && range != null) Small(range)
                    if (photo != null && card.ageLabel != null) Small(card.ageLabel, lines = if (stacked) 2 else 1)
                    if (stacked && card.noPermission && onGrant != null) GrantPill(onGrant, Modifier.padding(top = 8.dp))
                }
                if (!stacked && temp != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Temperature(temp, here)
                        if (range != null) Small(range)
                    }
                }
                if (!stacked && card.noPermission && onGrant != null) GrantPill(onGrant)
            }
        }
        if (!bare && !here && (onDelete != null || trash > 0.01f)) {
            val deletePress = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
                    .graphicsLayer {
                        alpha = trash
                        scaleX = 0.6f + 0.4f * trash
                        scaleY = 0.6f + 0.4f * trash
                    }
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(10, 14, 30).copy(alpha = 0.55f))
                    .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                    .then(if (onDelete != null) Modifier.clickable(interactionSource = deletePress, role = Role.Button, onClick = onDelete) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painterResource(R.drawable.ic_wx_delete),
                    contentDescription = stringResource(R.string.delete_place, name),
                    modifier = Modifier.size(20.dp),
                    colorFilter = ColorFilter.tint(Color.White),
                )
            }
        }
    }
}

@Composable
private fun HereLabel() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Image(painterResource(R.drawable.ic_wx_location), null, Modifier.size(textIcon(14.dp)), colorFilter = ColorFilter.tint(Color.White))
        Text(stringResource(R.string.place_here), color = OnPostal.Text, style = LocalTextStyle.current.merge(CristalType.labelMedium))
    }
}

/**
 * 024: un nombre largo («Las Palmas de Gran Canaria») baja de letra hasta 13 sp antes de cortarse. 031: con la letra grande,
 * en dos líneas ([lines]) y a su tamaño, que achicarlo es quitarle la razón a quien la agrandó.
 */
@Composable
private fun Name(name: String, here: Boolean, lines: Int, modifier: Modifier = Modifier) {
    val style = if (here) CristalType.headlineSmall else CristalType.titleLarge
    Text(
        text = name,
        color = OnPostal.Text,
        style = LocalTextStyle.current.merge(style),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        autoSize = if (lines > 1) {
            null
        } else {
            androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = NameMinSize, maxFontSize = style.fontSize, stepSize = 1.sp)
        },
        modifier = modifier,
    )
}

@Composable
private fun Temperature(temp: Int, here: Boolean) = Text(
    text = degreesText(temp),
    color = OnPostal.Text,
    style = LocalTextStyle.current.merge(if (here) AppFigures.hereTemp else CristalType.displayMedium).merge(Tabular),
    maxLines = 1,
    softWrap = false,
)

/** El renglón de debajo del nombre, con el icono del cielo delante (031), que crece con la letra. */
@Composable
private fun Line(text: String, @DrawableRes icon: Int? = null, lines: Int = 1) = Row(
    Modifier.padding(top = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    if (icon != null) Image(painterResource(icon), null, Modifier.size(textIcon(20.dp)).testTag("place_sky_icon"), colorFilter = ColorFilter.tint(Color.White))
    Text(
        text = text,
        color = OnPostal.Text,
        style = LocalTextStyle.current.merge(CristalType.bodyMedium),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Lo secundario: «Máx 24° · Mín 11°» y «Datos de las 15:10». */
@Composable
private fun Small(text: String, lines: Int = 1) = Text(
    text = text,
    color = OnPostal.Secondary,
    style = LocalTextStyle.current.merge(CristalType.bodySmall).merge(Tabular),
    maxLines = lines,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.padding(top = 2.dp),
)

/** 031: «Dar permiso» en la propia postal, en su píldora blanca de 40 dp (48 de zona). */
@Composable
private fun GrantPill(onGrant: () -> Unit, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalRippleConfiguration provides CristalRippleInk) {
        Box(
            modifier
                .testTag("place_grant")
                .minimumInteractiveComponentSize()
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(role = Role.Button, onClick = onGrant)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.grant_permission), color = WhiteInk, style = CristalType.labelLarge.copy(shadow = null))
        }
    }
}

/** De día, el color de su tiempo (031); si no, la franja de su foto. */
@Composable
internal fun Modifier.postalFill(card: PlaceCardModel, photo: SkyPhoto, here: Boolean, bands: PhotoBands): Modifier {
    val sky = card.sky
    val temp = card.temp
    return if (card.daylight && sky != null && temp != null) {
        skyPaint(remember(sky, temp) { postalPaint(sky, temp) })
    } else {
        photoBand(photo, here, bands)
    }
}

/**
 * Pinta detrás la franja de [photo] para el hueco de este elemento, y encima el velo de tinta uniforme de
 * [com.trastealabs.tiempo.ui.scene.ScreenLook] (el de «Donde estoy» si [here]). El velo está desde el primer fotograma; la
 * franja llega con un fundido de 150 ms cuando está decodificada (fuera del hilo principal).
 */
@Composable
private fun Modifier.photoBand(photo: SkyPhoto, here: Boolean, bands: PhotoBands): Modifier {
    val look = SCREEN_LOOKS.getValue(photo)
    val veil = if (here) look.herePostalVeil else look.postalVeil
    var size by remember { mutableStateOf(IntSize.Zero) }
    val band by produceState(initialValue = null as ImageBitmap?, photo, size) {
        value = if (size.width > 0 && size.height > 0) bands.getOrNull(photo, size.width, size.height) else null
    }
    val fade = remember(photo) { Animatable(0f) }
    val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    LaunchedEffect(band) { if (band != null) fade.animateTo(1f, fadeSpec) }
    return this
        .onSizeChanged { size = it }
        .drawBehind {
            drawRect(Color(0xFF26324F))
            band?.let {
                drawImage(
                    it,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                    alpha = fade.value,
                )
            }
            drawRect(Ink, alpha = veil)
        }
}
