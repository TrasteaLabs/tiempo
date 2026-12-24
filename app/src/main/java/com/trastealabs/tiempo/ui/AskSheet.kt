package com.trastealabs.tiempo.ui

import com.trastealabs.tiempo.domain.sinceText
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.clickable
import androidx.annotation.DrawableRes
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.data.ai.AI_DAILY_ASK
import com.trastealabs.tiempo.data.ai.ASK_MAX_CHARS
import com.trastealabs.tiempo.domain.AiProvider
import com.trastealabs.tiempo.domain.AskAnswer
import com.trastealabs.tiempo.domain.AskFailure
import com.trastealabs.tiempo.domain.AskKind
import com.trastealabs.tiempo.ui.scene.LocalBackdrop
import com.trastealabs.tiempo.ui.theme.OnSky
import com.trastealabs.tiempo.ui.theme.OnSheet
import com.trastealabs.tiempo.ui.theme.CristalColors
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.Tabular
import com.trastealabs.tiempo.ui.theme.WhiteInk
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val MONTHS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
private val Ink: Color
    @Composable get() = WhiteInk

/** El contador de letras sale cuando queda poco (031): antes no le hace falta a nadie. */
private const val COUNTER_FROM = 160

/** Una respuesta más larga que esto baja de tamaño (031, PRE-01) para que quepa sin desplazar. */
private const val LONG_ANSWER = 120

