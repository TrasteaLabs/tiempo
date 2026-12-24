package com.trastealabs.tiempo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.update.ApkProblem
import com.trastealabs.tiempo.update.AppRelease
import com.trastealabs.tiempo.update.DownloadState
import com.trastealabs.tiempo.update.UpdateState
import com.trastealabs.tiempo.ui.glass.GlassButton
import com.trastealabs.tiempo.ui.glass.WhiteButton
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.glass.translucent
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.OnScreen
import com.trastealabs.tiempo.ui.theme.OnSky
import com.trastealabs.tiempo.ui.theme.Tabular
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import com.trastealabs.tiempo.domain.whenText
import java.time.ZoneId
import java.util.Locale

/** Lo que se puede hacer con el actualizador (021) desde la principal y desde Ajustes. */
sealed interface UpdateAction {
    data object CheckNow : UpdateAction
    data class SetBeta(val on: Boolean) : UpdateAction

    /** «Bajar e instalar»: baja, comprueba y, si todo cuadra, abre el instalador de Android. */
    data object Download : UpdateAction
    data object Install : UpdateAction
    data object Retry : UpdateAction

    /** Visto (030): el punto del engranaje se va hasta la versión siguiente. */
    data object Dismiss : UpdateAction
}

/** «1.1.0, al día»: la fila «Versión» de Ajustes (031). */
@Composable
internal fun versionText(state: UpdateState): String = stringResource(
    when {
        !state.enabled -> R.string.version_dev
        state.available != null -> R.string.version_new
        state.lastCheck <= 0 -> R.string.version_never
        state.lastFailure != null -> R.string.version_failed
        else -> R.string.version_current
    },
    state.installedName,
)

/**
 * La página «Versión» (021; 031 fuera de Ajustes): una nueva si la hay, la instalada con cuándo se comprobó y «Buscar ahora»,
 * y el interruptor de betas. En la versión de desarrollo solo dice que no se actualiza.
 */
@Composable
fun UpdateSection(state: UpdateState, now: Long, zone: ZoneId, onUpdate: (UpdateAction) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (state.enabled) state.available?.let { NewVersionCard(it, state.download, onUpdate) }
        Column(
            Modifier
                .fillMaxWidth()
                .testTag("update_card")
                .translucent(SettingsCardShape)
                .padding(start = SettingsInset, end = SettingsInset, top = 14.dp, bottom = if (state.enabled) 8.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatusLine(state, now, zone, onUpdate)
            if (state.enabled) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.14f)))
                BetaSwitch(state.beta) { onUpdate(UpdateAction.SetBeta(it)) }
            }
        }
    }
}

/**
 * La versión nueva (031, AJU-01): su número a 22 sp, las novedades y un solo botón, el de bajarla. Sale encima de todo en
 * Ajustes y en la página «Versión», solo cuando la hay.
 */
