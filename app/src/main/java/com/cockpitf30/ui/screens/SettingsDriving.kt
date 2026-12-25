package com.cockpitf30.ui.screens

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cockpitf30.assistant.StartupBriefing
import com.cockpitf30.assistant.VoiceAssistant
import com.cockpitf30.nav.AlertCategory
import com.cockpitf30.nav.RouteAlerts
import com.cockpitf30.nav.RoutePois
import com.cockpitf30.radio.Radio
import com.cockpitf30.system.AppSettings
import com.cockpitf30.vehicle.trip.TripComputer

// Ajustes › Conducción, Avisos en ruta, Radio y «Junto a Google Maps».

@Composable
internal fun DrivingSettings(onOpen: (Screen) -> Unit) {
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    CarSettings(ctx)
    SettingGroup("Copiloto") {
        var copilot by remember { mutableStateOf(settings.copilotEnabled) }
        ToggleRow("Copiloto", "Con el coche en marcha te habla de vez en cuando contra la fatiga: descansos, tiempo o destino.", copilot) {
            copilot = it; settings.copilotEnabled = it
        }
        var minutes by remember { mutableStateOf(settings.copilotMinutes) }
        val options = listOf(5, 10, 15, 20, 30)
        ChoiceRow("Habla cada", null, options.map { "$it min" }, options.indexOf(minutes)) {
            minutes = options[it]; settings.copilotMinutes = minutes
        }
        ActionRow("Probar el copiloto", null, "Probar") { VoiceAssistant.copilotNow(ctx) }
        ActionRow("Juego de preguntas", "Di «vamos a jugar»: más de 600 preguntas, por turnos y con marcador, de viva voz. El acompañante también puede tocar la respuesta.", "Jugar") { VoiceAssistant.quizStart(ctx) }
        var company by remember { mutableStateOf(VoiceAssistant.passengersText(ctx)) }
        if (company == null) Hint("¿Viene alguien? Dile «mi acompañante es Marta»: le saluda y reparte los turnos entre los dos. Solo para este viaje.")
        else ActionRow("Acompañante: $company", "Se olvida solo al terminar el viaje, o di «ya voy solo».", "Se baja") { VoiceAssistant.clearPassengers(ctx); company = null }
    }
    SettingGroup("Al arrancar y al parar") {
        var sound by remember { mutableStateOf(settings.startSound) }
        ToggleRow("Iniciar con sonido", "El sonido de Athoox en la pantalla de arranque.", sound) {
            sound = it; settings.startSound = it
        }
        ActionRow("Ver la intro", "La presentación de Athoox otra vez, con su sonido, y vuelta al Inicio como al arrancar.", "Ver ›") {
            com.cockpitf30.ui.components.Startup.replay.value++
        }
        var briefing by remember { mutableStateOf(settings.briefing) }
        ToggleRow("Briefing al arrancar", "Saludo con el tiempo y los radares cercanos, si han pasado más de 45 minutos desde el anterior.", briefing) {
            briefing = it; settings.briefing = it
        }
        ActionRow("Escuchar el briefing", null, "Probar") { StartupBriefing.speak(ctx) }
        var summary by remember { mutableStateOf(settings.tripSummary) }
        ToggleRow("Resumen al llegar", "Km, tiempo, velocidad y nota del viaje: tras cuatro minutos parado o, si la radio se apaga antes, al volver a arrancar.", summary) {
            summary = it; settings.tripSummary = it
        }
        var noTrip by remember { mutableStateOf(false) }
        ActionRow("Ver el resumen", if (noTrip) "Aún no hay ningún trayecto guardado: sale en cuanto hagas el primero." else "El del trayecto en curso o el último.", "Ver") {
            noTrip = !TripComputer.showSummary(System.currentTimeMillis())
        }
    }
    SettingGroup("Casa") {
        val home by com.cockpitf30.nav.HomeArrival.home.collectAsStateWithLifecycle()
        var homeNote by remember { mutableStateOf<String?>(null) }
        ActionRow(
            "Ubicación de casa",
            homeNote ?: when {
                home == null -> "Sin guardar. Pulsa en casa (o di «esta es mi casa»); si no, se aprende sola tras ${com.cockpitf30.nav.HomeArrival.NIGHTS} noches aparcado en el mismo sitio."
                home!!.manual -> "Guardada a mano."
                else -> "Aprendida de dónde duerme el coche. Si no es, guárdala aquí estando en casa."
            },
            "Guardar aquí",
        ) { homeNote = if (com.cockpitf30.nav.HomeArrival.setHere(ctx)) "Guardada: esta es casa." else "Aún sin buena señal de GPS." }
        var greet by remember { mutableStateOf(settings.assistantHomeGreeting) }
        ChoiceRow("Avisar al llegar", "«Ya estamos en casa» al volver.", listOf("Sí", "No"), if (greet) 0 else 1) {
            greet = it == 0
            settings.assistantHomeGreeting = greet
        }
    }
    SettingGroup("Coche aparcado") {
        val spot by com.cockpitf30.nav.ParkingSpot.spot.collectAsStateWithLifecycle()
        ActionRow(
            "Dónde está el coche",
            spot?.let { "Guardado el ${it.day()} a las ${it.time()}. Sale como QR para el móvil y se puede compartir." }
                ?: "Se guarda solo al llevar unos segundos parado con buena señal de GPS.",
            "Ver QR",
        ) { com.cockpitf30.nav.ParkingSpot.showing.value = true }
        var email by remember { mutableStateOf(com.cockpitf30.nav.ParkingSpot.email(ctx)) }
        var editing by remember { mutableStateOf(false) }
        ActionRow("Correo para la ubicación", email ?: "Ninguno. Con un correo guardado, «Enviar» abre el correo ya escrito.", if (email == null) "Añadir" else "Cambiar") { editing = true }
        if (editing) TextDialog("Correo para la ubicación del coche", email.orEmpty(), onDismiss = { editing = false }) { v ->
            when {
                v.isBlank() -> { com.cockpitf30.nav.ParkingSpot.setEmail(ctx, null); email = null; editing = false; null }
                !com.cockpitf30.nav.ParkingSpot.validEmail(v) -> "Ese correo no parece válido."
                else -> { com.cockpitf30.nav.ParkingSpot.setEmail(ctx, v); email = v.trim(); editing = false; null }
            }
        }
    }
    SettingGroup("Mantenimiento") {
        ActionRow("Aceite, neumáticos e ITV", "Kilómetros del coche, intervalos y fechas de revisión.", "Abrir ›") { onOpen(Screen.MAINTENANCE) }
    }
}

