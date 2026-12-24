package com.trastealabs.tiempo.ui.glass

import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import com.trastealabs.tiempo.ui.theme.CristalRippleInk
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.WhiteInk
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Texto de los botones (`.btn` de la maqueta), sin la sombra de la escena. */
private val ButtonText = CristalType.labelLargeBig

/**
 * Botón blanco a todo el ancho («Dar permiso», «Reintentar», «Abrir ajustes»): `Button` de M3, cambia de forma al pulsar.
 * 031: los dos botones de la casa miden 48 dp como poco. Con [wide] en `false`, lo que mida su texto (en un diálogo).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WhiteButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, wide: Boolean = true) {
    // Sobre blanco la onda es de tinta.
    CompositionLocalProvider(LocalRippleConfiguration provides CristalRippleInk) {
        Button(
            onClick = onClick,
            modifier = modifier.then(if (wide) Modifier.fillMaxWidth() else Modifier).heightIn(min = ButtonHeight).testTag("white_button"),
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Ink),
            contentPadding = if (wide) ButtonPadding else PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(text = text, style = ButtonText)
        }
    }
}

/**
 * Botón de cristal a todo el ancho («Cerrar», «Ahora no»), sobre una tarjeta o una hoja oscura. 031: relleno plano, blanco al
 * 14 %, y borde al 24 %, los dos del propio botón: pintados por fuera, a la medida de la zona táctil, salía un borde doble.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GlassButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val fill = Color.White.copy(alpha = 0.14f)
    Button(
        onClick = onClick,
        // 024: desactivado («Buscando…») se lee en secundario y no responde; el borde y el relleno se quedan.
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = ButtonHeight).testTag("glass_button"),
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.buttonColors(
            containerColor = fill,
            contentColor = Color.White,
            disabledContainerColor = fill,
            disabledContentColor = com.trastealabs.tiempo.ui.theme.OnScreen.Secondary,
        ),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (enabled) 0.24f else 0.14f)),
        contentPadding = ButtonPadding,
    ) {
        Text(text = text, style = ButtonText)
    }
}

/** Botón de texto (`Ahora no`, `Borrar`, `Terminar`): sin relleno, con 48 dp de zona. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, said: String = text) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = ButtonHeight).semantics { contentDescription = said },
        colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(text, style = CristalType.labelLarge)
    }
}

private val ButtonHeight = 48.dp
private val ButtonPadding = PaddingValues(12.dp)
private val Ink: Color
    @Composable get() = WhiteInk
