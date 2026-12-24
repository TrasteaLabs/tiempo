package com.trastealabs.tiempo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.data.RefreshLogEntry
import com.trastealabs.tiempo.data.RefreshOutcome
import com.trastealabs.tiempo.domain.ApiUsage
import com.trastealabs.tiempo.domain.DAILY_CALL_LIMIT
import com.trastealabs.tiempo.domain.Freshness
import com.trastealabs.tiempo.domain.MONTHLY_CALL_LIMIT
import com.trastealabs.tiempo.domain.RefreshItem
import com.trastealabs.tiempo.domain.gapText
import com.trastealabs.tiempo.domain.groupedThousands
import com.trastealabs.tiempo.domain.kbText
import com.trastealabs.tiempo.domain.monthCalls
import com.trastealabs.tiempo.domain.refreshSummary
import com.trastealabs.tiempo.domain.shortWhen
import com.trastealabs.tiempo.domain.sinceText
import com.trastealabs.tiempo.domain.todayCalls
import com.trastealabs.tiempo.domain.usagePercent
import com.trastealabs.tiempo.domain.shortUntil
import com.trastealabs.tiempo.domain.whenText
import com.trastealabs.tiempo.refresh.AemetOutcome
import com.trastealabs.tiempo.refresh.RefreshOrigin
import com.trastealabs.tiempo.ui.glass.sceneText
import com.trastealabs.tiempo.ui.glass.translucent
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.OnScreen
import com.trastealabs.tiempo.ui.theme.Tabular
import java.time.Instant
import java.time.ZoneId

/** Desde qué parte del tope de Open-Meteo sale la barra (031): por debajo no hay nada que vigilar. */
private const val BAR_FROM = 0.5f

/**
 * «Datos técnicos» (024; 031, AJU-02): si el dato está al día, los refrescos de las últimas 24 h con los seguidos juntos y
 * los huecos a la vista, y el consumo de Open-Meteo de hoy y del mes. Se calcula con `now` al pintar: pasada la medianoche
 * «hoy» sale 0.
 */