@Composable
internal fun AlertSettings() {
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    val scope = rememberCoroutineScope()
    val pois by RoutePois.state.collectAsStateWithLifecycle()
    var on by remember { mutableStateOf(settings.routeAlerts) }
    var cats by remember { mutableStateOf(AlertCategory.entries.filter { settings.alertCategory(it) }.toSet()) }
    SettingGroup("General") {
        ToggleRow("Avisos en ruta", "El asistente avisa mientras conduces. Por voz: «desactiva los avisos».", on) {
            on = it
            settings.routeAlerts = it
            if (!it) RouteAlerts.hide()
        }
        ActionRow(
            "Probar un aviso",
            when {
                pois.loading -> "Descargando puntos de interés…"
                pois.error != null && pois.pois.isEmpty() -> "Sin conexión con OpenStreetMap ahora mismo."
                else -> "${pois.pois.size} puntos de interés en 12 km · ${pois.near.size} a menos de 5 km."
            },
            "Probar",
        ) { RouteAlerts.test(scope) }
    }
    SettingGroup("Qué avisar") {
        // Sin saber el combustible que queda no hay aviso de repostar.
        AlertCategory.entries.filter { it != AlertCategory.FUEL }.forEach { c ->
            ToggleRow(c.label, alertHint(c), c in cats, enabled = on) { v ->
                cats = if (v) cats + c else cats - c
                settings.setAlertCategory(c, v)
            }
        }
    }
}

