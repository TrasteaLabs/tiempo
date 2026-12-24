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
import com.trastealabs.tiempo.ui.scene.moonRadius
import com.trastealabs.tiempo.ui.theme.CristalType
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * El widget pintado entero en una imagen (010, P3): Glance solo admite letras del sistema por nombre, así que el fondo, los
 * textos con la letra de la app, los iconos, la luna y la píldora se dibujan aquí, a [MAX_WIDGET_SCALE] px por dp como
 * mucho. Glance solo pone la imagen (con su descripción) y el toque que abre la app. Pinta los cuatro tamaños (2×1, 4×1,
 * 4×2 y el de días, 025). 026: el fondo es un color diseñado por escena ([WidgetBackdrop]), sin foto ni velo, y todo lo
 * de encima sigue a su tinta ([WidgetInk]). 031: cifra, cielo de ahora y frase, seguidos y juntos.
 */
const val MAX_WIDGET_SCALE = 3f

/**
 * 031 (PLAT-16): lo que Android deja a las imágenes de un widget, en bytes por píxel de pantalla (6 × ancho × alto), y entre
 * cuántas se reparte: `SizeMode.Exact` guarda una por postura del móvil. Con targetSdk 37, pasarse deja el widget sin pintar.
 */
private const val BUDGET_BYTES_PER_PIXEL = 6f
private const val WIDGET_IMAGES = 2
private const val BUDGET_MARGIN = 0.9f

/** Los px por dp a los que se pinta un widget de [widthDp] × [heightDp] en una pantalla de [screenPixels] píxeles. */
fun widgetScale(widthDp: Float, heightDp: Float, density: Float, screenPixels: Long): Float {
    val budget = screenPixels * BUDGET_BYTES_PER_PIXEL * BUDGET_MARGIN / WIDGET_IMAGES / 4 // píxeles ARGB por imagen
    return min(min(density, MAX_WIDGET_SCALE), sqrt(budget / (widthDp * heightDp)))
}

/** Las esquinas redondeadas del widget, en dp. */
const val WIDGET_CORNER = 22f

/** Lo que solo hace la demo (debug): pintar el widget sin textos para medir el contraste. En la release nadie lo toca. */
object WidgetDemo {
    @Volatile var bare = false
}

/**
 * Un texto pintado: su caja de línea en px del bitmap, el tamaño de su rol (en px), su peso, su opacidad, su letra, su
 * color y, si va en una píldora, el color de esa píldora ([pill], `null` si va sobre el fondo).
 */
data class PaintedText(
    val text: String, val rect: RectF, val sizePx: Float, val weight: Int, val alpha: Float, val typeface: Typeface,
    val color: Int = Color.WHITE, val pill: Int? = null,
)

/** El resultado: la imagen, los textos pintados (vacío con `bare`) y el fondo que lleva. */
class WidgetImage(
    val bitmap: Bitmap, val texts: List<PaintedText>, val backdrop: WidgetBackdrop, val phraseShown: Boolean = false,
    /** 025: cuántas horas y días se pintaron (los que lee TalkBack). */
    val hoursShown: Int = 0, val daysShown: Int = 0,
)

/** Un rol de texto: su tamaño, la línea holgada y la apretada (dp), su peso y su espaciado (em). */
private class Role(val sizeDp: Float, val lineDp: Float, val weight: Int, val tracking: Float, val tightDp: Float = lineDp - 2f)

private fun role(style: TextStyle, lineDp: Float = style.lineHeight.value) =
    Role(style.fontSize.value, lineDp, style.fontWeight!!.weight, if (style.letterSpacing.isEm) style.letterSpacing.value else 0f)

// Los roles del widget, todos de la escala de la app. 031: el sitio baja a 14/500, porque es lo que menos cambia; la
// temperatura es de 57 (4×2 y de días) o de 45, y de 36 solo si es tan ancha que no deja sitio a lo de al lado.
private val PlaceRole = role(CristalType.titleSmall)
private val NoteRole = role(CristalType.bodyMedium)
private val TempRole = role(CristalType.displayLarge)
private val TempSmallRole = role(CristalType.displayMedium)
private val TempTightRole = role(CristalType.displaySmall)
private val SkyRole = role(CristalType.titleSmall)
private val PhraseRole = role(CristalType.bodyMedium)
private val RangeRole = role(CristalType.bodyMedium)
private val RangeSmallRole = role(CristalType.bodySmall)
private val HourLabelRole = role(CristalType.labelMedium)
private val RainRole = role(CristalType.labelSmall, lineDp = 12f)
private val ChipRole = role(CristalType.labelMedium)
private val EmptyRole = role(CristalType.labelLarge)
private val LineRole = role(CristalType.labelMedium)

@FontRes
private fun fontOf(weight: Int): Int = when (weight) {
    300 -> R.font.google_sans_flex_300
    400 -> R.font.google_sans_flex_400
    500 -> R.font.google_sans_flex_500
    600 -> R.font.google_sans_flex_600
    else -> R.font.google_sans_flex_700
}

private class IconOp(@DrawableRes val res: Int, val rect: RectF, val tint: Int)

/** Una píldora: su caja, su color y, si lo lleva, su borde de 1 dp. */
private class PillOp(val rect: RectF, val color: Int, val rim: Int? = null)

