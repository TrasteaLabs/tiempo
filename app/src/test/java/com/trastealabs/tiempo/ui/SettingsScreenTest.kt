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
 * Ajustes (010, H3; 031 en cinco filas): el parte de la mañana y, en páginas propias, la inteligencia artificial, los
 * refrescos del widget («Datos técnicos», con el consumo), la versión y «Acerca de».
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

    // ---------- 031: cinco filas ----------

    private val upToDate = UpdateState(
        enabled = true, installedName = "1.1.0", installedCode = 700, beta = false, checking = false,
        lastCheck = now - 3600, lastFailure = null, available = null, dismissedCode = 0, download = DownloadState.Idle,
    )
    private val release = AppRelease(
        versionName = "1.2.0", versionCode = 800, tag = "v1.2.0", notes = "Cosas", prerelease = false,
        apkName = "tiempo-1.2.0-800.apk", apkUrl = "https://example.com/a.apk", apkSize = 9_000_000,
        sha256 = "0".repeat(64), pageUrl = "https://example.com/r",
    )

    @Test @Config(sdk = [34], qualifiers = "w360dp-h740dp")
    fun `031 son cinco filas de 72 dp en una tarjeta, en su orden, y caben sin bajar`() {
        rule.setContent {
            WeatherTheme {
                Box {
                    SettingsScreen(
                        usage(now, 0, 0), now, {}, zone, update = upToDate,
                        refreshes = listOf(line(TestData.at(2025, 6, 10, 10, 15))),
                        ai = AiPanel(hints = mapOf(AiProvider.CLAUDE to "1234"), status = com.trastealabs.tiempo.data.ai.AiStatus(now - 60, null)),
                    )
                }
            }
        }
        val rows = listOf("morning_switch", "ai_line", "refresh_line", "version_line", "about_line")
        val boxes = rows.map { rule.onNodeWithTag(it).assertIsDisplayed().fetchSemanticsNode().boundsInRoot }
        assertEquals(boxes.map { it.top }.sorted(), boxes.map { it.top })
        val density = rule.density.density
        for ((tag, box) in rows.zip(boxes)) assertTrue("$tag mide ${box.height / density}", box.height / density >= 72f)
        rule.onNodeWithTag("ai_line").assertTextContains("Inteligencia artificial").assertTextContains("Claude, funciona")
        rule.onNodeWithTag("refresh_line").assertTextContains("Refrescos del widget").assertTextContains("Último a las 10:15")
        rule.onNodeWithTag("version_line").assertTextContains("Versión").assertTextContains("1.1.0, al día")
        rule.onNodeWithTag("about_line").assertTextContains("Acerca de")
        // Lo de taller está en sus páginas: ni consumo, ni claves, ni «Buscar ahora», ni el interruptor de betas.
        for (tag in listOf("settings_section", "ai_card", "update_check_now", "update_beta", "about_card", "update_new")) {
            rule.onAllNodesWithTag(tag).assertCountEquals(0)
        }
    }

    @Test fun `031 con version nueva sale arriba su tarjeta con un solo boton`() {
        rule.setContent { WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, {}, zone, update = upToDate.copy(available = release)) } } }
        val fresh = rule.onNodeWithTag("update_new").fetchSemanticsNode().boundsInRoot
        val rows = rule.onNodeWithTag("settings_card").fetchSemanticsNode().boundsInRoot
        assertTrue(fresh.bottom <= rows.top)
        rule.onNodeWithTag("update_new_title").assertTextContains("Hay una versión nueva").assertTextContains("1.2.0")
        rule.onNodeWithTag("update_download").assertExists()
        rule.onAllNodesWithTag("update_check_now").assertCountEquals(0)
        rule.onNodeWithTag("version_line").assertTextContains("1.1.0, hay una nueva")
    }

    @Test fun `031 cada fila abre su pagina y su flecha vuelve a Ajustes`() {
        var backs = 0
        rule.setContent { WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, { backs++ }, zone, update = upToDate) } } }
        val pages = listOf(
            Triple("ai_line", "Abre la inteligencia artificial", "ai_screen"),
            Triple("refresh_line", "Abre los datos técnicos", "tech_screen"),
            Triple("version_line", "Abre la versión", "version_screen"),
            Triple("about_line", "Abre Acerca de", "about_screen"),
        )
        for ((row, label, screen) in pages) {
            assertEquals(label, rule.onNodeWithTag(row).fetchSemanticsNode().config[SemanticsActions.OnClick].label)
            rule.onNodeWithTag(row).performClick()
            rule.waitForIdle()
            rule.onNodeWithTag(screen).assertExists()
            rule.onNode(hasContentDescription("Volver") and androidx.compose.ui.test.hasAnyAncestor(hasTestTag(screen))).performClick()
            rule.waitForIdle()
            rule.onAllNodesWithTag(screen).assertCountEquals(0)
            rule.onNodeWithTag("settings_screen").assertExists()
        }
        assertEquals(0, backs)
    }

    @Test fun `031 la fila de los refrescos dice el ultimo, y como acabo si no fue bien`() {
        var refreshes by mutableStateOf(emptyList<RefreshLogEntry>())
        rule.setContent { WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, {}, zone, refreshes = refreshes) } } }
        rule.onNodeWithTag("refresh_line").assertTextContains("Aún no hay refrescos registrados")
        refreshes = listOf(line(TestData.at(2025, 6, 9, 22, 40)))
        rule.waitForIdle()
        rule.onNodeWithTag("refresh_line").assertTextContains("Último ayer a las 22:40")
        refreshes = listOf(line(TestData.at(2025, 6, 10, 10, 15), outcome = RefreshOutcome.OFFLINE))
        rule.waitForIdle()
        rule.onNodeWithTag("refresh_line").assertTextContains("Último a las 10:15, sin conexión")
    }

    @Test fun `031 el interruptor de betas y Buscar ahora estan en la pagina de la version`() {
        rule.setContent { WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, {}, zone, update = upToDate, initialPage = Screen.VERSION) } } }
        rule.onNodeWithTag("update_beta").assertIsDisplayed()
        rule.onNodeWithTag("update_check_now").assertIsDisplayed()
        rule.onNodeWithTag("update_line", useUnmergedTree = true).assertTextEquals("Al día · 1.1.0")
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
        rule.onNodeWithText("NASA").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Open-Meteo.com, CC BY 4.0").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Avisos: información elaborada utilizando, entre otras, la obtenida de la Agencia Estatal de Meteorología", substring = true)
            .performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("GeoNames, CC BY 4.0").performScrollTo().assertIsDisplayed()
        // 024: CAMS ya no va en el pie de la principal: los créditos completos están aquí.
        rule.onNodeWithText("CAMS (Copernicus), vía Open-Meteo").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Google Sans Flex, licencia OFL").performScrollTo().assertIsDisplayed()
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
        rule.onNodeWithText("hola@trastealabs.com").assertExists()
        rule.onNodeWithTag("about_email").performTouchInput { longClick() }
        val clipboard = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSystemService(android.content.ClipboardManager::class.java)
        assertEquals("hola@trastealabs.com", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        assertEquals(6, opened.size) // mantener pulsado no abre el correo
        assertEquals(
            "Copiar el correo",
            rule.onNodeWithTag("about_email").fetchSemanticsNode().config[SemanticsActions.OnLongClick].label,
        )
        rule.onNodeWithText("En GitHub, con licencia GPL-3.0").assertExists()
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
        // 031: el titular, desde cuándo está al día (el primero tras el hueco), y debajo el último y el peor hueco.
        rule.onNodeWithTag("refresh_last").assertTextContains("Al día desde las 09:45")
        rule.onNodeWithTag("refresh_last").assertTextContains("Último a las 10:15, al abrir, bien")
        rule.onNodeWithTag("refresh_last").assertTextContains("Peor hueco en 24 h, 3 h 45 min")

        // Los dos seguidos van juntos, y el hueco, en su fila destacada entre ellos y lo de antes.
        rule.onNodeWithTag("refresh_gap").assertTextEquals("3 h 45 min sin dato nuevo, de 06:00 a 09:45")
        val rows = rule.onAllNodesWithTag("refresh_row")
        rows.assertCountEquals(3)
        rows[0].assertTextContains("De 09:45 a 10:15, dos veces, bien")
        rows[0].assertTextContains("Segundo plano 1, al abrir 1 · AEMET nuevos · 344 KB")
        rows[1].assertTextContains("08:00, sin conexión")
        rows[1].assertTextContains("Segundo plano")
        rows[2].assertTextContains("06:00, bien")
        rows[2].assertTextContains("Alarma de respaldo · AEMET sin cambios")
        val gap = rule.onNodeWithTag("refresh_gap").fetchSemanticsNode().boundsInRoot
        assertTrue(rows.fetchSemanticsNodes()[0].boundsInRoot.bottom <= gap.top && gap.bottom <= rows.fetchSemanticsNodes()[1].boundsInRoot.top)
    }

    @Test fun `solo una fila sin conexion no lleva linea de AEMET y no hay peor hueco`() {
        showRefreshes(
            listOf(line(TestData.at(2025, 6, 10, 10, 0), outcome = RefreshOutcome.NO_LOCATION, aemet = AemetOutcome.NOT_APPLICABLE)),
        )
        rule.onNodeWithTag("refresh_last").assertTextContains("sin ubicación", substring = true)
        rule.onNodeWithTag("refresh_last").assertTextContains("Aún sin ningún dato")
        rule.onAllNodesWithText("Peor hueco", substring = true).assertCountEquals(0)
        rule.onAllNodesWithText("AEMET", substring = true).assertCountEquals(0)
    }

    @Test fun `sin cambios pero con KB de red enseña los KB y nuevos con 0 bytes no dice nuevos`() {
        showRefreshes(
            listOf(
                line(TestData.at(2025, 6, 10, 8, 0), aemet = AemetOutcome.UNCHANGED, bytes = 155_000),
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
        rule.onAllNodesWithTag("refresh_last").assertCountEquals(0)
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
        rule.onNodeWithTag("refresh_last").assertTextContains("Sin dato nuevo desde el 8/6 a las 12:00")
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
        rule.onNodeWithTag("refresh_gap").performScrollTo().assertTextEquals("3 h 30 min sin dato nuevo, de 01:30 a 04:00")
        val rows = rule.onAllNodesWithTag("refresh_row")
        rows[0].assertTextContains("04:00", substring = true)
        rows[1].assertTextContains("01:30", substring = true)
    }

    // 031: los seguidos van juntos, con cada cuánto; un hueco que sigue abierto, arriba del todo.
    @Test fun `031 una noche entera cabe en tres filas y el hueco de ahora va arriba`() {
        val night = (0..10).map { line(TestData.at(2025, 6, 10, 0, 0) + it * 1800L + it % 2 * 60) }
        showRefreshes(night, at = TestData.at(2025, 6, 10, 8, 20))
        rule.onNodeWithTag("refresh_last").assertTextContains("Sin dato nuevo desde las 05:00")
        rule.onNodeWithTag("refresh_gap").assertTextEquals("3 h 20 min sin dato nuevo, desde las 05:00")
        val rows = rule.onAllNodesWithTag("refresh_row")
        rows.assertCountEquals(1)
        rows[0].assertTextContains("De 00:00 a 05:00, cada 30 min, bien")
        assertTrue(rule.onNodeWithTag("refresh_gap").fetchSemanticsNode().boundsInRoot.top < rows[0].fetchSemanticsNode().boundsInRoot.top)
    }

    // ---------- 016 P3, 031: la inteligencia artificial, en su página ----------

    @Test fun `la pagina de la IA reenvia sus acciones, y borrar la clave pide confirmar (024)`() {
        val actions = mutableListOf<AiAction>()
        val ai = AiPanel(hints = mapOf(AiProvider.CLAUDE to "1234"))
        rule.setContent {
            WeatherTheme { Box { SettingsScreen(usage(now, 0, 0), now, {}, zone, ai = ai, onAi = { actions += it }) } }
        }
        rule.onNodeWithTag("ai_line").assertTextContains("Claude, sin probar").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("ai_status_line").assertTextEquals("Claude, sin probar")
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
        show(usage(now, 0, 0), page = Screen.AI)
        rule.onNodeWithTag("ai_status_line").assertTextEquals("Sin clave")
        rule.onAllNodesWithTag("ai_test").assertCountEquals(0)
        rule.onAllNodesWithTag("ai_key_hint").assertCountEquals(0)
    }

    // ---------- 024 A5: lector de pantalla ----------

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    @Test fun `031 los titulos de las paginas son encabezados`() {
        show(usage(now, 0, 0), page = Screen.AI)
        for (title in listOf("Inteligencia artificial", "Qué sale del móvil", "Gasto")) {
            assertTrue(title, rule.onAllNodes(hasText(title) and isHeading).fetchSemanticsNodes().isNotEmpty())
        }
    }

    @Test fun `024 los titulos de Datos tecnicos y de Acerca de son encabezados`() {
        show(usage(now, 2140, 10460), page = Screen.TECH)
        assertTrue(rule.onAllNodes(hasText("Datos técnicos") and isHeading).fetchSemanticsNodes().isNotEmpty())
        rule.onNode(hasText("Consumo de Open-Meteo") and isHeading).assertExists()
    }

    @Test fun `024 el titulo de Acerca de es un encabezado`() {
        show(usage(now, 0, 0), page = Screen.ABOUT)
        for (title in listOf("Acerca de", "Tiempo es abierto", "De dónde salen los datos")) {
            assertTrue(title, rule.onAllNodes(hasText(title) and isHeading).fetchSemanticsNodes().isNotEmpty())
        }
    }

    @Test fun `024 las barras de consumo dan su progreso al lector de pantalla`() {
        // 031: la barra solo sale desde la mitad del tope; por debajo no hay nada que vigilar.
        var u by mutableStateOf(usage(now, 2140, 10460))
        rule.setContent { WeatherTheme { Box { SettingsScreen(u, now, {}, zone, initialPage = Screen.TECH) } } }
        val isBar = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        rule.onAllNodes(isBar).assertCountEquals(0)
        u = usage(now, 60_000, 60_000)
        rule.waitForIdle()
        val today = rule.onNode(isBar).fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(0.6f, today.current, 0.0005f)
        assertEquals(0f..1f, today.range)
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
