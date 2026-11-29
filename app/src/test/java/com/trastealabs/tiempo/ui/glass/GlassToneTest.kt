package com.trastealabs.tiempo.ui.glass

import com.trastealabs.tiempo.domain.SkyPhoto
import com.trastealabs.tiempo.ui.scene.PHOTO_LOOKS
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertSame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** H5 (009): un cristal por foto; el velado lleva sombra en el texto. 024: con un velo mínimo. */
class GlassToneTest {
    private val ink = Color(16, 22, 46)

    @Test fun `con velo, tinta de v menos y mas 0,06 como glassVars`() {
        for (photo in SkyPhoto.entries) {
            val v = maxOf(MIN_CARD_VEIL, PHOTO_LOOKS.getValue(photo).glassTint)
            val tone = GlassTone.forPhoto(photo)
            assertEquals(photo.name, ink.copy(alpha = v - 0.06f), tone.top)
            assertEquals(photo.name, ink.copy(alpha = v + 0.06f), tone.bottom)
            assertNotNull(photo.name, glassTextShadow(tone))
            assertSame("el mismo objeto cada vez", tone, GlassTone.forPhoto(photo))
        }
    }

    @Test fun `ninguna foto deja la tarjeta casi transparente`() {
        // De noche y con tormenta el contraste pedía 0–0,10: las tarjetas no se veían (retoque del 024).
        for (photo in listOf(SkyPhoto.NIGHT_CLEAR, SkyPhoto.NIGHT_CLOUDS, SkyPhoto.NIGHT_RAIN, SkyPhoto.STORM)) {
            assertTrue(photo.name, GlassTone.forPhoto(photo).top.alpha >= MIN_CARD_VEIL - 0.06f - 0.01f)
        }
    }

    @Test fun `las fotos de dia que pedian mas velo no cambian`() {
        for (photo in SkyPhoto.entries) {
            val tint = PHOTO_LOOKS.getValue(photo).glassTint
            if (tint >= MIN_CARD_VEIL) assertEquals(photo.name, tint, cardVeil(tint))
        }
    }
}