/** Los márgenes del 4×2 y del de días (dp). */
private const val PAD_X = 14f
private const val PAD_TOP = 10f
private const val PAD_BOTTOM = 7f
private const val TOP_ROW = 20f

/** El alfiler del sitio, su hueco hasta el nombre y lo que su dibujo se mete en la caja: ahí empieza también la cifra. */
private const val PIN = 14f
private const val PIN_SPACE = PIN + 3f
private const val PIN_INSET = 2f

/** Las píldoras: su alto, lo que ocupa todo menos el texto, lo mínimo de un aviso y su hueco con el nombre. */
private const val PILL_H = 20f
private const val CHIP_PAD = 6f + 13f + 3f + 8f
private const val CHIP_MIN = 58f
private const val CHIP_GAP = 6f
private const val NAME_MIN = 36f

/** 031: del grado al hueco del cielo de ahora, de ahí al texto, y del icono pequeño a su renglón. */
private const val SKY_GAP = 8f
private const val TEXT_GAP = 10f
private const val INLINE_GAP = 4f

/** Lo que ocupa el disco de la luna en el hueco del icono: los iconos traen su aire, la foto no. */
private const val MOON_DISC = 0.9f
private const val MOON_DARK_SIDE = 0x1AFFFFFF

/** Las filas de horas y de días (031): etiqueta, icono, cifra y, si hace falta, el % en su línea. */
private const val SIX_COLUMNS_FROM = 300f
private const val CELL_LINE = 14f
private const val CELL_ICON = 20f
private const val CELL_ICON_TIGHT = 16f
private const val CELL_HALF = 15f
private const val CELL_GAP = 6f
private const val PAIR_GAP = 4f

/** 025: el hueco entre la fila de horas y la de días, y lo que necesita la cifra encima (dp). */
private const val ROWS_GAP = 8f
private const val MIDDLE_MIN = 38f

/** El 4×1: márgenes, columnas de horas y los huecos entre sus filas (dp). */
private const val M_PAD = 12f
private const val M_CELL_W = 40f
private const val M_CELL_HALF = 11f
private const val M_GAP = 9f
private const val M_ROW_GAP = 4f
private const val M_BELOW = 8f

/** Lo de al lado de la cifra en el 4×1: dos renglones de alto, y el ancho por debajo del cual cede la cifra. */
private const val M_BESIDE_H = 38f
private const val M_BESIDE_MIN = 92f

/** 025: el ancho (dp) desde el que el 4×1 lleva tres horas; por debajo, dos (un 3×1, o un 4×1 estrecho, que así deja sitio al aviso). */
private const val M_THREE_HOURS_FROM = 300f

/** 025: y por debajo de este, una (un 3×1, de 200 a 250 dp: así caben el cielo o la lluvia, la etiqueta y el aviso). */
private const val M_TWO_HOURS_FROM = 260f

/** El 2×1: el cielo de ahora, su hueco con la cifra y el de la línea de debajo (dp). */
private const val S_ICON = 32f
private const val S_ICON_MIN = 20f
private const val S_ICON_GAP = 8f
private const val S_LINE_GAP = 8f

/** Antes de abrir la app: el alto de la píldora y el aire que deja a cada lado (dp). */
private const val EMPTY_H = 40f
private const val EMPTY_MARGIN = 16f

/**
 * Pinta el widget de [frame] en un bitmap de [widthDp] × [heightDp] a [widgetScale] px por dp. [moon] es la luna de la NASA
 * ya calculada (solo con `frame.moonPhase`). Con [bare] solo va el fondo (para medir el contraste con capturas del móvil).
 */
fun paintWidget(
    context: Context, frame: WidgetFrame, widthDp: Float, heightDp: Float, density: Float, moon: MoonLook?, bare: Boolean = false,
): WidgetImage {
    val screen = context.resources.displayMetrics
    val s = widgetScale(widthDp, heightDp, density, screen.widthPixels.toLong() * screen.heightPixels)
    val w = (widthDp * s).roundToInt().coerceAtLeast(1)
    val h = (heightDp * s).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { this.density = (s * 160).roundToInt() }
    val canvas = Canvas(bitmap)
    val backdrop = frame.backdrop

    // 1. El fondo de la escena.
    drawBackdrop(canvas, backdrop, w.toFloat(), h.toFloat())

    // 2. La maqueta de textos, con sus cajas.
    val plan = Plan(context, s, widthDp, heightDp, backdrop)
    if (frame.place == null) {
        plan.empty()
    } else {
        when (frame.layout) {
            WidgetLayout.LARGE -> plan.large(frame)
            WidgetLayout.TALL -> plan.tall(frame)
            WidgetLayout.MEDIUM -> plan.medium(frame)
            WidgetLayout.SMALL -> plan.small(frame)
        }
    }

    // 3. Píldoras, iconos, luna y textos (nada de esto con `bare`).
    if (!bare) {
        plan.pills.forEach { p ->
            val r = p.rect.height() / 2
            canvas.drawRoundRect(p.rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.color })
            p.rim?.let { rim ->
                // El borde, de 1 dp, por dentro de la píldora: no la agranda ni pisa lo de al lado.
                val half = s / 2
                val inner = RectF(p.rect).apply { inset(half, half) }
                canvas.drawRoundRect(inner, r - half, r - half, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = s
                    color = rim
                })
            }
        }
        plan.icons.forEach { drawIcon(context, canvas, it) }
        if (moon != null && plan.moonDiameter > 0f) drawMoon(canvas, plan.moonCenter, plan.moonDiameter, moon)
        plan.texts.forEach { drawText(canvas, it) }
    }

    clearCorners(canvas, w.toFloat(), h.toFloat(), WIDGET_CORNER * s)
    return WidgetImage(
        bitmap, if (bare) emptyList() else plan.texts.map { it.painted }, backdrop,
        phraseShown = plan.phraseShown, hoursShown = plan.hoursShown, daysShown = plan.daysShown,
    )
}

