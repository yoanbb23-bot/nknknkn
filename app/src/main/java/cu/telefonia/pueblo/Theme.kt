package cu.telefonia.pueblo

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

class Palette(
    val name: String, val top: Color, val night: Color, val card: Color,
    val a: Color, val b: Color, val c: Color, val d: Color,
    val ink: Color = Color.White, val soft: Color = Color(0xFF9AA8C4), val light: Boolean = false
)

val palettes = listOf(
    Palette("Noche caribeña", Color(0xFF14264A), Color(0xFF0A1020), Color(0xFF141D33),
        Color(0xFF3EE0C5), Color(0xFFF4C968), Color(0xFF6FB6FF), Color(0xFFFF8E7E)),
    Palette("Esmeralda", Color(0xFF0F3A2E), Color(0xFF07150F), Color(0xFF11261D),
        Color(0xFF58E39B), Color(0xFFE6D67A), Color(0xFF6FD8D0), Color(0xFFFFA27A)),
    Palette("Atardecer", Color(0xFF4A1F2E), Color(0xFF170B12), Color(0xFF2A1520),
        Color(0xFFFF9F6B), Color(0xFFFFD36E), Color(0xFFFF8FB1), Color(0xFFC7A6FF)),
    Palette("Violeta", Color(0xFF2E1B57), Color(0xFF0F0A1F), Color(0xFF1E1638),
        Color(0xFFB69CFF), Color(0xFFFFC76E), Color(0xFF7FD0FF), Color(0xFFFF8FD0)),
    Palette("Oro elegante", Color(0xFF2E2610), Color(0xFF0C0B08), Color(0xFF1B1810),
        Color(0xFFE4C158), Color(0xFFF3E2A4), Color(0xFFD9A066), Color(0xFFE88F7A)),
    Palette("Día claro", Color(0xFFDDEBFF), Color(0xFFF5F8FD), Color(0xFFFFFFFF),
        Color(0xFF00796B), Color(0xFF8A5A00), Color(0xFF1558B0), Color(0xFFB3382C),
        ink = Color(0xFF111A2E), soft = Color(0xFF4B5873), light = true)
)

const val DEFAULT_LABEL = 1.3f

object Settings {
    var theme by mutableStateOf(0)
        private set
    var amoled by mutableStateOf(false)
        private set
    var floating by mutableStateOf(true)
        private set
    // Iconos: 1.0 = la pantalla principal se ajusta sin deslizar. Letra: 130 % por defecto
    var iconScale by mutableStateOf(1f)
        private set
    var labelScale by mutableStateOf(DEFAULT_LABEL)
        private set

    private fun prefs(context: Context) = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    fun load(context: Context) {
        val p = prefs(context)
        theme = p.getInt("tema", 0).coerceIn(0, palettes.lastIndex)
        amoled = p.getBoolean("amoled", false)
        floating = p.getBoolean("flotante", true)
        iconScale = p.getFloat("iconos", 1f).coerceIn(0.7f, 1.4f)
        labelScale = p.getFloat("letra", DEFAULT_LABEL).coerceIn(0.7f, 1.5f)
    }

    fun chooseTheme(context: Context, value: Int) {
        theme = value
        prefs(context).edit().putInt("tema", value).apply()
    }

    fun changeAmoled(context: Context, value: Boolean) {
        amoled = value
        prefs(context).edit().putBoolean("amoled", value).apply()
    }

    fun changeIconScale(context: Context, value: Float) {
        iconScale = value.coerceIn(0.7f, 1.4f)
        prefs(context).edit().putFloat("iconos", iconScale).apply()
    }

    fun changeLabelScale(context: Context, value: Float) {
        labelScale = value.coerceIn(0.7f, 1.5f)
        prefs(context).edit().putFloat("letra", labelScale).apply()
    }

    fun changeFloating(context: Context, value: Boolean) {
        floating = value
        prefs(context).edit().putBoolean("flotante", value).apply()
    }
}

// El modo AMOLED usa negro puro y conserva los colores de acento del tema
private val palette get() = palettes[Settings.theme].let { if (Settings.amoled && it.light) palettes[0] else it }

val IsLight get() = palette.light
val Top get() = if (Settings.amoled) Color.Black else palette.top
val Night get() = if (Settings.amoled) Color.Black else palette.night
val Card get() = if (Settings.amoled) Color(0xFF0C0C0C) else palette.card
val Mint get() = palette.a
val Sun get() = palette.b
val Sky get() = palette.c
val Coral get() = palette.d
val Ink get() = palette.ink
val Soft get() = palette.soft
val OnAccent get() = if (palette.light) Color.White else Color(0xFF0A1020)
