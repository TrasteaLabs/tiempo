package com.trastealabs.tiempo.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.TestData
import com.trastealabs.tiempo.domain.ApiUsage
import com.trastealabs.tiempo.domain.PlaceCardModel
import com.trastealabs.tiempo.domain.PlaceRef
import com.trastealabs.tiempo.domain.Sky
import com.trastealabs.tiempo.domain.SkyPhoto
import com.trastealabs.tiempo.ui.scene.PhotoBands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** PLAT-04 y TAB-01 (031): en una tablet apaisada de 1.280 dp nada se estira de lado a lado. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class TabletWidthTest {
    @get:Rule val rule = createComposeRule()

    private val now = TestData.at(2025, 6, 10, 10, 20)
    private val content = UiState.Content(TestData.snapshot(now), now, offline = false, refreshing = false)

    private fun assertCentred(what: String, left: Dp, right: Dp, max: Dp = 640.dp) {
        assertTrue("$what mide ${right - left}", right - left <= max)
        assertTrue("$what: $left y $right", kotlin.math.abs(left.value - (1280f - right.value)) <= 1f)
    }

    private fun main(state: UiState) {
        rule.setContent { MainScreen(state, {}, {}, {}, phoneZone = TestData.zone) }
        rule.mainClock.advanceTimeBy(3_000)
    }

    @Test fun `la principal va centrada y se desplaza tambien desde el lado`() {
        main(content)
        val card = rule.onNodeWithTag("next24_card").getUnclippedBoundsInRoot()
        assertCentred("la tarjeta", card.left, card.right)
        assertEquals(608f, (card.right - card.left).value, 1f)
        // A 40 dp del canto, fuera de la columna.
        val before = rule.onNodeWithTag("next24_card").getUnclippedBoundsInRoot().top
        rule.onNodeWithTag("main_scroll").performTouchInput {
            down(Offset(40.dp.toPx(), height * 0.8f))
            repeat(8) { moveBy(Offset(0f, -height * 0.05f)) }
            up()
        }
        rule.waitForIdle()
        assertTrue(rule.onNodeWithTag("next24_card").getUnclippedBoundsInRoot().top < before)
    }

    @Test fun `el esqueleto y los mensajes tambien`() {
        main(UiState.Searching)
        val text = rule.onNodeWithTag("main_skeleton_text").getUnclippedBoundsInRoot()
        assertTrue("$text", text.left >= 320.dp && text.right <= 960.dp)
    }

    @Test fun `sin permiso, el sitio no se va a la esquina`() {
        main(UiState.NeedsPermission)
        assertTrue(rule.onNodeWithTag("white_button").getUnclippedBoundsInRoot().let { it.left >= 320.dp && it.right <= 960.dp })
        assertTrue(rule.onNodeWithText("Donde estoy", substring = true).getUnclippedBoundsInRoot().left >= 320.dp)
    }

    @Test fun `Ajustes va centrado`() {
        rule.setContent { SettingsScreen(ApiUsage("2025-06-10", 0, "2025-06", 0), now, {}) }
        val card = rule.onNodeWithTag("settings_card").getUnclippedBoundsInRoot()
        assertCentred("Ajustes", card.left, card.right)
    }

    private fun card(ref: PlaceRef, name: String) = PlaceCardModel(
        ref = ref, name = name, photo = SkyPhoto.CLEAR_MILD, sky = Sky.PARTLY_CLOUDY, temp = 22, max = 24, min = 11,
        ageLabel = null, localTime = null, noPermission = false, isShown = false,
    )

    private fun places(initialQuery: String? = null) = rule.setContent {
        PlacesScreen(
            cards = listOf(card(PlaceRef.Here, "Villa Ejemplo")) + (1..5).map { card(PlaceRef.Saved("s$it"), "Sitio $it") },
            search = SearchUi(), onBack = {}, onSelect = {}, onQueryChange = {}, onSaveAndOpen = {}, onDelete = {},
            bands = PhotoBands(ApplicationProvider.getApplicationContext()), initialQuery = initialQuery,
        )
    }

    private fun cardBounds() = rule.onAllNodesWithTag("place_card").let { all -> all.fetchSemanticsNodes().indices.map { all[it].getUnclippedBoundsInRoot() } }

    @Test fun `TAB-01 los guardados van en tres columnas y donde estoy ocupa la fila`() {
        places()
        val cards = cardBounds()
        assertEquals(6, cards.size)
        assertCentred("donde estoy", cards[0].left, cards[0].right, 1200.dp)
        assertEquals(3, cards.drop(1).map { it.left }.distinct().size)
        assertEquals("tres en la primera fila", 1, cards.slice(1..3).map { it.top }.distinct().size)
        assertTrue(cards[4].top > cards[1].bottom)
        assertTrue(cards.drop(1).all { it.right - it.left >= 320.dp })
        assertEquals("todas igual de anchas", (cards[1].right - cards[1].left).value, (cards[5].right - cards[5].left).value, 1f)
    }

    @Test fun `TAB-01 con la letra grande, menos columnas`() {
        RuntimeEnvironment.setFontScale(2f)
        places()
        assertEquals(1, cardBounds().drop(1).map { it.left }.distinct().size)
    }

    @Test fun `el buscador va centrado`() {
        places(initialQuery = "")
        val hint = rule.onNodeWithText("Escribe", substring = true).getUnclippedBoundsInRoot()
        assertTrue("$hint", hint.left >= 320.dp && hint.right <= 960.dp)
    }

    @Test fun `cuantas columnas caben`() {
        assertEquals(1, gridColumns(379.dp, 320.dp, 10.dp))
        assertEquals(1, gridColumns(649.dp, 320.dp, 10.dp))
        assertEquals(2, gridColumns(650.dp, 320.dp, 10.dp))
        assertEquals(1, gridColumns(100.dp, 320.dp, 10.dp))
    }
}
