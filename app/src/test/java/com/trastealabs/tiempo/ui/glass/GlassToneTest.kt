package com.trastealabs.tiempo.ui.glass

import com.trastealabs.tiempo.ui.scene.SkyInk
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
    @Test fun `cada foto de dia, con su tinta y del 64 al 72 por ciento o mas (030)`() {
        val inks = mapOf(
            SkyInk.SLATE to setOf(SkyPhoto.CLEAR_COOL, SkyPhoto.CLEAR_MILD, SkyPhoto.CLEAR_HOT, SkyPhoto.CLOUDS, SkyPhoto.FOG, SkyPhoto.RAIN, SkyPhoto.SNOW),
            SkyInk.INDIGO to setOf(SkyPhoto.GOLDEN_CLEAR, SkyPhoto.GOLDEN_CLOUDS),
            SkyInk.PLUM to setOf(SkyPhoto.SCORCHING),
            SkyInk.NIGHT to setOf(SkyPhoto.STORM, SkyPhoto.NIGHT_CLEAR, SkyPhoto.NIGHT_CLOUDS, SkyPhoto.NIGHT_RAIN),
        )
        assertEquals(inks, SkyPhoto.entries.groupBy { PHOTO_LOOKS.getValue(it).ink }.mapValues { it.value.toSet() })
        for (photo in inks.getValue(SkyInk.SLATE)) assertTrue(photo.name, PHOTO_LOOKS.getValue(photo).glassTint >= 0.68f)
        for (photo in inks.getValue(SkyInk.INDIGO) + inks.getValue(SkyInk.PLUM)) assertTrue(photo.name, PHOTO_LOOKS.getValue(photo).glassTint >= 0.64f)
    }

    @Test fun `con velo, la tinta de la foto un poco mas fuerte abajo`() {
        for (photo in SkyPhoto.entries) {
            val tint = PHOTO_LOOKS.getValue(photo).glassTint
            if (tint < FROST_BELOW) continue
            val tone = GlassTone.forPhoto(photo)
            val ink = PHOTO_LOOKS.getValue(photo).ink.color
            assertEquals(photo.name, ink.copy(alpha = tint - 0.04f), tone.top)
            assertEquals(photo.name, ink.copy(alpha = tint + 0.04f), tone.bottom)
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
