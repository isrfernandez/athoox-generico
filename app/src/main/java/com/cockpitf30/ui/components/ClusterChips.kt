package com.cockpitf30.ui.components

import androidx.compose.foundation.border
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cockpitf30.nav.RouteTracker
import kotlinx.coroutines.delay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Shadow
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cockpitf30.ui.theme.Cockpit
import com.cockpitf30.ui.theme.DriveModes
import com.cockpitf30.ui.theme.numeric
import com.cockpitf30.vehicle.SourceStatus
import com.cockpitf30.vehicle.VehicleState
import kotlin.math.sin

// Piezas de texto del cuadro: pestañas de valor, nota de carretera, flecha de cambio, línea de estado y chips.

@Composable
internal fun TabValue(
    value: String, caption: String, modifier: Modifier = Modifier, alignEnd: Boolean, glow: Color, intensity: Float,
    /** Fondo claro debajo (el mapa, de día): cifras oscuras y sin halo. */
    onLight: Boolean = false,
    below: (@Composable () -> Unit)? = null,
) {
    Column(modifier, horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
        // Cifra sobre la imagen: sombra oscura para que se lea y, encima, halo del color de su barra.
        Box(Modifier.padding(horizontal = 20.dp)) {
            val big = numeric(80, FontWeight.Bold)
            if (onLight) Text(value, style = big.copy(shadow = Shadow(Color.White, Offset.Zero, 14f)), color = Cockpit.Text, maxLines = 1)
            else {
            Text(value, style = big.copy(shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 3f), 18f)), color = Cockpit.OnDark, maxLines = 1)
            Text(
                value,
                style = big.copy(shadow = Shadow(glow.copy(alpha = 0.55f + 0.4f * intensity), Offset.Zero, 26f + 20f * intensity)),
                color = Cockpit.OnDark, maxLines = 1,
            )
            }
        }
        }
        Text(
            caption,
            style = numeric(20, FontWeight.Medium),
            color = if (onLight) Cockpit.TextDim else glow,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        // Lo de debajo no ocupa sitio: si no, al aparecer subiría la cifra de la velocidad.
        if (below != null) Box(
            Modifier.layout { m, c ->
                val pl = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
                layout(pl.width, 0) { pl.place(0, 0) }
            },
        ) { below() }
    }
}

/**
 * Lectura de carretera bajo la velocidad: una línea discreta («Subida 6 % · +45 % esfuerzo») que
 * solo aparece cuando la cuesta o el viento se notan y se va con un fundido. Lee su propio estado
 * para no recomponer el cuadro entero cada segundo.
 */
@Composable
internal fun RoadNote(onLight: Boolean = false) {
    val color = if (onLight) Cockpit.TextDim else RoadNoteColor
    val drive by com.cockpitf30.drive.DriveCoach.state.collectAsStateWithLifecycle()
    val label = drive.road?.label
    var last by remember { mutableStateOf("") }
    if (label != null) last = label
    androidx.compose.animation.AnimatedVisibility(
        label != null,
        enter = androidx.compose.animation.fadeIn(tween(700)),
        exit = androidx.compose.animation.fadeOut(tween(1200)),
    ) {
        val up = drive.road?.load?.let { it.slopePct >= 0f } ?: true
        Row(Modifier.padding(start = 24.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(width = 18.dp, height = 12.dp)) {
                // Rampa pequeña: hacia arriba en subida o con más esfuerzo, hacia abajo en bajada.
                val path = Path().apply {
                    if (up) { moveTo(0f, size.height); lineTo(size.width, 0f); lineTo(size.width, size.height) }
                    else { moveTo(0f, 0f); lineTo(size.width, size.height); lineTo(0f, size.height) }
                    close()
                }
                drawPath(path, color.copy(alpha = 0.85f))
            }
            Spacer(Modifier.width(8.dp))
            Text(last, style = numeric(18, FontWeight.Medium).copy(letterSpacing = 0.5.sp), color = color, maxLines = 1)
        }
    }
}

private val RoadNoteColor = Color(0xFFD9A36B)

/**
 * Línea inferior: filo de luz de Athoox, hora y rumbo a la izquierda; estado del GPS y temperatura
 * exterior a la derecha.
 */
@Composable
internal fun StatusLine(state: VehicleState, status: SourceStatus, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        AthosStripe(segment = 14.dp)
        Spacer(Modifier.width(18.dp))
        ClockText(style = numeric(28, FontWeight.SemiBold))
        Spacer(Modifier.width(36.dp))
        val route = RouteTracker.state.collectAsStateWithLifecycle()
        val heading by remember { derivedStateOf { route.value.takeIf { it.position != null }?.let { compass(it.bearing) } } }
        Text(heading ?: "--", style = numeric(28, FontWeight.SemiBold), color = Cockpit.Text)
        Text(" rumbo", style = numeric(18), color = Cockpit.TextDim)
        Spacer(Modifier.weight(1f))
        Text(
            if (status.connected) "READY" else "BUSCANDO GPS",
            style = MaterialTheme.typography.labelLarge,
            color = if (status.connected) Cockpit.Text else Cockpit.Alert,
        )
        Spacer(Modifier.width(32.dp))
        // La temperatura exterior es la del tiempo de la zona, salvo que la fuente la dé.
        val weather by com.cockpitf30.weather.WeatherRepository.state.collectAsStateWithLifecycle()
        val outside = state.outsideTempC ?: weather.forecast?.tempC?.toFloat()
        Text(
            outside?.let { if (state.outsideTempC != null) "%+.1f".format(it) else "%+.0f".format(it) } ?: "--",
            style = numeric(28, FontWeight.SemiBold),
            color = Cockpit.Text,
        )
        Text(" °C", style = numeric(18), color = Cockpit.TextDim)
    }
}