/** Un texto por pintar: lo que lleva [PaintedText], su color y dónde queda su línea base. */
private class TextOp(val painted: PaintedText, val color: Int, val baseline: Float, val spacing: Float)

/** Un renglón del bloque de al lado de la cifra; [muted], con la tinta secundaria. */
private class Row(val text: String, val role: Role, val muted: Boolean = false)

/**
 * Cómo se coloca el cielo de ahora respecto a la frase (031): [BIG] y [MID], en su hueco junto a la cifra, y el texto en su
 * columna; [INLINE], pequeño y delante del primer renglón, donde no hay sitio para más (4×1 y 3×2).
 */
private enum class Beside(val icon: Float) { BIG(38f), MID(28f), INLINE(18f) }

/** Qué se enseña en la fila de arriba: icono de delante, nombre, hora del dato y píldora. Se elige la primera que cabe. */
private class TopOption(
    @DrawableRes val pin: Int?, val named: Boolean, val note: String? = null, val chip: String? = null, val noteRole: Role = NoteRole,
)

/** La disposición: cada pieza con su caja en px. */
private class Plan(val context: Context, val s: Float, val widthDp: Float, val heightDp: Float, val backdrop: WidgetBackdrop) {
    val texts = ArrayList<TextOp>()
    val icons = ArrayList<IconOp>()
    val pills = ArrayList<PillOp>()

    /** 026: la tinta del fondo: color y opacidades de los dos roles de texto. */
    private val ink = backdrop.ink
    private val TEXT = ink.primary
    private val MUTED = ink.secondary
    var moonCenter = PointF2(0f, 0f)
    var moonDiameter = 0f

    /** 018 P3: `true` si la frase del parte cabía y se pintó (si no, se pintó la palabra del cielo). */
    var phraseShown = false

    /** 025: cuántas horas y cuántos días se pintaron (los que lee TalkBack). */
    var hoursShown = 0
    var daysShown = 0

    private fun fontFace(weight: Int): Typeface =
        ResourcesCompat.getFont(context, fontOf(weight)) ?: Typeface.DEFAULT

