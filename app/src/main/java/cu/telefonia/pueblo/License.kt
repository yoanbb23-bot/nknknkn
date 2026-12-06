package cu.telefonia.pueblo

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings as Device
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cu.telefonia.licencia.Licencia
import java.security.MessageDigest

const val DAY = 86_400_000L

class State(val active: Boolean, val text: String, val licensed: Boolean = false)

// Reglas de la prueba y la activación
fun evaluate(now: Long, start: Long, lastSeen: Long, expiry: Long?): State {
    val clockBack = now < lastSeen - 2 * 3_600_000L
    if (expiry == 0L) return State(true, "Licencia permanente", true)
    if (clockBack) return State(false, "La fecha del teléfono está atrasada. Corríjala para continuar")
    if (expiry != null) {
        val days = expiry - now / DAY
        if (days >= 0) return State(true, "Licencia activa: quedan ${days + 1} días", true)
        return State(false, "Su licencia venció")
    }
    val left = start + DAY - now
    if (left > 0) return State(true, "Prueba gratis: quedan ${left / 3_600_000} h ${left / 60_000 % 60} min")
    return State(false, "Terminó la prueba gratis de 1 día")
}

object License {
    var state by mutableStateOf(State(true, ""))
        private set

    @SuppressLint("HardwareIds")
    fun device(context: Context): String {
        val id = Device.Secure.getString(context.contentResolver, Device.Secure.ANDROID_ID) ?: "sin-id"
        return MessageDigest.getInstance("SHA-256").digest("cubmobile:$id".toByteArray())
            .take(6).joinToString("") { "%02X".format(it) }.chunked(4).joinToString("-")
    }

    private fun prefs(context: Context) = context.getSharedPreferences("licencia", Context.MODE_PRIVATE)

    fun check(context: Context) {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val start = p.getLong("inicio", 0L).takeIf { it > 0 } ?: now
        val seen = p.getLong("visto", now)
        val expiry = p.getString("codigo", null)?.let { Licencia.read(it, device(context)) }
        state = evaluate(now, start, seen, expiry)
        p.edit().putLong("inicio", start).putLong("visto", maxOf(now, seen)).apply()
    }

    fun activate(context: Context, code: String): String {
        val expiry = Licencia.read(code, device(context))
            ?: return "La licencia no es válida para este teléfono"
        if (expiry != 0L && expiry < System.currentTimeMillis() / DAY) return "Esa licencia ya venció"
        // Una licencia válida nueva restablece la referencia del reloj
        prefs(context).edit().putString("codigo", code.trim()).putLong("visto", System.currentTimeMillis()).apply()
        check(context)
        return "¡Aplicación activada!"
    }
}
