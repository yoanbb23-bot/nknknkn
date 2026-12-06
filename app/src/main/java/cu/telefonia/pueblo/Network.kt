package cu.telefonia.pueblo

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpCookie
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

// Conexión por Wi-Fi aunque los datos móviles estén encendidos. El certificado HTTPS se verifica siempre.
class WebTransport(private val context: Context, saved: String = "") : Transport {
    private val jar = CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER)
    private val home = URI(PORTAL)

    init {
        saved.lines().filter { '=' in it }.forEach {
            val cookie = HttpCookie(it.substringBefore('='), it.substringAfter('='))
            cookie.path = "/"
            cookie.version = 0
            jar.cookieStore.add(home, cookie)
        }
    }

    fun cookies(): String = jar.cookieStore.cookies.joinToString("\n") { "${it.name}=${it.value}" }

    @Suppress("DEPRECATION")
    private fun open(url: URL): HttpURLConnection {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val wifi = manager.allNetworks.firstOrNull {
            manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }
        return (wifi?.openConnection(url) ?: url.openConnection()) as HttpURLConnection
    }

    override fun send(url: String, form: String?): Response {
        val connection = open(URL(url))
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 25_000
            connection.instanceFollowRedirects = false
            // Cada petición usa una conexión nueva: las anteriores quedan inservibles al cerrar sesión
            connection.setRequestProperty("Connection", "close")
            val cookies = jar.cookieStore.cookies.joinToString("; ") { "${it.name}=${it.value}" }
            if (cookies.isNotEmpty()) connection.setRequestProperty("Cookie", cookies)
            if (form != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                connection.outputStream.use { it.write(form.toByteArray()) }
            }
            val status = connection.responseCode
            jar.put(URI(url), connection.headerFields.filterKeys { it != null })
            val stream = if (status >= 400) connection.errorStream else connection.inputStream
            val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return Response(status, connection.getHeaderField("Location"), body)
        } finally {
            connection.disconnect()
        }
    }
}