private fun alertHint(c: AlertCategory): String = when (c) {
    AlertCategory.RADAR -> "«Radar a 400 metros» con su límite."
    AlertCategory.SAFETY -> "Peligros señalizados y pasos a nivel."
    AlertCategory.FUEL -> "La gasolinera más barata a tu alcance cuando queda poca autonomía."
    AlertCategory.REST -> "Áreas de descanso tras hora y media al volante."
    AlertCategory.TOURISM -> "Monumentos, miradores y pueblos con artículo en Wikipedia, con foto."
    AlertCategory.FOOD -> "Restaurantes a la hora de comer o cenar, y hoteles y campings por la noche o tras tres horas al volante."
    AlertCategory.WIND -> "Viento de proa, de través o de popa según el rumbo, en términos náuticos, cuando sopla con fuerza."
    AlertCategory.ROAD -> "Cuestas y viento que se notan en el esfuerzo, el ritmo del viaje y los túneles o zonas sin cobertura."
}

@Composable
internal fun RadioSettings(onOpen: (Screen) -> Unit) {
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    val radio by Radio.state.collectAsStateWithLifecycle()
    SettingGroup("Sonido") {
        StepperRow("Volumen de la radio", "Independiente del volumen general.", "${radio.volume} %",
            onMinus = { Radio.changeVolume(-5) }, onPlus = { Radio.changeVolume(5) })
        var autoPlay by remember { mutableStateOf(settings.radioAutoPlay) }
        ToggleRow("Poner la última emisora al arrancar", "Vuelve a sonar la última que escuchaste, salvo que ya suene otra música.", autoPlay) {
            autoPlay = it; settings.radioAutoPlay = it
        }
        var duck by remember { mutableStateOf(settings.radioDuckAssistant) }
        ToggleRow("Bajar la radio cuando habla el asistente", "También mientras te escucha, para que te entienda.", duck) {
            duck = it; settings.radioDuckAssistant = it
        }
        var duckNav by remember { mutableStateOf(settings.radioDuckNav) }
        ToggleRow("Bajar la radio con las indicaciones de Google Maps", "Baja la radio por Internet mientras Maps da una indicación.", duckNav) {
            duckNav = it; settings.radioDuckNav = it
        }
        ActionRow("Emisoras y favoritas", null, "Abrir Radio ›") { onOpen(Screen.RADIO) }
    }
}

/**
 * Con Google Maps en pantalla completa: Android no deja meter Maps dentro de la app, así que
 * la app se queda «al lado»: mini cockpit flotante encima, «Hola Athos» sigue escuchando y las
 * indicaciones de Maps se ven en el cockpit al volver.
 */