    // 031: cifras proporcionales. Las de ancho fijo separaban el número («2 4°») y le quitaban tamaño.
    private fun paintOf(r: Role): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = fontFace(r.weight)
        textSize = r.sizeDp * s
        letterSpacing = r.tracking
    }

    private fun widthDp(text: String, r: Role): Float = paintOf(r).measureText(text) / s

    /** [text] recortado con «…» para que quepa en [maxDp]. */
    private fun fit(text: String, r: Role, maxDp: Float): String {
        val paint = paintOf(r)
        // Medio píxel de holgura: un ancho que se midió en dp y vuelve a px no da justo lo mismo, y no debe cortar.
        if (paint.measureText(text) <= maxDp * s + 0.5f) return text
        var t = text
        while (t.isNotEmpty() && paint.measureText("$t…") > maxDp * s + 0.5f) t = t.dropLast(1)
        return t.trimEnd() + "…"
    }

    /**
     * Añade un texto de la caja de línea que empieza en ([xDp], [topDp]) y mide [lineDp]; [align] RIGHT/CENTER: [xDp] es el
     * borde/centro. Con [baselineDp], la caja se coloca para que la línea base caiga ahí.
     */
    private fun add(
        text: String, r: Role, xDp: Float, topDp: Float, alpha: Float, color: Int = ink.color,
        align: Paint.Align = Paint.Align.LEFT, baselineDp: Float? = null, pill: Int? = null, lineDp: Float = r.lineDp,
    ): RectF {
        val paint = paintOf(r)
        val wPx = paint.measureText(text)
        val left = when (align) {
            Paint.Align.LEFT -> xDp * s
            Paint.Align.RIGHT -> xDp * s - wPx
            else -> xDp * s - wPx / 2
        }
        val fm = paint.fontMetrics
        val lineH = lineDp * s
        val toBase = (lineH - (fm.descent - fm.ascent)) / 2 - fm.ascent
        val top = if (baselineDp != null) baselineDp * s - toBase else topDp * s
        val rect = RectF(left, top, left + wPx, top + lineH)
        val painted = PaintedText(text, rect, r.sizeDp * s, r.weight, alpha, paint.typeface, color, pill)
        texts.add(TextOp(painted, color, top + toBase, r.tracking))
        return rect
    }

    /** La línea base (dp) de un texto de rol [r] centrado en [cy]. */
    private fun baselineAt(r: Role, cy: Float): Float = paintOf(r).fontMetrics.let { cy - (it.ascent + it.descent) / 2 / s }

    /** Un icono (blanco en el recurso), tintado con la tinta del fondo salvo que se diga otro color. */
    private fun icon(@DrawableRes res: Int, leftDp: Float, centerYDp: Float, sizeDp: Float, tint: Int = ink.color) {
        icons.add(IconOp(res, RectF(leftDp * s, (centerYDp - sizeDp / 2) * s, (leftDp + sizeDp) * s, (centerYDp + sizeDp / 2) * s), tint))
    }

    /** 031: el cielo de ahora en su hueco de [sizeDp]: la luna real si toca ([WidgetFrame.moonPhase]) o su icono. Nunca las dos. */
    private fun skyNow(frame: WidgetFrame, leftDp: Float, cy: Float, sizeDp: Float) {
        if (frame.moonPhase == null) {
            icon(frame.skyIcon, leftDp, cy, sizeDp)
        } else {
            moonDiameter = sizeDp * MOON_DISC * s
            moonCenter = PointF2((leftDp + sizeDp / 2) * s, cy * s)
        }
    }

    // ---------- píldoras ----------

    private fun chipWidth(text: String) = CHIP_PAD + widthDp(text, ChipRole)

    /** Una píldora de [w] dp centrada en [cy] desde [left], con su icono y su texto ya recortado. */
    private fun pill(left: Float, cy: Float, w: Float, bg: Int, fg: Int, @DrawableRes res: Int, text: String, rim: Int? = null) {
        pills.add(PillOp(RectF(left * s, (cy - PILL_H / 2) * s, (left + w) * s, (cy + PILL_H / 2) * s), bg, rim))
        icon(res, left + 6f, cy, 13f, tint = fg)
        add(text, ChipRole, left + 6f + 13f + 3f, cy - ChipRole.lineDp / 2, 1f, color = fg, pill = bg)
    }

    /** La píldora de un aviso: su color de nivel sobre este fondo y, si no se distingue, su borde ([needsRim]). */
    private fun warningPill(left: Float, cy: Float, w: Float, level: WarningLevel, text: String) = pill(
        left, cy, w, warningPill(level, backdrop), warningPillText(level, backdrop), R.drawable.ic_wx_warning, text,
        rim = if (needsRim(level, backdrop)) ink.rim else null,
    )

    /** La píldora de «Sin conexión», con el fondo y el texto de la tinta. */
    private fun offlinePill(left: Float, cy: Float, w: Float, text: String) =
        pill(left, cy, w, ink.pill, ink.color, R.drawable.ic_wx_cloud_off, text)

    /** Antes de abrir la app: «Abre la app para empezar» en su píldora blanca, en medio; en corto si no deja aire a los lados. */
    fun empty() {
        val long = context.getString(R.string.widget_open_app)
        fun pillW(text: String) = 16f + 18f + 8f + widthDp(text, EmptyRole) + 16f
        val text = if ((widthDp - pillW(long)) / 2 >= EMPTY_MARGIN) long else context.getString(R.string.widget_open_app_short)
        val w = pillW(text)
        val h = min(EMPTY_H, heightDp - 8f)
        val left = (widthDp - w) / 2
        val cy = heightDp / 2
        pills.add(PillOp(RectF(left * s, (cy - h / 2) * s, (left + w) * s, (cy + h / 2) * s), Color.WHITE))
        icon(R.drawable.ic_wx_touch, left + 16f, cy, 18f, tint = WidgetInk.DARK.color)
        add(text, EmptyRole, left + 16f + 18f + 8f, cy - EmptyRole.lineDp / 2, 1f, color = WidgetInk.DARK.color, pill = Color.WHITE)
    }

    // ---------- los cuatro tamaños ----------

    /** 4×2: arriba el sitio y la hora del dato; en medio, cifra, cielo y frase, seguidos; abajo, las próximas horas. */
    fun large(frame: WidgetFrame) {
        val hours = frame.hours.take(columns()).map(::hourCell)
        val rowH = cellsHeight(hours, CELL_ICON)
        val top = heightDp - PAD_BOTTOM - rowH
        topRow(frame, PAD_X, widthDp - PAD_X, PAD_TOP + TOP_ROW / 2)
        middle(frame, PAD_TOP + TOP_ROW, top)
        hoursShown = cells(hours, top, edge(hours), CELL_ICON)
    }

    /** 025, el de días: el 4×2 y debajo una fila con los próximos días, en las mismas columnas (031). */
    fun tall(frame: WidgetFrame) {
        val hours = frame.hours.take(columns()).map(::hourCell)
        val days = frame.days.map { Cell(it.label, it.icon, it.max, it.min, it.rain) }.let { it.take(daysThatFit(it)) }
        // En el alto justo (190 dp) las dos filas se aprietan antes que la cifra.
        fun heights(icon: Float) = cellsHeight(hours, icon) to cellsHeight(days, icon)
        val zone = PAD_TOP + TOP_ROW
        val roomy = heights(CELL_ICON).let { heightDp - PAD_BOTTOM - it.first - it.second - ROWS_GAP - zone } >= MIDDLE_MIN
        val iconDp = if (roomy) CELL_ICON else CELL_ICON_TIGHT
        val (hoursH, daysH) = heights(iconDp)
        val daysTop = heightDp - PAD_BOTTOM - daysH
        val hoursTop = daysTop - (if (roomy) ROWS_GAP else ROWS_GAP / 2) - hoursH
        topRow(frame, PAD_X, widthDp - PAD_X, PAD_TOP + TOP_ROW / 2)
        middle(frame, zone, hoursTop)
        val shared = max(edge(hours), edge(days))
        val aligned = hours.size == days.size
        hoursShown = cells(hours, hoursTop, if (aligned) shared else edge(hours), iconDp)
        daysShown = cells(days, daysTop, if (aligned) shared else edge(days), iconDp)
    }

    /** La parte de en medio del 4×2 y del de días: la temperatura y, a su lado, el cielo de ahora y la frase ([beside]). */
    private fun middle(frame: WidgetFrame, zoneTop: Float, zoneBottom: Float) {
        val cy = (zoneTop + zoneBottom) / 2
        val zoneH = zoneBottom - zoneTop
        // La cifra de 57 sp si sus dígitos caben entre la fila de arriba y las horas; si no, la de 45.
        val r = if (digitsHeightDp(frame.temp, TempRole) + 4f <= zoneH) TempRole else TempSmallRole
        val temp = temperature(frame, r, PAD_X, cy + digitsHeightDp(frame.temp, r) / 2)
        beside(frame, temp.right / s, widthDp - PAD_X, cy, listOf(Beside.BIG, Beside.MID, Beside.INLINE), maxH = zoneH)
    }

    /**
     * 4×1: a la izquierda sitio (y etiqueta), temperatura y, a su lado, lo que viene (la lluvia; si no, el cielo) con la
     * máxima y la mínima; a la derecha, tres horas (dos si es estrecho). 031: la etiqueta de cada hora comparte línea base
     * con el sitio, su temperatura con la cifra grande, y el icono va a mitad de camino.
     */
    fun medium(frame: WidgetFrame) {
        val count = if (widthDp >= M_THREE_HOURS_FROM) 3 else if (widthDp >= M_TWO_HOURS_FROM) 2 else 1
        val lastCenter = widthDp - M_PAD - M_CELL_HALF
        val firstCenter = lastCenter - M_CELL_W * (count - 1)
        val right = firstCenter - M_CELL_HALF - M_GAP
        // Una cifra ancha («−12°») baja de tamaño antes que dejar sin sitio al cielo y a la máxima.
        val r = if (right - M_PAD - widthDp(frame.temp, TempSmallRole) - M_GAP >= M_BESIDE_MIN) TempSmallRole else TempTightRole
        val digits = digitsHeightDp(frame.temp, r)
        val top = (heightDp - (TOP_ROW + M_ROW_GAP + digits + M_BELOW)) / 2
        val rowCy = top + TOP_ROW / 2
        val base = top + TOP_ROW + M_ROW_GAP + digits
        val temp = temperature(frame, r, M_PAD, base)
        topRow(frame, M_PAD, right, rowCy, chipFrom = temp.right / s + M_GAP)
        beside(frame, temp.right / s, right, base - digits / 2, listOf(Beside.INLINE), maxH = M_BESIDE_H)

        val hours = frame.hours.take(count)
        val labelBase = baselineAt(PlaceRole, rowCy)
        val iconCy = (labelBase + base - digitsHeightDp("0", HourLabelRole)) / 2
        hours.forEachIndexed { i, h ->
            // Con menos horas que columnas (017 H4), las que hay se reparten el ancho.
            val cx = if (hours.size == 1) (firstCenter + lastCenter) / 2 else firstCenter + (lastCenter - firstCenter) * i / (hours.size - 1)
            add(h.shown, HourLabelRole, cx, 0f, MUTED, align = Paint.Align.CENTER, baselineDp = labelBase)
            icon(h.icon, cx - CELL_ICON / 2, iconCy, CELL_ICON)
            add(h.temp, HourLabelRole, cx, 0f, TEXT, align = Paint.Align.CENTER, baselineDp = base)
        }
        hoursShown = hours.size
    }

    /**
     * 2×1: temperatura y cielo de ahora (o la luna); debajo, una línea con lo más importante que quepa: el aviso (y la nube
     * tachada si además el dato es viejo), el dato viejo, la lluvia que viene o «Máx 26° · Mín 12°».
     */
    fun small(frame: WidgetFrame) {
        val availW = widthDp - 2 * M_PAD
        val iconFor = { r: Role -> min(S_ICON, availW - widthDp(frame.temp, r) - S_ICON_GAP) }
        val r = if (iconFor(TempSmallRole) >= S_ICON_MIN) TempSmallRole else TempTightRole
        val digits = digitsHeightDp(frame.temp, r)
        val top = (heightDp - (digits + S_LINE_GAP + PILL_H)) / 2
        val temp = temperature(frame, r, M_PAD, top + digits)
        if (iconFor(r) >= S_ICON_MIN) skyNow(frame, temp.right / s + S_ICON_GAP, top + digits / 2, iconFor(r))
        smallLine(frame, top + digits + S_LINE_GAP + PILL_H / 2, availW)
    }

    private fun smallLine(frame: WidgetFrame, cy: Float, availW: Float) {
        val warning = frame.warning
        val age = frame.age
        when {
            warning != null -> {
                // Con el dato viejo, detrás de la píldora la nube tachada y la hora (o solo la nube si no cabe): la hora
                // manda sobre el nombre entero del aviso (025, hallazgo 1: nunca un dato viejo sin decirlo).
                val note = if (age?.stale == true) age.time.shown else null
                val names = listOf(warning.text) + warning.shorter
                val noteW = note?.let { 4f + 13f + 3f + widthDp(it, ChipRole) } ?: 0f
                val shownNote = note != null && (chipWidth(names.last()) + noteW <= availW || CHIP_MIN + noteW <= availW)
                val room = availW - (if (note == null) 0f else if (shownNote) noteW else 4f + 13f)
                val text = names.firstOrNull { chipWidth(it) <= room } ?: fit(names.last(), ChipRole, room - CHIP_PAD)
                val pillW = chipWidth(text)
                warningPill(M_PAD, cy, pillW, warning.level, text)
                if (note != null) {
                    icon(R.drawable.ic_wx_cloud_off, M_PAD + pillW + 4f, cy, 13f)
                    if (shownNote) add(note, ChipRole, M_PAD + pillW + 4f + 13f + 3f, cy - ChipRole.lineDp / 2, MUTED)
                }
            }
            age?.stale == true -> {
                val text = offlineTexts(age).firstOrNull { chipWidth(it) <= availW } ?: fit(age.time.shown, ChipRole, availW - CHIP_PAD)
                offlinePill(M_PAD, cy, chipWidth(text), text)
            }
            frame.rain != null -> {
                // 031: sin nube delante, que ya está el cielo al lado de la cifra. Pierde el «las» antes que la hora.
                val rain = frame.rain
                val shorter = "${rain.noun} ${rain.details.last().replace(" las ", " ")}"
                val text = (rain.details.map { "${rain.noun} $it" } + shorter).firstOrNull { widthDp(it, LineRole) <= availW }
                    ?: fit(shorter, LineRole, availW)
                add(text, LineRole, M_PAD, cy - LineRole.lineDp / 2, TEXT)
            }
            frame.range.isNotEmpty() && widthDp(frame.range, LineRole) <= availW ->
                add(frame.range, LineRole, M_PAD, cy - LineRole.lineDp / 2, MUTED)
        }
    }

    /** La cifra grande con su tinta (no su caja) en el margen: así «24°» empieza donde el alfiler. */
    private fun temperature(frame: WidgetFrame, r: Role, leftDp: Float, baselineDp: Float): RectF {
        val bounds = Rect()
        paintOf(r).getTextBounds(frame.temp, 0, frame.temp.length, bounds)
        return add(frame.temp, r, leftDp + PIN_INSET - bounds.left / s, 0f, TEXT, baselineDp = baselineDp)
    }

    /** «Sin conexión · 08:20» y, si no cabe, la hora sola: la hora de un dato viejo no se recorta nunca. */
    private fun offlineTexts(age: WidgetAge) =
        listOf(context.getString(R.string.widget_until_offline, context.getString(R.string.widget_offline), age.time.shown), age.time.shown)

    // ---------- la fila del sitio ----------

    /**
     * La fila del sitio, de [left] a [right] dp y centrada en [cy]: «Madrid · 10:20» (031: la hora del dato, junto al nombre;
     * suelta en la esquina parecía un reloj parado; en el 4×1, solo si es viejo) y, en la esquina, el aviso o «Sin
     * conexión». Si no cabe, se acorta el nombre y nunca la hora: se prueba de más a menos y gana la primera que cabe con
     * el nombre en su mínimo. Con aviso y dato viejo (025), la nube tachada va en lugar del alfiler. [chipFrom]: donde
     * empieza la píldora si hay sitio, para que caiga sobre la frase de debajo.
     */
    private fun topRow(frame: WidgetFrame, left: Float, right: Float, cy: Float, chipFrom: Float? = null) {
        val warning = frame.warning
        val age = frame.age
        val stale = age?.stale == true
        val wide = frame.layout == WidgetLayout.LARGE || frame.layout == WidgetLayout.TALL
        val name = frame.place.orEmpty()
        val nameFloor = min(widthDp(name, PlaceRole), max(NAME_MIN, widthDp(name.take(6) + "…", PlaceRole)))
        val clock = age?.time?.shown
        val pin = R.drawable.ic_wx_location
        val off = R.drawable.ic_wx_cloud_off
        val options: List<TopOption> = when {
            warning != null -> {
                val names = listOf(warning.text) + warning.shorter
                if (stale) {
                    names.map { TopOption(off, true, " · $clock", it) } + names.map { TopOption(off, false, clock, it, ChipRole) } +
                        TopOption(off, false, null, names.last())
                } else {
                    (if (wide) names.map { TopOption(pin, true, " · $clock", it) } else emptyList()) +
                        names.map { TopOption(pin, true, null, it) } + TopOption(null, false, null, names.last())
                }
            }
            stale -> {
                val words = context.getString(R.string.widget_offline)
                (if (wide) listOf(TopOption(pin, true, " · $clock", words)) else emptyList()) +
                    offlineTexts(age).map { TopOption(pin, true, null, it) } + offlineTexts(age).map { TopOption(null, false, null, it) }
            }
            wide -> listOf(TopOption(pin, true, " · $clock"), TopOption(pin, true))
            else -> listOf(TopOption(pin, true))
        }
        val total = right - left
        fun fixed(o: TopOption) = (if (o.pin == null) 0f else PIN_SPACE) + (o.note?.let { widthDp(it, o.noteRole) } ?: 0f) +
            (o.chip?.let { chipWidth(it) + if (o.pin == null) 0f else CHIP_GAP } ?: 0f)
        val o = options.firstOrNull { fixed(it) + (if (it.named) nameFloor else 0f) <= total + 0.2f } ?: options.last()

        if (o.pin != null) icon(o.pin, left, cy, PIN)
        var x = left + if (o.pin == null) 0f else PIN_SPACE
        if (o.named) x = add(fit(name, PlaceRole, total - fixed(o)), PlaceRole, x, cy - PlaceRole.lineDp / 2, TEXT).right / s
        if (o.note != null) x = add(o.note, o.noteRole, x, cy - o.noteRole.lineDp / 2, MUTED).right / s
        if (o.chip != null) {
            val w = min(chipWidth(o.chip), total)
            val chipLeft = max(min(chipFrom ?: right, right - w), if (o.pin == null) left else x + CHIP_GAP)
            val text = fit(o.chip, ChipRole, w - CHIP_PAD)
            if (warning != null) warningPill(chipLeft, cy, w, warning.level, text) else offlinePill(chipLeft, cy, w, text)
        }
    }

    // ---------- lo de al lado de la cifra ----------

    /**
     * 031: el cielo de ahora y la frase, pegados a la cifra que acaba en [fromDp] y centrados en [cy]. Dos o tres renglones
     * alineados a la izquierda: arriba la lluvia que viene, la frase del parte (solo 4×2 y de días) o la palabra del cielo;
     * debajo, «Máx 26° · Mín 12°», nunca más grande que lo de encima. Se prueba de mejor a peor y gana lo primero que cabe:
     * primero con el máx · mín, y antes un icono más pequeño ([modes]) que un texto partido. Nada se recorta con «…».
     * Con lluvia que aún no cae, antes el cielo de ahora que el máx · mín: con solo la nube en línea parecería que ya llueve.
     */
    private fun beside(frame: WidgetFrame, fromDp: Float, rightDp: Float, cy: Float, modes: List<Beside>, maxH: Float) {
        val (sky, inline) = modes.partition { it != Beside.INLINE }
        val passes = if (frame.rain?.starts == true) listOf(true to sky, false to sky, true to inline, false to inline) else listOf(true to modes, false to modes)
        for ((withRange, tried) in passes) {
            if (withRange && frame.range.isEmpty()) continue
            for (head in heads(frame)) for (mode in tried) {
                val left = fromDp + if (mode == Beside.INLINE) M_GAP else SKY_GAP + mode.icon + TEXT_GAP
                val indent = if (mode == Beside.INLINE) mode.icon + INLINE_GAP else 0f
                val rows = head.rows(rightDp - left - indent) ?: continue
                val smallest = rows.minOf { it.role.sizeDp }
                // En línea, el renglón partido y el máx · mín cuelgan del icono; la frase, no.
                val hanging = if (head.phrase) rows.size else 1
                for (range in if (withRange) listOf(RangeRole, RangeSmallRole).filter { it.sizeDp <= smallest } else listOf(null)) {
                    val all = rows + listOfNotNull(range?.let { Row(frame.range, it, muted = true) })
                    val fits = all.withIndex().all { (i, row) ->
                        widthDp(row.text, row.role) <= rightDp - left - (if (i < hanging) indent else 0f) + 0.2f
                    }
                    val lines = listOf(all.map { it.role.lineDp }, all.map { it.role.tightDp }).firstOrNull { it.sum() <= maxH }
                    if (!fits || lines == null) continue
                    var y = cy - lines.sum() / 2
                    if (mode == Beside.INLINE) icon(head.icon, left, y + lines[0] / 2, mode.icon) else skyNow(frame, fromDp + SKY_GAP, cy, mode.icon)
                    all.forEachIndexed { i, row ->
                        add(row.text, row.role, left + if (i < hanging) indent else 0f, y, if (row.muted) MUTED else TEXT, lineDp = lines[i])
                        y += lines[i]
                    }
                    phraseShown = head.phrase
                    return
                }
            }
        }
        // Sin sitio para ninguna palabra, solo el icono (el cielo lo dice TalkBack).
        icon(if (frame.rain != null) frame.rainIcon else frame.skyIcon, fromDp + M_GAP, cy, Beside.INLINE.icon)
    }

    /** Lo que puede ir arriba: con el ancho que hay, sus renglones, o `null` si no cabe. [icon], el suyo cuando va en línea. */
    private class Head(@DrawableRes val icon: Int, val phrase: Boolean = false, val rows: (Float) -> List<Row>?)

    /** Las formas de decirlo, de mejor a peor. La lluvia manda; sin ella, la frase del parte; y si no cabe entera, el cielo. */
    private fun heads(frame: WidgetFrame): List<Head> = buildList {
        val rain = frame.rain
        if (rain != null) {
            // «Lluvia a las 16:00» entera o «Lluvia» y debajo «a las 16:00»: se corta siempre ahí, nunca antes de la hora.
            for (detail in rain.details) {
                add(Head(frame.rainIcon) { listOf(Row("${rain.noun} $detail", SkyRole)) })
                add(Head(frame.rainIcon) { listOf(Row(rain.noun, SkyRole), Row(detail, RangeSmallRole)) })
            }
            return@buildList
        }
        frame.phrase?.let { phrase ->
            for (r in listOf(PhraseRole, RangeSmallRole)) add(Head(frame.skyIcon, phrase = true) { w -> wrap(phrase, r, w)?.map { Row(it, r) } })
        }
        for (r in listOf(SkyRole, LineRole)) for (text in listOf(frame.skyText, frame.skyShort)) {
            if (text.isNotEmpty()) add(Head(frame.skyIcon) { listOf(Row(text, r)) })
        }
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

    // ---------- las filas de horas y de días ----------

    /** Una celda: la etiqueta, el icono, la cifra (y la mínima) y, si la lleva, la lluvia debajo. */
    private class Cell(val label: String, @DrawableRes val icon: Int, val value: String, val second: String?, val rain: String?)

    private fun hourCell(h: WidgetHour) = Cell(h.shown, h.icon, h.temp, null, h.rain)

    /** 031: seis columnas siempre, para que la hora de «Lluvia a las 16:00» esté en la fila; cuatro en uno de tres celdas de ancho. */
    private fun columns() = if (widthDp >= SIX_COLUMNS_FROM) 6 else 4

    private fun valueWidth(c: Cell) = widthDp(c.value, HourLabelRole) + (c.second?.let { PAIR_GAP + widthDp(it, HourLabelRole) } ?: 0f)

    /** Lo que mide media columna del borde: las filas se justifican a los márgenes, y «−12° −15°» no se sale de ellos. */
    private fun edge(cells: List<Cell>): Float = max(CELL_HALF, (cells.maxOfOrNull(::valueWidth) ?: 0f) / 2)

    /** Cuántos días caben con su máxima y su mínima enteras: tantos como horas, o alguno menos si no («−12° −15°»). */
    private fun daysThatFit(days: List<Cell>): Int {
        var n = min(columns(), days.size)
        while (n > 2) {
            val some = days.take(n)
            val pitch = (widthDp - 2 * PAD_X - 2 * edge(some)) / (n - 1)
            if (pitch >= some.maxOf(::valueWidth) + CELL_GAP) return n
            n--
        }
        return n
    }

    /** El alto de una fila: la línea de la lluvia solo se guarda si alguna celda la lleva. */
    private fun cellsHeight(cells: List<Cell>, iconDp: Float) =
        2 * CELL_LINE + iconDp + if (cells.any { it.rain != null }) RainRole.lineDp else 0f

    /** Pinta la fila desde [top], con los centros repartidos de margen a margen ([edge]). Devuelve cuántas pintó. */
    private fun cells(cells: List<Cell>, top: Float, edge: Float, iconDp: Float): Int {
        val first = PAD_X + edge
        val last = widthDp - PAD_X - edge
        cells.forEachIndexed { i, c ->
            val cx = if (cells.size == 1) (first + last) / 2 else first + (last - first) * i / (cells.size - 1)
            add(c.label, HourLabelRole, cx, top, MUTED, align = Paint.Align.CENTER, lineDp = CELL_LINE)
            icon(c.icon, cx - iconDp / 2, top + CELL_LINE + iconDp / 2, iconDp)
            val valueTop = top + CELL_LINE + iconDp
            if (c.second == null) {
                add(c.value, HourLabelRole, cx, valueTop, TEXT, align = Paint.Align.CENTER, lineDp = CELL_LINE)
            } else {
                // Un día: máxima y mínima en la misma línea, la mínima más apagada (como la lista de días de la app).
                val maxRect = add(c.value, HourLabelRole, cx - valueWidth(c) / 2, valueTop, TEXT, lineDp = CELL_LINE)
                add(c.second, HourLabelRole, maxRect.right / s + PAIR_GAP, valueTop, MUTED, lineDp = CELL_LINE)
            }
            if (c.rain != null) add(c.rain, RainRole, cx, valueTop + CELL_LINE, MUTED, align = Paint.Align.CENTER)
        }
        return cells.size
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
        letterSpacing = op.spacing
        color = op.color
        alpha = (p.alpha * 255).roundToInt()
    }
    canvas.drawText(p.text, p.rect.left, op.baseline, paint)
}

