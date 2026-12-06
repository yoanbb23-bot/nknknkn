package cu.telefonia.pueblo

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// Accesos desde el icono (al mantenerlo presionado) y desde el widget
object Shortcut {
    const val BALANCE = "cu.telefonia.pueblo.SALDO"
    const val TRANSFER = "cu.telefonia.pueblo.TRANSFERIR"
    const val NAUTA = "cu.telefonia.pueblo.NAUTA"

    var pending by mutableStateOf<String?>(null)
        private set

    fun read(intent: Intent?) {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val action = intent.action
        if (action == BALANCE || action == TRANSFER || action == NAUTA) pending = action
    }

    fun done() {
        pending = null
    }
}
