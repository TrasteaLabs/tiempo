package com.trastealabs.tiempo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.domain.AirDay
import com.trastealabs.tiempo.domain.AirLevel
import com.trastealabs.tiempo.domain.PollenDay
import com.trastealabs.tiempo.domain.PollenLevel
import com.trastealabs.tiempo.domain.PollenType
import com.trastealabs.tiempo.domain.airAnswer
import com.trastealabs.tiempo.domain.pollenAnswer
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.OnSheet
import com.trastealabs.tiempo.ui.theme.Tabular
import java.time.LocalDate

/** Qué hoja de los próximos días está abierta (005, H9). */
enum class DaysSheetKind { AIR, POLLEN }

private val Rule = Color.White.copy(alpha = 0.12f)

/** Hasta dónde llega la barra del aire: seis tramos de 20; por encima, el punto se queda en el último. */
private const val AIR_TOP = 120

/**
 * H9. Hoy y los 3 días siguientes (031): cada día con el índice de su peor hora y el nivel, y debajo la barra de los seis
 * niveles a todo el ancho con el punto donde cae; los cortes, una sola vez, al pie.
 */
@Composable
fun AirSheet(days: List<AirDay>, today: String, onDismiss: () -> Unit) {
    AnswerSheet(
        "air_sheet", R.drawable.ic_wx_air, stringResource(R.string.sheet_air_title), airAnswer(days, today),
        stringResource(R.string.sheet_air_note), onDismiss,
    ) {
        days.forEach { day -> AirRow(dayName(day.date, today), day) }
        AirCuts()
    }
}

@Composable
private fun AirRow(name: String, day: AirDay) {
    val spoken = "$name, ${stringResource(R.string.air_index, day.worstAqi)}, ${day.level.label.lowercase()}"
    Column(
        Modifier
            .testTag("days_sheet_day")
            .clearAndSetSemantics { contentDescription = spoken }
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        val level = @Composable { modifier: Modifier, align: TextAlign ->
            Text("${day.worstAqi} · ${day.level.label}", color = OnSheet.Text, style = CristalType.bodyLarge.merge(Tabular).copy(textAlign = align), modifier = modifier)
        }
        // PLAT-02: con letra grande, el día encima y el nivel debajo, a lo ancho.
        if (stacksLabels()) {
            Column {
                Text(name, color = OnSheet.Secondary, style = CristalType.bodyLarge)
                level(Modifier, TextAlign.Start)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(name, color = OnSheet.Secondary, style = CristalType.bodyLarge)
                level(Modifier.weight(1f), TextAlign.End)
            }
        }
        AirBar(day)
    }
}

private val KnobBorder = Color(20, 30, 60).copy(alpha = 0.55f)

/** 8 dp: los seis tramos con el color de su nivel, el de este día entero y los demás apagados, y el punto blanco. */
@Composable
private fun AirBar(day: AirDay) {
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        val levels = AirLevel.entries
        val gap = 2.dp.toPx()
        val step = size.width / levels.size
        val radius = CornerRadius(size.height / 2)
        levels.forEachIndexed { i, level ->
            drawRoundRect(
                level.color().copy(alpha = if (level == day.level) 1f else 0.36f),
                topLeft = Offset(step * i + if (i == 0) 0f else gap / 2, 0f),
                size = Size(step - if (i == 0 || i == levels.lastIndex) gap / 2 else gap, size.height),
                cornerRadius = radius,
            )
        }
        val knob = 6.dp.toPx()
        val x = (size.width * day.worstAqi.coerceIn(0, AIR_TOP) / AIR_TOP).coerceIn(knob, size.width - knob)
        drawCircle(Color.White, knob, Offset(x, size.height / 2))
        drawCircle(KnobBorder, knob, Offset(x, size.height / 2), style = Stroke(1.5.dp.toPx()))
    }
}

/** 20, 40, 60, 80 y 100 bajo los cortes de las barras. Es el eje: TalkBack ya oye el nivel de cada día. */
@Composable
private fun AirCuts() {
    val cuts = listOf(20, 40, 60, 80, 100)
    Layout(
        content = { cuts.forEach { Text(it.toString(), color = OnSheet.Tertiary, style = CristalType.labelSmall.merge(Tabular), maxLines = 1, softWrap = false) } },
        modifier = Modifier.fillMaxWidth().testTag("air_cuts").clearAndSetSemantics {},
    ) { measurables, constraints ->
        val marks = measurables.map { it.measure(Constraints()) }
        layout(constraints.maxWidth, marks.maxOf { it.height }) {
            marks.forEachIndexed { i, mark -> mark.place(constraints.maxWidth * cuts[i] / AIR_TOP - mark.width / 2, 0) }
        }
    }
}

