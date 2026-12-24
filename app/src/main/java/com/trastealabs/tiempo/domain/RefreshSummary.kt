package com.trastealabs.tiempo.domain

import com.trastealabs.tiempo.data.RefreshLogEntry
import com.trastealabs.tiempo.data.RefreshOutcome
import com.trastealabs.tiempo.refresh.AemetOutcome
import kotlin.math.roundToInt

/** Lo que enseña la sección «Refrescos» de Ajustes (015 P2, H11). */
data class RefreshSummary(
    /** La línea más reciente, buena o no. */
    val last: RefreshLogEntry?,
    /** La mayor edad que llegó a tener el dato en las últimas 24 h; null si no hay ningún refresco bueno registrado. */
    val worstGapSeconds: Long?,
    /** Las líneas de las últimas 24 h, la más reciente primero (con los avisos de la mañana, que se enseñan en la lista). */
    val last24h: List<RefreshLogEntry>,
    /** Si el dato está al día y desde cuándo (031); null si nunca hubo un refresco bueno. */
    val freshness: Freshness? = null,
    /** Lo de las últimas 24 h para la lista de «Datos técnicos» (031), lo más reciente primero. */
    val timeline: List<RefreshItem> = emptyList(),
)

/** Cómo está el dato ahora (031): el titular de «Datos técnicos». */
sealed interface Freshness {
    /** Ni un hueco en las últimas 24 horas. */
    data object AllDay : Freshness

    /** Al día desde [at]: el primer refresco bueno tras el último hueco (o el primero que hay). */
    data class Since(val at: Long) : Freshness

    /** Sin dato nuevo desde [at], el último bueno, hace más de [GAP_SECONDS]. */
    data class Stale(val at: Long) : Freshness
}

/** Una fila de la lista de las últimas 24 h (031). */
sealed interface RefreshItem {
    /** Refrescos seguidos que acabaron igual, del más antiguo al más reciente. */
    data class Run(val entries: List<RefreshLogEntry>) : RefreshItem {
        val from get() = entries.first().at
        val to get() = entries.last().at
        val outcome get() = entries.first().outcome

        /** Cada cuántos minutos, a los 5 más cercanos (el de en medio, que uno suelto no lo mueva). */
        val everyMinutes: Int
            get() {
                val steps = entries.zipWithNext { a, b -> b.at - a.at }.sorted()
                return ((steps[steps.size / 2] / 60.0 / 5).roundToInt() * 5).coerceAtLeast(5)
            }
    }

    /** Más de [GAP_SECONDS] sin dato nuevo, de [from] a [to]; con [to] null, sigue. */
    data class Gap(val from: Long, val to: Long?) : RefreshItem

    /** El aviso de la mañana (018 P2). */
    data class Notice(val entry: RefreshLogEntry) : RefreshItem
}

/** Lo que puede pasar entre dos refrescos buenos sin que sea un hueco (031): el doble de lo que toca, media hora. */
const val GAP_SECONDS = 3600L

private const val WINDOW_SECONDS = 24 * 3600L

/**
 * Las reglas del resumen (H11, H12), todo en epoch para que la medianoche y el cambio de hora no cambien ninguna cifra;
 * la zona solo se usa al pintar las horas.
 *
 * Peor hueco = con los refrescos buenos ([RefreshOutcome.OK]) ordenados, el mayor `g[i+1] − g[i]` para cada `g[i+1]`
 * dentro de la ventana (el anterior puede caer antes de ella) y `now − último bueno`. Con uno solo, `now − ese`.
 */
fun refreshSummary(entries: List<RefreshLogEntry>, now: Long): RefreshSummary {
    val from = now - WINDOW_SECONDS
    val sorted = entries.sortedBy { it.at }
    // Una línea de aviso de la mañana (018 P2) no es un refresco: no es «el último», ni cuenta para el hueco.
    val refreshes = sorted.filter { it.morning == null }
    val good = refreshes.filter { it.outcome == RefreshOutcome.OK && it.at <= now }.map { it.at }
    val worst = if (good.isEmpty()) {
        null
    } else {
        val between = good.zipWithNext().filter { (_, next) -> next >= from }.map { (prev, next) -> next - prev }
        (between + (now - good.last())).max()
    }
    return RefreshSummary(
        last = refreshes.lastOrNull(),
        worstGapSeconds = worst,
        last24h = sorted.filter { it.at >= from }.asReversed(),
        freshness = freshnessOf(good, now),
        timeline = timelineOf(sorted, now),
    )
}

private fun freshnessOf(good: List<Long>, now: Long): Freshness? {
    val last = good.lastOrNull() ?: return null
    if (now - last > GAP_SECONDS) return Freshness.Stale(last)
    var since = last
    for (at in good.asReversed()) if (since - at <= GAP_SECONDS) since = at else break
    return if (since <= now - WINDOW_SECONDS) Freshness.AllDay else Freshness.Since(since)
}

/**
 * Las filas de las últimas 24 h: los refrescos seguidos que acabaron igual van juntos (también lo de AEMET: uno que falló no
 * se esconde entre los buenos), y entre dos buenos separados más de [GAP_SECONDS] va el hueco, aunque empiece antes de la
 * ventana o tenga intentos fallidos dentro. [sorted], por hora.
 */
private fun timelineOf(sorted: List<RefreshLogEntry>, now: Long): List<RefreshItem> {
    val from = now - WINDOW_SECONDS
    val items = ArrayList<RefreshItem>()
    val run = ArrayList<RefreshLogEntry>()
    fun close() {
        if (run.isNotEmpty()) items += RefreshItem.Run(run.toList())
        run.clear()
    }
    var lastGood: Long? = null
    for (entry in sorted) {
        val inside = entry.at >= from
        if (entry.morning != null) {
            if (inside) {
                close()
                items += RefreshItem.Notice(entry)
            }
            continue
        }
        val good = entry.outcome == RefreshOutcome.OK && entry.at <= now
        if (inside) {
            val before = lastGood
            val gap = good && before != null && entry.at - before > GAP_SECONDS
            val previous = run.lastOrNull()
            val same = previous != null && previous.outcome == entry.outcome &&
                (previous.aemet == AemetOutcome.FAILED) == (entry.aemet == AemetOutcome.FAILED)
            if (gap || !same) close()
            if (gap) items += RefreshItem.Gap(checkNotNull(before), entry.at)
            run += entry
        }
        if (good) lastGood = entry.at
    }
    close()
    lastGood?.let { if (items.isNotEmpty() && now - it > GAP_SECONDS) items += RefreshItem.Gap(it, null) }
    return items.asReversed()
}

/** «41 min», «2 h 05 min», «3 h»: lo que dura un hueco, en minutos enteros hacia abajo; menos de uno, «menos de 1 min». */
fun gapText(seconds: Long): String {
    val minutes = (seconds / 60).coerceAtLeast(0)
    if (minutes == 0L) return "menos de 1 min"
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0L -> "$m min"
        m == 0L -> "$h h"
        else -> "$h h ${m.toString().padStart(2, '0')} min"
    }
}

/** «344 KB», con punto de miles: lo que bajó AEMET, redondeado al KB y como poco 1 KB si bajó algo. */
fun kbText(bytes: Long): String = "${groupedThousands(((bytes + 512) / 1024).coerceAtLeast(1))} KB"
