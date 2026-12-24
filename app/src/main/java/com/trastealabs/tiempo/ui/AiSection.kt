package com.trastealabs.tiempo.ui

import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import com.trastealabs.tiempo.ui.theme.CristalRippleInk
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.trastealabs.tiempo.ui.theme.OnSky
import com.trastealabs.tiempo.ui.theme.WhiteInk
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.data.ai.AI_DAILY_ASK
import com.trastealabs.tiempo.data.ai.AiFailure
import com.trastealabs.tiempo.data.ai.AiStatus
import com.trastealabs.tiempo.data.ai.AiUsage
import com.trastealabs.tiempo.domain.AiProvider
import com.trastealabs.tiempo.domain.groupedThousands
import com.trastealabs.tiempo.ui.glass.GlassButton
import com.trastealabs.tiempo.ui.glass.WhiteButton
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.glass.translucent
import com.trastealabs.tiempo.ui.theme.OnScreen
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.Tabular
import androidx.compose.runtime.saveable.rememberSaveable
import com.trastealabs.tiempo.domain.whenText
import java.time.ZoneId

/**
 * Lo que enseña la sección «IA» de Ajustes (016 P3). La clave nunca viaja aquí: solo [hints], sus últimos caracteres.
 * `testText` es el parte de la última prueba si salió bien; si falló, el motivo está en [status].
 */
data class AiPanel(
    val provider: AiProvider = AiProvider.CLAUDE,
    val hints: Map<AiProvider, String> = emptyMap(),
    val usage: AiUsage = AiUsage(),
    val status: AiStatus? = null,
    val testing: Boolean = false,
    val testText: String? = null,
    /** 024: el proveedor del último intento ([status]); null si no se sabe. Con otro proveedor elegido no se enseña. */
    val statusProvider: AiProvider? = null,
)

/** Lo que se puede hacer en la sección. */
sealed interface AiAction {
    data class Choose(val provider: AiProvider) : AiAction

    data class SaveKey(val provider: AiProvider, val key: String) : AiAction {
        // La clave no sale en ningún texto de depuración.
        override fun toString() = "SaveKey($provider)"
    }

    data class ClearKey(val provider: AiProvider) : AiAction
    data object Test : AiAction
}

/** El nombre de cada proveedor, como sale en el selector. */
@Composable
internal fun providerName(provider: AiProvider): String = stringResource(
    when (provider) {
        AiProvider.CLAUDE -> R.string.ai_provider_claude
        AiProvider.GEMINI -> R.string.ai_provider_gemini
        AiProvider.OPENAI -> R.string.ai_provider_openai
    },
)

/** El último intento que cuenta: el del proveedor elegido; uno de antes de guardar con cuál fue (null), para el elegido. */
private fun AiPanel.shownStatus(): AiStatus? = status?.takeIf { statusProvider == null || statusProvider == provider }

/** «Claude, funciona» o «Sin clave»: la fila de Ajustes y lo primero de su página (031). */
@Composable
internal fun aiStatusText(panel: AiPanel): String {
    val name = providerName(panel.provider)
    val status = panel.shownStatus()
    return when {
        panel.hints[panel.provider] == null -> stringResource(R.string.ai_status_none)
        status == null -> stringResource(R.string.ai_status_untested, name)
        status.failure == null -> stringResource(R.string.ai_status_ok, name)
        else -> stringResource(R.string.ai_status_failed, name)
    }
}

/**
 * La página «Inteligencia artificial» de Ajustes (016 P3; 031 en su propia pantalla): cómo está, el proveedor y la clave en
 * una tarjeta, qué sale del móvil en otra y el gasto en la última. Translúcidas, sin cristal en vivo. Sin clave, delante va
 * para qué sirve y qué cuesta.
 *
 * Elegir un proveedor sin clave no lo cambia (la IA que funcionaba sigue): solo cambia lo que se configura, y pegar su
 * clave lo deja elegido. El último intento solo sale si es del proveedor elegido.
 */