@Composable
internal fun NewVersionCard(release: AppRelease, download: DownloadState, onUpdate: (UpdateAction) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .testTag("update_new")
            .translucent(SettingsCardShape)
            .padding(start = SettingsInset, end = SettingsInset, top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { Available(release, download, onUpdate) }
}

/**
 * «Al día · 1.1.0» y cuándo se comprobó, con «Buscar ahora» a la derecha (024); sin comprobar o sin poder, lo mismo con
 * su frase. La versión de desarrollo solo dice que no se actualiza.
 */
@Composable
private fun StatusLine(state: UpdateState, now: Long, zone: ZoneId, onUpdate: (UpdateAction) -> Unit) {
    val checked = state.lastCheck.takeIf { it > 0 }?.let { whenText(it, now, zone) }
    val (title, detail, tag) = when {
        !state.enabled -> Triple(
            stringResource(R.string.update_line_dev, state.installedName),
            stringResource(R.string.update_dev),
            "update_dev",
        )
        state.available != null -> Triple(
            stringResource(R.string.update_line_installed, state.installedName),
            stringResource(R.string.update_checked_at, checked.orEmpty()),
            "update_installed",
        )
        state.lastCheck <= 0 -> Triple(
            stringResource(R.string.update_line_never, state.installedName),
            stringResource(R.string.update_never),
            "update_never",
        )
        state.lastFailure != null -> Triple(
            stringResource(R.string.update_line_failed, state.installedName),
            stringResource(R.string.update_failed_hint, checked.orEmpty()),
            "update_failed",
        )
        else -> Triple(
            stringResource(R.string.update_line_current, state.installedName),
            stringResource(R.string.update_checked_at, checked.orEmpty()),
            "update_current",
        )
    }
    val line = @Composable { modifier: Modifier ->
        Column(modifier.testTag(tag).semantics(mergeDescendants = true) {}) {
            Text(title, color = Color.White, style = sceneText(CristalType.bodyLarge.merge(Tabular)), modifier = Modifier.testTag("update_line"))
            Text(detail, color = OnScreen.Secondary, style = sceneText(CristalType.bodyMedium))
        }
    }
    // Con letra grande el botón se comería el texto: baja a su propia línea (031).
    if (stacksLabels()) {
        line(Modifier.fillMaxWidth())
        if (state.enabled) CheckButton(state.checking, onUpdate, Modifier.fillMaxWidth())
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            line(Modifier.weight(1f))
            if (state.enabled) CheckButton(state.checking, onUpdate, Modifier.width(IntrinsicSize.Max))
        }
    }
}

/** «Buscar ahora»; mientras busca, apagado, con «Buscando…» y la rueda (024: antes parecía que se podía volver a tocar). */
@Composable
private fun CheckButton(checking: Boolean, onUpdate: (UpdateAction) -> Unit, modifier: Modifier) {
    Box(modifier.testTag("update_check_now"), contentAlignment = Alignment.Center) {
        GlassButton(
            text = stringResource(if (checking) R.string.update_checking_short else R.string.update_check_now),
            onClick = { if (!checking) onUpdate(UpdateAction.CheckNow) },
            enabled = !checking,
        )
        if (checking) {
            CircularProgressIndicator(
                Modifier.align(Alignment.CenterStart).padding(start = 14.dp).size(14.dp).testTag("update_checking"),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        }
    }
}

@Composable
private fun Available(release: AppRelease, download: DownloadState, onUpdate: (UpdateAction) -> Unit) {
    val uri = LocalUriHandler.current
    Column(Modifier.testTag("update_available"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.semantics(mergeDescendants = true) { heading() }.testTag("update_new_title")) {
            Text(
                stringResource(if (release.prerelease) R.string.update_new_beta else R.string.update_new),
                color = OnScreen.Secondary,
                style = sceneText(CristalType.titleSmall),
            )
            Text(release.versionName, color = Color.White, style = sceneText(CristalType.titleLarge.merge(Tabular)))
        }
        val notes = plainNotes(release.notes)
        if (notes.isNotEmpty()) {
            Text(
                notes,
                color = OnScreen.Secondary,
                style = sceneText(CristalType.bodyMedium),
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("update_notes"),
            )
        }
        if (release.pageUrl.startsWith("https://")) {
            ExternalLink(stringResource(R.string.update_notes_link), "update_notes_link") { runCatching { uri.openUri(release.pageUrl) } }
        }
    }
    when (download) {
        DownloadState.Idle -> WhiteButton(
            stringResource(R.string.update_download, megabytes(release.apkSize)),
            { onUpdate(UpdateAction.Download) },
            Modifier.testTag("update_download"),
        )
        is DownloadState.Downloading -> Column(Modifier.testTag("update_downloading"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.update_downloading, megabytes(download.done), megabytes(download.total.takeIf { it > 0 } ?: release.apkSize)),
                color = Color.White,
                style = sceneText(CristalType.bodyMedium.merge(Tabular)),
            )
            ProgressBar(download.fraction ?: 0f)
        }
        DownloadState.Verifying -> Text(
            stringResource(R.string.update_verifying),
            color = Color.White,
            style = sceneText(CristalType.bodyMedium),
            modifier = Modifier.testTag("update_verifying").padding(vertical = 12.dp),
        )
        is DownloadState.Ready -> WhiteButton(stringResource(R.string.update_install), { onUpdate(UpdateAction.Install) }, Modifier.testTag("update_install"))
        is DownloadState.NeedsPermission -> {
            Hint(stringResource(R.string.update_permission), "update_permission")
            WhiteButton(stringResource(R.string.update_install), { onUpdate(UpdateAction.Install) }, Modifier.testTag("update_install"))
        }
        is DownloadState.Installing -> {
            Hint(stringResource(R.string.update_installing), "update_installing")
            GlassButton(stringResource(R.string.update_install), { onUpdate(UpdateAction.Install) }, Modifier.testTag("update_install"))
        }
        // 024: una versión sin `digest` de GitHub ni se baja (no hay con qué comprobarla): decirlo así, sin «Volver a
        // intentarlo», que daría lo mismo. Antes salía «El fichero bajado no es…» sin haber bajado nada.
        is DownloadState.Failed -> if (download.problem == ApkProblem.DIGEST && release.sha256 == null) {
            Problem(stringResource(R.string.update_no_digest), "update_error")
        } else {
            Problem(stringResource(if (download.problem == ApkProblem.DOWNLOAD) R.string.update_download_failed else R.string.update_invalid), "update_error")
            WhiteButton(stringResource(R.string.update_retry), { onUpdate(UpdateAction.Retry) }, Modifier.testTag("update_retry"))
        }
        DownloadState.InstallFailed -> {
            Problem(stringResource(R.string.update_install_failed), "update_error")
            WhiteButton(stringResource(R.string.update_retry), { onUpdate(UpdateAction.Retry) }, Modifier.testTag("update_retry"))
        }
    }
}

