package cu.telefonia.pueblo

import java.net.URI
import java.net.URLEncoder

const val PORTAL = "https://secure.etecsa.net:8443/"

class Response(val status: Int, val location: String?, val body: String)

fun interface Transport {
    fun send(url: String, form: String?): Response
}

class PortalError(message: String) : Exception(message)

data class Session(val username: String, val csrf: String, val userIp: String, val uuid: String, val cookies: String = "")

fun fullUser(text: String): String {
    val user = text.trim().lowercase()
    return if (user.isEmpty() || "@" in user) user else "$user@nauta.com.cu"
}

fun encode(fields: Map<String, String>): String = fields.entries.joinToString("&") {
    URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
}

private fun attribute(tag: String, name: String): String? =
    Regex("""\b$name\s*=\s*(["'])(.*?)\1""", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(2)

// Campos ocultos del formulario de inicio de sesión
fun loginForm(html: String): Map<String, String>? {
    val forms = Regex("""<form\b[^>]*>.*?</form>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    val form = forms.findAll(html).map { it.value }
        .firstOrNull { "LoginServlet" in it.substringBefore('>') } ?: return null
    val fields = Regex("""<input\b[^>]*>""", RegexOption.IGNORE_CASE).findAll(form)
        .map { it.value }
        .filter { attribute(it, "type").equals("hidden", ignoreCase = true) }
        .mapNotNull { tag -> attribute(tag, "name")?.let { it to (attribute(tag, "value") ?: "") } }
        .toMap()
    return fields.takeIf { "CSRFHW" in it }
}

fun alertText(html: String): String? =
    Regex("""alert\(\s*(["'])(.+?)\1\s*\)""").findAll(html).lastOrNull()?.groupValues?.get(2)

class Portal(private val transport: Transport, private val pause: (Long) -> Unit = { Thread.sleep(it) }) {
    // Sigue las redirecciones a mano y solo dentro del portal, para no enviar datos a otro sitio
    private fun request(url: String, form: String?): Pair<String, Response> {
        var address = url
        var body = form
        repeat(6) {
            val response = transport.send(address, body)
            val next = response.location
            if (response.status in 300..399 && next != null) {
                val target = URI(address).resolve(next)
                if (target.scheme != "https" || target.host != "secure.etecsa.net")
                    throw PortalError("El portal de ETECSA no está disponible en esta red")
                address = target.toString()
                if (response.status != 307 && response.status != 308) body = null
            } else {
                if (response.status != 200) throw PortalError("El portal respondió con el error ${response.status}")
                return address to response
            }
        }
        throw PortalError("El portal redirigió demasiadas veces")
    }

    // Justo después de cerrar sesión el portal puede tardar en volver a entregar el formulario.
    // Solo se reintenta esta lectura: la contraseña nunca se envía dos veces.
    private fun form(): Map<String, String> {
        var failure: Exception? = null
        for (attempt in 1..4) {
            try {
                loginForm(request(PORTAL, null).second.body)?.let { return it }
                failure = null
            } catch (e: java.io.IOException) {
                failure = e
            } catch (e: PortalError) {
                failure = e
            }
            if (attempt < 4) pause(attempt * 1500L)
        }
        throw failure
            ?: PortalError("No se encontró el formulario. Compruebe que está en su red Nauta Hogar y sin sesión abierta")
    }

    fun login(username: String, password: String): Session {
        val fields = form()
        val (url, response) = request(
            PORTAL + "LoginServlet",
            encode(fields + mapOf("username" to username, "password" to password))
        )
        val uuid = Regex("""ATTRIBUTE_UUID=(\w+)""").find(response.body)?.groupValues?.get(1)
        if (uuid == null) {
            throw PortalError(
                alertText(response.body)
                    ?: if ("online.do" in url) "El portal aceptó la entrada pero no entregó los datos de la sesión"
                    else "No se pudo iniciar sesión. Revise el usuario y la contraseña"
            )
        }
        return Session(username, fields.getValue("CSRFHW"), fields["wlanuserip"] ?: "", uuid)
    }

    private fun data(s: Session) = mapOf(
        "ATTRIBUTE_UUID" to s.uuid, "CSRFHW" to s.csrf, "wlanuserip" to s.userIp, "username" to s.username
    )

    fun timeLeft(s: Session): String? {
        val text = request(PORTAL + "EtecsaQueryServlet", encode(data(s) + ("op" to "getLeftTime"))).second.body.trim()
        return text.takeIf { Regex("""\d+:\d{2}:\d{2}""").matches(it) }
    }

    fun logout(s: Session) {
        val text = request(PORTAL + "LogoutServlet?" + encode(data(s)), "").second.body
        if (!text.contains("SUCCESS", ignoreCase = true)) throw PortalError("El portal no confirmó el cierre de sesión")
    }
}
