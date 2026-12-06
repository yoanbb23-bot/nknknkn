package cu.telefonia.pueblo

import androidx.compose.ui.graphics.Color

data class Code(val title: String, val code: String, val icon: String, val color: Color)

const val NETWORK_INFO = "red"
const val WIFI_SCAN = "wifi"
const val ROUTER = "router"
const val WAITING = "espera"

val cubaCodes get() = listOf(
    Code("Saldo", "*222#", "coin", Mint),
    Code("Bonos", "*222*266#", "gift", Mint),
    Code("Datos", "*222*328#", "signal", Mint),
    Code("Plan de voz", "*222*869#", "hablando", Mint),
    Code("Plan SMS", "*222*767#", "mail", Mint),
    Code("Plan Amigos", "*222*264#", "familia", Mint),
    Code("Límite recarga", "*222*732#", "codes", Mint),
    Code("Comprar planes", "*133#", "codes", Sun),
    Code("Transferir saldo", "*234#", "coin", Sun),
    Code("Atención cliente", "*2266", "chat", Sky),
    Code("Buzón de voz", "*123", "parlante", Sky),
    Code("Espera y desvío", WAITING, "phone", Coral),
    Code("Escanear red", WIFI_SCAN, "wifi", Sky),
    Code("Mi red", NETWORK_INFO, "antena", Sky),
    Code("Router", ROUTER, "router", Coral)
)

// Funciones que piden una licencia activa (gratis o Ultimate)
fun needsLicense(code: String) = code == WIFI_SCAN || code == NETWORK_INFO || code == ROUTER

val waitingShortcuts = listOf(
    "Activar llamada en espera" to "*43#",
    "Quitar llamada en espera" to "#43#",
    "Quitar desvío de llamadas" to "#21#"
)

fun subtitle(code: String) = when (code) {
    "*133#", WAITING -> "Ver opciones"
    NETWORK_INFO -> "Señal y torres"
    WIFI_SCAN -> "Quién está en mi Wi-Fi"
    ROUTER -> "Gestionar router"
    else -> code
}

// Accesos directos del menú de compra
val planShortcuts = listOf(
    "Planes de datos" to "*133*1#",
    "Planes de voz" to "*133*2#",
    "Planes de SMS" to "*133*3#",
    "Plan Amigos" to "*133*4#",
    "Menú completo" to "*133#"
)

// Deja solo las cifras y quita el prefijo de Cuba (+53) si viene incluido
fun cleanNumber(text: String): String {
    val digits = text.filter { it in '0'..'9' }
    return if (digits.length == 10 && digits.startsWith("53")) digits.drop(2) else digits
}
