package com.cockpitf30.vehicle.source

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Velocidad continua a partir del GPS. El GPS mide bien la velocidad (efecto Doppler) pero una vez
 * por segundo: entre medida y medida se sigue la aceleración que llevaba el coche, o la del
 * acelerómetro de la radio si ha demostrado que cuadra con el GPS (según cómo vaya montada la
 * pantalla, sus ejes pueden no ser los del coche; muchas radios ni lo llevan).
 *
 * Velocidades en m/s, tiempos en segundos. Puro, sin Android, para poder probarlo.
 */
class SpeedFusion {
    private var fixT = Double.NaN
    private var fixV = 0f
    private var slope = 0f

    private var out = 0f
    private var outT = Double.NaN

    // Acelerómetro: integral desde la última medida y su correlación con el GPS.
    private var imuDv = 0f
    private var imuT = Double.NaN
    private var imuNow = 0f
    private var bias = 0f
    private var pairs = 0
    private var sgi = 0f; private var sgg = 0f; private var sii = 0f

    /** El acelerómetro ha cuadrado con el GPS el rato suficiente para fiarse de él. */
    val imuTrusted: Boolean
        get() {
            if (pairs < MIN_PAIRS || sgg <= 0f || sii <= 0f) return false
            return sgi / sqrt(sgg * sii) >= MIN_CORR && sgi / sgg in GAIN
        }

    /** Medida del GPS. */
    fun fix(t: Double, v: Float) {
        val still = v < STILL
        val nv = if (still) 0f else v
        if (!fixT.isNaN()) {
            val dt = (t - fixT).toFloat()
            if (dt <= 0f) return
            if (dt <= MAX_GAP) {
                val a = (nv - fixV) / dt
                if (imuDv != 0f) compare(a, imuDv / dt)
                // Media con la anterior para no perseguir el ruido; al cambiar de sentido, solo la nueva.
                slope = if (a * slope > 0f) (a + slope) / 2 else a
            } else slope = 0f
        }
        if (still) slope = 0f
        fixT = t; fixV = nv; imuDv = 0f
        if (outT.isNaN()) { out = nv; outT = t }
    }

    /** Aceleración longitudinal del acelerómetro (m/s², + acelerando). */
    fun accel(t: Double, a: Float) {
        if (!imuT.isNaN()) {
            val dt = (t - imuT).toFloat()
            if (dt in 0f..0.5f) imuDv += a * dt
        }
        imuT = t; imuNow = a
    }

    private fun compare(gps: Float, imu: Float) {
        // Lo que marca de más con el coche en marcha: pantalla inclinada, cuesta…
        bias += (imu - gps - bias) * 0.05f
        if (abs(gps) < 0.3f) return
        val i = imu - bias
        sgi = sgi * DECAY + gps * i; sgg = sgg * DECAY + gps * gps; sii = sii * DECAY + i * i
        pairs++
    }

    private fun target(t: Double): Float {
        val age = (t - fixT).toFloat().coerceAtLeast(0f)
        if (fixV == 0f && !imuTrusted) return 0f
        val lead = if (imuTrusted) imuDv - bias * age else slope * age.coerceAtMost(LEAD_S)
        return (fixV + lead).coerceAtLeast(0f)
    }

    /** Velocidad en [t], o null si el GPS lleva demasiado sin medir. */
    fun speed(t: Double): Float? {
        if (fixT.isNaN() || t - fixT > if (imuTrusted) LOST_IMU_S else LOST_S) { outT = Double.NaN; return null }
        if (outT.isNaN()) { out = fixV; outT = t }
        val dt = (t - outT).toFloat().coerceIn(0f, 1f)
        outT = t
        out += (target(t) - out) * (1f - kotlin.math.exp(-dt / TAU))
        if (fixV == 0f && out < STILL) out = 0f
        return out
    }

    /** Aceleración en [t] (m/s²), o null sin velocidad. */
    fun acceleration(t: Double): Float? = when {
        fixT.isNaN() || t - fixT > LOST_S -> null
        imuTrusted -> imuNow - bias
        else -> slope
    }

    /** Última velocidad medida si no tiene más de [maxAge] s: para estimar la posición en un túnel. */
    fun lastKnown(t: Double, maxAge: Double): Float? = if (fixT.isNaN() || t - fixT > maxAge) null else fixV

    companion object {
        /** Por debajo de 2 km/h el GPS baila aunque el coche esté quieto. */
        const val STILL = 0.56f
        const val LOST_S = 4.0
        const val LOST_IMU_S = 8.0
        private const val MAX_GAP = 3f
        private const val LEAD_S = 1.2f
        private const val TAU = 0.25f
        private const val DECAY = 0.985f
        private const val MIN_PAIRS = 25
        private const val MIN_CORR = 0.75f
        private val GAIN = 0.6f..1.5f
    }
}