@Composable
internal fun MapsSettings() {
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    // Los permisos se dan en pantallas del sistema: al volver se miran otra vez.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val resumed by lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val canOverlay = remember(resumed) { com.cockpitf30.overlay.MiniCockpit.canShow(ctx) }
    val hasNotif = remember(resumed) { com.cockpitf30.nav.MapsGuidanceState.hasAccess(ctx) }

    SettingGroup("Encima de Maps") {
        var mini by remember { mutableStateOf(settings.miniCockpit) }
        ToggleRow(
            "Mini cockpit flotante",
            "Barra con velocidad, gasolinera, radares y el asistente encima de Maps y de otras apps. Se arrastra a donde moleste menos; tocar la velocidad la pliega.",
            mini && canOverlay,
        ) {
            mini = it; settings.miniCockpit = it
            if (it && !canOverlay) com.cockpitf30.overlay.MiniCockpit.requestPermission(ctx)
        }
        if (mini && !canOverlay) {
            ActionRow("Falta el permiso «Mostrar sobre otras apps»", "Sin él no se puede pintar encima de Maps.", "Dar permiso ›") {
                com.cockpitf30.overlay.MiniCockpit.requestPermission(ctx)
            }
        }
        var listen by remember { mutableStateOf(settings.listenOutsideApp) }
        ToggleRow(
            "«Hola Athoox» también con Maps delante",
            "El micrófono sigue abierto fuera de la app. Las preguntas se contestan sin quitar el mapa; «abre la radio» o «vuelve al inicio» traen la app.",
            listen,
        ) {
            listen = it; settings.listenOutsideApp = it
            com.cockpitf30.service.VehicleService.start(ctx)
        }
    }

    SettingGroup("Indicaciones de Maps en la app") {
        Hint("Mientras Maps navega, el próximo giro y la llegada salen arriba del cockpit, y puedes preguntar «¿cuál es el siguiente giro?» o «¿cuánto falta?». Se leen de la notificación de Maps.")
        if (hasNotif) {
            ActionRow("Acceso a notificaciones: concedido", "Para quitarlo, en los ajustes de Android.", "Abrir ›") {
                com.cockpitf30.nav.MapsGuidanceState.requestAccess(ctx)
            }
        } else {
            ActionRow("Acceso a notificaciones", "En la lista que se abre, activa Athoox.", "Dar acceso ›") {
                if (!com.cockpitf30.nav.MapsGuidanceState.requestAccess(ctx)) {
                    android.widget.Toast.makeText(ctx, "Esta radio no tiene esa pantalla de ajustes", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    SettingGroup("Pantalla dividida (experimental)") {
        Hint("Android no deja meter Google Maps dentro de otra app: solo el sistema puede incrustar ventanas ajenas. Lo más parecido es la pantalla dividida, si la radio la permite.")
        var split by remember { mutableStateOf(settings.splitScreenMaps) }
        ToggleRow(
            "Abrir Maps al lado del cockpit",
            "Pide a Android abrir Maps en la otra mitad de la pantalla. Si la radio no tiene pantalla dividida, Maps se abre como siempre (y queda el mini cockpit).",
            split,
        ) { split = it; settings.splitScreenMaps = it }
    }
}

/** Los datos con los que se calcula la potencia y se rotula el marcador. */
@Composable
private fun CarSettings(ctx: android.content.Context) {
    val spec by com.cockpitf30.vehicle.CarSpec.current.collectAsStateWithLifecycle()
    fun save(s: com.cockpitf30.vehicle.CarSpec) = com.cockpitf30.vehicle.CarSpec.save(ctx, s)
    SettingGroup("Tu coche") {
        Hint("Sin conexión con el coche, la velocidad sale del GPS y la potencia se calcula con la aceleración, la pendiente y estos datos. Es una estimación: cuanto más se parezcan a tu coche, mejor sale.")
        var naming by remember { mutableStateOf(false) }
        ActionRow("Marca y modelo", spec.name.ifBlank { "Sin poner. Athoox lo usa al hablar de tu coche." }, if (spec.name.isBlank()) "Poner" else "Cambiar") { naming = true }
        if (naming) TextDialog("Marca y modelo", spec.name, onDismiss = { naming = false }) { v -> save(spec.copy(name = v)); naming = false; null }
        StepperRow("Peso en vacío", "El de la ficha técnica (casilla G). Se le suman 100 kg de quien conduce y el combustible.", "${spec.weightKg} kg",
            onMinus = { save(spec.copy(weightKg = spec.weightKg - 25)) }, onPlus = { save(spec.copy(weightKg = spec.weightKg + 25)) })
        StepperRow("Potencia máxima", "Fija la escala del marcador de la derecha.", "${spec.powerCv} CV",
            onMinus = { save(spec.copy(powerCv = spec.powerCv - 5)) }, onPlus = { save(spec.copy(powerCv = spec.powerCv + 5)) })
        ChoiceRow("Carrocería", "Cuenta para la resistencia del aire.", com.cockpitf30.vehicle.BodyType.entries.map { it.label }, spec.body.ordinal) {
            save(spec.copy(body = com.cockpitf30.vehicle.BodyType.entries[it]))
        }
        ChoiceRow("Potencia en", null, listOf("CV", "kW"), if (spec.kw) 1 else 0) { save(spec.copy(kw = it == 1)) }
    }
}
