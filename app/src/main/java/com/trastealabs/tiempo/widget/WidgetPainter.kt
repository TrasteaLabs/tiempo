package com.trastealabs.tiempo.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.annotation.DrawableRes
import androidx.annotation.FontRes
import androidx.compose.ui.text.TextStyle
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.domain.WarningLevel
import com.trastealabs.tiempo.ui.scene.MoonLook
import com.trastealabs.tiempo.ui.scene.decodeBand
import com.trastealabs.tiempo.ui.scene.moonRadius
import com.trastealabs.tiempo.ui.theme.CristalType
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * El widget pintado entero en una imagen (010, P3): Glance solo admite letras del sistema por nombre, así que la foto, el
 * velo, los textos con la letra de la app, los iconos, la luna y la píldora se dibujan aquí, a [MAX_WIDGET_SCALE] px por dp
 * como mucho. Glance solo pone la imagen (con su descripción) y el toque que abre la app. Pinta los cuatro tamaños (2×1, 4×1, 4×2 y el de días, 025).
 */
const val MAX_WIDGET_SCALE = 3f

/** Las esquinas redondeadas del widget, en dp. */
const val WIDGET_CORNER = 22f

/** Lo que solo hace la demo (debug): pintar el widget sin textos para medir el contraste. En la release nadie lo toca. */
object WidgetDemo {
    @Volatile var bare = false
}

/** Quién saca la franja de la foto: [decodeBand] en el móvil; los tests de píxeles (Robolectric no sabe decodificar por regiones) la cambian. */
internal fun interface BandDecoder {
    fun decode(context: Context, photo: com.trastealabs.tiempo.domain.SkyPhoto, widthPx: Int, heightPx: Int, sample: Int): Bitmap
}

internal var bandDecoder = BandDecoder { context, photo, w, h, sample -> decodeBand(context, photo, w, h, sample) }

/** Un texto pintado: su caja de línea en px del bitmap, el tamaño de su rol (en px), su peso, su opacidad y su letra. */
data class PaintedText(
    val text: String, val rect: RectF, val sizePx: Float, val weight: Int, val alpha: Float, val typeface: Typeface,
)

/** El resultado: la imagen, los textos pintados (vacío con `bare`) y el velo que se midió. */
class WidgetImage(
    val bitmap: Bitmap, val texts: List<PaintedText>, val veil: VeilSolution, val phraseShown: Boolean = false,
    /** 025: cuántas horas y días se pintaron (los que lee TalkBack). */
    val hoursShown: Int = 0, val daysShown: Int = 0,
)

private class Role(val sizeDp: Float, val lineDp: Float, val weight: Int)

private fun role(style: TextStyle) = Role(style.fontSize.value, style.lineHeight.value, style.fontWeight!!.weight)

// Los roles del widget (plan, «De la maqueta a la escala»). La temperatura baja a displayMedium si no cabe.
private val PlaceRole = role(CristalType.titleMedium)
private val TempRole = role(CristalType.displayLarge)
private val TempSmallRole = role(CristalType.displayMedium)
private val TempCompactRole = role(CristalType.displaySmall)
private val SkyRole = role(CristalType.titleSmall)
private val RangeRole = role(CristalType.bodyMedium)
private val HourLabelRole = role(CristalType.labelMedium)
private val ChipRole = role(CristalType.labelMedium)
private val EmptyRole = role(CristalType.labelLarge)
private val LineRole = role(CristalType.labelMedium)
private val PhraseRole = role(CristalType.bodySmall)

@FontRes
private fun fontOf(weight: Int): Int = when (weight) {
    300 -> R.font.google_sans_flex_300
    400 -> R.font.google_sans_flex_400
    500 -> R.font.google_sans_flex_500
    600 -> R.font.google_sans_flex_600
    else -> R.font.google_sans_flex_700
}

private const val TEXT = 0.92f
private const val MUTED = 0.75f


private class IconOp(@DrawableRes val res: Int, val rect: RectF, val tint: Int?)

private class PillOp(val rect: RectF, val color: Int)

/** Los márgenes del 4×2 de la maqueta (dp). */
private const val PAD_X = 14f
private const val PAD_TOP = 10f
private const val PAD_BOTTOM = 8f
private const val TOP_ROW = 20f
private const val MAX_CELLS = 6
private const val MOON_BOX = 26f
private const val MOON_DISC = 22f
private const val CHIP_MIN = 58f
private const val NAME_MIN = 36f

/** 025: lo mínimo que mide una celda de hora o de día (dp); con «100 %» al lado del icono, algo más. */
private const val CELL_MIN = 48f
private const val CELL_MIN_RAIN = 58f

/** 025: el hueco entre la fila de horas y la de días (dp). */
private const val ROWS_GAP = 8f

/** Los márgenes del 4×1 y del 2×1 de la maqueta (dp). */
private const val M_PAD_L = 12f
private const val M_PAD_R = 10f
private const val M_CELL_W = 40f
private const val M_GAP = 8f
private const val M_MOON_BOX = 20f
private const val S_MOON_BOX = 22f
private const val PILL_H = 20f
private const val LINE_GAP = 2f

/** 025: el ancho (dp) desde el que el 4×1 lleva tres horas; por debajo, dos (un 3×1, o un 4×1 estrecho, que así deja sitio al aviso). */
private const val M_THREE_HOURS_FROM = 300f

