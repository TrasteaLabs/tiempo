package com.trastealabs.tiempo.ui.theme

import androidx.compose.ui.unit.em
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.trastealabs.tiempo.R
import kotlin.math.roundToInt

/**
 * Colores que van encima de cualquier cielo (diseño B): la principal, su cabecera y sus tarjetas, y la franja de la foto
 * de la ventana del día.
 *
 * Niveles de texto (019, Cristal 1.4): medidos con `tools/medir_niveles.py` sobre el punto más claro de las 14 fotos con
 * su velo, y vigilados por `TextLevelsTest`. Aquí no hay sitio para bajar: la cabecera pide 0,97, así que los tres son
 * blanco pleno y la jerarquía sale del tamaño y del peso de la letra, no del gris. Ningún texto lleva un
 * alfa escrito a mano fuera de este fichero (`TextLevelsTest`).
 */
object OnSky {
    /** Principal: cifras, títulos, el texto que se lee primero. */
    val Text = Color.White

    /** Secundario: lo que acompaña (sensación, máximas y mínimas, etiquetas de las horas). Medido: blanco pleno. */
    val Secondary = Color.White

    /** Terciario: lo que se lee el último (horas pasadas, notas). Medido: blanco pleno; lo atenuado se dibuja, no se escribe. */
    val Tertiary = Color.White

    /** Asa de las hojas, bordes de casillas y pistas de interruptores: no es texto (3:1 basta). */
    val Control = Color.White.copy(alpha = 0.4f)
    val Line = Color.White.copy(alpha = 0.25f)
    val Card = Color.White.copy(alpha = 0.15f)
    val CardBorder = Color.White.copy(alpha = 0.18f)
    val Temperature = Color(0xFFFFD27A)
    val Rain = Color(0xFFA8D4FF)
}

/**
 * Texto dentro de las tarjetas de la principal (030). Con el velo de color de cada foto (`SkyInk`) cabe un segundo nivel:
 * el 80 % llega a 4,5:1 en el punto más claro de las 14. Solo para lo que acompaña a una cifra: horas, mínimas, mm, % y
 * detalles de las fichas. Las frases y los títulos, siempre en [Text]. Fuera de las tarjetas no vale: la cabecera es [OnSky].
 */
object OnCard {
    val Text = Color.White
    val Secondary = Color.White.copy(alpha = 0.80f)
}

/**
 * Texto de las postales de Sitios (031), sobre el color de su tiempo o la foto con su velo. El peor punto (la nieve y el
 * calor de 30 a 37°) pide 0,92 para llegar a 4,5: lo fija `PostalToneTest`.
 */
object OnPostal {
    val Text = Color.White
    val Secondary = Color.White.copy(alpha = 0.92f)
}

/**
 * Texto de Ajustes y Sitios (019): sobre la foto desenfocada con su velo (`ScreenLook.sceneVeil`), sobre las tarjetas y
 * campos de encima y sobre las postales. Medido: el peor punto pide 0,81 (postal), así que el secundario va al 85 %.
 */
object OnScreen {
    val Text = Color.White
    val Secondary = Color.White.copy(alpha = 0.85f)

    /** Lo que se lee el último y el texto de ayuda de los campos: el mismo 85 %, no hay sitio para más. */
    val Tertiary = Color.White.copy(alpha = 0.85f)
    val Hint = Color.White.copy(alpha = 0.85f)
}

/**
 * Texto de las superficies opacas (019): hojas y ventana del día (`CristalColors.SheetSurface`), sus tarjetas y paneles
 * (blanco del 7 al 14 % encima) y el diálogo. Medido contra el panel más claro (blanco al 14 %): 0,62 da 5,4:1.
 */
object OnSheet {
    val Text = Color.White
    val Secondary = Color.White.copy(alpha = 0.78f)
    val Tertiary = Color.White.copy(alpha = 0.62f)
    val Hint = Color.White.copy(alpha = 0.62f)
}