@Composable
fun AiSection(panel: AiPanel, now: Long, zone: ZoneId, onAi: (AiAction) -> Unit) {
    // Lo que se configura: el elegido, salvo que se haya tocado otro aún sin clave.
    var picked by rememberSaveable(panel.provider) { mutableStateOf(panel.provider) }
    val hint = panel.hints[picked]
    val activeHint = panel.hints[panel.provider]
    var confirmClear by rememberSaveable { mutableStateOf<AiProvider?>(null) }
    val status = panel.shownStatus()
    val name = providerName(panel.provider)
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        AiCard("ai_card") {
            Column {
                Text(
                    aiStatusText(panel),
                    color = Color.White,
                    style = sceneText(CristalType.titleLarge),
                    modifier = Modifier.testTag("ai_status_line"),
                )
                status?.let { s ->
                    val at = whenText(s.at, now, zone)
                    Text(
                        text = s.failure?.let { stringResource(R.string.ai_last_failed, at, failureText(it)) }
                            ?: stringResource(R.string.ai_last_ok, at),
                        color = OnScreen.Secondary,
                        style = sceneText(CristalType.bodyMedium),
                        modifier = Modifier.padding(top = 4.dp).testTag("ai_status"),
                    )
                }
            }
            if (activeHint == null) {
                Text(
                    stringResource(R.string.ai_intro),
                    color = OnScreen.Secondary,
                    style = sceneText(CristalType.bodyMedium),
                    modifier = Modifier.testTag("ai_intro"),
                )
            }
            Text(
                stringResource(R.string.ai_provider_label),
                color = OnScreen.Text,
                style = sceneText(CristalType.titleSmall),
                modifier = Modifier.padding(top = 4.dp),
            )
            ProviderPicker(picked) { chosen ->
                picked = chosen
                // Solo cambia de verdad si ese ya tiene clave (o si no funciona ninguno): si no, la IA de antes sigue
                // hasta que se pegue una.
                if (chosen != panel.provider && (panel.hints[chosen] != null || activeHint == null)) onAi(AiAction.Choose(chosen))
            }
            if (picked != panel.provider && hint == null && activeHint != null) {
                Text(
                    stringResource(R.string.ai_pending_provider, providerName(picked), name),
                    color = OnScreen.Secondary,
                    style = sceneText(CristalType.bodyMedium),
                    modifier = Modifier.testTag("ai_pending_provider"),
                )
            }
            Text(
                stringResource(R.string.ai_key_label),
                color = OnScreen.Text,
                style = sceneText(CristalType.titleSmall),
                modifier = Modifier.padding(top = 4.dp),
            )
            if (hint != null) {
                Text(
                    stringResource(R.string.ai_key_hint_saved, hint),
                    color = Color.White,
                    style = sceneText(CristalType.bodyLarge.merge(Tabular)),
                    modifier = Modifier.testTag("ai_key_hint"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f).testTag("ai_test")) {
                        // De cristal: si ya funciona, no es lo principal de la pantalla (031).
                        GlassButton(stringResource(R.string.ai_test), { if (!panel.testing) onAi(AiAction.Test) }, enabled = !panel.testing)
                    }
                    Box(Modifier.weight(1f).testTag("ai_clear")) {
                        GlassButton(stringResource(R.string.ai_clear), { confirmClear = picked })
                    }
                }
            } else {
                KeyField(picked, onAi)
                KeyLink(picked)
            }
            // PLAT-06: el hueco está siempre, y TalkBack dice lo que aparece dentro («Probando…» o el resultado).
            Box(Modifier.fillMaxWidth().testTag("ai_test_live").semantics { liveRegion = LiveRegionMode.Polite }) {
                val said = when {
                    panel.testing -> stringResource(R.string.ai_testing) to "ai_testing"
                    panel.testText != null -> stringResource(R.string.ai_test_ok, panel.testText) to "ai_test_result"
                    else -> null
                }
                said?.let { (text, tag) ->
                    Text(text, color = Color.White, style = sceneText(CristalType.bodyMedium), modifier = Modifier.testTag(tag))
                }
            }
        }
        Section(stringResource(R.string.ai_privacy_title))
        AiCard("ai_privacy_card") {
            Text(
                stringResource(R.string.ai_privacy),
                color = OnScreen.Text,
                style = sceneText(CristalType.bodyMedium),
                modifier = Modifier.testTag("ai_privacy"),
            )
        }
        Section(stringResource(R.string.ai_usage_title))
        AiCard("ai_usage_card") {
            val used = panel.usage.at(now, zone)
            // 024: hoy cuenta lo mismo que el mes (también las preguntas), y «1 llamada» en singular.
            val today = used.dayHere + used.daySaved + used.dayAsk
            Text(
                stringResource(
                    R.string.ai_usage_today,
                    pluralStringResource(R.plurals.ai_calls, today, groupedThousands(today.toLong())),
                    pluralStringResource(R.plurals.ai_usage_asks, used.dayAsk, used.dayAsk, AI_DAILY_ASK),
                ),
                color = Color.White,
                style = sceneText(CristalType.bodyMedium.merge(Tabular)),
                modifier = Modifier.testTag("ai_usage_today"),
            )
            Text(
                stringResource(
                    R.string.ai_usage_month,
                    pluralStringResource(R.plurals.ai_calls, used.monthCalls, groupedThousands(used.monthCalls.toLong())),
                    groupedThousands(used.monthInputTokens + used.monthOutputTokens),
                ),
                color = Color.White,
                style = sceneText(CristalType.bodyMedium.merge(Tabular)),
                modifier = Modifier.testTag("ai_usage_month"),
            )
        }
    }
    confirmClear?.let { provider ->
        ConfirmSheet(
            title = stringResource(R.string.ai_clear_title, providerName(provider)),
            body = stringResource(R.string.ai_clear_body),
            confirmText = stringResource(R.string.ai_clear),
            onDismiss = { confirmClear = null },
            onConfirm = { onAi(AiAction.ClearKey(provider)) },
            tag = "ai_clear_sheet",
        )
    }
}

@Composable
private fun AiCard(tag: String, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().testTag(tag).translucent(SettingsCardShape).padding(SettingsInset),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    content = content,
)

