package com.trastealabs.tiempo.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import com.trastealabs.tiempo.BuildConfig
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.glass.translucent
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.OnScreen
import com.trastealabs.tiempo.ui.theme.Tabular
import com.trastealabs.tiempo.update.UpdateConfig

private const val AEMET_URL = "https://www.aemet.es/"

/**
 * «Acerca de» (024; 031, AJU-03) en tres bloques: quién es (el icono grande, la versión, que sale una sola vez, y el sello),
 * los enlaces de un proyecto abierto y de dónde salen los datos, en texto y sin iconos.
 */
@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    SubScreen(stringResource(R.string.about_title), "about_screen", onBack) {
        Identity()
        Section(stringResource(R.string.about_open_title))
        Links()
        Section(stringResource(R.string.about_sources_title))
        Sources()
    }
}

/** El icono a 72 dp, «Tiempo», la versión y el sello, centrados y sin tarjeta. */
@Composable
private fun Identity() {
    val context = LocalContext.current
    val icon = remember(context) { launcherIcon(context) }
    Column(
        Modifier.fillMaxWidth().testTag("about_card").padding(start = SettingsInset, end = SettingsInset, top = 20.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) Image(icon.asImageBitmap(), null, Modifier.size(72.dp).clip(RoundedCornerShape(30)))
        Text(
            stringResource(R.string.app_name),
            color = Color.White,
            style = sceneText(CristalType.headlineSmall),
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            color = OnScreen.Secondary,
            style = sceneText(CristalType.bodyMedium.merge(Tabular)),
        )
        Text(
            stringResource(R.string.about_seal),
            color = OnScreen.Secondary,
            style = sceneText(CristalType.bodyMedium.copy(textAlign = TextAlign.Center)),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** El código, la privacidad, contar un fallo, el correo y las licencias, en filas de 56 dp como poco. */
@Composable
private fun Links() {
    Column(Modifier.fillMaxWidth().testTag("about_links").translucent(SettingsCardShape).clip(SettingsCardShape)) {
        LinkRow(R.drawable.ic_wx_code, stringResource(R.string.about_source_code), stringResource(R.string.about_source_code_detail), UpdateConfig.REPO_URL, "about_code")
        SettingsDivider()
        LinkRow(R.drawable.ic_wx_lock, stringResource(R.string.about_privacy), stringResource(R.string.about_privacy_detail), UpdateConfig.PRIVACY_URL, "about_privacy")
        SettingsDivider()
        LinkRow(R.drawable.ic_wx_chat, stringResource(R.string.about_feedback), stringResource(R.string.about_feedback_detail), UpdateConfig.NEW_ISSUE_URL, "about_feedback")
        SettingsDivider()
        // 022: el correo, como texto que se lee entero; tocar abre el correo y mantener pulsado lo copia.
        LinkRow(
            R.drawable.ic_wx_mail,
            stringResource(R.string.about_email),
            UpdateConfig.CONTACT_EMAIL,
            "mailto:${UpdateConfig.CONTACT_EMAIL}",
            "about_email",
            onLongClick = rememberCopyText(UpdateConfig.CONTACT_EMAIL),
            onLongClickLabel = stringResource(R.string.about_email_copy),
        )
        SettingsDivider()
        ThirdPartyRow()
    }
}

@Composable
private fun LinkRow(
    @DrawableRes icon: Int,
    title: String,
    detail: String,
    url: String,
    tag: String,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val uri = LocalUriHandler.current
    SettingsRowContent(
        icon, title, detail,
        Modifier.testTag(tag).combinedClickable(role = Role.Button, onLongClick = onLongClick, onLongClickLabel = onLongClickLabel) {
            // 022: si no hay app que lo abra (un móvil sin app de correo), se copia si la fila sabe copiar.
            runCatching { uri.openUri(url) }.onFailure { onLongClick?.invoke() }
        },
        height = 56.dp,
        trailing = { OpenInNew() },
    )
}

/** «Abre fuera de la app» (031): el dibujo de Material Symbols, el mismo en todos los enlaces de Ajustes. */
@Composable
internal fun OpenInNew() {
    Image(
        painterResource(R.drawable.ic_wx_open_in_new),
        null,
        Modifier.size(18.dp).testTag("open_in_new"),
        colorFilter = ColorFilter.tint(OnScreen.Secondary),
    )
}

/** «Licencias de terceros»: se despliega dentro de la tarjeta con la lista de lo que va dentro de la app. */
@Composable
private fun ThirdPartyRow() {
    var open by rememberSaveable { mutableStateOf(false) }
    // 024: TalkBack dice si la lista está desplegada o plegada y qué hace tocar.
    val state = stringResource(if (open) R.string.about_licenses_open else R.string.about_licenses_closed)
    val action = stringResource(if (open) R.string.about_licenses_fold else R.string.about_licenses_unfold)
    // Sin icono delante: su texto empieza donde el de las demás filas.
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag("about_licenses")
            .clickable(role = Role.Button, onClickLabel = action) { open = !open }
            .semantics { stateDescription = state }
            .padding(start = SettingsInset + 40.dp, end = SettingsInset, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.about_licenses), color = Color.White, style = sceneText(CristalType.titleMedium), modifier = Modifier.weight(1f))
        Image(
            painterResource(R.drawable.ic_wx_expand),
            null,
            Modifier.size(24.dp).rotate(if (open) 180f else 0f),
            colorFilter = ColorFilter.tint(OnScreen.Secondary),
        )
    }
    if (open) {
        Column(
            Modifier.padding(start = SettingsInset + 40.dp, end = SettingsInset, bottom = 16.dp).testTag("about_licenses_list"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            THIRD_PARTY.filter { it.shipped }.forEach {
                Text(
                    stringResource(R.string.about_license_line, it.name, it.license),
                    color = OnScreen.Secondary,
                    style = sceneText(CristalType.bodySmall),
                )
            }
        }
    }
}

/**
 * De dónde sale cada cosa, a dos columnas. 021: las atribuciones que piden Open-Meteo (enlace junto a los datos, CC BY 4.0)
 * y AEMET (nota legal: servicio con valor añadido, «información elaborada utilizando, entre otras…», sin dar a entender que
 * la patrocina), esta al pie y entera.
 */
@Composable
private fun Sources() {
    Column(Modifier.fillMaxWidth().testTag("about_sources").translucent(SettingsCardShape).clip(SettingsCardShape).padding(top = 8.dp, bottom = 16.dp)) {
        SourceRow(stringResource(R.string.about_weather), stringResource(R.string.about_openmeteo), OPEN_METEO_URL, "about_openmeteo")
        SourceRow(stringResource(R.string.about_warnings), stringResource(R.string.about_aemet_name), AEMET_URL, "about_aemet")
        SourceRow(stringResource(R.string.about_air_label), stringResource(R.string.about_air))
        SourceRow(stringResource(R.string.about_places_label), stringResource(R.string.about_places))
        SourceRow(stringResource(R.string.about_moon_label), stringResource(R.string.about_moon))
        SourceRow(stringResource(R.string.about_font_label), stringResource(R.string.about_font))
        Text(
            stringResource(R.string.about_aemet),
            color = OnScreen.Secondary,
            style = sceneText(CristalType.bodySmall),
            modifier = Modifier.padding(start = SettingsInset, end = SettingsInset, top = 8.dp).testTag("about_aemet_legal"),
        )
    }
}

@Composable
private fun SourceRow(label: String, value: String, url: String? = null, tag: String? = null) {
    val uri = LocalUriHandler.current
    val row = Modifier
        .fillMaxWidth()
        .then(if (tag != null) Modifier.testTag(tag) else Modifier)
        .then(
            if (url != null) {
                Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { runCatching { uri.openUri(url) } }
            } else {
                Modifier.semantics(mergeDescendants = true) {}
            },
        )
        .padding(horizontal = SettingsInset, vertical = 6.dp)
    Row(row, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val name = @Composable { modifier: Modifier ->
            Text(label, color = OnScreen.Secondary, style = sceneText(CristalType.bodyMedium), modifier = modifier)
        }
        val said = @Composable { modifier: Modifier ->
            Text(value, color = Color.White, style = sceneText(CristalType.bodyMedium), modifier = modifier)
        }
        // PLAT-02: con letra grande, la etiqueta va encima del valor.
        if (stacksLabels()) {
            Column(Modifier.weight(1f)) {
                name(Modifier)
                said(Modifier)
            }
        } else {
            name(Modifier.width(96.dp))
            said(Modifier.weight(1f))
        }
        if (url != null) OpenInNew()
    }
}

/** Copia [text] al portapapeles. Android 13+ ya enseña su propio aviso de «copiado»; en el 12, un aviso nuestro. */
@Composable
private fun rememberCopyText(text: String): () -> Unit {
    val context = LocalContext.current
    val copied = stringResource(R.string.about_email_copied)
    return remember(context, text, copied) {
        {
            val ok = runCatching {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(text, text))
            }.isSuccess
            if (ok && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

/** El icono del lanzador (adaptativo) como bitmap a 72 dp de los móviles más densos; `null` si el sistema no lo da. */
private fun launcherIcon(context: Context): Bitmap? = runCatching {
    ResourcesCompat.getDrawable(context.resources, R.mipmap.ic_launcher, context.theme)?.toBitmap(288, 288)
}.getOrNull()
