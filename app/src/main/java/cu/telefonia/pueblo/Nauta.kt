package cu.telefonia.pueblo

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import javax.net.ssl.SSLException
import kotlin.concurrent.thread

// Vive fuera de la pantalla: cambiar de pestaña no interrumpe una conexión en curso
object Nauta {
    var session by mutableStateOf<Session?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
        private set
    var time by mutableStateOf<String?>(null)
        private set

    var windowClosed by mutableStateOf(false)
        private set
    var since by mutableStateOf(0L)
        private set
    private var timeAt = 0L

    fun closeWindow(value: Boolean) {
        windowClosed = value
    }

    // Tiempo disponible según la última consulta, descontando lo transcurrido
    fun secondsLeft(now: Long): Long? {
        val parts = time?.split(":")?.map { it.toLongOrNull() ?: return null } ?: return null
        if (parts.size != 3) return null
        return (parts[0] * 3600 + parts[1] * 60 + parts[2] - (now - timeAt) / 1000).coerceAtLeast(0)
    }

    private fun clock(context: Context) = context.getSharedPreferences("sesion_hora", Context.MODE_PRIVATE)

    private val main = Handler(Looper.getMainLooper())
    private var loaded = false

    fun restore(context: Context) {
        if (loaded) return
        loaded = true
        val p = Vault(context).load("sesion")
        since = clock(context).getLong("inicio", System.currentTimeMillis())
        time = clock(context).getString("restante", null)
        timeAt = clock(context).getLong("consulta", 0L)
        if (p != null && p.size == 5) session = Session(p[0], p[1], p[2], p[3], p[4])
    }

    private fun work(task: () -> (() -> Unit)) {
        if (busy) return
        busy = true
        message = ""
        thread {
            val done: () -> Unit = try {
                task()
            } catch (e: Exception) {
                val text = when (e) {
                    is PortalError -> e.message ?: "Error del portal"
                    is SSLException -> "No se pudo verificar la seguridad del portal. No se completó la conexión"
                    is IOException -> "Sin respuesta del portal. Revise que está conectado a su Wi-Fi de Nauta Hogar"
                    else -> "Ocurrió un error inesperado"
                }
                ({ message = text })
            }
            main.post {
                done()
                busy = false
            }
        }
    }

    fun login(context: Context, user: String, password: String, remember: Boolean) {
        val app = context.applicationContext
        val name = fullUser(user)
        work {
            val vault = Vault(app)
            if (remember) vault.save("cuenta", listOf(name, password)) else vault.remove("cuenta")
            val web = WebTransport(app)
            val s = Portal(web).login(name, password).copy(cookies = web.cookies())
            val kept = vault.save("sesion", listOf(s.username, s.csrf, s.userIp, s.uuid, s.cookies))
            val left = try { Portal(web).timeLeft(s) } catch (e: Exception) { null }
            val start = System.currentTimeMillis()
            clock(app).edit().putLong("inicio", start).putString("restante", left).putLong("consulta", start).apply()
            ({
                since = start
                timeAt = start
                windowClosed = false
                session = s
                time = left
                message = if (kept) "Sesión iniciada" else "Sesión iniciada. Ciérrela antes de salir de la app"
            })
        }
    }

    fun refresh(context: Context) {
        val s = session ?: return
        val app = context.applicationContext
        work {
            val left = Portal(WebTransport(app, s.cookies)).timeLeft(s)
            val at = System.currentTimeMillis()
            clock(app).edit().putString("restante", left).putLong("consulta", at).apply()
            ({
                timeAt = at
                time = left
                if (left == null) message = "El portal no informó el tiempo disponible"
            })
        }
    }

    fun logout(context: Context) {
        val s = session ?: return
        val app = context.applicationContext
        work {
            Portal(WebTransport(app, s.cookies)).logout(s)
            Vault(app).remove("sesion")
            ({
                clear()
                message = "Sesión cerrada"
            })
        }
    }

    fun discard(context: Context) {
        Vault(context).remove("sesion")
        clear()
        message = "Sesión borrada de la app. En el portal puede seguir abierta"
    }

    private fun clear() {
        session = null
        time = null
    }
}