private fun drawIcon(context: Context, canvas: Canvas, op: IconOp) {
    val d = ContextCompat.getDrawable(context, op.res)?.mutate() ?: return
    d.setTint(op.tint)
    d.setBounds(op.rect.left.roundToInt(), op.rect.top.roundToInt(), op.rect.right.roundToInt(), op.rect.bottom.roundToInt())
    d.draw(canvas)
}

/** La luna de la NASA (ya iluminada, con 4 px de margen) escalada al disco de [diameter] px. */
private fun drawMoon(canvas: Canvas, center: PointF2, diameter: Float, moon: MoonLook) {
    val photo = moon.lit ?: return
    val k = diameter / (2 * moonRadius(photo.width))
    val matrix = Matrix().apply {
        setScale(k, k)
        postTranslate(center.x - photo.width / 2f * k, center.y - photo.height / 2f * k)
    }
    // El disco entero, apenas insinuado: en un cuarto, lo que no se ve de la luna no parece un hueco.
    canvas.drawCircle(center.x, center.y, diameter / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MOON_DARK_SIDE })
    canvas.drawBitmap(photo, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
}

/** Las paradas del brillo: muchas, para que la curva `(1 − d)²` no deje escalones ni línea. */
private const val GLOW_STOPS = 16

/**
 * 026: el fondo de [backdrop] en [w] × [h] px, lo mismo que [WidgetBackdrop.colorAt]: el degradado en diagonal (la recta
 * de `GRADIENT_X·x/w + GRADIENT_Y·y/h`) y encima el brillo, un degradado radial con la curva de [glowFade].
 */
internal fun drawBackdrop(canvas: Canvas, backdrop: SkyPaint, w: Float, h: Float) {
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