@Composable
internal fun TechScreen(usage: ApiUsage, now: Long, zone: ZoneId, refreshes: List<RefreshLogEntry>, onBack: () -> Unit) {
    SubScreen(stringResource(R.string.settings_tech), "tech_screen", onBack) {
        Section(stringResource(R.string.refresh_title))
        Refreshes(refreshes, now, zone)
        val today = usage.todayCalls(now, zone)
        val month = usage.monthCalls(now, zone)
        Section(stringResource(R.string.usage_title))
        Column(
            Modifier
                .fillMaxWidth()
                .testTag("settings_section")
                .translucent(SettingsCardShape)
                .padding(start = SettingsInset, end = SettingsInset, top = 2.dp, bottom = 14.dp),
        ) {
            Figure(
                label = stringResource(R.string.usage_today),
                calls = today,
                detail = stringResource(
                    R.string.usage_today_detail,
                    groupedThousands(DAILY_CALL_LIMIT),
                    usagePercent(today, DAILY_CALL_LIMIT),
                ),
                fraction = today.toFloat() / DAILY_CALL_LIMIT,
            )
            Figure(
                label = stringResource(R.string.usage_month),
                calls = month,
                detail = stringResource(
                    R.string.usage_month_detail,
                    groupedThousands(MONTHLY_CALL_LIMIT),
                    usagePercent(month, MONTHLY_CALL_LIMIT),
                ),
                fraction = month.toFloat() / MONTHLY_CALL_LIMIT,
            )
            Text(
                text = stringResource(R.string.usage_note),
                color = OnScreen.Secondary,
                style = sceneText(CristalType.bodySmall),
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/**
 * Una cifra del consumo (024: dos líneas, sin la cifra de 64 sp): «Hoy · 123 llamadas» y debajo «de 10.000 · 1 % · …»,
 * con la barra solo desde la mitad del tope ([BAR_FROM]).
 */
@Composable
private fun Figure(label: String, calls: Long, detail: String, fraction: Float) {
    Column(Modifier.padding(top = 14.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, color = OnScreen.Text, style = sceneText(CristalType.titleSmall), modifier = Modifier.weight(1f))
            Text(
                pluralStringResource(R.plurals.usage_calls, calls.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), groupedThousands(calls)),
                color = Color.White,
                style = sceneText(CristalType.titleSmall.merge(Tabular)),
            )
        }
        Text(detail, color = OnScreen.Secondary, style = sceneText(CristalType.bodyMedium.merge(Tabular)), modifier = Modifier.padding(top = 2.dp))
        if (fraction >= BAR_FROM) UsageBar(fraction)
    }
}

/**
 * «Refrescos» (015 P2, H11, H12; 031) en una tarjeta translúcida: el titular con si el dato está al día, el último y el peor
 * hueco, y lo de las últimas 24 h, lo más reciente arriba. Sin ninguna línea, solo el aviso de que aún no hay.
 */
@Composable
private fun Refreshes(refreshes: List<RefreshLogEntry>, now: Long, zone: ZoneId) {
    val summary = remember(refreshes, now) { refreshSummary(refreshes, now) }
    val last = summary.last
    Column(
        Modifier
            .fillMaxWidth()
            .testTag("refresh_card")
            .translucent(SettingsCardShape)
            .padding(start = SettingsInset, end = SettingsInset, top = 16.dp, bottom = 10.dp),
    ) {
        if (last == null) {
            Text(
                stringResource(R.string.refresh_empty),
                color = OnScreen.Secondary,
                style = sceneText(CristalType.bodyMedium),
                modifier = Modifier.padding(bottom = 6.dp),
            )
            return@Column
        }
        Column(Modifier.testTag("refresh_last").semantics(mergeDescendants = true) {}) {
            Text(
                when (val fresh = summary.freshness) {
                    Freshness.AllDay -> stringResource(R.string.refresh_fresh_day)
                    is Freshness.Since -> stringResource(R.string.refresh_fresh_since, sinceText(fresh.at, now, zone))
                    is Freshness.Stale -> stringResource(R.string.refresh_stale_since, sinceText(fresh.at, now, zone))
                    null -> stringResource(R.string.refresh_never_good)
                },
                color = Color.White,
                style = sceneText(CristalType.titleLarge.merge(Tabular)),
            )
            Text(
                stringResource(R.string.refresh_last, whenText(last.at, now, zone).removePrefix("hoy "), originText(last.origin).lowercase(), outcomeText(last.outcome).lowercase()),
                color = OnScreen.Secondary,
                style = sceneText(CristalType.bodyMedium.merge(Tabular)),
                modifier = Modifier.padding(top = 4.dp),
            )
            summary.worstGapSeconds?.let { gap ->
                Text(
                    stringResource(R.string.refresh_worst, gapText(gap)),
                    color = OnScreen.Secondary,
                    style = sceneText(CristalType.bodyMedium.merge(Tabular)),
                )
            }
        }
        Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.14f)))
        if (summary.timeline.isEmpty()) {
            Text(
                stringResource(R.string.refresh_none_24h),
                color = OnScreen.Secondary,
                style = sceneText(CristalType.bodyMedium),
                modifier = Modifier.padding(vertical = 10.dp),
            )
        } else {
            Text(
                stringResource(R.string.refresh_list),
                color = OnScreen.Text,
                style = sceneText(CristalType.titleSmall),
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
            )
            summary.timeline.forEachIndexed { index, item ->
                val gap = item is RefreshItem.Gap || summary.timeline.getOrNull(index - 1) is RefreshItem.Gap
                if (index > 0 && !gap) Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.10f)))
                RefreshRow(item, now, zone)
            }
        }
    }
}

/**
 * Una fila de las últimas 24 h (031): los refrescos seguidos que acabaron igual, juntos («De 14:52 a 20:00, cada 30 min, bien»),
 * con quién los pidió y lo de AEMET debajo; un hueco, destacado en su recuadro; y el aviso de la mañana.
 */
