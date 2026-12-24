package com.trastealabs.tiempo.ui.scene

import androidx.compose.ui.graphics.Color

/**
 * La tinta de los velos de cada foto (030): la llevan sus tarjetas, el velo de la cabecera y de las barras, y el fondo de
 * Ajustes y Sitios, para que todo cambie a la vez. Los mismos valores que `INKS` en `tools/build_skies.py`.
 */
enum class SkyInk(val color: Color) {
    /** Pizarra azul: todo lo de día. */
    SLATE(Color(10, 28, 88)),

    /** Añil: las dos fotos doradas. */
    INDIGO(Color(26, 22, 72)),

    /** Ciruela: solo el calor fuerte. */
    PLUM(Color(52, 18, 64)),

    /** La de siempre: noche y tormenta. */
    NIGHT(Color(10, 16, 40)),
}