/** Cifras de anchura fija, para que no bailen al cambiar. */
val Tabular = TextStyle(fontFeatureSettings = "tnum")

/** Google Sans Flex: cinco ficheros fijos, uno por peso de Cristal 1.2 (§4: 300, 400, 500, 600 y 700). */
val SansFlex = FontFamily(
    Font(R.font.google_sans_flex_300, FontWeight.Light),
    Font(R.font.google_sans_flex_400, FontWeight.Normal),
    Font(R.font.google_sans_flex_500, FontWeight.Medium),
    Font(R.font.google_sans_flex_600, FontWeight.SemiBold),
    Font(R.font.google_sans_flex_700, FontWeight.Bold),
)

/** [tracking]: el espaciado en em; las cifras grandes van más juntas (030): −0,02 desde 36 sp y −0,03 la de 112. */
private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = SansFlex,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = if (tracking == 0.0) 0.sp else tracking.em,
)

/** Cristal 1.2 §4: la escala de Material 3. Todo texto de la app sale de aquí. */
object CristalType {
    val displayLarge = style(57, 64, FontWeight.Light, tracking = -0.02)
    val displayMedium = style(45, 52, FontWeight.Normal, tracking = -0.02)
    val displaySmall = style(36, 44, FontWeight.Normal, tracking = -0.02)
    val headlineLarge = style(32, 40, FontWeight.Bold)
    val headlineMedium = style(28, 36, FontWeight.Bold)
    val headlineSmall = style(24, 32, FontWeight.Medium)
    val titleLarge = style(22, 28, FontWeight.Medium)
    val titleMedium = style(16, 24, FontWeight.SemiBold)
    val titleSmall = style(14, 20, FontWeight.Medium)
    val bodyLarge = style(16, 24, FontWeight.Normal)
    val bodyMedium = style(14, 20, FontWeight.Normal)
    val bodySmall = style(12, 16, FontWeight.Normal)
    val labelLarge = style(14, 20, FontWeight.Medium)
    val labelMedium = style(12, 16, FontWeight.Medium)
    val labelSmall = style(11, 16, FontWeight.Medium)

    /** El botón grande de §4: labelLarge a 16. */
    val labelLargeBig = style(16, 24, FontWeight.Medium)
}

/** Cifras propias de El Tiempo, fuera de la escala (decisión de diseño, 2026-11-10). */
object AppFigures {
    val mainTemp = style(112, 112, FontWeight.Light, tracking = -0.03)
    val hereTemp = style(68, 70, FontWeight.Light, tracking = -0.02)
}

val cristalTypography: Typography by lazy {
    Typography(
        displayLarge = CristalType.displayLarge,
        displayMedium = CristalType.displayMedium,
        displaySmall = CristalType.displaySmall,
        headlineLarge = CristalType.headlineLarge,
        headlineMedium = CristalType.headlineMedium,
        headlineSmall = CristalType.headlineSmall,
        titleLarge = CristalType.titleLarge,
        titleMedium = CristalType.titleMedium,
        titleSmall = CristalType.titleSmall,
        bodyLarge = CristalType.bodyLarge,
        bodyMedium = CristalType.bodyMedium,
        bodySmall = CristalType.bodySmall,
        labelLarge = CristalType.labelLarge,
        labelMedium = CristalType.labelMedium,
        labelSmall = CristalType.labelSmall,
    )
}


fun degrees(celsius: Double): String = com.trastealabs.tiempo.domain.degreesText(celsius.roundToInt())

/** «40 %» (024: el mismo formato en toda la app, `percentText`); sin dato, «–». */
fun percent(probability: Int?): String = if (probability == null) "–" else com.trastealabs.tiempo.domain.percentText(probability)

/** "0 mm", "2 mm", "1,2 mm" (`mmText`, la misma cifra que los resúmenes). */
fun millimetres(mm: Double): String = com.trastealabs.tiempo.domain.mmText(mm)
