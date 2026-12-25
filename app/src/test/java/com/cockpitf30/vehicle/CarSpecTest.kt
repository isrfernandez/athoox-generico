package com.cockpitf30.vehicle

import com.cockpitf30.ui.theme.DesignCanvas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarSpecTest {
    @Test fun `la escala siempre llega a la potencia máxima`() {
        for (cv in CarSpec.POWERS step 5) for (kw in listOf(false, true)) {
            val s = CarSpec(powerCv = cv, kw = kw)
            assertTrue("$cv $kw", s.powerStep * 7 >= s.shown(cv.toFloat()))
        }
        assertEquals(20, CarSpec(powerCv = 130).powerStep)
        assertEquals(15, CarSpec(powerCv = 130, kw = true).powerStep)
    }

    @Test fun `el lienzo llena cada radio y nunca baja del diseño`() {
        for ((w, h) in listOf(1920 to 720, 1280 to 720, 1024 to 600, 2000 to 1200, 1280 to 480, 800 to 480)) {
            val (d, cw, ch) = DesignCanvas.fit(w.toFloat(), h.toFloat())
            assertTrue("$w x $h", cw >= 1919.9f && ch >= 719.9f)
            assertEquals(w.toFloat(), cw * d, 0.5f)
            assertEquals(h.toFloat(), ch * d, 0.5f)
        }
        // En la radio para la que nació, igual que siempre.
        assertEquals(Triple(1f, 1920f, 720f), DesignCanvas.fit(1920f, 720f))
    }

    @Test fun `en vertical queda en bandas`() {
        val (d, _, ch) = DesignCanvas.fit(1080f, 1920f)
        assertEquals(720f, ch * d, 0.5f)
    }
}
