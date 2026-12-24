package com.trastealabs.tiempo.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.data.MorningMark
import com.trastealabs.tiempo.data.RefreshLogEntry
import com.trastealabs.tiempo.domain.DEFAULT_MORNING_MINUTE
import com.trastealabs.tiempo.domain.clockOf
import com.trastealabs.tiempo.domain.whenText
import com.trastealabs.tiempo.ui.glass.GlassButton
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.theme.OnScreen
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.CristalColors
import com.trastealabs.tiempo.ui.theme.cristalSwitchColors
import com.trastealabs.tiempo.ui.theme.cristalTimePickerColors
import com.trastealabs.tiempo.ui.theme.Tabular
import java.time.ZoneId

/**
 * Lo que enseña «Parte de la mañana» en Ajustes (018 P2). [denied]: está encendida pero el sistema no deja avisar
 * (permiso negado o quitado en los ajustes del móvil). [last] y [lastAt]: el último aviso enviado, del registro.
 */
data class MorningPanel(
    val enabled: Boolean = false,
    val minuteOfDay: Int = DEFAULT_MORNING_MINUTE,
    val denied: Boolean = false,
    val last: MorningMark? = null,
    val lastAt: Long? = null,
)

/**
 * El panel a partir de los ajustes, del permiso del sistema y del registro: encendida sin permiso es [MorningPanel.denied];
 * «la última vez» es la línea de aviso más reciente (la que lleva [RefreshLogEntry.morning]), no un refresco.
 */
fun morningPanelOf(enabled: Boolean, minuteOfDay: Int, allowed: Boolean, entries: List<RefreshLogEntry>): MorningPanel {
    val last = entries.lastOrNull { it.morning != null }
    return MorningPanel(enabled, minuteOfDay, denied = enabled && !allowed, last = last?.morning, lastAt = last?.at)
}

/** El permiso de notificaciones: se mira y se pide desde la sección; los tests ponen el suyo. */
interface NotificationPermission {
    fun granted(): Boolean

    /** Pide el permiso; [onResult] con lo que respondió el usuario (o el sistema, si ya no deja preguntar). */
    fun request(onResult: (Boolean) -> Unit)
}

