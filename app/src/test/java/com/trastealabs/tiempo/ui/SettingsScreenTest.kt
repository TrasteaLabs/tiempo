package com.trastealabs.tiempo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.data.RefreshLogEntry
import com.trastealabs.tiempo.data.RefreshOutcome
import com.trastealabs.tiempo.domain.AiProvider
import com.trastealabs.tiempo.domain.ApiUsage
import com.trastealabs.tiempo.refresh.AemetOutcome
import com.trastealabs.tiempo.refresh.RefreshOrigin
import com.trastealabs.tiempo.ui.motion.Screen
import com.trastealabs.tiempo.ui.theme.WeatherTheme
import com.trastealabs.tiempo.update.DownloadState
import com.trastealabs.tiempo.update.AppRelease
import com.trastealabs.tiempo.update.UpdateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * Ajustes (010, H3; 024 nuevo): de arriba abajo, el parte de la mañana, la IA, la versión, «Widget y refrescos» y
 * «Acerca de» en una línea; el consumo y los refrescos en «Datos técnicos» y «Acerca de» en su pantalla.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h1800dp")
class SettingsScreenTest {
    @get:Rule val rule = createComposeRule()

    private val now = TestData.at(2025, 6, 10, 10, 20)
    private val zone = TestData.zone

    private fun usage(at: Long, tenthsToday: Long, tenthsMonth: Long): ApiUsage {
        val day = Instant.ofEpochSecond(at).atZone(zone).toLocalDate().toString()
        return ApiUsage(day, tenthsToday, day.take(7), tenthsMonth)
    }

    private fun show(usage: ApiUsage, at: Long = now, onBack: () -> Unit = {}, page: Screen? = null) =
        rule.setContent { WeatherTheme { Box { SettingsScreen(usage, at, onBack, zone, initialPage = page) } } }

    // ---------- 024: Ajustes nuevo ----------