/**
 * H9. El polen (031) en una tabla: los días una vez, arriba, y una fila para el olivo y otra para las gramíneas; en cada
 * celda, un medidor de tres segmentos y el nivel escrito, para que se entienda sin el color. Con letra grande, una lista de
 * días por cada planta.
 */
@Composable
fun PollenSheet(days: List<PollenDay>, today: String, onDismiss: () -> Unit) {
    AnswerSheet(
        "pollen_sheet", R.drawable.ic_wx_pollen, stringResource(R.string.card_pollen), pollenAnswer(days, today),
        stringResource(R.string.sheet_pollen_note), onDismiss,
    ) {
        val names = days.map { dayName(it.date, today) }
        val stacked = stacksLabels()
        if (!stacked) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clearAndSetSemantics {}) {
                Box(Modifier.width(TypeColumn))
                names.forEach { Text(it, color = OnSheet.Secondary, style = CristalType.labelMedium.copy(textAlign = TextAlign.Center), modifier = Modifier.weight(1f)) }
                FillColumns(days.size)
            }
        }
        PollenType.entries.forEach { type ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(Rule))
            val levels = days.map { if (type == PollenType.OLIVE) it.olive else it.grass }
            val tag = Modifier.testTag("pollen_block_" + type.name.lowercase())
            if (stacked) {
                Column(tag.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TypeName(type)
                    levels.forEachIndexed { i, level ->
                        Row(
                            pollenCell("${type.label}, ${names[i]}", level).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(names[i], color = OnSheet.Secondary, style = CristalType.bodyMedium, modifier = Modifier.weight(1f))
                            // El medidor, al canto: así quedan todos en columna.
                            PollenWord(level)
                            PollenMeter(level)
                        }
                    }
                }
            } else {
                Row(tag.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(TypeColumn)) { TypeName(type) }
                    levels.forEachIndexed { i, level ->
                        Column(
                            pollenCell("${type.label}, ${names[i]}", level).weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PollenMeter(level)
                            PollenWord(level)
                        }
                    }
                    FillColumns(days.size)
                }
            }
        }
    }
}

/** «Gramíneas» con su planta encima. */
private val TypeColumn = 76.dp

private const val SHEET_COLUMNS = 4

/** Con menos de 4 días, cada columna sigue con su ancho de 4. */
@Composable
private fun RowScope.FillColumns(shown: Int) = repeat(SHEET_COLUMNS - shown) { Box(Modifier.weight(1f)) }

private fun pollenCell(name: String, level: PollenLevel): Modifier =
    Modifier.testTag("days_sheet_day").clearAndSetSemantics { contentDescription = "$name, ${level.label.lowercase()}" }

@Composable
private fun TypeName(type: PollenType) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Image(painterResource(type.icon()), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(Color.White))
    Text(type.label, color = OnSheet.Text, style = CristalType.bodyMedium, maxLines = 1, softWrap = false)
}

@Composable
private fun PollenWord(level: PollenLevel) = Text(
    level.label,
    style = CristalType.labelMedium,
    color = if (level == PollenLevel.NONE) OnSheet.Hint else OnSheet.Text,
    maxLines = 1,
    softWrap = false,
)

/** Tres segmentos de 16 × 6 dp: ninguno, uno, dos o los tres llenos, con el color del nivel. */
@Composable
private fun PollenMeter(level: PollenLevel) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(3) { i ->
            val color = level.color().takeIf { i < level.ordinal } ?: Color.White.copy(alpha = 0.16f)
            Box(Modifier.size(16.dp, 6.dp).clip(CircleShape).background(color))
        }
    }
}

/** 024: como la lista de 10 días, «Hoy», «Lun», «Mar»: son 4 días seguidos, el nombre no se repite. */
@Composable
private fun dayName(date: String, today: String): String =
    if (date == today) stringResource(R.string.today) else stringArrayResource(R.array.weekdays_short)[LocalDate.parse(date).dayOfWeek.value - 1]
