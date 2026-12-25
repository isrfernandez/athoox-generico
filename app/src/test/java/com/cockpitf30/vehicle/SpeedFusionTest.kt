package com.cockpitf30.vehicle

import com.cockpitf30.vehicle.source.SpeedFusion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class SpeedFusionTest {
    /** Recorre [secs] s a 10 Hz con el GPS una vez por segundo; [imu] da el acelerómetro. */
    private fun drive(f: SpeedFusion, secs: Int, v: (Double) -> Float, imu: ((Double) -> Float)? = null, each: (Double, Float?) -> Unit = { _, _ -> }) {
        for (i in 0..secs * 10) {
            val t = i / 10.0
            imu?.let { f.accel(t, it(t)) }
            if (i % 10 == 0) f.fix(t, v(t))
            each(t, f.speed(t))
        }
    }

    @Test fun `sin medidas no hay velocidad`() = assertNull(SpeedFusion().speed(1.0))

    @Test fun `parado marca cero aunque el GPS baile`() {
        drive(SpeedFusion(), 20, { (0.25 + 0.25 * sin(it * 3)).toFloat() }) { _, s -> assertEquals(0f, s!!, 0f) }
    }

    @Test fun `acelerando sigue al coche entre medidas y sin saltos`() {
        var last = 0f
        drive(SpeedFusion(), 12, { (it * 2.5).toFloat() }) { t, s ->
            if (t > 3) {
                assertEquals("en $t", (t * 2.5).toFloat(), s!!, 1.4f)
                assertTrue("salto en $t", abs(s - last) < 0.6f)
                assertTrue("retrocede en $t", s >= last - 0.01f)
            }
            last = s!!
        }
    }

    @Test fun `al frenar no pasa de cero ni se queda andando`() {
        val f = SpeedFusion()
        drive(f, 14, { (20 - it * 2.5).coerceAtLeast(0.0).toFloat() }) { _, s -> assertTrue(s!! >= 0f) }
        assertEquals(0f, f.speed(14.0)!!, 0f)
    }

    @Test fun `sin GPS se pierde a los pocos segundos y vuelve`() {
        val f = SpeedFusion()
        drive(f, 10, { 20f })
        assertEquals(20f, f.speed(12.0)!!, 0.5f)
        assertNull(f.speed(15.0))
        assertEquals(20f, f.lastKnown(60.0, 90.0)!!, 0.01f)
        assertNull(f.lastKnown(200.0, 90.0))
        f.fix(30.0, 25f)
        assertEquals(25f, f.speed(30.1)!!, 0.5f)
    }

    private val wave = { t: Double -> (15 + 8 * sin(t / 4)).toFloat() }
    private val waveA = { t: Double -> (2 * kotlin.math.cos(t / 4)).toFloat() }

    @Test fun `el acelerómetro se usa cuando cuadra con el GPS`() {
        val f = SpeedFusion()
        drive(f, 120, wave, { waveA(it) + 0.3f }) { t, s -> if (t > 110) assertEquals(wave(t), s!!, 1.0f) }
        assertTrue(f.imuTrusted)
    }

    @Test fun `montado al revés o sin relación no se usa`() {
        val back = SpeedFusion(); drive(back, 120, wave, { -waveA(it) }); assertFalse(back.imuTrusted)
        val side = SpeedFusion(); drive(side, 120, wave, { (2 * sin(it * 1.7)).toFloat() }); assertFalse(side.imuTrusted)
    }

    @Test fun `sin acelerómetro nunca se fía de él`() {
        val f = SpeedFusion(); drive(f, 120, wave); assertFalse(f.imuTrusted)
    }
}