/**
 * Fichas de cristal bajo la velocidad (media y máxima) y bajo la potencia (viaje en curso:
 * distancia y tiempo). Redundan con otras pantallas, pero llenan la vista del coche con datos
 * útiles. El viaje se lee aquí para que sus cambios solo recompongan las fichas.
 */
@Composable
internal fun CarInfoChips(modifier: Modifier, inset: Dp, bottom: Dp = 22.dp) {
    val trips by com.cockpitf30.vehicle.trip.TripComputer.state.collectAsStateWithLifecycle()
    val trip = trips.current ?: trips.last
    val km = trip?.distanceKm
    val minutes = trip?.let { (it.durationMillis / 60_000L).toInt() }
    Box(modifier) {
        Row(
            Modifier.align(Alignment.BottomStart).padding(start = inset, bottom = bottom),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoChip("VEL. MEDIA", trip?.avgSpeedKmh?.toString() ?: "--", "km/h")
            InfoChip("VEL. MÁXIMA", trip?.maxSpeedKmh?.takeIf { it > 0 }?.toString() ?: "--", "km/h")
        }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = inset, bottom = bottom),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoChip("VIAJE", km?.let { if (it < 100) String.format(java.util.Locale.US, "%.1f", it).replace('.', ',') else "${it.roundToInt()}" } ?: "--", "km")
            InfoChip("TIEMPO", minutes?.let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" } ?: "--", "h")
        }
    }
}

/**
 * Fichas de la vista Athoox (antes eran etiquetas unidas al anillo con una línea, de otro estilo):
 * GPS y altitud a la izquierda, fuerza G y pendiente a la derecha, justo encima de las velocidades y
 * viaje/tiempo, para no tapar el vídeo. Se refrescan dos veces por segundo y solo mientras se ven.
 */
@Composable
internal fun AthosChips(visible: () -> Boolean, modifier: Modifier, inset: Dp, bottom: Dp = 22.dp) {
    val shown by remember { derivedStateOf(visible) }
    if (!shown) return
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(500); tick++ } }
    // Leer tick aquí hace que las fichas se recompongan con cada refresco y vuelvan a leer los datos.
    if (tick < 0) return
    val route = RouteTracker.state.value
    val tel = com.cockpitf30.vehicle.telemetry.Telemetry.state.value
    val g = kotlin.math.sqrt(tel.longG * tel.longG + tel.latG * tel.latG)
    // Alto de una ficha (rótulo + cifra) más el hueco entre filas.
    val above = bottom + 72.dp + 12.dp
    Box(modifier) {
        Row(Modifier.align(Alignment.BottomStart).padding(start = inset, bottom = above), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val acc = route.fix?.accuracyM?.roundToInt()
            InfoChip("GPS", if (route.position != null && acc != null) "±$acc" else "--", if (route.position != null) "m" else "sin señal")
            InfoChip("ALTITUD", tel.altitudeM?.roundToInt()?.toString() ?: "--", "m", accentColor = DriveModes.darkPalette.copper)
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(end = inset, bottom = above), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoChip("FUERZA G", String.format(java.util.Locale.US, "%.2f", g).replace('.', ','), "g")
            InfoChip("PENDIENTE", tel.slopePct?.let { "%+d".format(it.roundToInt()) } ?: "--", "%", accentColor = DriveModes.darkPalette.copper)
        }
    }
}

private val ChipShape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)

@Composable
private fun InfoChip(caption: String, value: String, unit: String, warn: Boolean = false, accentColor: Color? = null, valueColor: Color? = null) {
    val accent = accentColor ?: if (warn) Color(0xFFFFB347) else Cockpit.OnDarkAccent
    Column(
        Modifier
            .width(150.dp)
            .background(Color(0xFF050B14).copy(alpha = 0.58f), ChipShape)
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.06f), accent.copy(alpha = 0.45f))),
                ChipShape,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(accent, androidx.compose.foundation.shape.CircleShape))
            Spacer(Modifier.width(7.dp))
            // Encoge el rótulo si no cabe (con la letra grande, «CONSUMO» se cortaba en «CONSUM»).
            FitText(caption, style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp, letterSpacing = 0.6.sp), color = Color.White.copy(alpha = 0.7f), minSp = 10.sp)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = numeric(30, FontWeight.SemiBold), color = valueColor ?: if (warn) accent else Cockpit.OnDark, maxLines = 1)
            Spacer(Modifier.width(4.dp))
            Text(unit, style = numeric(15, FontWeight.Medium), color = Cockpit.OnDarkDim, maxLines = 1, modifier = Modifier.padding(bottom = 5.dp))
        }
    }
}
