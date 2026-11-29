package com.trastealabs.tiempo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePickerColors
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/** La tinta sobre lo blanco (botón blanco, chip o pestaña elegidos, icono del interruptor): el `onPrimary` del tema (020). */
val WhiteInk: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onPrimary

/** El interruptor de la casa (020): encendido blanco sobre el gris de los controles, apagado con el pulgar de ayuda. */
@Composable
fun cristalSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = MaterialTheme.colorScheme.primary,
    checkedIconColor = WhiteInk,
    checkedTrackColor = OnSky.Control,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = OnScreen.Hint,
    uncheckedTrackColor = Color.White.copy(alpha = 0.18f),
    uncheckedBorderColor = OnSky.Control,
)

/**
 * El reloj de la hora de la mañana (024): blanco sobre la superficie del diálogo, como el resto de la app. Sin esto, el
 * `TimePicker` sacaba el morado de los contenedores de M3, que el tema no define.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun cristalTimePickerColors(): TimePickerColors = TimePickerDefaults.colors(
    containerColor = CristalColors.DialogSurface,
    clockDialColor = Color.White.copy(alpha = 0.08f),
    clockDialSelectedContentColor = WhiteInk,
    clockDialContentColor = Color.White,
    selectorColor = MaterialTheme.colorScheme.primary,
    periodSelectorBorderColor = OnSky.Control,
    periodSelectorSelectedContainerColor = MaterialTheme.colorScheme.primary,
    periodSelectorContainerColor = Color.Transparent,
    periodSelectorSelectedContentColor = WhiteInk,
    periodSelectorContentColor = Color.White,
    timeSelectorSelectedContainerColor = MaterialTheme.colorScheme.primary,
    timeSelectorContainerColor = Color.White.copy(alpha = 0.10f),
    timeSelectorSelectedContentColor = WhiteInk,
    timeSelectorContentColor = Color.White,
)
