package com.cockpitf30.assistant

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.cockpitf30.vehicle.VehicleRepository

/**
 * Botón de voz del volante = «Hola Athoox», por las vías que ofrece Android en cualquier radio:
 * - una tecla de voz (VOICE_ASSIST, SEARCH, ASSIST) con la app delante;
 * - que la radio abra «la app de voz» elegida: [VoiceButtonActivity] responde a VOICE_COMMAND/ASSIST;
 * - un aviso [OWN_ACTION], para las radios que dejan asignar una acción a una tecla.
 */
object VoiceButton {
    private const val TAG = "VoiceButton"
    const val OWN_ACTION = "com.athoox.auto.action.VOICE_BUTTON"
    val KEYS = setOf(KeyEvent.KEYCODE_VOICE_ASSIST, KeyEvent.KEYCODE_SEARCH, KeyEvent.KEYCODE_ASSIST)

    private var lastAt = 0L

    fun register(context: Context) {
        val app = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val extras = intent.extras?.keySet()?.joinToString { k -> "$k=${intent.extras?.get(k)}" }.orEmpty()
                press(app, "aviso ${intent.action}" + if (extras.isNotEmpty()) " ($extras)" else "")
            }
        }
        val filter = IntentFilter(OWN_ACTION)
        runCatching { ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_EXPORTED) }
            .onFailure { Log.w(TAG, "No se puede escuchar el botón de voz", it) }
    }

    /** Tecla con la app delante: true si era la de voz (y se ha atendido). */
    fun onKey(context: Context, e: KeyEvent): Boolean {
        if (e.keyCode !in KEYS) return false
        if (e.action == KeyEvent.ACTION_UP && e.repeatCount == 0) press(context, "tecla ${KeyEvent.keyCodeToString(e.keyCode)}")
        return true
    }

    /** Como decir «Hola Athos» (o tocar el asistente). Dos avisos seguidos del mismo toque cuentan una vez. */
    fun press(context: Context, source: String) {
        VehicleRepository.logInput("Botón de voz: $source")
        val now = System.currentTimeMillis()
        if (now - lastAt < 800) return
        lastAt = now
        Log.i(TAG, "Botón de voz: $source")
        VoiceAssistant.tap(context)
    }
}

/** La radio puede abrir «la app de voz» con el botón del volante: se atiende y se cierra sin verse. */
class VoiceButtonActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        VoiceButton.press(this, "app de voz (${intent?.action})")
        finish()
        overridePendingTransition(0, 0)
    }
}

/** El aviso del botón de voz llega aunque la app no esté abierta (el servicio lo manda a nuestro paquete). */
class VoiceButtonReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        VoiceButton.press(context, "aviso ${intent.action} (receptor)")
    }
}