/** 025: y por debajo de este, una (un 3×1, de 200 a 250 dp: así caben el cielo o la lluvia, la etiqueta y el aviso). */
private const val M_TWO_HOURS_FROM = 260f

/** El porcentaje de lluvia junto al icono de una hora o un día (025). */
private val RainRole = role(CristalType.labelSmall)

/**
 * Pinta el widget de [frame] en un bitmap de [widthDp] × [heightDp] a `min(density, MAX_WIDGET_SCALE)` px por dp. [moon]
 * es la luna de la NASA ya calculada (solo con `frame.moon` ≠ NONE). Con [bare] solo van la foto y el velo (para medir el
 * contraste con capturas del móvil).
 */
fun paintWidget(
    context: Context, frame: WidgetFrame, widthDp: Float, heightDp: Float, density: Float, moon: MoonLook?, bare: Boolean = false,
): WidgetImage {
    val s = min(density, MAX_WIDGET_SCALE)
    val w = (widthDp * s).roundToInt().coerceAtLeast(1)
    val h = (heightDp * s).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { this.density = (s * 160).roundToInt() }
    val canvas = Canvas(bitmap)

    // 1. La foto, en su franja y sin estirarse.
    val band = bandDecoder.decode(context, frame.photo, w, h, 2)
    canvas.drawBitmap(band, null, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
    band.recycle()

    // 2. La maqueta de textos, con sus cajas.
    val plan = Plan(context, s, widthDp, heightDp)
    if (frame.place == null) {
        plan.empty(context.getString(if (frame.layout == WidgetLayout.SMALL) R.string.widget_open_app_short else R.string.widget_open_app))
    } else {
        when (frame.layout) {
            WidgetLayout.LARGE -> plan.large(frame)
            WidgetLayout.TALL -> plan.tall(frame)
            WidgetLayout.MEDIUM -> plan.medium(frame)
            WidgetLayout.SMALL -> plan.small(frame)
        }
    }

    // 3. El velo, medido con los textos reales sobre los píxeles de la foto.
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    var pillAlpha = 0f
    val layers = VEIL_LAYERS.getValue(frame.layout)
    val veil = if (frame.place == null) {
        solvePill(pixels, w, h, s, plan.emptyPill, base = 0.42f).also { pillAlpha = it.k }
    } else {
        solveVeil(pixels, w, h, s, plan.samples, layers)
    }
    if (frame.place != null) drawVeil(canvas, layers, veil.k, s, w, h)

    // 4. Píldoras, iconos, luna y textos (nada de esto con `bare`).
    if (!bare) {
        if (frame.place == null) {
            canvas.drawRoundRect(plan.emptyPill, plan.emptyPill.height() / 2, plan.emptyPill.height() / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((pillAlpha * 255).roundToInt(), VEIL_R, VEIL_G, VEIL_B)
            })
        }
        plan.pills.forEach { p ->
            canvas.drawRoundRect(p.rect, p.rect.height() / 2, p.rect.height() / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.color })
        }
        plan.icons.forEach { drawIcon(context, canvas, it) }
        if (moon != null && frame.moon.alpha > 0f && plan.moonDiameter > 0f) drawMoon(canvas, plan.moonCenter, plan.moonDiameter, moon, frame.moon.alpha)
        plan.texts.forEach { drawText(canvas, it) }
    }

    clearCorners(canvas, w.toFloat(), h.toFloat(), WIDGET_CORNER * s)
    return WidgetImage(
        bitmap, if (bare) emptyList() else plan.texts.map { it.painted }, veil,
        phraseShown = plan.phraseShown, hoursShown = plan.hoursShown, daysShown = plan.daysShown,
    )
}

/** Un texto por pintar: lo que lleva [PaintedText], su color y dónde queda su línea base. */
private class TextOp(val painted: PaintedText, val color: Int, val baseline: Float, val align: Paint.Align)

/** Lo que va en la esquina de arriba: el aviso, la nube tachada (dato viejo) o la hora del dato a secas. */
private enum class ChipKind { WARNING, OFFLINE, TIME }

/** La disposición: cada pieza con su caja en px. */
private class Plan(val context: Context, val s: Float, val widthDp: Float, val heightDp: Float) {
    val texts = ArrayList<TextOp>()
    val icons = ArrayList<IconOp>()
    val pills = ArrayList<PillOp>()
    val samples = ArrayList<TextSample>()
    var moonCenter = PointF2(0f, 0f)
    var moonDiameter = 0f
    var emptyPill = RectF()

    /** 018 P3: `true` si la frase del parte cabía y se pintó (si no, se pintó la palabra del cielo). */
    var phraseShown = false

    /** 025: cuántas horas y cuántos días se pintaron (los que lee TalkBack). */
    var hoursShown = 0
    var daysShown = 0

    private fun fontFace(weight: Int): Typeface =
        ResourcesCompat.getFont(context, fontOf(weight)) ?: Typeface.DEFAULT

