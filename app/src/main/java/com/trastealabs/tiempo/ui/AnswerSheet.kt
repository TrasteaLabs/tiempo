package com.trastealabs.tiempo.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trastealabs.tiempo.ui.scene.LocalBackdrop
import com.trastealabs.tiempo.ui.theme.CristalColors
import com.trastealabs.tiempo.ui.theme.CristalType
import com.trastealabs.tiempo.ui.theme.OnSheet
import com.trastealabs.tiempo.ui.theme.OnSky

/** El relleno de los lados de las hojas. */
internal val SheetPadding = 22.dp

/**
 * El esqueleto de las cuatro hojas de datos (031, HOJ-01): el icono y el nombre, la respuesta en grande ([answer], hecha con
 * reglas fijas; null sin datos), la tabla ([content]) y, al pie, cómo se lee ([note], dos líneas como mucho). Un
 * `ModalBottomSheet` de M3 opaco (012, P5): se baja con el dedo, el asa, el velo y atrás.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AnswerSheet(
    tag: String,
    @DrawableRes icon: Int,
    title: String,
    answer: String?,
    note: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CristalColors.SheetSurface,
        contentColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = OnSky.Control) },
    ) {
        // Dentro, nada de la escena y sin la sombra del texto de la principal.
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(shadow = null),
            LocalBackdrop provides null,
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Column(
                    Modifier
                        .testTag(tag)
                        .fillMaxWidth()
                        .padding(start = SheetPadding, end = SheetPadding, bottom = 22.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Image(painterResource(icon), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(OnSheet.Secondary))
                        Text(
                            title,
                            color = OnSheet.Secondary,
                            style = CristalType.titleMedium,
                            modifier = Modifier.testTag("sheet_title").semantics { heading() },
                        )
                    }
                    if (answer != null) {
                        Text(
                            answer,
                            color = OnSheet.Text,
                            style = CristalType.headlineSmall,
                            modifier = Modifier.padding(top = 6.dp).testTag("sheet_answer"),
                        )
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 16.dp), content = content)
                    Text(
                        note,
                        color = OnSheet.Tertiary,
                        style = CristalType.bodySmall,
                        modifier = Modifier.padding(top = 12.dp).testTag("sheet_note"),
                    )
                }
            }
        }
    }
}
