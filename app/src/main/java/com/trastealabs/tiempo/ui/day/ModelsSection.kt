package com.trastealabs.tiempo.ui.day

import com.trastealabs.tiempo.domain.keepUnitsTogether
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.domain.DayPoint
import com.trastealabs.tiempo.domain.DayReliability
import com.trastealabs.tiempo.domain.ModelDay
import com.trastealabs.tiempo.domain.RAIN_MM_SHOWN
import com.trastealabs.tiempo.domain.acronym
import com.trastealabs.tiempo.domain.country
import com.trastealabs.tiempo.domain.dimmedModels
import com.trastealabs.tiempo.domain.modelScale
import com.trastealabs.tiempo.domain.modelSpoken
import com.trastealabs.tiempo.domain.modelsPhrase
import com.trastealabs.tiempo.domain.simulationsText
import com.trastealabs.tiempo.domain.skyOf
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.OnSheet
import com.trastealabs.tiempo.ui.theme.Tabular
import com.trastealabs.tiempo.ui.theme.WeatherIcon
import com.trastealabs.tiempo.ui.theme.degrees
import com.trastealabs.tiempo.ui.theme.millimetres
import com.trastealabs.tiempo.ui.theme.tempColor
import kotlin.math.roundToInt

/** La fila de un modelo atenuado (H9 de la 004): así los tests la ven sin mirar la opacidad. */
val ModelDimmedKey = SemanticsPropertyKey<Boolean>("ModelDimmed")
private var SemanticsPropertyReceiver.modelDimmed by ModelDimmedKey

/** Lo atenuado (019, Cristal 1.4): se apaga el dibujo (icono y punto), no el texto, que baja como mucho al terciario. */
private const val DIMMED_ALPHA = 0.36f

// Las columnas de una fila, con la letra al 100 %.
private val NameColumn = 80.dp      // «Canadiense», «Météo-France»
private val FigureColumn = 32.dp
private val MmColumn = 56.dp        // «12,5 mm»
private val IconSize = 20.dp
private val Gap = 8.dp

/** Menos que esto y la pista no compara nada: baja a una segunda línea, a todo el ancho. */
private val MinTrack = 64.dp

/**
 * «Modelos», la última sección de la página del día (030; antes, un marcador y nueve fichas): lo que dicen en una frase y,
 * debajo, una fila por modelo que llega a ese día con su máxima como un punto en una escala común, del color de su
 * temperatura. La raya vertical es la máxima de la previsión que se ve en la app ([shown]): el que se aparta se ve
 * apartado, y además va apagado. Hoy, nunca por debajo de [nowC], como en la franja. Al pie, las simulaciones.
 */
@Composable
fun ModelsSection(day: DayReliability, shown: DayPoint, nowC: Double? = null) {
    val models = remember(day) { dimmedModels(day.models).map { (verdict, dimmed) -> verdict.day to dimmed } }
    Column(Modifier.fillMaxWidth()) {
        modelsPhrase(day.models)?.let {
            Text(keepUnitsTogether(it), Modifier.testTag("models_phrase"), color = OnSheet.Text, style = sceneText(CristalType.bodyLarge))
        }
        if (models.isNotEmpty()) ModelsChart(models, maxOf(shown.maxC, nowC ?: shown.maxC), Modifier.padding(top = 10.dp))
        simulationsText(day)?.let {
            Text(keepUnitsTogether(it), Modifier.testTag("models_simulations").padding(top = 8.dp), color = OnSheet.Secondary, style = sceneText(CristalType.bodySmall))
        }
    }
}

