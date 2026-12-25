package com.cockpitf30.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Pantalla: lo que se puede cambiar desde una app en cualquier radio Android.
 *  - Brillo: el de Android (Settings.System.SCREEN_BRIGHTNESS), con el permiso «Modificar ajustes del
 *    sistema»; sin él, se abre el control de brillo de la radio.
 *  - Contraste y color de Athoox: una matriz de color sobre toda la app (solo si no es neutra).
 */
object PanelTuning {

    /** Contraste y saturación de la app (100 = sin tocar). Lo lee MainActivity. */
    val look = MutableStateFlow(Look(100, 100))
    data class Look(val contrast: Int, val saturation: Int) { val neutral get() = contrast == 100 && saturation == 100 }

    const val CONTRAST_MIN = 80
    const val CONTRAST_MAX = 130
    const val SAT_MIN = 60
    const val SAT_MAX = 150

    private fun prefs(context: Context) = context.getSharedPreferences("cockpit", Context.MODE_PRIVATE)

    fun loadLook(context: Context) {
        val p = prefs(context)
        look.value = Look(p.getInt("ui_contrast", 100).coerceIn(CONTRAST_MIN, CONTRAST_MAX), p.getInt("ui_saturation", 100).coerceIn(SAT_MIN, SAT_MAX))
    }

    fun setLook(context: Context, contrast: Int = look.value.contrast, saturation: Int = look.value.saturation) {
        val l = Look(contrast.coerceIn(CONTRAST_MIN, CONTRAST_MAX), saturation.coerceIn(SAT_MIN, SAT_MAX))
        prefs(context).edit().putInt("ui_contrast", l.contrast).putInt("ui_saturation", l.saturation).apply()
        look.value = l
    }

    /** Matriz de color 4×5 (Android ColorMatrix) para contraste y saturación. */
    fun matrix(l: Look): FloatArray {
        val s = l.saturation / 100f
        val c = l.contrast / 100f
        val lr = 0.2126f; val lg = 0.7152f; val lb = 0.0722f
        val sr = (1 - s) * lr; val sg = (1 - s) * lg; val sb = (1 - s) * lb
        val t = 128f * (1 - c)
        return floatArrayOf(
            c * (sr + s), c * sg, c * sb, 0f, t,
            c * sr, c * (sg + s), c * sb, 0f, t,
            c * sr, c * sg, c * (sb + s), 0f, t,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    // ── Brillo de Android ────────────────────────────────────────────────

    fun canWrite(context: Context): Boolean = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)

    /** Brillo de 0 a 100 (null si no se puede leer). */
    fun brightness(context: Context): Int? = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) * 100 / 255
    }.getOrNull()

    /** Pone el brillo (10–100 %). false si falta el permiso. */
    fun setBrightness(context: Context, percent: Int): Boolean {
        if (!canWrite(context)) return false
        return runCatching {
            val cr = context.contentResolver
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, (percent.coerceIn(10, 100) * 255 / 100))
            true
        }.getOrDefault(false)
    }

    /** Pantalla de Android para dar el permiso «Modificar ajustes del sistema». */
    fun askPermission(context: Context): Boolean = runCatching {
        context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    /** El control de brillo de la propia radio (la barra del sistema). */
    fun openSystemDialog(context: Context): Boolean = listOf("com.android.intent.action.SHOW_BRIGHTNESS_DIALOG", "android.intent.action.SHOW_BRIGHTNESS_DIALOG").any { a ->
        runCatching { context.startActivity(Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    }
}
