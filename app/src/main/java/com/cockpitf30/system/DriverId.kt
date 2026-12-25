package com.cockpitf30.system

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Quién conduce, al arrancar: quien condujo la última vez, con un botón por cada otro conductor. */
object DriverId {
    enum class How(val text: String) { WIFI("por tu móvil"), VOICE("por tu voz"), SAID("por tu nombre"), LAST("último conductor") }
    data class Greeting(val profileId: String, val name: String, val capi: Boolean, val how: How, val at: Long = System.currentTimeMillis())

    /** Aviso en pantalla de quién conduce (unos segundos tras arrancar o al reconocerlo). */
    val greeting = MutableStateFlow<Greeting?>(null)

    /** Ya se ha mirado la voz en este viaje: los pasajeros no cambian de conductor. */
    @Volatile var voiceChecked = false

    /** Alguien ha dicho quién es en este arranque: la red del móvil ya no cambia de conductor. */
    @Volatile var answered = false

    /** Pedir en pantalla el PIN de Zeus para entrar en su perfil (nombre del perfil). */
    val askPin = MutableStateFlow<String?>(null)

    private const val KEY_WIFI = "driver_wifi_"
    private var started = false

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("cockpit", Context.MODE_PRIVATE)

    // ── Red Wi-Fi del móvil ─────────────────────────────────────────────

    fun wifi(ctx: Context, profileId: String): String? = prefs(ctx).getString(KEY_WIFI + profileId, null)
    fun setWifi(ctx: Context, profileId: String, ssid: String?) {
        prefs(ctx).edit().apply { if (ssid.isNullOrBlank()) remove(KEY_WIFI + profileId) else putString(KEY_WIFI + profileId, ssid) }.apply()
    }

    fun clean(ssid: String?): String? = ssid?.trim()?.removeSurrounding("\"")?.takeIf { it.isNotBlank() && it != "<unknown ssid>" && it != "0x" }

    /** La red a la que está conectada la radio ahora. */
    @SuppressLint("MissingPermission")
    fun connectedSsid(ctx: Context): String? = runCatching {
        @Suppress("DEPRECATION")
        clean((ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).connectionInfo?.ssid)
    }.getOrNull()

    /** Redes a la vista (la conectada primero). Con la ubicación encendida, como el GPS. */
    @SuppressLint("MissingPermission")
    fun visibleSsids(ctx: Context, scan: Boolean = false): List<String> {
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return emptyList()
        @Suppress("DEPRECATION")
        if (scan) runCatching { wm.startScan() }
        val seen = runCatching { wm.scanResults.mapNotNull { clean(it.SSID) } }.getOrDefault(emptyList())
        return (listOfNotNull(connectedSsid(ctx)) + seen).distinct()
    }

    /** El perfil cuya red está a la vista. */
    fun byWifi(ctx: Context, visible: List<String>): Profile? {
        val set = visible.toSet()
        return Profiles.list(ctx).firstOrNull { p -> wifi(ctx, p.id)?.let { it in set } == true }
    }

    // ── Al arrancar ─────────────────────────────────────────────────────

    /** Una vez por arranque de la app: saluda al último conductor. */
    fun onStart(context: Context, scope: CoroutineScope) {
        if (started) return
        started = true
        val ctx = context.applicationContext
        scope.launch {
            delay(3_000)
            Profiles.current(ctx).takeIf { it.name.isNotBlank() }?.let { greeting.value = Greeting(it.id, it.name, it.capi, How.LAST) }
        }
    }
}
