package com.cockpitf30.vehicle.source

import android.os.SystemClock
import com.cockpitf30.nav.GeoPoint
import com.cockpitf30.nav.RouteTracker
import com.cockpitf30.vehicle.VehicleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Velocidad por GPS al día, para quien la quiera con decimales (telemetría, cronómetro). */
object GpsSpeed {
    private val fusion = SpeedFusion()
    @Volatile var running = false
        internal set
    /** km/h, o null sin GPS. */
    @Volatile var kmh: Float? = null
        private set
    /** m/s². */
    @Volatile var accel: Float? = null
        private set
    /** Última velocidad medida, sin estimar entre medidas: para los máximos. */
    @Volatile var measuredKmh: Float? = null
        private set
    @Volatile var imuTrusted = false
        private set

    private fun now() = SystemClock.elapsedRealtime() / 1000.0

    @Synchronized internal fun fix(atMs: Long, kmh: Float) { measuredKmh = kmh; fusion.fix(atMs / 1000.0, kmh / 3.6f) }
    @Synchronized fun imu(a: Float) { if (running) fusion.accel(now(), a) }
    @Synchronized internal fun tick(): Float? {
        val t = now()
        kmh = fusion.speed(t)?.times(3.6f)
        accel = if (kmh == null) null else fusion.acceleration(t)
        imuTrusted = fusion.imuTrusted
        return kmh
    }
    /** La última velocidad buena, para seguir la posición a ciegas (túnel). */
    @Synchronized fun lastKnownKmh(maxAgeS: Double = 90.0): Float? = if (!running) null else fusion.lastKnown(now(), maxAgeS)?.times(3.6f)
    internal fun clear() { running = false; kmh = null; accel = null; measuredKmh = null }
}

/**
 * El coche genérico: sin caja CAN, la velocidad sale del GPS ([SpeedFusion]). Rpm, marcha y
 * combustible se quedan en null; un lector OBD-II sería otra [VehicleDataSource] que los rellene.
 */
class GpsSource : VehicleDataSource {
    override val name = "GPS"

    override fun start(scope: CoroutineScope) {
        GpsSpeed.running = true
        scope.launch {
            var lastFix = 0L
            var lastPos: GeoPoint? = null
            var count = 0L
            while (isActive) {
                val r = RouteTracker.state.value
                val f = r.fix?.takeIf { r.live && it.fromGps }
                if (f != null && f.elapsedMs != lastFix) {
                    val dt = (f.elapsedMs - lastFix) / 1000f
                    val prev = lastPos
                    // Sin velocidad Doppler (raro): por la distancia entre dos posiciones buenas.
                    val v = f.speedKmh ?: if (prev != null && r.position != null && dt in 0.5f..3f && (f.accuracyM ?: 99f) <= 12f)
                        (RouteTracker.distance(prev, r.position) / dt * 3.6).toFloat() else null
                    lastFix = f.elapsedMs
                    lastPos = r.position
                    if (v != null) { count++; GpsSpeed.fix(f.elapsedMs, v) }
                }
                val kmh = GpsSpeed.tick()
                VehicleRepository.updateState { it.copy(speedKmh = kmh?.roundToInt()) }
                VehicleRepository.updateStatus { if (it.connected == (kmh != null) && it.framesReceived == count) it else it.copy(connected = kmh != null, framesReceived = count) }
                delay(TICK_MS)
            }
        }
    }

    override fun stop() = GpsSpeed.clear()

    private companion object { const val TICK_MS = 100L }
}
