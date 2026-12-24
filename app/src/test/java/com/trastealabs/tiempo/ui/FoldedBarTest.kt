package com.trastealabs.tiempo.ui

import android.os.PowerManager
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.update.AppRelease
import com.trastealabs.tiempo.update.DownloadState
import com.trastealabs.tiempo.update.UpdateState
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/** 030: la barra plegada de la principal, el engranaje con su punto y los mensajes sin datos en apaisado. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h700dp")
class FoldedBarTest {
    @get:Rule val rule = createComposeRule()

    private val now = TestData.at(2025, 6, 10, 10, 20)
    private fun content(currentC: Double = 12.0, feelsC: Double? = null) = UiState.Content(
        snapshot = TestData.snapshot(now, currentC = currentC, fetchedAt = now).let {
            if (feelsC == null) it else it.copy(current = it.current.copy(apparentC = feelsC))
        },
        now = now, offline = false, refreshing = false,
    )

    private val release = AppRelease(
        versionName = "1.1.0", versionCode = 512, tag = "v1.1.0", notes = "", prerelease = false,
        apkName = "tiempo-1.1.0-512.apk", apkUrl = "https://github.com/x.apk", apkSize = 9_412_608, sha256 = null,
        pageUrl = "https://github.com/trastealabs/tiempo/releases/tag/v1.1.0",
    )
    private val upToDate = UpdateState(
        enabled = true, installedName = "1.0.0", installedCode = 500, beta = false, checking = false,
        lastCheck = now - 3600, lastFailure = null, available = null, dismissedCode = 0, download = DownloadState.Idle,
    )

    private fun scrolled() = rule.onNodeWithTag("main_scroll").fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange].value()

    private fun toFoot() {
        rule.onNodeWithTag("footer").performScrollTo()
        rule.waitForIdle()
    }

    @Test fun `arriba del todo no hay barra y al bajar entra con el sitio y la temperatura`() {
        rule.setContent { MainScreen(content(currentC = -12.0), {}, {}, {}, phoneZone = TestData.zone) }
        rule.onNodeWithTag("folded_bar").assertDoesNotExist()
        toFoot()
        rule.onNodeWithTag("folded_bar").assertIsDisplayed()
        rule.onNodeWithTag("folded_bar_glass", useUnmergedTree = true).assertExists()
        val said = rule.onNodeWithTag("folded_temp").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()
        assertTrue(said, "12" in said && "°" !in said)
        for (tag in listOf("folded_place", "folded_temp")) rule.onNodeWithTag(tag).assertTouchAtLeast48(tag)
    }

    @Test fun `la temperatura de la barra vuelve arriba y la barra se va`() {
        rule.setContent { MainScreen(content(), {}, {}, {}, phoneZone = TestData.zone) }
        toFoot()
        assertTrue(scrolled() > 0f)
        rule.onNodeWithTag("folded_temp").performClick()
        rule.waitForIdle()
        assertEquals(0f, scrolled(), 0f)
        rule.onNodeWithTag("folded_bar").assertDoesNotExist()
    }

    @Test fun `el sitio de la barra abre Sitios`() {
        rule.setContent { MainScreen(content(), {}, {}, {}, phoneZone = TestData.zone) }
        toFoot()
        rule.onNodeWithTag("folded_place").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("places_screen").assertIsDisplayed()
    }

    @Test fun `el engranaje de la barra abre Ajustes`() {
        rule.setContent { MainScreen(content(), {}, {}, {}, phoneZone = TestData.zone, settings = SettingsPanel(now = now)) }
        toFoot()
        rule.onNode(gearInBar).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("settings_screen").assertIsDisplayed()
    }

    private val gearInBar = SemanticsMatcher("engranaje de la barra") { node ->
        node.config.getOrNull(SemanticsProperties.TestTag) == "settings_gear" &&
            generateSequence(node.parent) { it.parent }.any { it.config.getOrNull(SemanticsProperties.TestTag) == "folded_bar" }
    }

    @Test fun `con ahorro de bateria la barra es opaca`() {
        val power = ApplicationProvider.getApplicationContext<android.app.Application>().getSystemService(PowerManager::class.java)
        Shadows.shadowOf(power).setIsPowerSaveMode(true)
        rule.setContent { MainScreen(content(), {}, {}, {}, phoneZone = TestData.zone) }
        toFoot()
        rule.onNodeWithTag("folded_bar_opaque", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("folded_bar_glass", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun `tocar el widget deja la principal arriba del todo`() {
        val goHere = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        rule.setContent { MainScreen(content(), {}, {}, {}, phoneZone = TestData.zone, goHere = goHere) }
        toFoot()
        assertTrue(scrolled() > 0f)
        rule.runOnIdle { goHere.tryEmit(Unit) }
        rule.waitForIdle()
        assertEquals(0f, scrolled(), 0f)
    }

    // ---------- el punto de versión nueva ----------

    @Test fun `el punto sale solo con version nueva, lleva a ella y al abrirla se da por vista`() {
        val state = mutableStateOf(upToDate)
        val actions = mutableListOf<UpdateAction>()
        rule.setContent {
            MainScreen(content(), {}, {}, {}, phoneZone = TestData.zone, settings = SettingsPanel(now = now), update = state.value, onUpdate = { actions += it })
        }
        rule.onNodeWithTag("settings_dot", useUnmergedTree = true).assertDoesNotExist()
        rule.runOnIdle { state.value = upToDate.copy(available = release) }
        rule.onNodeWithTag("settings_dot", useUnmergedTree = true).assertExists()
        val gear = rule.onNodeWithTag("settings_gear")
        val said = gear.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()
        assertTrue(said, "1.1.0" in said && "Ajustes" in said)
        gear.performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("settings_screen").assertIsDisplayed()
        assertTrue("$actions", UpdateAction.Dismiss in actions)
        // Vista: el punto se va hasta la siguiente.
        rule.runOnIdle { state.value = state.value.copy(dismissedCode = 512) }
        assertEquals(false, state.value.showNotice)
    }

    // ---------- la sensación ----------

    @Test fun `la sensacion solo sale si se nota, dos grados o mas`() {
        val state = mutableStateOf(content(currentC = 12.0, feelsC = 11.0))
        rule.setContent { MainScreen(state.value, {}, {}, {}, phoneZone = TestData.zone) }
        rule.onNodeWithText("Sensación", substring = true, useUnmergedTree = true).assertDoesNotExist()
        rule.runOnIdle { state.value = content(currentC = 12.0, feelsC = 14.0) }
        rule.onNodeWithText("Sensación 14°", substring = true, useUnmergedTree = true).assertExists()
    }

    // ---------- los mensajes sin datos ----------

    @Test @Config(qualifiers = "w800dp-h360dp-land")
    fun `en apaisado el mensaje no choca con el sitio ni con Ajustes`() {
        rule.setContent { MainScreen(UiState.NeedsPermission, {}, {}, {}, phoneZone = TestData.zone, settings = SettingsPanel(now = now)) }
        rule.onAllNodesWithTag("message_settings").assertCountEquals(1)
        val settings = rule.onNodeWithTag("message_settings").performScrollTo().fetchSemanticsNode().boundsInRoot
        val button = rule.onNodeWithText("Dar permiso").fetchSemanticsNode().boundsInRoot
        assertTrue("$button / $settings", button.bottom <= settings.top)
        rule.onNodeWithTag("message_settings").assertIsDisplayed()
    }
}
