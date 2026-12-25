package com.cockpitf30.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cockpitf30.input.IDriveInput
import com.cockpitf30.input.KnobFunction
import com.cockpitf30.system.AppSettings
import com.cockpitf30.system.BatteryOptimization
import com.cockpitf30.ui.theme.Cockpit

// Ajustes › Sistema: lanzador, botones del mando, batería, «Aligerar la radio» y Diagnóstico.

@Composable
internal fun SystemSettings(onOpen: (Screen) -> Unit) {
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    SettingGroup("Pantalla de inicio") {
        val isHome = remember { isDefaultHome(ctx) }
        ActionRow(
            "Lanzador de la radio",
            if (isHome) "Athoox es la pantalla de inicio." else "La pantalla de inicio es otra app.",
            "Elegir",
        ) { chooseHome(ctx) }
        ActionRow("Lanzador de serie", "Abre el de fábrica sin cambiar el de inicio.", "Abrir") { openStockLauncher(ctx) }
    }
    SettingGroup("Botones del mando") {
        val learning by IDriveInput.learning.collectAsStateWithLifecycle()
        var learned by remember { mutableStateOf(IDriveInput.learned) }
        // Cuando se aprende una tecla, el mapa cambia fuera de Compose: lo releemos.
        LaunchedEffect(learning) { learned = IDriveInput.learned }
        ChoiceRow(
            "Enseñar un botón",
            if (learning != null) "Pulsa ahora en el mando o el volante el botón para «${learning!!.label}»… (toca otra vez para cancelar)"
            else "Elige una función y pulsa en el mando o el volante el botón que quieras para ella.",
            KnobFunction.entries.map { it.label }, KnobFunction.entries.indexOf(learning),
        ) {
            val f = KnobFunction.entries[it]
            IDriveInput.startLearning(if (learning == f) null else f)
        }
        if (learned.isEmpty()) Hint("Sin botones aprendidos: se usan la ruleta y las flechas estándar.")
        else {
            learned.forEach { (from, to) -> Hint("${KeyEvent.keyCodeToString(from)} → ${KnobFunction.ofKeyCode(to)?.label ?: KeyEvent.keyCodeToString(to)}") }
            ActionRow("Borrar botones aprendidos", null, "Borrar") {
                IDriveInput.learned = emptyMap()
                settings.knobKeys = emptyMap()
                learned = emptyMap()
            }
        }
    }
    SettingGroup("Batería") {
        var ok by remember { mutableStateOf(BatteryOptimization.isIgnoring(ctx)) }
        // Al volver del diálogo de Android refrescamos el estado.
        LifecycleResumeEffect(Unit) {
            ok = BatteryOptimization.isIgnoring(ctx)
            onPauseOrDispose {}
        }
        ActionRow(
            "Funcionar en segundo plano",
            if (ok) "Android no cierra la app para ahorrar batería ✓" else "Android puede cerrar la app para ahorrar batería.",
            if (ok) "Hecho" else "Permitir",
        ) { BatteryOptimization.request(ctx) }
    }
    SettingGroup("Acerca de") {
        if (com.cockpitf30.system.Profiles.current(ctx).capi) {
            ActionRow("Athoox ${installedVersion(ctx)}", "Información técnica, informe para depurar y modo demo.", "Diagnóstico ›") {
                onOpen(Screen.DIAGNOSTICS)
            }
        } else Labels("Athoox ${installedVersion(ctx)}", "Diagnóstico y modo demo: solo para Zeus.", true, Modifier.fillMaxWidth())
    }
}

/** ¿Es Cockpit la app de inicio (HOME) por defecto? */
private fun isDefaultHome(context: android.content.Context): Boolean {
    val home = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
    return context.packageManager.resolveActivity(home, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == context.packageName
}

/**
 * Abre el ajuste de Android para elegir la app de inicio. Si la radio no lo tiene, los de apps
 * por defecto, y como último recurso la ficha de Cockpit (allí «Borrar valores predeterminados»).
 */
private fun chooseHome(context: android.content.Context) {
    val tries = listOf(
        android.content.Intent(android.provider.Settings.ACTION_HOME_SETTINGS),
        android.content.Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
        android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + context.packageName)),
    )
    for (i in tries) {
        if (runCatching { context.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
    android.widget.Toast.makeText(context, "La radio no deja abrir el ajuste de pantalla de inicio", android.widget.Toast.LENGTH_LONG).show()
}

/** Abre el lanzador de serie de la radio (o cualquier otro instalado que no sea Athoox). */
private fun openStockLauncher(context: android.content.Context) {
    val pm = context.packageManager
    val home = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
    val others = pm.queryIntentActivities(home, 0).map { it.activityInfo }.filter { it.packageName != context.packageName && it.packageName != "com.android.settings" }
    val target = others.firstOrNull()
    if (target == null) {
        android.widget.Toast.makeText(context, "No hay otro lanzador instalado", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    runCatching {
        context.startActivity(android.content.Intent(home).setClassName(target.packageName, target.name).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