@Composable
private fun Hint(text: String, tag: String) {
    Text(text, color = OnScreen.Secondary, style = sceneText(CristalType.bodyMedium), modifier = Modifier.testTag(tag))
}

/** Un fallo de la bajada: blanco con el icono de aviso, sin rojo (el rojo es de los avisos de AEMET). */
@Composable
private fun Problem(text: String, tag: String) {
    // TalkBack lo dice al aparecer: llega sin que nadie lo pida, cuando falla la bajada o la comprobación.
    Row(Modifier.testTag(tag).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Image(painterResource(R.drawable.ic_wx_warning), contentDescription = null, Modifier.padding(top = 2.dp).size(16.dp))
        Text(text, color = Color.White, style = sceneText(CristalType.bodyMedium))
    }
}

@Composable
private fun ProgressBar(fraction: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .progressSemantics(fraction.coerceIn(0f, 1f))
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color.White.copy(alpha = 0.18f)),
    ) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).background(OnSky.Control))
    }
}

@Composable
private fun BetaSwitch(on: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag("update_beta")
            .toggleable(value = on, role = Role.Switch, onValueChange = onToggle)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.update_beta), color = Color.White, style = sceneText(CristalType.titleSmall))
            Text(stringResource(R.string.update_beta_hint), color = OnScreen.Secondary, style = sceneText(CristalType.bodyMedium))
        }
        CristalSwitch(on)
    }
}

/** «8,6 MB» (un decimal, coma). */
internal fun megabytes(bytes: Long): String = String.format(Locale.forLanguageTag("es-ES"), "%.1f MB", bytes / 1_000_000.0)

/**
 * Las notas de GitHub vienen en Markdown: se enseñan como texto, sin almohadillas de título, con viñetas «•» y sin
 * asteriscos ni comillas invertidas.
 */
internal fun plainNotes(markdown: String): String =
    markdown.lineSequence()
        .map { it.trimEnd() }
        .map { line ->
            line.replace(Regex("""^\s*#{1,6}\s*"""), "")
                .replace(Regex("""^(\s*)[-*+]\s+"""), "$1• ")
                .replace("**", "")
                .replace("`", "")
        }
        .joinToString("\n")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()