@Composable
fun rememberNotificationPermission(): NotificationPermission {
    val context = LocalContext.current
    val pending = remember { arrayOfNulls<(Boolean) -> Unit>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        pending[0]?.invoke(ok)
        pending[0] = null
    }
    return remember(context, launcher) {
        object : NotificationPermission {
            // Antes de Android 13 no hay permiso que pedir: las notificaciones están permitidas.
            override fun granted() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

            override fun request(onResult: (Boolean) -> Unit) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return onResult(true)
                pending[0] = onResult
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

private val Warn = Color(0xFFF4C20D)

/** «07:30»: la misma forma que el resto de la app (024, `clockOf`). */
internal fun morningClock(minuteOfDay: Int): String = clockOf(minuteOfDay)

/** Los ajustes de notificaciones de Tiempo en el móvil (024): de ahí vuelve con el permiso dado o no. */
private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

/**
 * «Parte de la mañana» (018 P2, H13; 031 una fila de Ajustes): el interruptor y, solo encendida, la fila de la hora con la
 * última vez que avisó. Encender pide el permiso; si se niega, el interruptor queda apagado y sale cómo darlo. Va dentro de
 * la tarjeta de Ajustes: no pinta la suya.
 */
@Composable
fun MorningSection(
    state: MorningPanel,
    now: Long,
    zone: ZoneId,
    onToggle: (Boolean) -> Unit,
    onTime: (Int) -> Unit,
    permission: NotificationPermission = rememberNotificationPermission(),
) {
    var deniedHere by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // 024: al volver de los ajustes del móvil con el permiso dado, el aviso de «Sin permiso» se va sin tocar nada.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, permission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && deniedHere && permission.granted()) deniedHere = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val on = state.enabled && !state.denied
    val time = morningClock(state.minuteOfDay)
    Column(Modifier.fillMaxWidth().testTag("morning_card")) {
        SettingsRowContent(
            R.drawable.ic_wx_twilight,
            stringResource(R.string.morning_title_section),
            if (on) stringResource(R.string.morning_on, time) else stringResource(R.string.morning_switch_hint),
            Modifier
                .testTag("morning_switch")
                .toggleable(value = on, role = Role.Switch) { want ->
                    when {
                        !want -> {
                            deniedHere = false
                            onToggle(false)
                        }
                        permission.granted() -> {
                            deniedHere = false
                            onToggle(true)
                        }
                        else -> permission.request { ok ->
                            deniedHere = !ok
                            // Encendida en los ajustes pero sin permiso: si no lo da, se apaga y no queda un estado oculto.
                            if (ok) onToggle(true) else if (state.enabled) onToggle(false)
                        }
                    }
                },
            trailing = { CristalSwitch(on) },
        )
        // La hora, solo con el parte encendido (031): apagado no hay nada que elegir.
        if (on) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("morning_time_row")
                    .clickable(role = Role.Button) { picking = true }
                    .padding(start = SettingsInset + 40.dp, end = SettingsInset, top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.morning_time), color = OnScreen.Text, style = sceneText(CristalType.titleSmall))
                    if (state.lastAt != null && state.last != null) {
                        Text(
                            lastText(state.lastAt, state.last, now, zone),
                            color = OnScreen.Secondary,
                            style = sceneText(CristalType.bodySmall),
                            modifier = Modifier.testTag("morning_last"),
                        )
                    }
                }
                Text(
                    time,
                    color = OnScreen.Text,
                    style = sceneText(CristalType.titleLarge.merge(Tabular)),
                    modifier = Modifier.testTag("morning_time_value"),
                )
            }
        }
        if (deniedHere || state.denied) {
            Column(
                Modifier
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.testTag("morning_denied"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(painterResource(R.drawable.ic_wx_warning), null, Modifier.size(20.dp), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Warn))
                    Text(stringResource(R.string.morning_denied), color = Color.White, style = sceneText(CristalType.bodyMedium))
                }
                GlassButton(
                    stringResource(R.string.morning_open_settings),
                    { openNotificationSettings(context) },
                    Modifier.testTag("morning_open_settings"),
                )
            }
        }
    }
    if (picking) {
        TimeDialog(
            minuteOfDay = state.minuteOfDay,
            onDismiss = { picking = false },
            onConfirm = {
                picking = false
                onTime(it)
            },
        )
    }
}

/** El interruptor de Cristal, con la marca dentro cuando está encendido; lo toca su fila. */
@Composable
internal fun CristalSwitch(on: Boolean) {
    Switch(
        checked = on,
        onCheckedChange = null,
        thumbContent = if (on) {
            { Icon(painterResource(R.drawable.ic_wx_check), null, Modifier.size(16.dp)) }
        } else {
            null
        },
        colors = cristalSwitchColors(),
    )
}

/** «Última vez hoy a las 07:30, con reglas» (024: el cuándo con `whenText`, como en el resto de Ajustes). */
@Composable
private fun lastText(at: Long, mark: MorningMark, now: Long, zone: ZoneId): String {
    val how = stringResource(if (mark.withAi) R.string.morning_last_ai else R.string.morning_last_rules)
    return stringResource(R.string.morning_last, whenText(at, now, zone), how)
}

/** El `TimePicker` de M3 en 24 h, en su diálogo, con «Dejar como está» y «Poner hora» (020: botones con verbo). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(minuteOfDay: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val picker = rememberTimePickerState(initialHour = minuteOfDay / 60, initialMinute = minuteOfDay % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("morning_time_dialog"),
        containerColor = CristalColors.DialogSurface,
        textContentColor = Color.White,
        text = { TimePicker(picker, colors = cristalTimePickerColors()) },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.morning_time_cancel)) } },
        confirmButton = {
            TextButton(onClick = { onConfirm(picker.hour * 60 + picker.minute) }) { Text(stringResource(R.string.morning_time_ok)) }
        },
    )
}
