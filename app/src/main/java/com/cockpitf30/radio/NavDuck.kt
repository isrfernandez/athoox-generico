package com.cockpitf30.radio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import com.cockpitf30.system.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Bajar la radio cuando habla Google Maps.
 *
 * Se escucha qué suena en Android: con una indicación de navegación sonando
 * (USAGE_ASSISTANCE_NAVIGATION_GUIDANCE), la radio por Internet se baja desde [Radio] con [guidance].
 */
object NavDuck {
    private const val TAG = "NavDuck"

    /** Suena ahora una indicación de navegación (de Maps u otro navegador). */
    private val _guidance = MutableStateFlow(false)
    val guidance: StateFlow<Boolean> = _guidance.asStateFlow()

    /** Cómo se sabe si un reproductor está sonando (para Diagnóstico). */
    @Volatile var detectNote: String = "sin datos"
        private set

    private val _log = MutableStateFlow<List<String>>(emptyList())
    /** Últimas indicaciones vistas y qué se hizo con la radio. */
    val log: StateFlow<List<String>> = _log.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var started = false
    private var holding = false
    private var releaseJob: Job? = null
    private var request: AudioFocusRequest? = null
    private lateinit var app: Context

    fun start(context: Context) {
        if (started) return
        started = true
        app = context.applicationContext
        val am = app.getSystemService(AudioManager::class.java) ?: return
        request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener { }
            .build()
        runCatching {
            am.registerAudioPlaybackCallback(object : AudioManager.AudioPlaybackCallback() {
                override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                    onPlayers(configs.orEmpty())
                }
            }, Handler(Looper.getMainLooper()))
            onPlayers(am.activePlaybackConfigurations)
        }.onFailure { detectNote = "no se puede escuchar qué suena: ${it.message}" }
    }

    private fun onPlayers(configs: List<AudioPlaybackConfiguration>) {
        val nav = configs.filter { it.audioAttributes.usage == AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE }
        val playing = nav.any { isPlaying(it) }
        if (playing == _guidance.value) return
        _guidance.value = playing
        val s = AppSettings(app)
        if (playing) {
            releaseJob?.cancel()
            val st = Radio.state.value
            note("indicación del navegador" + when {
                !s.radioDuckNav -> " · bajar radio desactivado en Ajustes"
                !st.playing -> " · radio parada"
                else -> " · radio bajada"
            })
        } else if (holding) {
            // Maps a veces deja un instante entre frases: se espera un poco antes de subir la FM.
            releaseJob?.cancel()
            releaseJob = scope.launch {
                delay(900)
                release()
            }
        }
    }

    private fun release() {
        if (!holding) return
        holding = false
        request?.let { r -> runCatching { app.getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(r) } }
        note("fin de la indicación · FM restaurada")
    }

    /**
     * ¿Está sonando? Android 10 no da el estado del reproductor a las apps normales de forma pública:
     * se prueba isActive()/getPlayerState() y, si no se dejan, se toma como sonando todo lo que
     * aparece en la lista (Maps la quita al terminar cada indicación).
     */
    private fun isPlaying(c: AudioPlaybackConfiguration): Boolean {
        runCatching { (c.javaClass.getMethod("isActive").invoke(c) as Boolean) }.getOrNull()?.let {
            detectNote = "estado del reproductor: isActive()"
            return it
        }
        runCatching { (c.javaClass.getMethod("getPlayerState").invoke(c) as Int) }.getOrNull()?.let {
            detectNote = "estado del reproductor: getPlayerState()"
            return it == 2 // PLAYER_STATE_STARTED
        }
        detectNote = "estado del reproductor no disponible: cuenta cualquier reproductor de navegación"
        return true
    }

    private val time = DateTimeFormatter.ofPattern("HH:mm:ss")
    private fun note(line: String) = _log.update { (listOf("${LocalTime.now().format(time)} $line") + it).take(12) }
}