/**
 * La hoja de la pregunta (018 P4): un `ModalBottomSheet` opaco como el resto, sin estado a medias. Se cierra con el dedo,
 * el asa, el velo o atrás; al cerrarse se pierden la pregunta y la respuesta (H7), que solo viven en memoria.
 *
 * @param place el nombre del sitio que se ve («Villa Ejemplo», «Sevilla»).
 * @param dataAt de cuándo es la previsión guardada (`snapshot.fetchedAt`), para la cabecera.
 * @param lastDay el último día de la previsión.
 * @param zone la zona del sitio: las horas se leen en la suya.
 * @param now el «ahora» de la pantalla; la hora de la respuesta es la suya propia (`AskAnswer.at`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskSheet(
    place: String,
    provider: AiProvider,
    state: AskState,
    dataAt: Long,
    lastDay: LocalDate,
    @Suppress("UNUSED_PARAMETER") now: Long,
    zone: ZoneId,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // La pregunta escrita vive aquí, en memoria: «Cancelar» y «Cambiar la pregunta» la dejan puesta.
    var text by remember { mutableStateOf("") }
    var cut by remember { mutableStateOf(false) }
    val providerName = providerName(provider)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("ask_sheet"),
        containerColor = CristalColors.SheetSurface,
        contentColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = OnSky.Control) },
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(shadow = null),
            LocalBackdrop provides null,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 22.dp, end = 22.dp, bottom = 22.dp),
            ) {
                if (state == AskState.Writing) {
                    Text(
                        text = stringResource(R.string.ask_title, place),
                        style = CristalType.titleLarge,
                        modifier = Modifier.testTag("ask_title").semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.ask_subtitle, clock(dataAt, zone), dayLabel(lastDay)),
                        color = OnSheet.Tertiary,
                        style = CristalType.bodyMedium,
                        modifier = Modifier.padding(top = 2.dp, bottom = 12.dp).testTag("ask_subtitle"),
                    )
                    Writing(
                        text = text,
                        cut = cut,
                        providerName = providerName,
                        onChange = { new ->
                            cut = new.length > ASK_MAX_CHARS
                            text = new.take(ASK_MAX_CHARS)
                        },
                        onSend = { onSend(text.trim()) },
                    )
                } else {
                    // 031 (PRE-01): enviada, la pregunta hace de título, y lo que se lee es la respuesta.
                    Question(
                        when (state) {
                            is AskState.Asking -> state.question
                            is AskState.Answered -> state.question
                            is AskState.Failed -> state.question
                            AskState.Writing -> ""
                        },
                    )
                    // PLAT-06: el mismo contenedor en los tres estados, sin el campo ni los botones: TalkBack dice cada cambio.
                    Column(Modifier.fillMaxWidth().testTag("ask_live").semantics { liveRegion = LiveRegionMode.Polite }) {
                        when (state) {
                            is AskState.Asking -> Asking(place)
                            is AskState.Answered -> Answered(state.answer, place, lastDay, zone)
                            is AskState.Failed -> Failed(state.failure, providerName)
                            AskState.Writing -> Unit
                        }
                    }
                    when (state) {
                        is AskState.Asking -> QuietAction(stringResource(R.string.ask_cancel), "ask_cancel", null, onCancel)
                        is AskState.Answered -> QuietAction(stringResource(R.string.ask_again), "ask_again", R.drawable.ic_wx_edit) {
                            text = ""
                            cut = false
                            onCancel()
                        }
                        is AskState.Failed -> FailedActions(state.failure, onRetry = { onSend(state.question) }, onChange = onCancel)
                        AskState.Writing -> Unit
                    }
                }
            }
        }
    }
}

private fun clock(epochSeconds: Long, zone: ZoneId): String = TIME_FORMAT.format(Instant.ofEpochSecond(epochSeconds).atZone(zone))

private fun dayLabel(day: LocalDate): String = "${day.dayOfMonth} ${MONTHS[day.monthValue - 1]}."

/** Escribiendo: tres ejemplos que rellenan el campo (031), el campo con su botón de enviar y, debajo, a dónde va lo escrito. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Writing(text: String, cut: Boolean, providerName: String, onChange: (String) -> Unit, onSend: () -> Unit) {
    val canSend = text.isNotBlank()
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val fieldShape = RoundedCornerShape(24.dp)
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val label = stringResource(R.string.ask_field_label)
    FlowRow(Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("ask_examples"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stringArrayResource(R.array.ask_examples).forEach { example ->
            // 40 dp de píldora y 48 de zona.
            Box(
                Modifier
                    .testTag("ask_example")
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(role = Role.Button) { onChange(example) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(example, color = OnSheet.Text, style = CristalType.labelLarge)
            }
        }
    }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp, max = 120.dp)
                .clip(fieldShape)
                .border(1.dp, if (focused) OnSheet.Secondary else Color.White.copy(alpha = 0.22f), fieldShape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val style = CristalType.bodyLarge.copy(fontSize = 16.sp, color = Color.White)
            if (text.isEmpty()) {
                Text(stringResource(R.string.ask_hint), color = OnSheet.Hint, style = style)
            }
            BasicTextField(
                value = text,
                onValueChange = onChange,
                textStyle = style,
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ask_field")
                    .semantics { contentDescription = label }
                    .focusRequester(focus)
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        FilledIconButton(
            onClick = onSend,
            enabled = canSend,
            modifier = Modifier.minimumInteractiveComponentSize().size(40.dp).testTag("ask_send"),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = Color.White,
                contentColor = Ink,
                disabledContainerColor = Color.White.copy(alpha = 0.18f),
                disabledContentColor = OnSky.Control,
            ),
        ) {
            Icon(painterResource(R.drawable.ic_wx_send), contentDescription = stringResource(R.string.ask_send), modifier = Modifier.size(20.dp))
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = if (cut) stringResource(R.string.ask_cut, ASK_MAX_CHARS) else stringResource(R.string.ask_sent_to, providerName),
            color = if (cut) OnSheet.Text else OnSheet.Tertiary,
            style = CristalType.bodySmall,
            modifier = Modifier.weight(1f).testTag("ask_info"),
        )
        if (text.length >= COUNTER_FROM) {
            Text(
                text = stringResource(R.string.ask_counter, text.length, ASK_MAX_CHARS),
                color = OnSheet.Tertiary,
                style = CristalType.bodySmall.merge(Tabular),
                modifier = Modifier.padding(start = 12.dp).testTag("ask_counter"),
            )
        }
    }
}

/** La pregunta, arriba, como un antetítulo (031): en los estados que no son escribir. */
@Composable
private fun Question(question: String) = Text(
    question,
    color = OnSheet.Secondary,
    style = CristalType.bodyMedium,
    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("ask_question").semantics { heading() },
)

