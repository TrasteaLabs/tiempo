package com.trastealabs.tiempo.ui.glass

import androidx.compose.foundation.layout.defaultMinSize
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.domain.degreesText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.animateFloatAsState
import androidx.annotation.DrawableRes
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.ui.theme.CristalColors
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * La barra superior de Ajustes y Sitios (012 P4, Cristal 1.3 §3): una `LargeTopAppBar` de Material 3 que se pliega con
 * [scrollBehavior] (el título grande de `headlineMedium` se va y queda el pequeño de `titleLarge` junto a la flecha) y,
 * **detrás, el único cristal en vivo de la app**: la escena desenfocada, que solo se ve cuando la barra se ha plegado
 * (sin plegar, el título grande va sobre la escena sin franja). La usan `SettingsScreen` y `PlacesScreen` dentro de un
 * `Scaffold` con `nestedScroll(scrollBehavior.nestedScrollConnection)`.
 *
 * El cristal nace en el canto de arriba de la pantalla (030): la barra lleva dentro el hueco de la barra de estado y el
 * contenido pasa por detrás; las pantallas secundarias solo ponen los lados y el teclado. [actions] va a la derecha. Con [opaque] (el ahorro de batería, Cristal 1.4 §5; 019) la franja es la superficie opaca de las
 * hojas, sin desenfoque en vivo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTopBar(
    title: String,
    onBack: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    opaque: Boolean = rememberPowerSave(),
) {
    Box(modifier.fillMaxWidth().testTag("glass_top_bar")) {
        // El cristal asoma al plegarse: la lectura de la fracción va dentro de la capa (dibujo, no composición).
        Box(
            Modifier
                .matchParentSize()
                .testTag(if (opaque) "glass_top_bar_opaque" else "glass_top_bar_glass")
                .graphicsLayer { alpha = scrollBehavior.state.collapsedFraction }
                .then(if (opaque) Modifier.background(CristalColors.SheetSurface) else Modifier.glass(RectangleShape)),
        )
        LargeTopAppBar(
            title = { Text(title, color = Color.White, modifier = Modifier.semantics { heading() }) },
            navigationIcon = { BackButton(onBack) },
            actions = actions,
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                navigationIconContentColor = Color.White,
                titleContentColor = Color.White,
                actionIconContentColor = Color.White,
            ),
            scrollBehavior = scrollBehavior,
        )
    }
}

/** Lo que mide la barra plegada por debajo de la barra de estado. */
val FoldedBarHeight = 52.dp

/**
 * La barra plegada de la principal (030): cuando la cifra grande sale por arriba ([shown]) entra, con el fundido de efectos
 * del tema, el mismo cristal que en Ajustes y Sitios, con tres cosas: el sitio ([place]), que abre Sitios; el cielo y la
 * temperatura, que vuelven arriba; y el engranaje. Arriba del todo no existe, ni para el dedo ni para el lector. Con
 * [opaque] (ahorro de batería), sin desenfoque.
 */
@Composable
fun FoldedBar(
    shown: Boolean,
    place: String,
    placeSaid: String,
    onPlace: () -> Unit,
    @DrawableRes skyIcon: Int,
    sky: String,
    temperature: Int,
    onTop: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    news: String? = null,
    opaque: Boolean = rememberPowerSave(),
) {
    val alpha = animateFloatAsState(if (shown) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "barra")
    val gone by remember { derivedStateOf { alpha.value <= 0.01f } }
    if (!shown && gone) return
    Box(
        modifier
            .fillMaxWidth()
            .testTag("folded_bar")
            // Se lee antes que lo que pasa por debajo.
            .semantics {
                isTraversalGroup = true
                traversalIndex = -1f
            }
            .graphicsLayer { this.alpha = alpha.value },
    ) {
        Box(
            Modifier
                .matchParentSize()
                .testTag(if (opaque) "folded_bar_opaque" else "folded_bar_glass")
                .then(if (opaque) Modifier.background(CristalColors.SheetSurface) else Modifier.glass(RectangleShape))
                // Lo de debajo no se toca a través de la barra.
                .pointerInput(Unit) { detectTapGestures { } },
        )
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .fillMaxWidth()
                .heightIn(min = FoldedBarHeight)
                .padding(start = 8.dp, end = GearEnd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier
                        .testTag("folded_place")
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(role = Role.Button, onClick = onPlace)
                        .semantics { contentDescription = placeSaid }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        place,
                        color = Color.White,
                        style = CristalType.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).clearAndSetSemantics { },
                    )
                    Image(painterResource(R.drawable.ic_wx_expand), contentDescription = null, Modifier.size(20.dp))
                }
            }
            val said = stringResource(R.string.temp_spoken, temperature) + ", " + sky.lowercase()
            Row(
                Modifier
                    .testTag("folded_temp")
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.back_to_top), onClick = onTop)
                    .semantics { contentDescription = said }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Image(painterResource(skyIcon), contentDescription = null, Modifier.size(20.dp))
                Text(degreesText(temperature), color = Color.White, style = CristalType.titleLarge, modifier = Modifier.clearAndSetSemantics { })
            }
            SettingsGear(onSettings, news = news)
        }
    }
}

/** Lo que queda entre la zona táctil del engranaje y el canto: el dibujo, de 24 dp en una zona de 48, cae a 16. */
internal val GearEnd = 4.dp

/**
 * «Ajustes» en la principal (030): un engranaje sin círculo, a la altura de «Donde estoy» y en la barra plegada. Con versión
 * nueva ([news], la frase entera para el lector), un punto blanco.
 */
@Composable
fun SettingsGear(onClick: () -> Unit, modifier: Modifier = Modifier, news: String? = null) {
    val said = news ?: stringResource(R.string.settings)
    Box(
        modifier
            .testTag("settings_gear")
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_wx_settings), contentDescription = null, Modifier.size(24.dp))
        if (news != null) {
            Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 7.dp).size(8.dp).background(Color.White, CircleShape).testTag("settings_dot"))
        }
    }
}

/** El alto de la barra de gestos: va al final de lo que se desplaza, que pasa por detrás de ella (030). */
@Composable
fun navigationBar(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** La flecha de volver: el círculo translúcido de siempre, con la onda de Material al pulsar. */
@Composable
private fun BackButton(onBack: () -> Unit) {
    Box(
        Modifier
            .padding(start = 9.dp) // con los 4 dp de la barra y los 3 de la zona táctil, el círculo cae a 16 (031)
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .translucent(CircleShape)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_wx_back), stringResource(R.string.back), Modifier.size(22.dp))
    }
}

/** ¿Está el ahorro de batería puesto? Se vuelve a mirar en cada `ON_START` y al momento si cambia con la pantalla abierta. */
@Composable
fun rememberPowerSave(): Boolean {
    val context = LocalContext.current
    val power = remember(context) { context.applicationContext.getSystemService(PowerManager::class.java) }
    var saving by remember(power) { mutableStateOf(power?.isPowerSaveMode == true) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, power) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) saving = power?.isPowerSaveMode == true
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(context, power) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                saving = power?.isPowerSaveMode == true
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return saving
}
