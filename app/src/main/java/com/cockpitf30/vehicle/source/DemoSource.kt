package com.cockpitf30.vehicle.source

import com.cockpitf30.nav.RouteTracker
import com.cockpitf30.vehicle.VehicleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

/** Datos simulados para probar la interfaz fuera del coche. */
class DemoSource : VehicleDataSource {
    override val name = "Demo"

    override fun start(scope: CoroutineScope) {
        scope.launch {
            VehicleRepository.updateStatus { it.copy(connected = true) }
            var t = 0.0
            var tick = 0
            var current: Float? = null
            while (isActive) {
                // Ciclo lento (~1 min de 10 a 130 km/h y vuelta): aceleraciones realistas. El modo
                // demo puede marcar otra velocidad ([DemoDrive.target], p. ej. una salida desde
                // parado); los cambios se limitan a lo que acelera o frena un coche, sin saltos.
                val wanted = DemoDrive.target ?: (70 + 60 * sin(t / 18)).toFloat()
                current = DemoDrive.approach(current ?: wanted, wanted)
                val speed = current!!.roundToInt()
                VehicleRepository.updateState {
                    it.copy(
                        speedKmh = speed,
                    )
                }
                // El contador se publica una vez por segundo: cada cambio de estado recompone el Inicio.
                if (tick % 20 == 0) VehicleRepository.updateStatus { it.copy(framesReceived = it.framesReceived + 20) }
                // Sin GPS real, el mapa del Inicio recorre una ruta de ejemplo a esta velocidad.
                RouteTracker.simulate(speed, 0.05)
                t += 0.1
                tick++
                delay(50)
            }
        }
    }
}

/** Velocidad que pide el modo demo en vez del ciclo normal (null = ciclo normal). */
object DemoDrive {
    @Volatile var target: Float? = null
    /** km/h por muestra (50 ms): 20 km/h/s acelerando (~0,57 G) y 28 frenando (~0,8 G). */
    private const val UP = 1.0f
    private const val DOWN = 1.4f

    fun approach(from: Float, to: Float): Float =
        if (to > from) minOf(to, from + UP) else maxOf(to, from - DOWN)
}