/** Contestando: el indicador y tres barras del tamaño de la respuesta. */
@Composable
private fun Asking(place: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp)
        Text(
            stringResource(R.string.ask_working, place),
            color = OnSheet.Text,
            style = CristalType.bodyMedium,
            modifier = Modifier.testTag("ask_working"),
        )
    }
    Column(Modifier.padding(top = 16.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0.92f, 0.84f, 0.46f).forEach { w ->
            Box(Modifier.fillMaxWidth(w).height(14.dp).clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = 0.14f)))
        }
    }
}

/** La respuesta (o «solo sé de…»), que es lo que manda (031), y una sola línea al pie con de cuándo es la previsión. */
@Composable
private fun Answered(answer: AskAnswer, place: String, lastDay: LocalDate, zone: ZoneId) {
    val body = if (answer.kind == AskKind.ANSWER) {
        answer.text
    } else {
        stringResource(R.string.ask_out_of_scope, place, dayLabel(lastDay))
    }
    Text(
        text = body,
        color = OnSheet.Text,
        style = if (body.length > LONG_ANSWER) CristalType.bodyLarge else CristalType.titleLarge,
        modifier = Modifier.fillMaxWidth().testTag("ask_answer"),
    )
    Text(
        stringResource(R.string.ask_answer_label, sinceText(answer.dataAt, answer.at, zone)),
        color = OnSheet.Tertiary,
        style = CristalType.bodySmall,
        modifier = Modifier.padding(top = 10.dp, bottom = 16.dp).testTag("ask_answer_label"),
    )
}

@Composable
private fun QuietAction(text: String, tag: String, @DrawableRes icon: Int?, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.testTag(tag),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.White.copy(alpha = 0.16f), contentColor = Color.White),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
        }
        Text(text, style = CristalType.labelLarge)
    }
}

/** El fallo con su causa en llano y en blanco (031): el amarillo es de los avisos. */
@Composable
private fun Failed(failure: AskFailure, providerName: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(painterResource(R.drawable.ic_wx_error), contentDescription = null, tint = Color.White, modifier = Modifier.padding(top = 2.dp).size(20.dp))
        Text(
            text = when (failure) {
                AskFailure.UNSURE -> stringResource(R.string.ask_fail_unsure)
                AskFailure.OFFLINE -> stringResource(R.string.ask_fail_offline)
                AskFailure.BAD_KEY -> stringResource(R.string.ask_fail_bad_key, providerName)
                AskFailure.NO_CREDIT -> stringResource(R.string.ask_fail_no_credit, providerName)
                AskFailure.TIMEOUT -> stringResource(R.string.ask_fail_timeout, providerName)
                AskFailure.CUT -> stringResource(R.string.ask_fail_cut)
                AskFailure.OTHER -> stringResource(R.string.ask_fail_other, providerName)
                AskFailure.CAP -> stringResource(R.string.ask_fail_cap, AI_DAILY_ASK)
                AskFailure.NO_KEY -> stringResource(R.string.ask_fail_no_key, providerName)
            },
            color = Color.White,
            style = CristalType.bodyLarge,
            modifier = Modifier.testTag("ask_failure"),
        )
    }
}

/** «Reintentar» (salvo con el tope o sin clave, que no se arreglan reintentando) y «Cambiar la pregunta». */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FailedActions(failure: AskFailure, onRetry: () -> Unit, onChange: () -> Unit) {
    FlowRow(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (failure != AskFailure.CAP && failure != AskFailure.NO_KEY) {
            Button(
                onClick = onRetry,
                modifier = Modifier.testTag("ask_retry"),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Ink),
            ) {
                Icon(painterResource(R.drawable.ic_wx_refresh), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.ask_retry), style = CristalType.labelLarge)
            }
        }
        TextButton(
            onClick = onChange,
            modifier = Modifier.testTag("ask_change"),
            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
        ) {
            Text(stringResource(R.string.ask_change), style = CristalType.labelLarge)
        }
    }
}