@Composable
private fun RefreshRow(item: RefreshItem, now: Long, zone: ZoneId) {
    if (item is RefreshItem.Gap) {
        val text = if (item.to == null) {
            stringResource(R.string.refresh_gap_open, gapText(now - item.from), sinceText(item.from, now, zone))
        } else {
            stringResource(R.string.refresh_gap, gapText(item.to - item.from), shortWhen(item.from, now, zone), shortUntil(item.from, item.to, now, zone))
        }
        Text(
            text,
            color = Color.White,
            style = sceneText(CristalType.titleSmall.merge(Tabular)),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .testTag("refresh_gap")
                .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
        return
    }
    Column(Modifier.fillMaxWidth().testTag("refresh_row").semantics(mergeDescendants = true) {}.padding(vertical = 8.dp)) {
        val (title, detail) = when (item) {
            is RefreshItem.Run -> runTitle(item, now, zone) to listOfNotNull(originsText(item), aemetText(item)).joinToString(" · ")
            is RefreshItem.Notice -> "${shortWhen(item.entry.at, now, zone)}, ${stringResource(R.string.morning_title_section).lowercase()}".replaceFirstChar { it.uppercase() } to
                noticeText(item.entry, zone)
            is RefreshItem.Gap -> error("los huecos se pintan arriba")
        }
        Text(title, color = Color.White, style = sceneText(CristalType.titleSmall.merge(Tabular)))
        Text(detail, color = OnScreen.Secondary, style = sceneText(CristalType.bodySmall.merge(Tabular)))
    }
}

/** «10:15, bien», «De 14:52 a 20:00, cada 30 min, bien» o «De 08:00 a 09:00, 3 intentos, sin conexión». */
@Composable
private fun runTitle(run: RefreshItem.Run, now: Long, zone: ZoneId): String {
    val outcome = outcomeText(run.outcome).lowercase()
    val count = run.entries.size
    if (count == 1) return "${shortWhen(run.from, now, zone)}, $outcome".replaceFirstChar { it.uppercase() }
    val how = when {
        run.outcome != RefreshOutcome.OK -> stringResource(R.string.refresh_run_tries, count)
        count == 2 -> stringResource(R.string.refresh_run_twice)
        else -> stringResource(R.string.refresh_run_every, run.everyMinutes)
    }
    return stringResource(R.string.refresh_run, shortWhen(run.from, now, zone), shortUntil(run.from, run.to, now, zone), how, outcome)
}

/** «Bien», «Sin conexión» o «Sin ubicación». */
@Composable
internal fun outcomeText(outcome: RefreshOutcome): String = stringResource(
    when (outcome) {
        RefreshOutcome.OK -> R.string.refresh_ok
        RefreshOutcome.OFFLINE -> R.string.refresh_offline
        RefreshOutcome.NO_LOCATION -> R.string.refresh_no_location
    },
)

@Composable
private fun originText(origin: RefreshOrigin): String = stringResource(
    when (origin) {
        RefreshOrigin.WORKER -> R.string.refresh_origin_worker
        RefreshOrigin.ALARM -> R.string.refresh_origin_alarm
        RefreshOrigin.APP -> R.string.refresh_origin_app
        RefreshOrigin.MORNING -> R.string.refresh_origin_morning
    },
)

/** Quién pidió los refrescos de una fila: «Segundo plano» o, si hubo de varios, «Segundo plano 10, alarma de respaldo 2». */
@Composable
private fun originsText(run: RefreshItem.Run): String {
    val counts = run.entries.groupingBy { it.origin }.eachCount().entries.sortedByDescending { it.value }
    if (counts.size == 1) return originText(counts.single().key)
    val parts = ArrayList<String>()
    for ((origin, n) in counts) {
        val name = originText(origin)
        parts += "${if (parts.isEmpty()) name else name.lowercase()} $n"
    }
    return parts.joinToString(", ")
}

/** «Pedido a las 07:30, con IA» (018 P2). */
@Composable
private fun noticeText(entry: RefreshLogEntry, zone: ZoneId): String {
    val mark = checkNotNull(entry.morning)
    val asked = Instant.ofEpochSecond(mark.askedAt).atZone(zone)
    val how = stringResource(if (mark.withAi) R.string.morning_last_ai else R.string.morning_last_rules)
    return stringResource(R.string.refresh_morning_notice, morningClock(asked.hour * 60 + asked.minute), how)
}

/** Lo de AEMET en esos refrescos; null si no aplica (sin conexión, sin ubicación o fuera de España). */
@Composable
private fun aemetText(run: RefreshItem.Run): String? {
    val asked = run.entries.filter { it.aemet != AemetOutcome.NOT_APPLICABLE }
    val bytes = asked.sumOf { it.aemetBytes }
    return when {
        asked.isEmpty() -> null
        asked.any { it.aemet == AemetOutcome.FAILED } -> stringResource(R.string.refresh_aemet_failed)
        // Una consulta que no bajó nada es «sin cambios»: «nuevos» solo si llegó algo (decisión de la coordinadora, 015 P2).
        asked.any { it.aemet == AemetOutcome.NEW && it.aemetBytes > 0 } -> stringResource(R.string.refresh_aemet_new, kbText(bytes))
        // Sin cambios pero con algo de red (el RSS cambió y enlazaba el mismo tar.gz): se dice cuánto.
        bytes > 0 -> stringResource(R.string.refresh_aemet_unchanged_kb, kbText(bytes))
        else -> stringResource(R.string.refresh_aemet_unchanged)
    }
}

/** 6 dp, blanca sobre blanco al 18 %. */
@Composable
private fun UsageBar(fraction: Float) {
    Box(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .height(6.dp)
            // 024: TalkBack da el progreso de la barra (0 a 1), no solo la cifra de al lado.
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f) }
            .clip(RoundedCornerShape(3.dp))
            .background(Color.White.copy(alpha = 0.18f)),
    ) {
        Layout(
            content = {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(3.dp)).background(Color.White))
            },
        ) { measurables, constraints ->
            val width = (constraints.maxWidth * fraction.coerceIn(0f, 1f)).toInt()
            val placeable = measurables.single().measure(constraints.copy(minWidth = width, maxWidth = width))
            layout(constraints.maxWidth, placeable.height) { placeable.place(0, 0) }
        }
    }
}