@Composable
private fun ModelsChart(models: List<Pair<ModelDay, Boolean>>, shownC: Double, modifier: Modifier = Modifier) {
    val scale = remember(models, shownC) { modelScale(models.map { it.first.maxC } + shownC) }
    // Los mm, solo si alguno ve lluvia: una columna de «0 mm» no dice nada.
    val showMm = models.any { it.first.precipMm >= RAIN_MM_SHOWN }
    BoxWithConstraints(modifier.testTag("models_chart").fillMaxWidth()) {
        val k = LocalDensity.current.fontScale.coerceIn(1f, 2f)
        val name = NameColumn * k
        val figures = FigureColumn * k + if (showMm) MmColumn * k + Gap else 0.dp
        val before = name + Gap + IconSize + Gap
        val stacked = maxWidth - before - figures - Gap < MinTrack
        val trackStart = if (stacked) 0.dp else before
        val trackWidth = if (stacked) maxWidth else maxWidth - before - figures - Gap
        val shownAt = ((shownC - scale.start) / (scale.endInclusive - scale.start)).toFloat()
        Column {
            ShownLabel(shownC, trackStart + trackWidth * shownAt)
            models.forEach { (model, dimmed) ->
                val spoken = modelSpoken(model, dimmed)
                val row = Modifier.testTag("model_row").fillMaxWidth().clearAndSetSemantics {
                    contentDescription = spoken
                    modelDimmed = dimmed
                }
                val track: @Composable (Modifier) -> Unit = { ModelTrack(model.maxC, scale, shownAt, dimmed, it) }
                if (stacked) {
                    StackedModel(model, dimmed, row.padding(top = 6.dp)) { track(Modifier.fillMaxWidth().height(20.dp)) }
                } else {
                    ModelLine(model, dimmed, k, showMm, row.height(IntrinsicSize.Min).heightIn(min = 36.dp)) { track(Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
}

/** «La previsión que ves, 24°», centrado sobre su raya y sin salirse de la tarjeta. */
@Composable
private fun ShownLabel(shownC: Double, lineAt: Dp) {
    Text(
        stringResource(R.string.models_shown, degrees(shownC)),
        Modifier.testTag("models_shown").padding(bottom = 2.dp).layout { measurable, constraints ->
            val text = measurable.measure(constraints.copy(minWidth = 0))
            val x = (lineAt.toPx() - text.width / 2f).roundToInt().coerceIn(0, (constraints.maxWidth - text.width).coerceAtLeast(0))
            layout(constraints.maxWidth, text.height) { text.place(x, 0) }
        },
        color = OnSheet.Secondary,
        style = sceneText(CristalType.labelMedium.merge(Tabular)),
    )
}

/** Nombre y sigla, cielo, [track], máxima y, con [showMm], los milímetros. */
@Composable
private fun ModelLine(
    model: ModelDay,
    dimmed: Boolean,
    k: Float,
    showMm: Boolean,
    modifier: Modifier,
    track: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val ink = if (dimmed) OnSheet.Tertiary else OnSheet.Text
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap)) {
        Column(Modifier.width(NameColumn * k)) {
            Text(model.model.country, color = ink, style = sceneText(CristalType.titleSmall), maxLines = 1, softWrap = false)
            Text(model.model.acronym, color = OnSheet.Tertiary, style = sceneText(CristalType.labelSmall), maxLines = 1, softWrap = false)
        }
        WeatherIcon(skyOf(model.weatherCode), isDay = true, size = IconSize, modifier = Modifier.alpha(if (dimmed) DIMMED_ALPHA else 1f))
        track()
        Text(
            degrees(model.maxC), Modifier.width(FigureColumn * k),
            color = ink, textAlign = TextAlign.End, style = sceneText(CristalType.titleSmall.merge(Tabular)), maxLines = 1, softWrap = false,
        )
        if (showMm) {
            Text(
                if (model.precipMm >= RAIN_MM_SHOWN) millimetres(model.precipMm) else "", Modifier.width(MmColumn * k),
                color = if (dimmed) OnSheet.Tertiary else OnSheet.Secondary, textAlign = TextAlign.End,
                style = sceneText(CristalType.labelMedium.merge(Tabular)), maxLines = 1, softWrap = false,
            )
        }
    }
}

/** Con la letra grande en un móvil estrecho: nombre, cielo y máxima; debajo la sigla y los milímetros; y la pista a todo el ancho. */
@Composable
private fun StackedModel(model: ModelDay, dimmed: Boolean, modifier: Modifier, track: @Composable () -> Unit) {
    val ink = if (dimmed) OnSheet.Tertiary else OnSheet.Text
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap)) {
            Text(model.model.country, Modifier.weight(1f), color = ink, style = sceneText(CristalType.titleSmall))
            WeatherIcon(skyOf(model.weatherCode), isDay = true, size = IconSize, modifier = Modifier.alpha(if (dimmed) DIMMED_ALPHA else 1f))
            Text(degrees(model.maxC), color = ink, style = sceneText(CristalType.titleSmall.merge(Tabular)))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
            Text(model.model.acronym, Modifier.weight(1f), color = OnSheet.Tertiary, style = sceneText(CristalType.labelSmall))
            if (model.precipMm >= RAIN_MM_SHOWN) {
                Text(millimetres(model.precipMm), color = if (dimmed) OnSheet.Tertiary else OnSheet.Secondary, style = sceneText(CristalType.labelMedium.merge(Tabular)))
            }
        }
        track()
    }
}

/** La pista de un modelo: la escala común, la raya de la previsión que se ve (de arriba abajo de la fila) y su punto. */
@Composable
private fun ModelTrack(maxC: Double, scale: ClosedFloatingPointRange<Double>, shownAt: Float, dimmed: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val middle = size.height / 2
        val bar = 4.dp.toPx()
        drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(0f, middle - bar / 2), Size(size.width, bar), CornerRadius(bar / 2))
        val line = size.width * shownAt
        drawLine(OnSheet.Tertiary, Offset(line, 0f), Offset(line, size.height), 1.dp.toPx())
        val at = ((maxC - scale.start) / (scale.endInclusive - scale.start)).toFloat() * size.width
        drawCircle(Color(tempColor(maxC)), 4.dp.toPx(), Offset(at, middle), alpha = if (dimmed) DIMMED_ALPHA else 1f)
    }
}
