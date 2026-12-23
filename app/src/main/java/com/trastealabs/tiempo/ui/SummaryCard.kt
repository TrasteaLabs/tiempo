package com.trastealabs.tiempo.ui

import com.trastealabs.tiempo.ui.theme.OnCard
import com.trastealabs.tiempo.ui.theme.CristalType
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.domain.SummaryIcon
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.annotation.DrawableRes
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.domain.SummaryLine
import com.trastealabs.tiempo.domain.Warning
import com.trastealabs.tiempo.ui.glass.translucent
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.theme.summaryIcon
import java.time.ZoneId

/** Títulos de las tarjetas de la principal (009, H11): sin mayúsculas espaciadas, `titleMedium`, como `.ct` de la maqueta D. */
internal val SectionTitle = CristalType.titleMedium

/**
 * El Resumen de la principal (009, H12; 030): contesta antes de enseñar la tabla. La primera frase ([lines], como mucho
 * tres) hace de título, en 16 SemiBold y con el cielo de ahora ([todayIcon]) delante; las demás van debajo en 14. El rótulo
 * «Resumen» queda solo para el lector de pantalla.
 *
 * Con avisos ([warnings], el más grave arriba), el titular es la franja del primero, los demás van en filas y las frases,
 * todas en 14; cada uno se toca para abrir su hoja ([onWarningClick]). La zona se dice una vez si es la misma. Sin conexión,
 * debajo, de cuándo son ([savedLabel]). Con un parte de la IA ([report], 016) sale en lugar de las frases, en 16, con su
 * marca debajo ([reportLabel]). Con clave, al pie va la píldora de la pregunta ([ask], 018 P4).
 */
@Composable
fun SummaryCard(
    warnings: List<Warning>,
    lines: List<SummaryLine>,
    now: Long,
    zone: ZoneId,
    onWarningClick: (Warning) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes todayIcon: Int = R.drawable.ic_wx_clear_day,
    savedLabel: String? = null,
    report: String? = null,
    reportLabel: String? = null,
    /** 018 P4: la píldora de la pregunta al pie de la tarjeta; `Hidden` (sin clave) no pinta nada. */
    ask: AskEntry = AskEntry.Hidden,
    onAsk: () -> Unit = {},
    /** El nombre del sitio que sale en la píldora. */
    askPlace: String = "",
) {
    val shape = RoundedCornerShape(28.dp)
    val title = stringResource(R.string.summary_title)
    Column(
        modifier
            .testTag("summary_card")
            .fillMaxWidth()
            .translucent(shape)
            .padding(bottom = if (ask != AskEntry.Hidden) 8.dp else 14.dp),
    ) {
        Spacer(
            Modifier.fillMaxWidth().height(if (warnings.isNotEmpty()) 8.dp else 14.dp).semantics {
                heading()
                contentDescription = title
            },
        )
        if (warnings.isNotEmpty()) {
            val oneArea = warnings.all { it.areaName == warnings.first().areaName }
            Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                warnings.forEachIndexed { i, warning ->
                    if (i == 0) {
                        WarningBanner(warning, now, zone, onClick = { onWarningClick(warning) })
                    } else {
                        WarningRow(warning, now, zone, area = !oneArea, onClick = { onWarningClick(warning) })
                    }
                }
            }
            if (savedLabel != null) {
                Text(
                    text = savedLabel,
                    color = OnCard.Secondary,
                    style = sceneText(CristalType.bodySmall),
                    modifier = Modifier.padding(horizontal = 16.dp).padding(top = 6.dp),
                )
            }
            if (lines.isNotEmpty() || report != null) Spacer(Modifier.height(10.dp))
        }
        if (report != null) {
            Text(
                text = report,
                color = Color.White,
                style = sceneText(CristalType.bodyLarge),
                modifier = Modifier.testTag("summary_report").fillMaxWidth().padding(horizontal = 16.dp),
            )
            if (reportLabel != null) {
                Text(
                    text = reportLabel,
                    color = OnCard.Secondary,
                    style = sceneText(CristalType.bodySmall),
                    modifier = Modifier.testTag("summary_report_label").padding(horizontal = 16.dp).padding(top = 6.dp),
                )
            }
        } else {
            SummaryLines(lines, todayIcon, headline = warnings.isEmpty())
        }
        if (ask != AskEntry.Hidden) {
            AskPill(ask, askPlace, onAsk, Modifier.padding(horizontal = 8.dp).padding(top = 12.dp))
        }
    }
}

/** Las frases, con el texto alineado: la que no lleva icono es la segunda línea de la de arriba. */
@Composable
private fun SummaryLines(lines: List<SummaryLine>, @DrawableRes todayIcon: Int, headline: Boolean) {
    lines.forEachIndexed { i, line ->
        val title = headline && i == 0
        val gap = when {
            i == 0 -> 0.dp
            line.icon == null -> 2.dp
            else -> 8.dp
        }
        Row(
            Modifier.fillMaxWidth().testTag("summary_line").padding(horizontal = 16.dp).padding(top = gap),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // El icono, centrado con la primera línea del texto (24 de alto en 16 sp, 20 en 14), que crece con la letra.
            val line1 = with(LocalDensity.current) { (if (title) CristalType.titleMedium else CristalType.bodyMedium).lineHeight.toDp() }
            Box(Modifier.width(22.dp).height(line1), contentAlignment = Alignment.Center) {
                line.icon?.let { icon ->
                    Image(
                        painterResource(if (icon == SummaryIcon.TODAY) todayIcon else summaryIcon(icon)),
                        contentDescription = null,
                        modifier = Modifier.size(if (title) 22.dp else 18.dp),
                        colorFilter = ColorFilter.tint(Color.White),
                    )
                }
            }
            Text(
                text = line.text,
                color = Color.White,
                style = sceneText(if (title) CristalType.titleMedium else CristalType.bodyMedium),
            )
        }
    }
}