    private fun paintOf(r: Role): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = fontFace(r.weight)
        textSize = r.sizeDp * s
        fontFeatureSettings = "tnum"
    }

    private fun width(text: String, r: Role): Float = paintOf(r).measureText(text)

    private fun widthDp(text: String, r: Role): Float = width(text, r) / s

    /** [text] recortado con «…» para que quepa en [maxDp]. */
    private fun fit(text: String, r: Role, maxDp: Float): String {
        val paint = paintOf(r)
        // Medio píxel de holgura: un ancho que se midió en dp y vuelve a px no da justo lo mismo, y no debe cortar.
        if (paint.measureText(text) <= maxDp * s + 0.5f) return text
        var t = text
        while (t.isNotEmpty() && paint.measureText("$t…") > maxDp * s + 0.5f) t = t.dropLast(1)
        return t.trimEnd() + "…"
    }

    /** Añade un texto de la caja de línea que empieza en ([xDp], [topDp]); [align] RIGHT/CENTER: [xDp] es el borde/centro. */
    private fun add(
        text: String, r: Role, xDp: Float, topDp: Float, alpha: Float, color: Int = Color.WHITE,
        align: Paint.Align = Paint.Align.LEFT, measured: Boolean = true, baselineDp: Float? = null,
    ): RectF {
        val paint = paintOf(r)
        val wPx = paint.measureText(text)
        val left = when (align) {
            Paint.Align.LEFT -> xDp * s
            Paint.Align.RIGHT -> xDp * s - wPx
            else -> xDp * s - wPx / 2
        }
        val fm = paint.fontMetrics
        val lineH = r.lineDp * s
        val top = if (baselineDp != null) baselineDp * s - ((lineH - (fm.descent - fm.ascent)) / 2 - fm.ascent) else topDp * s
        val base = top + (lineH - (fm.descent - fm.ascent)) / 2 - fm.ascent
        val rect = RectF(left, top, left + wPx, top + lineH)
        val painted = PaintedText(text, rect, r.sizeDp * s, r.weight, alpha, paint.typeface)
        texts.add(TextOp(painted, color, base, Paint.Align.LEFT))
        if (measured) samples.add(TextSample(rect, alpha))
        return rect
    }

    private fun icon(@DrawableRes res: Int, leftDp: Float, centerYDp: Float, sizeDp: Float, tint: Int? = null) {
        icons.add(IconOp(res, RectF(leftDp * s, (centerYDp - sizeDp / 2) * s, (leftDp + sizeDp) * s, (centerYDp + sizeDp / 2) * s), tint))
    }

    /** Una píldora de [widthDp] centrada en [cy] desde [left], con su icono y su texto ya recortado. */
    private fun pill(left: Float, cy: Float, w: Float, bg: Int, ink: Int, @DrawableRes res: Int, text: String, measured: Boolean) {
        pills.add(PillOp(RectF(left * s, (cy - PILL_H / 2) * s, (left + w) * s, (cy + PILL_H / 2) * s), bg))
        icon(res, left + 6f, cy, 13f, tint = ink)
        add(text, ChipRole, left + 6f + 13f + 3f, cy - ChipRole.lineDp / 2, 1f, color = ink, measured = measured)
    }

    /** Antes de abrir la app: «Abre la app para empezar» en su píldora, en medio. */
    fun empty(text: String) {
        val tw = width(text, EmptyRole) / s
        val pillW = 14f + 18f + 8f + tw + 14f
        val pillH = 34f
        val left = (widthDp - pillW) / 2
        val top = (heightDp - pillH) / 2
        emptyPill = RectF(left * s, top * s, (left + pillW) * s, (top + pillH) * s)
        icon(R.drawable.ic_wx_touch, left + 14f, top + pillH / 2, 18f)
        add(text, EmptyRole, left + 14f + 18f + 8f, top + pillH / 2 - EmptyRole.lineDp / 2, 1f, measured = false)
    }

    private fun hoursHeight() = HourLabelRole.lineDp + 1f + 18f + 1f + HourLabelRole.lineDp

    /** 4×2: arriba sitio y etiqueta; en medio, temperatura y lo que viene; abajo, las próximas horas. */
    fun large(frame: WidgetFrame) {
        val hoursTop = heightDp - PAD_BOTTOM - hoursHeight()
        topRow(frame, PAD_X, widthDp - PAD_X, PAD_TOP + TOP_ROW / 2, MOON_BOX)
        middle(frame, PAD_TOP + TOP_ROW, hoursTop)
        hoursShown = cells(frame.hours.map { Cell(it.label, it.icon, it.temp, null, it.rain) }, hoursTop)
    }

    /** 025, el de días: el 4×2 y debajo una fila con los próximos días. */
    fun tall(frame: WidgetFrame) {
        val daysTop = heightDp - PAD_BOTTOM - hoursHeight()
        val hoursTop = daysTop - ROWS_GAP - hoursHeight()
        topRow(frame, PAD_X, widthDp - PAD_X, PAD_TOP + TOP_ROW / 2, MOON_BOX)
        middle(frame, PAD_TOP + TOP_ROW, hoursTop)
        hoursShown = cells(frame.hours.map { Cell(it.label, it.icon, it.temp, null, it.rain) }, hoursTop)
        daysShown = cells(frame.days.map { Cell(it.label, it.icon, it.max, it.min, it.rain) }, daysTop)
    }

    /**
     * La fila del sitio, de [left] a [right] dp y centrada en [cy]: nombre, luna de [moonBox] dp y etiqueta. La etiqueta es
     * el aviso; si no hay, la nube tachada con «Sin conexión · 08:20» (o solo la hora si no cabe) cuando el dato es viejo;
     * si no, la hora del dato a secas (solo en el 4×2 y el de días). 025: con aviso y dato viejo, la nube tachada y la hora
     * van en lugar del alfiler, detrás del nombre.
     */
    private fun topRow(frame: WidgetFrame, left: Float, right: Float, cy: Float, moonBox: Float) {
        val warning = frame.warning
        val age = frame.age
        val wide = frame.layout == WidgetLayout.LARGE || frame.layout == WidgetLayout.TALL
        val kind = when {
            warning != null -> ChipKind.WARNING
            age?.stale == true -> ChipKind.OFFLINE
            age != null && wide -> ChipKind.TIME
            else -> null
        }
        val pinSpace = 14f + 3f
        val gap = 6f
        val isPill = kind == ChipKind.WARNING || kind == ChipKind.OFFLINE
        val chipPad = if (isPill) 6f + 13f + 3f + 8f else 0f
        val fullName = frame.place.orEmpty()
        val fullNameFloor = min(widthDp(fullName, PlaceRole), max(NAME_MIN, widthDp(fullName.take(6) + "…", PlaceRole)))
        val stale = warning != null && age?.stale == true
        // Lo mínimo de la etiqueta: el aviso, su primera palabra (y en apuros 58 dp); sin conexión, la hora entera.
        val chipMin = when (kind) {
            ChipKind.WARNING -> max(CHIP_MIN, chipPad + widthDp(warning!!.text.substringBefore(" · ").substringBefore(' ') + "…", ChipRole))
            ChipKind.OFFLINE, ChipKind.TIME -> chipPad + widthDp(age!!.time.shown, ChipRole)
            null -> 0f
        }
        val longNote = if (stale) widthDp(" · ${age!!.time.shown}", PlaceRole) else 0f
        // 025: la luna, solo si deja sitio a lo que importa (en un 4×1 estrecho con aviso o dato viejo, no).
        val moonOn = frame.moon.alpha > 0f &&
            right - left - (moonBox + 6f) - pinSpace - gap >= fullNameFloor + longNote + chipMin
        val moonSpace = if (moonOn) moonBox + 6f else 0f
        val base = right - left - moonSpace - pinSpace - gap
        // Con aviso y dato viejo, la hora del dato va tras la nube tachada; si con el nombre no queda sitio para el aviso,
        // el nombre se va (el aviso y la edad pesan más que saber cuál de los sitios es); si aun así no cabe la hora, queda
        // la nube tachada en lugar del alfiler (y TalkBack lo dice entero).
        val dropName = stale && fullNameFloor + longNote + CHIP_MIN > base
        val shortNote = if (stale) age!!.time.shown else null
        val showNote = stale && (!dropName || CHIP_MIN + widthDp(shortNote!!, ChipRole) + gap <= base)
        val name = if (dropName) "" else fullName
        val staleNote = if (!showNote) null else if (dropName) shortNote else " · $shortNote"
        val noteW = staleNote?.let { widthDp(it, if (dropName) ChipRole else PlaceRole) } ?: 0f
        var avail = right - left - moonSpace - pinSpace - noteW - (if (kind != null) gap else 0f)
        var nameW = widthDp(name, PlaceRole)
        val nameFloor = if (dropName) 0f else fullNameFloor

        // El texto de la etiqueta: sin conexión, con palabras si caben junto al nombre; si no, la hora sola.
        val chipText = when (kind) {
            // «Vientos · hasta las 15:20» si cabe con el nombre; si no, «Vientos» entero antes que «Vientos · hasta las 1…».
            ChipKind.WARNING -> warning!!.text.let { full ->
                val short = full.substringBefore(" · ")
                if (short == full || chipPad + widthDp(full, ChipRole) + nameFloor <= avail) full else short
            }
            ChipKind.OFFLINE -> {
                val words = context.getString(R.string.widget_until_offline, context.getString(R.string.widget_offline), age!!.time.shown)
                if (chipPad + widthDp(words, ChipRole) + nameFloor <= avail) words else age.time.shown
            }
            ChipKind.TIME -> age!!.time.shown
            null -> null
        }
        var chipW = if (chipText == null) 0f else chipPad + widthDp(chipText, ChipRole)
        var pinOn = true
        val overflow = chipW + nameW - avail
        if (overflow > 0f) {
            // Como la maqueta (la etiqueta se encoge mucho antes que el nombre): primero cede el aviso, hasta su mínimo; si
            // aún no cabe, el nombre.
            val chipCut = if (kind == ChipKind.WARNING) min(chipW - min(chipMin, chipW), overflow).coerceAtLeast(0f) else 0f
            chipW -= chipCut
            nameW = max(nameFloor, nameW - (overflow - chipCut))
            if (chipW + nameW > avail) {
                if (kind == ChipKind.WARNING) {
                    chipW = max(min(CHIP_MIN, chipW), avail - nameW)
                    nameW = max(0f, avail - chipW)
                } else {
                    // La hora de un dato viejo no se recorta nunca: el nombre cede, y sin nombre tampoco va el alfiler.
                    nameW = max(0f, avail - chipW)
                }
            }
        }
        val shownName = if (name.isEmpty() || nameW < widthDp(name.take(2) + "…", PlaceRole)) "" else fit(name, PlaceRole, nameW)
        if (shownName.isEmpty() && staleNote == null && !stale) {
            pinOn = false
            avail += pinSpace
        }
        if (kind != null) chipW = min(chipW, avail - (if (shownName.isEmpty()) 0f else widthDp(shownName, PlaceRole)) + 0.5f)
        val textLeft = if (pinOn) left + pinSpace else left
        if (pinOn) icon(if (stale) R.drawable.ic_wx_cloud_off else R.drawable.ic_wx_location, left, cy, 14f)
        val nameRect = if (shownName.isEmpty()) RectF(textLeft * s, 0f, textLeft * s, 0f)
            else add(shownName, PlaceRole, textLeft, cy - PlaceRole.lineDp / 2, TEXT)
        // Sin nombre, la hora va en la letra de la etiqueta, para dejar sitio al aviso.
        if (staleNote != null) {
            val r = if (dropName) ChipRole else PlaceRole
            add(staleNote, r, nameRect.right / s, cy - r.lineDp / 2, MUTED)
        }

        var x = right
        if (chipText != null && chipW > 0f) {
            val chipLeft = x - chipW
            when (kind) {
                ChipKind.WARNING -> pill(
                    chipLeft, cy, chipW, warningColor(warning!!.level), warningTextColor(warning.level), R.drawable.ic_wx_warning,
                    fit(chipText, ChipRole, chipW - chipPad), measured = false,
                )
                ChipKind.OFFLINE -> pill(
                    chipLeft, cy, chipW, Color.argb(128, VEIL_R, VEIL_G, VEIL_B), Color.WHITE, R.drawable.ic_wx_cloud_off,
                    fit(chipText, ChipRole, chipW - chipPad), measured = true,
                )
                else -> add(chipText, ChipRole, x, cy - ChipRole.lineDp / 2, MUTED, align = Paint.Align.RIGHT)
            }
            x = chipLeft - gap
        }
        if (moonOn) {
            moonDiameter = moonBox * (MOON_DISC / MOON_BOX) * s
            moonCenter = PointF2((x - moonBox / 2) * s, cy * s)
        }
    }

    /**
     * 4×1: a la izquierda sitio (y etiqueta), temperatura y, a su lado, lo que viene (la lluvia; si no, el cielo) con la
     * máxima y la mínima; a la derecha, tres horas (dos si es estrecho).
     */
    fun medium(frame: WidgetFrame) {
        val count = if (widthDp >= M_THREE_HOURS_FROM) 3 else if (widthDp >= M_TWO_HOURS_FROM) 2 else 1
        val hoursW = M_CELL_W * count
        val hoursLeft = widthDp - M_PAD_R - hoursW
        val leftRight = hoursLeft - M_GAP
        val tempH = TempCompactRole.lineDp
        val top = (heightDp - (TOP_ROW + tempH)) / 2
        topRow(frame, M_PAD_L, leftRight, top + TOP_ROW / 2, M_MOON_BOX)
        val cy = top + TOP_ROW + tempH / 2
        val digits = digitsHeightDp(frame.temp, TempCompactRole)
        val tempRect = add(frame.temp, TempCompactRole, M_PAD_L, 0f, TEXT, baselineDp = cy + digits / 2)
        val condLeft = tempRect.right / s + M_GAP
        // Lo que viene puede usar el hueco de antes de las horas (017 H3); el máx · mín se recorta primero.
        conditions(frame, condLeft, leftRight + M_GAP, cy, 15f, Paint.Align.LEFT)
        hoursShown = cells(frame.hours.map { Cell(it.label, it.icon, it.temp, null, null) }, (heightDp - hoursHeight()) / 2, hoursLeft, M_CELL_W, count)
    }

    /**
     * El bloque de al lado de la temperatura, de [leftDp] a [rightDp] y centrado en [cy]: arriba, con su icono, la lluvia
     * que viene, la frase del parte (solo 4×2 y de días) o la palabra del cielo; abajo, «Máx 26° · Mín 12°». La lluvia y
     * la frase van en una o dos líneas, nunca recortadas: si la lluvia no cabe en una, va en dos y el máx · mín se queda
     * fuera si tampoco cabe; la frase que no cabe entera deja paso a la palabra del cielo.
     */
    private fun conditions(
        frame: WidgetFrame, leftDp: Float, rightDp: Float, cy: Float, iconSize: Float, align: Paint.Align, maxH: Float = Float.MAX_VALUE,
    ) {
        val rowGap = 4f
        val availW = rightDp - leftDp
        val textW = availW - iconSize - rowGap
        val range = frame.range
        val rangeRole = if (range.isEmpty() || widthDp(range, RangeRole) <= availW) RangeRole else PhraseRole

        // Qué va arriba y en cuántas líneas.
        var role = SkyRole
        var lines: List<String> = listOf(frame.skyText)
        var icon = frame.skyIcon
        val rain = frame.rain
        if (rain != null) {
            icon = frame.rainIcon
            lines = if (widthDp(rain, SkyRole) <= textW) {
                listOf(rain)
            } else {
                role = PhraseRole
                val shorter = rain.replace(" las ", " ")
                wrap(rain, PhraseRole, textW) ?: wrap(shorter, PhraseRole, textW) ?: listOf(fit(shorter, PhraseRole, textW))
            }
        } else if (frame.phrase != null) {
            val wrapped = wrap(frame.phrase, PhraseRole, textW)
            if (wrapped != null) {
                role = PhraseRole
                lines = wrapped
                phraseShown = true
            }
        }
        if (role == SkyRole && lines.size == 1) {
            // Sin sitio ni para «Nub…», solo el icono (el cielo lo dice TalkBack).
            lines = listOf(fit(lines[0], SkyRole, textW).takeIf { it.removeSuffix("…").length >= 3 || it == lines[0] } ?: "")
        }
        // El máx · mín va entero o no va: recortado («Máx 18° · M…») no se entiende.
        // 025: y solo si el bloque cabe en su hueco, sin pisar la fila de arriba ni las horas.
        val showRange = range.isNotEmpty() && widthDp(range, rangeRole) <= availW && (lines.size == 1 || frame.layout != WidgetLayout.MEDIUM) &&
            lines.size * role.lineDp + rangeRole.lineDp <= maxH
        val shownRange = if (showRange) range else ""
        val blockH = lines.size * role.lineDp + if (showRange) rangeRole.lineDp else 0f
        val top = cy - blockH / 2
        val firstW = widthDp(lines.first(), role)
        if (align == Paint.Align.RIGHT) {
            lines.forEachIndexed { i, line -> if (line.isNotEmpty()) add(line, role, rightDp, top + i * role.lineDp, TEXT, align = Paint.Align.RIGHT) }
            icon(icon, rightDp - firstW - rowGap - iconSize, top + role.lineDp / 2, iconSize)
            if (showRange) add(shownRange, rangeRole, rightDp, top + lines.size * role.lineDp, MUTED, align = Paint.Align.RIGHT)
        } else {
            icon(icon, leftDp, top + role.lineDp / 2, iconSize)
            lines.forEachIndexed { i, line -> if (line.isNotEmpty()) add(line, role, leftDp + iconSize + rowGap, top + i * role.lineDp, TEXT) }
            if (showRange) add(shownRange, rangeRole, leftDp, top + lines.size * role.lineDp, MUTED)
        }
    }

    /**
     * 2×1: icono y temperatura (y la luna); debajo, una línea con lo más importante que quepa: el aviso (y la nube tachada
     * si además el dato es viejo), el dato viejo, la lluvia que viene o «Máx 26° · Mín 12°».
     */
    fun small(frame: WidgetFrame) {
        val rowH = TempCompactRole.lineDp
        val top = (heightDp - (rowH + LINE_GAP + PILL_H)) / 2
        val cy = top + rowH / 2
        val iconSize = 24f
        icon(frame.skyIcon, M_PAD_L, cy, iconSize)
        val digits = digitsHeightDp(frame.temp, TempCompactRole)
        val tempRect = add(frame.temp, TempCompactRole, M_PAD_L + iconSize + 6f, 0f, TEXT, baselineDp = cy + digits / 2)
        if (frame.moon.alpha > 0f) {
            val right = widthDp - M_PAD_R
            if (right - S_MOON_BOX >= tempRect.right / s + 4f) {
                moonDiameter = S_MOON_BOX * (MOON_DISC / MOON_BOX) * s
                moonCenter = PointF2((right - S_MOON_BOX / 2) * s, cy * s)
            }
        }
        val lineCy = top + rowH + LINE_GAP + PILL_H / 2
        val availW = widthDp - M_PAD_L - M_PAD_R
        val chipPad = 6f + 13f + 3f + 8f
        val warning = frame.warning
        val age = frame.age
        when {
            warning != null -> {
                // Con el dato viejo, detrás de la píldora la nube tachada y la hora (o solo la nube si no cabe): la hora
                // manda sobre el nombre entero del aviso, que se recorta hasta 58 dp (hallazgo 1: nunca un dato viejo sin decirlo).
                val note = if (age?.stale == true) age.time.shown else null
                val noteW = note?.let { 4f + 13f + 3f + widthDp(it, ChipRole) } ?: 0f
                val shownNote = note != null && CHIP_MIN + noteW <= availW
                val room = availW - (if (note == null) 0f else if (shownNote) noteW else 4f + 13f)
                val text = fit(warning.text, ChipRole, room - chipPad)
                val pillW = chipPad + widthDp(text, ChipRole)
                pill(M_PAD_L, lineCy, pillW, warningColor(warning.level), warningTextColor(warning.level), R.drawable.ic_wx_warning, text, measured = false)
                if (note != null) {
                    icon(R.drawable.ic_wx_cloud_off, M_PAD_L + pillW + 4f, lineCy, 13f)
                    if (shownNote) add(note, ChipRole, M_PAD_L + pillW + 4f + 13f + 3f, lineCy - ChipRole.lineDp / 2, MUTED)
                }
            }
            age?.stale == true -> {
                val words = context.getString(R.string.widget_until_offline, context.getString(R.string.widget_offline), age.time.shown)
                val text = if (chipPad + widthDp(words, ChipRole) <= availW) words else fit(age.time.shown, ChipRole, availW - chipPad)
                pill(M_PAD_L, lineCy, chipPad + widthDp(text, ChipRole), Color.argb(128, VEIL_R, VEIL_G, VEIL_B), Color.WHITE, R.drawable.ic_wx_cloud_off, text, measured = true)
            }
            frame.rain != null -> {
                icon(frame.rainIcon, M_PAD_L, lineCy, 14f)
                // Si no cabe, sin el «las» («Lluvia hasta 13:00») antes que con la hora cortada.
                val room = availW - 18f
                val text = listOf(frame.rain, frame.rain.replace(" las ", " ")).firstOrNull { widthDp(it, LineRole) <= room }
                    ?: fit(frame.rain.replace(" las ", " "), LineRole, room)
                add(text, LineRole, M_PAD_L + 18f, lineCy - LineRole.lineDp / 2, TEXT)
            }
            frame.range.isNotEmpty() && widthDp(frame.range, LineRole) <= availW ->
                add(frame.range, LineRole, M_PAD_L, lineCy - LineRole.lineDp / 2, MUTED)
        }
    }

    /** La parte de en medio del 4×2 y del de días: la temperatura a la izquierda y [conditions] a la derecha. */
    private fun middle(frame: WidgetFrame, zoneTop: Float, zoneBottom: Float) {
        val cy = (zoneTop + zoneBottom) / 2
        val zoneH = zoneBottom - zoneTop
        // La cifra de 57 sp si sus dígitos caben entre la fila de arriba y las horas; si no, la de 45.
        val big = digitsHeightDp(frame.temp, TempRole) + 4f <= zoneH
        val r = if (big) TempRole else TempSmallRole
        val digits = digitsHeightDp(frame.temp, r)
        val tempRect = add(frame.temp, r, PAD_X, 0f, TEXT, baselineDp = cy + digits / 2)
        conditions(frame, tempRect.right / s + 10f, widthDp - PAD_X, cy, 18f, Paint.Align.RIGHT, maxH = zoneH)
    }

    /**
     * [text] partido por palabras en una o dos líneas de [maxDp] como mucho (la maqueta de 018: cada palabra a la línea de
     * antes si cabe), o `null` si no cabe entera en dos: nunca se recorta ni se pone «…». Una palabra suelta más ancha que la línea tampoco cabe.
     */
    private fun wrap(text: String, r: Role, maxDp: Float): List<String>? {
        val words = text.trim().split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty() || maxDp <= 0f) return null
        val lines = mutableListOf("")
        for (word in words) {
            val joined = if (lines.last().isEmpty()) word else lines.last() + " " + word
            if (widthDp(joined, r) <= maxDp) lines[lines.lastIndex] = joined else lines.add(word)
        }
        return lines.takeIf { it.size <= 2 && it.all { line -> widthDp(line, r) <= maxDp } }
    }

    /** Una celda de la fila de horas o de días: arriba la etiqueta, en medio el icono (y la lluvia), abajo la cifra (y la mínima). */
    private class Cell(val label: String, @DrawableRes val icon: Int, val value: String, val second: String?, val rain: String?)

    /**
     * Una fila de celdas desde [top]. En el 4×2 y el de días, tantas como quepan a lo ancho (como mucho 6, y algo más
     * anchas si alguna lleva «60 %» junto al icono); en el 4×1, [count] de [cellW]. Con menos celdas que sitio (017 H4),
     * el ancho se reparte entre las que hay. Devuelve cuántas pintó.
     */
    private fun cells(all: List<Cell>, top: Float, left: Float = PAD_X, cellW: Float? = null, count: Int? = null): Int {
        val rowW = if (cellW != null && count != null) cellW * count else widthDp - 2 * PAD_X
        val fits = count ?: run {
            val minW = if (all.take(MAX_CELLS).any { it.rain != null }) CELL_MIN_RAIN else CELL_MIN
            (rowW / minW).toInt().coerceIn(1, MAX_CELLS)
        }
        val shown = all.take(fits)
        if (shown.isEmpty()) return 0
        val shareW = rowW / shown.size
        shown.forEachIndexed { i, c ->
            val cx = left + shareW * (i + 0.5f)
            add(c.label, HourLabelRole, cx, top, MUTED, align = Paint.Align.CENTER)
            val iconTop = top + HourLabelRole.lineDp + 1f
            val rain = c.rain
            if (rain == null) {
                icon(c.icon, cx - 9f, iconTop + 9f, 18f)
            } else {
                // El icono y su «60 %» juntos, centrados en la celda.
                val rw = widthDp(rain, RainRole)
                val groupW = 18f + 2f + rw
                icon(c.icon, cx - groupW / 2, iconTop + 9f, 18f)
                add(rain, RainRole, cx - groupW / 2 + 20f, iconTop + 9f - RainRole.lineDp / 2, TEXT)
            }
            val valueTop = iconTop + 18f + 1f
            val second = c.second
            if (second == null) {
                add(c.value, HourLabelRole, cx, valueTop, TEXT, align = Paint.Align.CENTER)
            } else {
                // Un día: máxima y mínima en la misma línea, la mínima más apagada (como la lista de días de la app).
                val gap = 5f
                val total = widthDp(c.value, HourLabelRole) + gap + widthDp(second, HourLabelRole)
                val x0 = cx - total / 2
                val maxRect = add(c.value, HourLabelRole, x0, valueTop, TEXT)
                add(second, HourLabelRole, maxRect.right / s + gap, valueTop, MUTED)
            }
        }
        return shown.size
    }

    /** Lo que miden los dígitos de [text] (sin la caja de línea), en dp. */
    private fun digitsHeightDp(text: String, r: Role): Float {
        val bounds = Rect()
        paintOf(r).getTextBounds(text, 0, text.length, bounds)
        val h = bounds.height() / s
        return if (h > 0f) h else r.sizeDp * 0.73f // sin medida (Robolectric heredado): la altura de un dígito
    }
}

