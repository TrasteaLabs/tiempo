package com.trastealabs.tiempo.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.data.RefreshLogEntry
import com.trastealabs.tiempo.data.RefreshOutcome
import com.trastealabs.tiempo.domain.ApiUsage
import com.trastealabs.tiempo.domain.refreshSummary
import com.trastealabs.tiempo.domain.whenText
import com.trastealabs.tiempo.ui.glass.GlassTopBar
import com.trastealabs.tiempo.ui.glass.navigationBar
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.glass.translucent
import com.trastealabs.tiempo.ui.motion.Screen
import com.trastealabs.tiempo.ui.motion.ScreenHost
import com.trastealabs.tiempo.ui.motion.secondaryContent
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.OnScreen
import com.trastealabs.tiempo.ui.theme.Tabular
import com.trastealabs.tiempo.update.UpdateState
import java.time.ZoneId

/** Todo lo que pinta Ajustes, también sin previsión (024: Ajustes se abre sin permiso, sin conexión o sin datos). */
data class SettingsPanel(
    val usage: ApiUsage = ApiUsage(),
    val refreshes: List<RefreshLogEntry> = emptyList(),
    val ai: AiPanel = AiPanel(),
    val morning: MorningPanel = MorningPanel(),
    val now: Long = 0,
)

/** Las tarjetas de Ajustes y de sus páginas. */
internal val SettingsCardShape = RoundedCornerShape(28.dp)

/** El margen de dentro de esas tarjetas (031): con los 16 dp del canto, el texto queda a 32 dp, como en toda la app. */
internal val SettingsInset = 16.dp

/** Las páginas que entran de lado desde Ajustes. */
private val PAGES = setOf(Screen.AI, Screen.TECH, Screen.VERSION, Screen.ABOUT)

/**
 * Ajustes (010, Cristal; 031 en cinco filas) sobre la escena desenfocada: ver [SettingsHome]. La inteligencia artificial,
 * los datos técnicos, la versión y «Acerca de» son páginas propias que entran de lado desde aquí.
 */
@Composable
fun SettingsScreen(
    usage: ApiUsage,
    now: Long,
    onBack: () -> Unit,
    zone: ZoneId = ZoneId.systemDefault(),
    refreshes: List<RefreshLogEntry> = emptyList(),
    /** La página «Inteligencia artificial» (016 P3). */
    ai: AiPanel = AiPanel(),
    onAi: (AiAction) -> Unit = {},
    /** «Parte de la mañana» (018 P2). */
    morning: MorningPanel = MorningPanel(),
    onMorningToggle: (Boolean) -> Unit = {},
    onMorningTime: (Int) -> Unit = {},
    /** La versión de la app (021). Null: no se enseña. */
    update: UpdateState? = null,
    onUpdate: (UpdateAction) -> Unit = {},
    /** Solo la demo y los tests: empieza en una de sus páginas ([PAGES]). */
    initialPage: Screen? = null,
) {
    // Las páginas entran de lado sobre Ajustes, con su atrás predictivo: un host dentro de este (024).
    var page by rememberSaveable { mutableStateOf(initialPage?.takeIf { it in PAGES }) }
    val close = { page = null }
    ScreenHost(
        target = page ?: Screen.MAIN,
        onBack = close,
        tagPrefix = "settings_",
        main = {
            SettingsHome(
                now, onBack, zone, refreshes, ai, morning, onMorningToggle, onMorningTime, update, onUpdate,
                onPage = { page = it },
            )
        },
        secondary = { screen ->
            // Sin estado del actualizador no hay nada que enseñar en su página: de vuelta, en vez de una pantalla vacía.
            if (screen == Screen.VERSION && update == null) LaunchedEffect(Unit) { close() }
            Box(Modifier.fillMaxSize().secondaryContent()) {
                when (screen) {
                    Screen.AI -> SubScreen(stringResource(R.string.ai_page_title), "ai_screen", close) { AiSection(ai, now, zone, onAi) }
                    Screen.TECH -> TechScreen(usage, now, zone, refreshes, onBack = close)
                    Screen.VERSION -> if (update != null) {
                        SubScreen(stringResource(R.string.settings_version), "version_screen", close) {
                            Box(Modifier.padding(top = 12.dp)) { UpdateSection(update, now, zone, onUpdate) }
                        }
                    }
                    Screen.ABOUT -> AboutScreen(onBack = close)
                    else -> Unit
                }
            }
        },
    )
}

