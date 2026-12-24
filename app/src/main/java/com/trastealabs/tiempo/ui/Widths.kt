package com.trastealabs.tiempo.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Lo más ancho que se lee sin que cada cosa quede lejos de su texto (031, PLAT-04). Es el tope de las hojas de M3. */
internal val ContentMaxWidth = 640.dp

/** Sitios, que va en rejilla (031, TAB-01): tres columnas en una tablet apaisada. */
internal val GridMaxWidth = 1200.dp

/** Lo mínimo de una postal; con la letra grande, más. */
internal val GridColumnMin = 320.dp

/**
 * Lo que viene detrás, centrado y sin pasar de [max] (031). Va **después** de `verticalScroll`: así se puede desplazar
 * también desde los lados, que siguen siendo de la pantalla.
 */
internal fun Modifier.contentWidth(max: Dp = ContentMaxWidth): Modifier =
    fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = max).fillMaxWidth()

/** Cuántas columnas de [min] caben en [width] con [gap] entre ellas; una como poco. */
internal fun gridColumns(width: Dp, min: Dp, gap: Dp): Int = ((width + gap) / (min + gap)).toInt().coerceAtLeast(1)