private class PointF2(val x: Float, val y: Float)

private fun drawText(canvas: Canvas, op: TextOp) {
    val p = op.painted
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = p.typeface
        textSize = p.sizePx
        fontFeatureSettings = "tnum"
        color = op.color
        alpha = (p.alpha * 255).roundToInt()
    }
    canvas.drawText(p.text, p.rect.left, op.baseline, paint)
}

private fun drawIcon(context: Context, canvas: Canvas, op: IconOp) {
    val d = ContextCompat.getDrawable(context, op.res)?.mutate() ?: return
    op.tint?.let { d.setTint(it) }
    d.setBounds(op.rect.left.roundToInt(), op.rect.top.roundToInt(), op.rect.right.roundToInt(), op.rect.bottom.roundToInt())
    d.draw(canvas)
}

/** La luna de la NASA (ya iluminada, con 4 px de margen) escalada al disco de [diameter] px, con su opacidad. */
private fun drawMoon(canvas: Canvas, center: PointF2, diameter: Float, moon: MoonLook, alpha: Float) {
    val photo = moon.lit ?: return
    val k = diameter / (2 * moonRadius(photo.width))
    val matrix = Matrix().apply {
        setScale(k, k)
        postTranslate(center.x - photo.width / 2f * k, center.y - photo.height / 2f * k)
    }
    canvas.drawBitmap(photo, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.alpha = (alpha * 255).roundToInt() })
}

