package com.cockpitf30.vehicle

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Forma de la carrocería: cambia la resistencia del aire (Cx × superficie frontal, m²). */
enum class BodyType(val label: String, val cdaM2: Float) {
    CAR("Turismo", 0.62f), SUV("SUV", 0.82f), VAN("Furgoneta", 1.15f)
}

/** Datos del coche que pone cada uno en Ajustes › Conducción › Tu coche. */
data class CarSpec(
    val name: String = "",
    /** Peso en vacío de la ficha técnica, kg. */
    val weightKg: Int = 1400,
    /** Potencia máxima, CV: solo fija la escala del marcador. */
    val powerCv: Int = 130,
    val body: BodyType = BodyType.CAR,
    /** Enseñar la potencia en kW en vez de CV. */
    val kw: Boolean = false,
) {
    /** En marcha: con quien conduce y algo de combustible. */
    val massKg: Float get() = weightKg + 100f
    val unit: String get() = if (kw) "kW" else "CV"

    /** De CV a la unidad elegida. */
    fun shown(cv: Float): Float = if (kw) cv * 0.7355f else cv

    /** Cada cuánto va una marca del marcador: siete cifras y sitio de sobra para la potencia máxima. */
    val powerStep: Int get() = STEPS.firstOrNull { it * 7 >= shown(powerCv.toFloat()) } ?: STEPS.last()

    companion object {
        private val STEPS = listOf(10, 15, 20, 25, 30, 40, 50, 60, 75, 100, 125, 150)
        val WEIGHTS = 600..3500
        val POWERS = 40..1000

        private val _current = MutableStateFlow(CarSpec())
        val current: StateFlow<CarSpec> = _current.asStateFlow()
        val now: CarSpec get() = _current.value

        private fun prefs(ctx: Context) = ctx.getSharedPreferences("car_spec", Context.MODE_PRIVATE)

        fun load(ctx: Context) {
            val p = prefs(ctx)
            val d = CarSpec()
            _current.value = CarSpec(
                name = p.getString("name", "").orEmpty(),
                weightKg = p.getInt("weight", d.weightKg).coerceIn(WEIGHTS),
                powerCv = p.getInt("power", d.powerCv).coerceIn(POWERS),
                body = BodyType.entries.getOrElse(p.getInt("body", 0)) { BodyType.CAR },
                kw = p.getBoolean("kw", false),
            )
        }

        fun save(ctx: Context, s: CarSpec) {
            val c = s.copy(name = s.name.trim().take(24), weightKg = s.weightKg.coerceIn(WEIGHTS), powerCv = s.powerCv.coerceIn(POWERS))
            prefs(ctx).edit().putString("name", c.name).putInt("weight", c.weightKg).putInt("power", c.powerCv)
                .putInt("body", c.body.ordinal).putBoolean("kw", c.kw).apply()
            _current.value = c
        }

        /** ¿Ha puesto ya sus datos? Si no, la potencia sale con un peso medio. */
        fun isSet(ctx: Context): Boolean = prefs(ctx).contains("weight")
    }
}
