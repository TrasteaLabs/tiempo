package com.trastealabs.tiempo.domain

import com.trastealabs.tiempo.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YesterdayPhraseTest {
    private val now = TestData.at(2025, 6, 10, 10, 20)

    @Test fun `mas frio que ayer`() {
        val s = TestData.snapshot(now, currentC = 12.0, yesterdayTempC = 15.0)
        assertEquals("3° menos que ayer", yesterdayPhrase(s, now))
    }

    @Test fun `mas calido que ayer`() {
        val s = TestData.snapshot(now, currentC = 20.0, yesterdayTempC = 17.0)
        assertEquals("3° más que ayer", yesterdayPhrase(s, now))
    }

    @Test fun `menos de un grado es igual`() {
        val s = TestData.snapshot(now, currentC = 12.6, yesterdayTempC = 12.0)
        assertEquals("Igual que ayer", yesterdayPhrase(s, now))
    }

    // 024: la flecha sigue a la frase nueva («menos» baja, «más» sube); antes buscaba «frío» y salía siempre la plana.
    @Test fun `la flecha sigue a la frase`() {
        assertEquals(com.trastealabs.tiempo.R.drawable.ic_wx_trend_down, com.trastealabs.tiempo.ui.trendIcon("3° menos que ayer"))
        assertEquals(com.trastealabs.tiempo.R.drawable.ic_wx_trend_up, com.trastealabs.tiempo.ui.trendIcon("3° más que ayer"))
        assertEquals(com.trastealabs.tiempo.R.drawable.ic_wx_trend_flat, com.trastealabs.tiempo.ui.trendIcon("Igual que ayer"))
    }

    @Test fun `sin hora de ayer no hay frase`() {
        val s = TestData.snapshot(now, yesterdayTempC = null)
        assertNull(yesterdayPhrase(s, now))
    }
}