/** Las paradas del degradado de una capa: pleno hasta [fullAt] (0 a 1) y luego la rampa de [veilFade] en [FADE_STOPS] pasos. */
internal fun veilStops(fullAt: Float, alpha: Float): Pair<FloatArray, IntArray> {
    val n = FADE_STOPS
    val stops = FloatArray(n + 2)
    val colors = IntArray(n + 2)
    stops[0] = 0f
    colors[0] = Color.argb((alpha * 255).roundToInt(), VEIL_R, VEIL_G, VEIL_B)
    for (i in 0..n) {
        val t = i / n.toFloat()
        stops[i + 1] = fullAt + (1f - fullAt) * t
        colors[i + 1] = Color.argb((alpha * veilFade(t) * 255).roundToInt(), VEIL_R, VEIL_G, VEIL_B)
    }
    return stops to colors
}

private const val FADE_STOPS = 12

/** Las capas del velo, una encima de otra: cada una, tinta que se desvanece desde su lado (o plana, `ALL`). */
private fun drawVeil(canvas: Canvas, layers: List<VeilLayer>, k: Float, s: Float, w: Int, h: Int) {
    if (k <= 0.001f) return
    for (l in layers) {
        val a = min(VEIL_MAX, k * l.weight)
        val solid = Color.argb((a * 255).roundToInt(), VEIL_R, VEIL_G, VEIL_B)
        val paint = Paint()
        if (l.side == VeilSide.ALL) {
            paint.color = solid
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            continue
        }
        val full = l.fullDp * s
        val total = (l.fullDp + l.fadeDp) * s
        val (stops, colors) = veilStops(full / total, a)
        when (l.side) {
            VeilSide.TOP -> {
                paint.shader = LinearGradient(0f, 0f, 0f, total, colors, stops, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w.toFloat(), min(total, h.toFloat()), paint)
            }
            VeilSide.BOTTOM -> {
                paint.shader = LinearGradient(0f, h.toFloat(), 0f, h - total, colors, stops, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, max(0f, h - total), w.toFloat(), h.toFloat(), paint)
            }
            VeilSide.LEFT -> {
                paint.shader = LinearGradient(0f, 0f, total, 0f, colors, stops, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, min(total, w.toFloat()), h.toFloat(), paint)
            }
            VeilSide.RIGHT -> {
                paint.shader = LinearGradient(w.toFloat(), 0f, w - total, 0f, colors, stops, Shader.TileMode.CLAMP)
                canvas.drawRect(max(0f, w - total), 0f, w.toFloat(), h.toFloat(), paint)
            }
            VeilSide.ALL -> Unit
        }
    }
}