/**
 * Ajustes (031, AJU-01): una sola tarjeta de cinco filas, que cabe entera. El parte de la mañana con su interruptor y, en
 * páginas propias, la inteligencia artificial, los refrescos del widget, la versión y «Acerca de», cada una con cómo está.
 * Encima, solo si la hay, la versión nueva con su botón.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsHome(
    now: Long,
    onBack: () -> Unit,
    zone: ZoneId,
    refreshes: List<RefreshLogEntry>,
    ai: AiPanel,
    morning: MorningPanel,
    onMorningToggle: (Boolean) -> Unit,
    onMorningTime: (Int) -> Unit,
    update: UpdateState?,
    onUpdate: (UpdateAction) -> Unit,
    onPage: (Screen) -> Unit,
) {
    SubScreen(stringResource(R.string.settings), "settings_screen", onBack) {
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            update?.takeIf { it.enabled }?.available?.let { NewVersionCard(it, update.download, onUpdate) }
            Column(Modifier.fillMaxWidth().testTag("settings_card").translucent(SettingsCardShape).clip(SettingsCardShape)) {
                MorningSection(morning, now, zone, onMorningToggle, onMorningTime)
                SettingsDivider()
                SettingsRow(
                    R.drawable.ic_wx_chat, stringResource(R.string.ai_page_title), aiStatusText(ai), "ai_line",
                    openLabel = stringResource(R.string.ai_open), onOpen = { onPage(Screen.AI) },
                )
                SettingsDivider()
                SettingsRow(
                    R.drawable.ic_wx_refresh, stringResource(R.string.settings_widget_title), lastRefreshText(refreshes, now, zone), "refresh_line",
                    openLabel = stringResource(R.string.refresh_details_open), onOpen = { onPage(Screen.TECH) },
                )
                if (update != null) {
                    SettingsDivider()
                    SettingsRow(
                        R.drawable.ic_wx_update, stringResource(R.string.settings_version), versionText(update), "version_line",
                        openLabel = stringResource(R.string.version_open), onOpen = { onPage(Screen.VERSION) },
                    )
                }
                SettingsDivider()
                SettingsRow(
                    R.drawable.ic_wx_info, stringResource(R.string.about_title), stringResource(R.string.about_support), "about_line",
                    openLabel = stringResource(R.string.about_open), onOpen = { onPage(Screen.ABOUT) },
                )
            }
        }
    }
}

/** «Último a las 13:18» o «Último ayer a las 22:40», y cómo acabó si no fue bien; sin ninguno, que aún no hay. */
@Composable
private fun lastRefreshText(refreshes: List<RefreshLogEntry>, now: Long, zone: ZoneId): String {
    val last = remember(refreshes, now) { refreshSummary(refreshes, now) }.last ?: return stringResource(R.string.refresh_empty)
    val base = stringResource(R.string.refresh_line, whenText(last.at, now, zone).removePrefix("hoy "))
    return if (last.outcome == RefreshOutcome.OK) base else "$base, ${outcomeText(last.outcome).lowercase()}"
}

/** Una fila de Ajustes (031): 72 dp como poco, icono de 24, título, cómo está y la flecha. */
@Composable
internal fun SettingsRow(
    @DrawableRes icon: Int,
    title: String,
    support: String,
    tag: String,
    openLabel: String,
    onOpen: () -> Unit,
) {
    SettingsRowContent(
        icon, title, support,
        Modifier.testTag(tag).clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen),
        trailing = { TapHint(tint = OnScreen.Secondary, size = 24.dp) },
    )
}

/** Lo de dentro de una fila de Ajustes; [modifier] lleva el toque y la etiqueta, y [trailing], la flecha o el interruptor. */
@Composable
internal fun SettingsRowContent(
    @DrawableRes icon: Int,
    title: String,
    support: String,
    modifier: Modifier = Modifier,
    height: Dp = 72.dp,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .padding(horizontal = SettingsInset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(painterResource(icon), null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(Color.White))
        Column(Modifier.weight(1f)) {
            Text(title, color = OnScreen.Text, style = sceneText(CristalType.titleMedium))
            Text(support, color = OnScreen.Secondary, style = sceneText(CristalType.bodyMedium.merge(Tabular)))
        }
        trailing()
    }
}

/** La línea entre dos filas, desde donde empieza el texto ([SettingsInset] + icono + aire) o a todo lo ancho del interior. */
@Composable
internal fun SettingsDivider(inset: Dp = SettingsInset + 40.dp) {
    Box(Modifier.padding(start = inset).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.14f)))
}

/** Una pantalla que entra de lado (024): su barra de cristal y el contenido con desplazamiento. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubScreen(title: String, tag: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.testTag(tag).nestedScroll(scroll.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { GlassTopBar(title = title, onBack = onBack, scrollBehavior = scroll) },
    ) { inner ->
        Column(
            Modifier
                .padding(inner)
                // El teclado empuja el contenido: el campo de la clave no queda tapado.
                .imePadding()
                .verticalScroll(rememberScrollState())
                .contentWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 26.dp + navigationBar()),
        ) { content() }
    }
}

/** El título de un grupo, alineado con el texto de las tarjetas (031). */
@Composable
internal fun Section(text: String) {
    Text(
        text,
        color = Color.White,
        style = sceneText(CristalType.titleMedium),
        modifier = Modifier.semantics { heading() }.padding(start = SettingsInset, end = SettingsInset, top = 24.dp, bottom = 8.dp),
    )
}