    @Test fun `024 de arriba abajo van la manana, la IA, la version, widget y refrescos y Acerca de`() {
        val update = UpdateState(
            enabled = true, installedName = "1.1.0", installedCode = 700, beta = false, checking = false,
            lastCheck = now - 3600, lastFailure = null, available = null, dismissedCode = 0, download = DownloadState.Idle,
        )
        rule.setContent { WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, {}, zone, update = update) } } }
        val order = listOf("Parte de la mañana", "IA", "Versión de la app", "Widget y refrescos", "Acerca de").map { title ->
            rule.onNodeWithText(title).performScrollTo().fetchSemanticsNode().positionInRoot.y + scrolled()
        }
        assertEquals(order.sorted(), order)
        // Ya no hay consumo ni cifras de llamadas en Ajustes: está en «Datos técnicos».
        rule.onAllNodesWithText("Consumo de Open-Meteo").assertCountEquals(0)
        rule.onAllNodesWithTag("settings_section").assertCountEquals(0)
        rule.onNodeWithTag("update_line", useUnmergedTree = true).assertTextEquals("Al día · 1.1.0")
    }

    /** Lo que se ha desplazado la lista, para comparar posiciones de cosas que no caben a la vez. */
    private fun scrolled(): Float = 0f

    @Test fun `024 con version nueva, la version sube arriba del todo con Bajar e instalar`() {
        val release = AppRelease(
            versionName = "1.2.0", versionCode = 800, tag = "v1.2.0", notes = "Cosas", prerelease = false,
            apkName = "tiempo-1.2.0-800.apk", apkUrl = "https://example.com/a.apk", apkSize = 9_000_000,
            sha256 = "0".repeat(64), pageUrl = "https://example.com/r",
        )
        val update = UpdateState(
            enabled = true, installedName = "1.1.0", installedCode = 700, beta = false, checking = false,
            lastCheck = now - 3600, lastFailure = null, available = release, dismissedCode = 0, download = DownloadState.Idle,
        )
        rule.setContent { WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, {}, zone, update = update) } } }
        val version = rule.onNodeWithText("Versión de la app").fetchSemanticsNode().positionInRoot.y
        val morning = rule.onNodeWithText("Parte de la mañana").fetchSemanticsNode().positionInRoot.y
        assertTrue(version < morning)
        rule.onNodeWithTag("update_download").assertExists()
    }

    @Test fun `024 widget y refrescos es una linea con el ultimo, como acabo y el peor hueco, y abre Datos tecnicos`() {
        var backs = 0
        rule.setContent {
            WeatherTheme {
                Box {
                    SettingsScreen(
                        usage(now, 2140, 10460), now, { backs++ }, zone,
                        refreshes = listOf(line(TestData.at(2025, 6, 10, 9, 39)), line(TestData.at(2025, 6, 10, 10, 15), RefreshOrigin.APP)),
                    )
                }
            }
        }
        rule.onNodeWithTag("refresh_line", useUnmergedTree = true).performScrollTo().assertTextEquals("Último refresco 10:15 · bien · peor hueco 36 min")
        val card = rule.onNodeWithTag("refresh_line_card")
        assertEquals("Abre los datos técnicos", card.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        card.performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tech_screen").assertExists()
        rule.onNodeWithText("214 llamadas").assertExists()
        rule.onNodeWithTag("refresh_last").assertExists()
        // La flecha de «Datos técnicos» vuelve a Ajustes, no cierra Ajustes.
        rule.onNode(hasContentDescription("Volver") and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("tech_screen"))).performClick()
        rule.waitForIdle()
        rule.onAllNodesWithTag("tech_screen").assertCountEquals(0)
        rule.onNodeWithTag("settings_screen").assertExists()
        assertEquals(0, backs)
    }

    @Test fun `024 Acerca de es una linea con el nombre y la version que abre su pantalla`() {
        show(usage(now, 0, 0))
        val appName = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(com.trastealabs.tiempo.R.string.app_name)
        val line = rule.onNodeWithTag("about_line").performScrollTo()
        line.assertTextContains("$appName ${com.trastealabs.tiempo.BuildConfig.VERSION_NAME}")
        assertEquals("Abre Acerca de", line.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        // En Ajustes ya no está la tarjeta de «Acerca de».
        rule.onAllNodesWithTag("about_card").assertCountEquals(0)
        line.performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("about_screen").assertExists()
        rule.onNodeWithTag("about_card").assertExists()
    }

    @Test fun `024 sin refrescos la linea dice que aun no hay y tambien abre Datos tecnicos`() {
        show(usage(now, 0, 0))
        rule.onNodeWithTag("refresh_line", useUnmergedTree = true).performScrollTo().assertTextEquals("Aún no hay refrescos registrados")
        rule.onNodeWithTag("refresh_line_card").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tech_screen").assertExists()
    }

    // ---------- «Datos técnicos»: el consumo (de antes, 010 y 017) ----------

    @Test fun `hoy y este mes salen con la cifra, llamadas, la referencia y el porcentaje`() {
        show(usage(now, 2140, 10460), page = Screen.TECH)
        rule.onNodeWithText("Datos técnicos").assertIsDisplayed()
        rule.onNodeWithText("Consumo de Open-Meteo").assertIsDisplayed()
        rule.onNodeWithText("Hoy").assertIsDisplayed()
        rule.onNodeWithText("214 llamadas").assertIsDisplayed()
        rule.onNodeWithText("de 10.000 · 2 % · vuelve a 0 a medianoche").assertIsDisplayed()
        rule.onNodeWithText("Este mes").assertIsDisplayed()
        rule.onNodeWithText("1.046 llamadas").assertIsDisplayed()
        rule.onNodeWithText("de 300.000 · 0,3 % · vuelve a 0 el día 1").assertIsDisplayed()
    }

    @Test fun `024 una llamada va en singular`() {
        show(usage(now, 10, 10), page = Screen.TECH)
        rule.onAllNodesWithText("1 llamada").assertCountEquals(2)
        rule.onAllNodesWithText("1 llamadas").assertCountEquals(0)
    }

    @Test @Config(sdk = [34], qualifiers = "w360dp-h1800dp")
    fun `la cifra de llamadas sale en una sola linea con 0, 1, 9999 y 99999 a 360 dp (017 H2)`() {
        var tenths by mutableStateOf(0L)
        rule.setContent { WeatherTheme { Box { SettingsScreen(usage(now, tenths, tenths), now, {}, zone, initialPage = Screen.TECH) } } }
        for ((t, shown) in listOf(0L to "0 llamadas", 10L to "1 llamada", 99_990L to "9.999 llamadas", 999_990L to "99.999 llamadas")) {
            tenths = t
            rule.waitForIdle()
            // Hoy y este mes llevan la misma cifra: las dos tienen que estar en una línea.
            val nodes = rule.onAllNodesWithText(shown).fetchSemanticsNodes()
            assertEquals("$shown: dos cifras", 2, nodes.size)
            for (node in nodes) {
                val results = ArrayList<androidx.compose.ui.text.TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
                assertEquals("$shown en una línea", 1, results.first().lineCount)
            }
        }
    }

    @Test fun `con cero llamadas salen dos ceros`() {
        show(usage(now, 0, 0), page = Screen.TECH)
        rule.onAllNodesWithText("0 llamadas").assertCountEquals(2)
        rule.onNodeWithText("de 10.000 · 0 % · vuelve a 0 a medianoche").assertIsDisplayed()
        rule.onNodeWithText("de 300.000 · 0 % · vuelve a 0 el día 1").assertIsDisplayed()
    }

    @Test fun `sale la nota de siempre`() {
        show(usage(now, 2140, 10460), page = Screen.TECH)
        rule.onNodeWithText("Estimación de esta app", substring = true).assertIsDisplayed()
    }

    @Test fun `pasada la medianoche hoy vuelve a 0 y el mes se queda`() {
        var at by mutableStateOf(TestData.at(2025, 6, 10, 23, 55))
        val u = usage(at, 2140, 10460)
        rule.setContent { WeatherTheme { Box { SettingsScreen(u, at, {}, zone, initialPage = Screen.TECH) } } }
        rule.onNodeWithText("214 llamadas").assertIsDisplayed()
        at = TestData.at(2025, 6, 11, 0, 5)
        rule.waitForIdle()
        rule.onNodeWithText("0 llamadas").assertIsDisplayed()
        rule.onNodeWithText("1.046 llamadas").assertIsDisplayed()
    }

    // ---------- «Acerca de», en su pantalla ----------

    @Test fun `Acerca de lleva el nombre, la version, la luna, las fuentes, la letra y el sello exacto`() {
        var version = ""
        val appName = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(com.trastealabs.tiempo.R.string.app_name)   // 017: «Tiempo dev» en debug
        rule.setContent {
            val context = LocalContext.current
            version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, {}, zone, initialPage = Screen.ABOUT) } }
        }
        rule.waitForIdle()
        assertEquals(true, version.isNotEmpty())
        rule.onNodeWithText("Acerca de").assertIsDisplayed()
        rule.onNodeWithText(appName).performScrollTo().assertIsDisplayed()
        assertEquals(com.trastealabs.tiempo.BuildConfig.VERSION_NAME, version)
        // 024: la versión sale una sola vez en la pantalla.
        rule.onAllNodesWithText(version, substring = true).assertCountEquals(1)
        rule.onNodeWithText("Versión $version (${com.trastealabs.tiempo.BuildConfig.VERSION_CODE})").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Luna: NASA").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Datos del tiempo de Open-Meteo.com · CC BY 4.0").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("información elaborada utilizando, entre otras, la obtenida de la Agencia Estatal de Meteorología", substring = true)
            .performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Lugares: GeoNames · CC BY 4.0").performScrollTo().assertIsDisplayed()
        // 024: CAMS ya no va en el pie de la principal: los créditos completos están aquí.
        rule.onNodeWithText("Aire y polen: CAMS (Copernicus), vía Open-Meteo").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Letra: Google Sans Flex, con licencia OFL").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Trastea Labs · por Álvaro García · Córdoba").performScrollTo().assertIsDisplayed()
    }

    // 022: un móvil sin app de correo no puede abrir el mailto; tocar el correo lo copia en vez de no hacer nada.
    @Test fun `sin app de correo, tocar el correo lo copia`() {
        val failing = object : androidx.compose.ui.platform.UriHandler {
            override fun openUri(uri: String) = throw IllegalStateException("sin app para $uri")
        }
        val clipboard = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSystemService(android.content.ClipboardManager::class.java)
        clipboard.clearPrimaryClip()
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides failing) {
                WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, {}, zone, initialPage = Screen.ABOUT) } }
            }
        }
        rule.onNodeWithTag("about_email").performScrollTo().performClick()
        assertEquals("hola@trastealabs.com", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test fun `Acerca de enlaza al codigo, la privacidad y los comentarios, y despliega las licencias`() {
        val opened = mutableListOf<String>()
        val handler = object : androidx.compose.ui.platform.UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides handler) {
                WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, {}, zone, initialPage = Screen.ABOUT) } }
            }
        }
        for (tag in listOf("about_openmeteo", "about_aemet", "about_code", "about_privacy", "about_feedback", "about_email")) {
            rule.onNodeWithTag(tag).performScrollTo().performClick()
            rule.onNodeWithTag(tag).assertTouchAtLeast48(tag)
        }
        assertEquals(
            listOf(
                "https://open-meteo.com/",
                "https://www.aemet.es/",
                "https://github.com/trastealabs/tiempo",
                "https://github.com/trastealabs/tiempo/blob/main/PRIVACY.md",
                "https://github.com/trastealabs/tiempo/issues/new/choose",
                "mailto:hola@trastealabs.com",
            ),
            opened,
        )
        // 022: el correo se lee entero y, manteniendo pulsado, se copia.
        rule.onNodeWithText("Por correo: hola@trastealabs.com").assertExists()
        rule.onNodeWithTag("about_email").performTouchInput { longClick() }
        val clipboard = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSystemService(android.content.ClipboardManager::class.java)
        assertEquals("hola@trastealabs.com", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        assertEquals(6, opened.size) // mantener pulsado no abre el correo
        assertEquals(
            "Copiar el correo",
            rule.onNodeWithTag("about_email").fetchSemanticsNode().config[SemanticsActions.OnLongClick].label,
        )
        rule.onNodeWithText("Código abierto (GPL-3.0)").assertExists()
        rule.onAllNodesWithText("OkHttp · Apache 2.0").assertCountEquals(0)
        rule.onNodeWithTag("about_licenses").performScrollTo().performClick()
        rule.onNodeWithText("OkHttp · Apache 2.0").performScrollTo().assertIsDisplayed()
        // Lo que solo sirve para probar no se enseña.
        rule.onAllNodesWithText("Robolectric", substring = true).assertCountEquals(0)
    }

    @Test fun `la flecha llama a volver`() {
        var backs = 0
        show(usage(now, 0, 0), onBack = { backs++ })
        rule.onNode(hasContentDescription("Volver")).performClick()
        assertEquals(1, backs)
    }

    // --- 015 P2: los refrescos (H11, H12), en «Datos técnicos» desde el 024 ---

    private fun line(
        at: Long,
        origin: RefreshOrigin = RefreshOrigin.WORKER,
        outcome: RefreshOutcome = RefreshOutcome.OK,
        aemet: AemetOutcome = AemetOutcome.UNCHANGED,
        bytes: Long = 0,
    ) = RefreshLogEntry(at, origin, outcome, aemet, bytes)

    private fun showRefreshes(refreshes: List<RefreshLogEntry>, at: Long = now, z: java.time.ZoneId = zone) =
        rule.setContent { WeatherTheme { Box { SettingsScreen(usage(at, 0, 0), at, {}, z, refreshes, initialPage = Screen.TECH) } } }

    @Test fun `con tres lineas salen el ultimo, el peor hueco y las filas en orden (H11)`() {
        showRefreshes(
            listOf(
                line(TestData.at(2025, 6, 10, 6, 0), RefreshOrigin.ALARM),
                line(TestData.at(2025, 6, 10, 8, 0), RefreshOrigin.WORKER, RefreshOutcome.OFFLINE, AemetOutcome.NOT_APPLICABLE),
                line(TestData.at(2025, 6, 10, 9, 45), RefreshOrigin.WORKER, aemet = AemetOutcome.NEW, bytes = 352_256),
                line(TestData.at(2025, 6, 10, 10, 15), RefreshOrigin.APP),
            ),
        )

        rule.onNodeWithText("Refrescos").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Último refresco").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("refresh_last").assertTextContains("10:15", substring = true)
        rule.onNodeWithTag("refresh_last").assertTextContains("Al abrir", substring = true)
        rule.onNodeWithText("Peor hueco en 24 h").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Pasaron 3 h 45 min sin dato nuevo").performScrollTo().assertIsDisplayed()

        val rows = rule.onAllNodesWithTag("refresh_row")
        rows.assertCountEquals(4)
        rows[0].assertTextContains("10:15", substring = true)
        rows[0].assertTextContains("Al abrir", substring = true)
        rows[0].assertTextContains("Bien", substring = true)
        rows[0].assertTextContains("AEMET sin cambios", substring = true)
        rows[1].assertTextContains("09:45", substring = true)
        rows[1].assertTextContains("Segundo plano", substring = true)
        rows[1].assertTextContains("AEMET nuevos · 344 KB", substring = true)
        rows[2].assertTextContains("08:00", substring = true)
        rows[2].assertTextContains("Sin conexión", substring = true)
        rows[3].assertTextContains("06:00", substring = true)
        rows[3].assertTextContains("Alarma de respaldo", substring = true)
    }

    @Test fun `solo una fila sin conexion no lleva linea de AEMET y no hay peor hueco`() {
        showRefreshes(
            listOf(line(TestData.at(2025, 6, 10, 10, 0), outcome = RefreshOutcome.NO_LOCATION, aemet = AemetOutcome.NOT_APPLICABLE)),
        )
        rule.onNodeWithTag("refresh_last").assertTextContains("Sin ubicación", substring = true)
        rule.onAllNodesWithText("Peor hueco", substring = true).assertCountEquals(0)
        rule.onAllNodesWithText("AEMET", substring = true).assertCountEquals(0)
    }

    @Test fun `sin cambios pero con KB de red enseña los KB y nuevos con 0 bytes no dice nuevos`() {
        showRefreshes(
            listOf(
                line(TestData.at(2025, 6, 10, 9, 0), aemet = AemetOutcome.UNCHANGED, bytes = 155_000),
                line(TestData.at(2025, 6, 10, 10, 0), aemet = AemetOutcome.NEW, bytes = 0),
            ),
        )
        val rows = rule.onAllNodesWithTag("refresh_row")
        rows[0].assertTextContains("AEMET sin cambios", substring = true)
        rows[1].assertTextContains("AEMET sin cambios · 151 KB", substring = true)
        rule.onAllNodesWithText("AEMET nuevos", substring = true).assertCountEquals(0)
    }

    @Test fun `una consulta que fallo a AEMET lo dice`() {
        showRefreshes(listOf(line(TestData.at(2025, 6, 10, 10, 0), aemet = AemetOutcome.FAILED)))
        rule.onAllNodesWithTag("refresh_row")[0].assertTextContains("AEMET falló", substring = true)
    }

    @Test fun `sin ninguna linea sale el aviso y ni peor hueco ni ceros raros (H12)`() {
        showRefreshes(emptyList())
        rule.onNodeWithText("Refrescos").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Aún no hay refrescos registrados").performScrollTo().assertIsDisplayed()
        rule.onAllNodesWithText("Peor hueco", substring = true).assertCountEquals(0)
        rule.onAllNodesWithText("Último refresco").assertCountEquals(0)
        rule.onAllNodesWithText("0 min", substring = true).assertCountEquals(0)
        rule.onAllNodesWithTag("refresh_row").assertCountEquals(0)
    }

    @Test fun `solo salen las ultimas 24 horas y lo de ayer lleva ayer`() {
        showRefreshes(
            listOf(
                line(TestData.at(2025, 6, 8, 12, 0)),                 // de hace más de 24 h: no sale
                line(TestData.at(2025, 6, 9, 23, 50)),                // ayer
                line(TestData.at(2025, 6, 10, 10, 0)),
            ),
        )
        val rows = rule.onAllNodesWithTag("refresh_row")
        rows.assertCountEquals(2)
        rows[0].assertTextContains("10:00", substring = true)
        rows[1].assertTextContains("ayer 23:50", substring = true)
    }

    @Test fun `con el ultimo de hace mas de 24 horas la lista dice que no hay ninguno`() {
        showRefreshes(listOf(line(TestData.at(2025, 6, 8, 12, 0))))
        // 024: la fecha corta es la de toda la app, «8/6».
        rule.onNodeWithTag("refresh_last").assertTextContains("8/6 12:00", substring = true)
        rule.onAllNodesWithTag("refresh_row").assertCountEquals(0)
        rule.onNodeWithText("Ningún refresco en las últimas 24 h").performScrollTo().assertIsDisplayed()
    }

    @Test fun `las horas cambian con la zona`() {
        // 10:15 en Madrid (CEST, UTC+2) son las 17:15 en Tokio (UTC+9).
        val tokyo = java.time.ZoneId.of("Asia/Tokyo")
        showRefreshes(listOf(line(TestData.at(2025, 6, 10, 10, 15))), z = tokyo)
        rule.onAllNodesWithTag("refresh_row")[0].assertTextContains("17:15", substring = true)
        rule.onNodeWithTag("refresh_last").assertTextContains("17:15", substring = true)
    }

    @Test fun `la noche del cambio de hora el hueco es el real y las horas las de la pared`() {
        val at = TestData.at(2026, 10, 25, 4, 10)
        showRefreshes(
            listOf(line(TestData.at(2026, 10, 25, 1, 30)), line(TestData.at(2026, 10, 25, 4, 0))),
            at = at,
        )
        rule.onNodeWithText("Pasaron 3 h 30 min sin dato nuevo").performScrollTo().assertIsDisplayed()
        val rows = rule.onAllNodesWithTag("refresh_row")
        rows[0].assertTextContains("04:00", substring = true)
        rows[1].assertTextContains("01:30", substring = true)
    }

    // ---------- 016 P3: la sección «IA» dentro de Ajustes ----------

    @Test fun `Ajustes lleva la seccion IA y reenvia sus acciones, y borrar la clave pide confirmar (024)`() {
        val actions = mutableListOf<AiAction>()
        val ai = AiPanel(hints = mapOf(AiProvider.CLAUDE to "1234"))
        rule.setContent {
            WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, {}, zone, ai = ai, onAi = { actions += it }) } }
        }
        rule.onNodeWithTag("ai_card").performScrollTo()
        rule.onNodeWithTag("ai_status_line").assertTextEquals("Claude · …1234")
        rule.onNodeWithTag("ai_configure").performClick()
        rule.onNodeWithTag("ai_key_hint").assertTextContains("…1234", substring = true)
        rule.onNodeWithTag("ai_clear").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(emptyList<AiAction>(), actions)
        rule.onNodeWithText("¿Borrar la clave de Claude?").assertExists()
        rule.onNodeWithTag("ai_clear_sheet_confirm").performClick()
        rule.waitForIdle()
        assertEquals(listOf<AiAction>(AiAction.ClearKey(AiProvider.CLAUDE)), actions)
    }

    @Test fun `con el panel de IA por defecto no hay clave ni boton de probar`() {
        show(usage(now, 0, 0))
        rule.onNodeWithTag("ai_card").performScrollTo()
        rule.onNodeWithTag("ai_status_line").assertTextEquals("Sin clave")
        rule.onAllNodesWithTag("ai_test").assertCountEquals(0)
        rule.onAllNodesWithTag("ai_key_hint").assertCountEquals(0)
    }

    @Test fun `024 la privacidad de la IA va siempre en una linea y el detalle en Mas`() {
        show(usage(now, 0, 0))
        rule.onNodeWithText("A la IA van cifras y horas, nunca dónde estás.").performScrollTo().assertIsDisplayed()
        rule.onAllNodesWithTag("ai_privacy").assertCountEquals(0)
        rule.onAllNodesWithTag("ai_intro").assertCountEquals(0)
        rule.onNodeWithTag("ai_more").performClick()
        rule.onNodeWithTag("ai_privacy").assertExists()
        rule.onNodeWithTag("ai_intro").assertExists()
        assertTrue(rule.onNodeWithTag("ai_privacy").fetchSemanticsNode().config[SemanticsProperties.Text].first().text.startsWith("Qué sale del móvil"))
    }

    // ---------- 024 A5: lector de pantalla ----------

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    @Test fun `024 los titulos de seccion de Ajustes, Datos tecnicos y Acerca de son encabezados`() {
        show(usage(now, 0, 0))
        for (title in listOf("Parte de la mañana", "IA", "Widget y refrescos", "Acerca de")) {
            rule.onNode(hasText(title) and isHeading).performScrollTo().assertExists()
        }
    }

    @Test fun `024 los titulos de Datos tecnicos y de Acerca de son encabezados`() {
        show(usage(now, 2140, 10460), page = Screen.TECH)
        assertTrue(rule.onAllNodes(hasText("Datos técnicos") and isHeading).fetchSemanticsNodes().isNotEmpty())
        rule.onNode(hasText("Consumo de Open-Meteo") and isHeading).assertExists()
    }

    @Test fun `024 el titulo de Acerca de es un encabezado`() {
        show(usage(now, 0, 0), page = Screen.ABOUT)
        assertTrue(rule.onAllNodes(hasText("Acerca de") and isHeading).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun `024 las barras de consumo dan su progreso al lector de pantalla`() {
        show(usage(now, 2140, 10460), page = Screen.TECH)
        val bars = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).fetchSemanticsNodes()
        assertEquals(2, bars.size)
        val today = bars[0].config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(0.0214f, today.current, 0.0005f)
        assertEquals(0f..1f, today.range)
        assertEquals(0.00349f,bars[1].config[SemanticsProperties.ProgressBarRangeInfo].current, 0.0005f)
    }

    @Test fun `024 las licencias de terceros dicen si estan desplegadas o plegadas y que hace tocar`() {
        show(usage(now, 0, 0), page = Screen.ABOUT)
        val row = rule.onNodeWithTag("about_licenses").performScrollTo()
        assertEquals("Plegado", row.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        assertEquals("Despliega la lista", row.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        row.performClick()
        rule.waitForIdle()
        assertEquals("Desplegado", rule.onNodeWithTag("about_licenses").fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        assertEquals("Pliega la lista", rule.onNodeWithTag("about_licenses").fetchSemanticsNode().config[SemanticsActions.OnClick].label)
    }
}