/** Las paradas del brillo: muchas, para que la curva `(1 − d)²` no deje escalones ni línea. */
private const val GLOW_STOPS = 16

/**
 * 026: el fondo de [backdrop] en [w] × [h] px, lo mismo que [WidgetBackdrop.colorAt]: el degradado en diagonal (la recta
 * de `GRADIENT_X·x/w + GRADIENT_Y·y/h`) y encima el brillo, un degradado radial con la curva de [glowFade].
 */
internal fun drawBackdrop(canvas: Canvas, backdrop: WidgetBackdrop, w: Float, h: Float) {
    val a = GRADIENT_X / w
    val b = GRADIENT_Y / h
    val n = a * a + b * b
    canvas.drawRect(0f, 0f, w, h, Paint().apply {
        shader = LinearGradient(0f, 0f, a / n, b / n, backdrop.top, backdrop.bottom, Shader.TileMode.CLAMP)
    })
    val radius = backdrop.glowRadius * max(w, h)
    val stops = FloatArray(GLOW_STOPS + 1) { it / GLOW_STOPS.toFloat() }
    val colors = IntArray(GLOW_STOPS + 1) { i ->
        val alpha = backdrop.glowAlpha * glowFade(stops[i])
        (backdrop.glow and 0x00FFFFFF) or ((alpha * 255).roundToInt().coerceIn(0, 255) shl 24)
    }
    canvas.drawRect(0f, 0f, w, h, Paint(Paint.DITHER_FLAG).apply {
        shader = RadialGradient(backdrop.glowX * w, backdrop.glowY * h, radius, colors, stops, Shader.TileMode.CLAMP)
    })
}

/** Deja transparente lo que queda fuera de las esquinas redondeadas del widget. */
private fun clearCorners(canvas: Canvas, w: Float, h: Float, radius: Float) {
    val outside = Path().apply {
        fillType = Path.FillType.EVEN_ODD
        addRect(0f, 0f, w, h, Path.Direction.CW)
        addRoundRect(0f, 0f, w, h, radius, radius, Path.Direction.CW)
    }
    canvas.drawPath(outside, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
}
