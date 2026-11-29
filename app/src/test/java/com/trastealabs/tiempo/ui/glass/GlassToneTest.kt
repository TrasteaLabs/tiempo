package com.trastealabs.tiempo.ui.glass

import com.trastealabs.tiempo.domain.SkyPhoto
import com.trastealabs.tiempo.ui.scene.PHOTO_LOOKS
import com.trastealabs.tiempo.ui.scene.screenTone
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertSame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** H5 (009): un cristal por foto; el velado lleva sombra en el texto. 024: las fotos oscuras, con el cristal de Ajustes. */
class GlassToneTest {
    private val ink = Color(16, 22, 46)

    @Test fun `con velo, tinta de glassTint menos y mas 0,06 como glassVars`() {
        for (photo in SkyPhoto.entries) {
            val tint = PHOTO_LOOKS.getValue(photo).glassTint
            if (tint < FROST_BELOW) continue
            val tone = GlassTone.forPhoto(photo)
            assertEquals(photo.name, ink.copy(alpha = tint - 0.06f), tone.top)
            assertEquals(photo.name, ink.copy(alpha = tint + 0.06f), tone.bottom)
            assertNotNull(photo.name, glassTextShadow(tone))
            assertSame("el mismo objeto cada vez", tone, GlassTone.forPhoto(photo))
        }
    }

    @Test fun `de noche y con tormenta, el cristal de Ajustes`() {
        // Con su velo de contraste (0–0,10) las tarjetas casi no se veían (retoque del 024).
        val frost = screenTone(FROST_INK)
        for (photo in listOf(SkyPhoto.NIGHT_CLEAR, SkyPhoto.NIGHT_CLOUDS, SkyPhoto.NIGHT_RAIN, SkyPhoto.STORM)) {
            val tone = GlassTone.forPhoto(photo)
            assertEquals(photo.name, frost.top, tone.top)
            assertEquals(photo.name, frost.bottom, tone.bottom)
            assertTrue(photo.name, tone.top.alpha > 0.5f)
        }
    }
}
