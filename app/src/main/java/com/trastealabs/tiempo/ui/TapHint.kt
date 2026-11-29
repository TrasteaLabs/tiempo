package com.trastealabs.tiempo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.ui.theme.OnSky

/**
 * 024: la señal común de «esto se toca», la › de las franjas de aviso. La llevan todas las tarjetas que abren algo (24 horas,
 * viento, humedad, sol y luna, aire, polen y, en el día, viento y humedad) y ninguna de las que no. Es adorno: TalkBack ya
 * dice «botón» y lo que abre.
 */
@Composable
fun TapHint(modifier: Modifier = Modifier, tint: Color = OnSky.Secondary, size: Dp = 18.dp) {
    Image(
        painterResource(R.drawable.ic_wx_expand),
        contentDescription = null,
        modifier = modifier.testTag("tap_hint").size(size).rotate(-90f),
        colorFilter = ColorFilter.tint(tint),
    )
}
