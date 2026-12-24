// Generado por tools/build_skies.py: no se edita a mano. Para cambiarlo, cambia la tabla del script y vuelve a
// ejecutarlo.
package com.trastealabs.tiempo.ui.scene

import com.trastealabs.tiempo.domain.SkyPhoto

/**
 * Cómo se lee el texto blanco sobre cada foto (009, H5), medido por el script como `solveGlass` de la maqueta.
 * [ink]: la tinta de los velos de la foto (030). [glassTint]: el centro del velo de las tarjetas; por debajo de
 * `FROST_BELOW` (noche y tormenta) no se usa: llevan el cristal de Ajustes.
 * [headerVeil]: alfa del velo de lectura de la cabecera, 0 si no hace falta.
 * [cardContrast]: el del texto secundario (80 %) en el punto más claro de las tarjetas (de noche y con tormenta, el
 * del blanco); [headerContrast]: el del blanco en la cabecera (≥ 4,5).
 */
data class PhotoLook(
    val glassTint: Float,
    val headerVeil: Float,
    val cardContrast: Float,
    val headerContrast: Float,
    val ink: SkyInk,
)

val PHOTO_LOOKS: Map<SkyPhoto, PhotoLook> = mapOf(
    SkyPhoto.CLEAR_COOL to PhotoLook(0.68f, 0.32f, 5.07f, 4.85f, SkyInk.SLATE),
    SkyPhoto.CLEAR_MILD to PhotoLook(0.68f, 0.42f, 4.85f, 4.77f, SkyInk.SLATE),
    SkyPhoto.CLEAR_HOT to PhotoLook(0.68f, 0.44f, 5.16f, 4.86f, SkyInk.SLATE),
    SkyPhoto.SCORCHING to PhotoLook(0.64f, 0.44f, 5.13f, 4.72f, SkyInk.PLUM),
    SkyPhoto.CLOUDS to PhotoLook(0.72f, 0.60f, 4.65f, 4.85f, SkyInk.SLATE),
    SkyPhoto.FOG to PhotoLook(0.68f, 0.50f, 4.79f, 4.91f, SkyInk.SLATE),
    SkyPhoto.RAIN to PhotoLook(0.68f, 0.12f, 6.27f, 4.77f, SkyInk.SLATE),
    SkyPhoto.STORM to PhotoLook(0.10f, 0.00f, 5.07f, 9.72f, SkyInk.NIGHT),
    SkyPhoto.SNOW to PhotoLook(0.68f, 0.48f, 4.67f, 4.91f, SkyInk.SLATE),
    SkyPhoto.GOLDEN_CLEAR to PhotoLook(0.64f, 0.40f, 4.85f, 4.73f, SkyInk.INDIGO),
    SkyPhoto.GOLDEN_CLOUDS to PhotoLook(0.64f, 0.28f, 5.06f, 4.84f, SkyInk.INDIGO),
    SkyPhoto.NIGHT_CLEAR to PhotoLook(0.00f, 0.00f, 5.13f, 17.90f, SkyInk.NIGHT),
    SkyPhoto.NIGHT_CLOUDS to PhotoLook(0.10f, 0.00f, 8.87f, 8.15f, SkyInk.NIGHT),
    SkyPhoto.NIGHT_RAIN to PhotoLook(0.10f, 0.00f, 9.93f, 13.32f, SkyInk.NIGHT),
)