@Composable
private fun failureText(failure: AiFailure): String = stringResource(
    when (failure) {
        AiFailure.NO_KEY -> R.string.ai_failure_no_key
        AiFailure.BAD_KEY -> R.string.ai_failure_bad_key
        AiFailure.NO_CREDIT -> R.string.ai_failure_no_credit
        AiFailure.RATE_LIMIT -> R.string.ai_failure_rate_limit
        AiFailure.OFFLINE -> R.string.ai_failure_offline
        AiFailure.PROVIDER -> R.string.ai_failure_provider
        AiFailure.BAD_REPLY -> R.string.ai_failure_bad_reply
        AiFailure.TIMEOUT -> R.string.ai_failure_timeout
    },
)

/**
 * El proveedor (020): el botón segmentado de M3, un tercio para cada uno. El elegido en blanco con la tinta del tema, el
 * resto como los demás controles; sin la marca de elegido de M3, para que el ancho no salte.
 */
@Composable
private fun ProviderPicker(chosen: AiProvider, onChoose: (AiProvider) -> Unit) {
    val colors = SegmentedButtonDefaults.colors(
        activeContainerColor = Color.White,
        activeContentColor = WhiteInk,
        activeBorderColor = Color.White,
        inactiveContainerColor = Color.White.copy(alpha = 0.16f),
        inactiveContentColor = Color.White,
        inactiveBorderColor = OnSky.Control,
    )
    val providers = AiProvider.entries
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().testTag("ai_provider")) {
        providers.forEachIndexed { i, provider ->
            val name = providerName(provider)
            // Sobre el blanco del elegido, la onda es de tinta.
            val ripple = if (provider == chosen) CristalRippleInk else LocalRippleConfiguration.current
            CompositionLocalProvider(LocalRippleConfiguration provides ripple) {
                SegmentedButton(
                    selected = provider == chosen,
                    onClick = { onChoose(provider) },
                    shape = SegmentedButtonDefaults.itemShape(i, providers.size),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("ai_provider_${provider.name}"),
                    colors = colors,
                    icon = {},
                ) {
                    // A letra muy grande en un móvil estrecho no cabe entero: puntos suspensivos, no media palabra.
                    Text(name, style = CristalType.titleSmall, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** 021: dónde saca cada proveedor sus claves de API (la página de claves de su consola). */
internal fun keyPageUrl(provider: AiProvider): String = when (provider) {
    AiProvider.CLAUDE -> "https://console.anthropic.com/settings/keys"
    AiProvider.GEMINI -> "https://aistudio.google.com/apikey"
    AiProvider.OPENAI -> "https://platform.openai.com/api-keys"
}

/** «Dónde sacar una clave de Claude», que abre la consola del proveedor en el navegador. */
@Composable
private fun KeyLink(provider: AiProvider) {
    val uri = LocalUriHandler.current
    ExternalLink(stringResource(R.string.ai_key_where, providerName(provider)), "ai_key_where") {
        runCatching { uri.openUri(keyPageUrl(provider)) }
    }
}

/**
 * Un enlace que abre el navegador (024): subrayado y con el dibujo de «Acerca de» ([OpenInNew]), para que se vea que es un enlace y no
 * un texto. 48 dp de alto.
 */
@Composable
internal fun ExternalLink(text: String, tag: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text,
            color = Color.White,
            style = sceneText(CristalType.labelLarge.copy(textDecoration = TextDecoration.Underline)),
            modifier = Modifier.weight(1f, fill = false),
        )
        OpenInNew()
    }
}

/** El campo de contraseña y «Guardar»: con el campo vacío no hace nada. */
@Composable
private fun KeyField(provider: AiProvider, onAi: (AiAction) -> Unit) {
    // Solo en memoria: la clave escrita no va al estado guardado de la pantalla.
    var text by remember(provider) { mutableStateOf("") }
    val style = CristalType.bodyLarge.copy(color = Color.White)
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // 024: la pista es un texto aparte; TalkBack lee la misma como etiqueta del campo.
    val fieldLabel = stringResource(R.string.ai_key_field)
    val save = {
        val key = text.trim()
        if (key.isNotEmpty()) {
            // No se vacía el campo: si guardar falla, lo pegado sigue ahí. Al guardarse, aparece la pista y
            // este campo sale de pantalla (y con él el texto).
            onAi(AiAction.SaveKey(provider, key))
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (text.isEmpty()) {
            Text(stringResource(R.string.ai_key_field), color = OnScreen.Hint, style = style)
        }
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(OnSky.Temperature),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            // «Hecho» hace lo mismo que «Guardar» y cierra el teclado.
            keyboardActions = KeyboardActions(onDone = {
                save()
                keyboard?.hide()
                focusManager.clearFocus()
            }),
            modifier = Modifier.fillMaxWidth().testTag("ai_key_field").semantics { contentDescription = fieldLabel },
        )
    }
    Box(Modifier.testTag("ai_save")) {
        WhiteButton(stringResource(R.string.ai_save), { save() })
    }
}
