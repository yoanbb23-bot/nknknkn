package cu.telefonia.pueblo

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.ConnectException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class WifiDevice(val ip: String, val name: String, val mac: String, val me: Boolean, val router: Boolean)

private class WifiInfo(val me: String, val prefix: Int, val gateway: String?)

private fun wifiInfo(context: Context): WifiInfo? {
    if (Build.VERSION.SDK_INT < 23) return null
    return try {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return null
        val caps = manager.getNetworkCapabilities(network) ?: return null
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
        val link = manager.getLinkProperties(network) ?: return null
        val address = link.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return null
        val gateway = link.routes.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway?.hostAddress
        WifiInfo(address.address.hostAddress ?: return null, address.prefixLength, gateway)
    } catch (e: Exception) {
        null
    }
}

private fun toLong(ip: String): Long = ip.split(".").fold(0L) { total, part -> (total shl 8) or part.toLong() }

private fun toIp(value: Long) = "${(value shr 24) and 255}.${(value shr 16) and 255}.${(value shr 8) and 255}.${value and 255}"

// Los teléfonos suelen ignorar el ping: si no contesta, se prueban algunos puertos comunes.
// Un puerto cerrado que responde "rechazado" también prueba que el equipo está encendido.
private fun alive(ip: String): Boolean {
    val address = InetAddress.getByName(ip)
    try {
        if (address.isReachable(350)) return true
    } catch (e: Exception) {
        // se sigue con los puertos
    }
    for (port in intArrayOf(80, 443, 53, 445, 8080, 62078)) {
        try {
            Socket().use {
                it.connect(InetSocketAddress(address, port), 200)
                return true
            }
        } catch (e: ConnectException) {
            if (e.message?.contains("refused", ignoreCase = true) == true) return true
        } catch (e: Exception) {
            // sin respuesta en este puerto
        }
    }
    return false
}

private val resolver = Executors.newCachedThreadPool()

private fun hostName(ip: String): String? = try {
    val task = resolver.submit(Callable<String?> {
        val name = InetAddress.getByName(ip).canonicalHostName
        if (name == ip) null else name
    })
    try {
        task.get(1200, TimeUnit.MILLISECONDS)
    } catch (e: Exception) {
        task.cancel(true)
        null
    }
} catch (e: Exception) {
    null
}

// Tabla de vecinos del teléfono. Android 10 o superior suele impedir leerla; entonces no se muestra la MAC.
private fun arp(): Map<String, String> = try {
    File("/proc/net/arp").readLines().drop(1).mapNotNull { line ->
        val c = line.trim().split(Regex("\\s+"))
        if (c.size >= 4 && c[2] == "0x2" && c[3] != "00:00:00:00:00:00") c[0] to c[3].uppercase() else null
    }.toMap()
} catch (e: Exception) {
    emptyMap()
}

private suspend fun scan(info: WifiInfo, onFound: (WifiDevice) -> Unit, onProgress: (Float) -> Unit) = coroutineScope {
    // Se revisa como máximo el bloque de 254 direcciones donde está este teléfono
    val bits = info.prefix.coerceIn(24, 30)
    val mask = (0xFFFFFFFFL shl (32 - bits)) and 0xFFFFFFFFL
    val base = toLong(info.me) and mask
    val hosts = ((base + 1)..(base + (mask.inv() and 0xFFFFFFFFL) - 1)).map { toIp(it) }
    val limit = Semaphore(64)
    val finished = AtomicInteger(0)
    val seen = java.util.Collections.synchronizedSet(HashSet<String>())

    hosts.map { ip ->
        async(Dispatchers.IO) {
            limit.withPermit {
                val itsMe = ip == info.me
                if (itsMe || alive(ip)) {
                    seen.add(ip)
                    val device = WifiDevice(
                        ip, if (itsMe) Build.MODEL else hostName(ip).orEmpty(),
                        arp()[ip].orEmpty(), itsMe, ip == info.gateway
                    )
                    withContext(Dispatchers.Main) { onFound(device) }
                }
            }
            val count = finished.incrementAndGet()
            withContext(Dispatchers.Main) { onProgress(count / hosts.size.toFloat()) }
        }
    }.awaitAll()

    // Equipos que el teléfono ya conocía por su tabla de vecinos
    for ((ip, mac) in arp()) {
        if (ip in hosts && seen.add(ip)) onFound(WifiDevice(ip, "", mac, false, ip == info.gateway))
    }
}

@Composable
fun WifiScanDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val devices = remember { mutableStateListOf<WifiDevice>() }
    var progress by remember { mutableFloatStateOf(0f) }
    var running by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val generation = remember { intArrayOf(0) }
    val job = remember { arrayOfNulls<Job>(1) }

    fun start() {
        job[0]?.cancel()
        val mine = ++generation[0]
        devices.clear()
        message = ""
        progress = 0f
        val info = wifiInfo(context)
        if (info == null) {
            running = false
            message = "Conéctese a una red Wi-Fi para buscar los dispositivos conectados."
            return
        }
        running = true
        job[0] = scope.launch {
            try {
                scan(info, { devices.add(it) }, { progress = it })
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (generation[0] == mine) message = "No se pudo completar la búsqueda."
            } finally {
                if (generation[0] == mine) running = false
            }
        }
    }

    LaunchedEffect(Unit) { start() }
    DisposableEffect(Unit) { onDispose { generation[0]++; job[0]?.cancel() } }

    val sorted = devices.sortedBy { toLong(it.ip) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Dispositivos en mi Wi-Fi") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (running) {
                    Text("Buscando… ${(progress * 100).toInt()} %", color = Soft, fontSize = 12.sp)
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                } else if (message.isEmpty()) {
                    Text("Se encontraron ${sorted.size} dispositivos conectados", color = Mint, fontWeight = FontWeight.Bold)
                }
                if (message.isNotEmpty()) Text(message, color = Coral)
                sorted.forEach {
                    val marks = (if (it.me) " · ESTE TELÉFONO" else "") + (if (it.router) " · ROUTER" else "")
                    Column {
                        Text(it.name.ifEmpty { "Dispositivo" } + marks, color = if (it.me) Mint else Ink,
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(it.ip + if (it.mac.isNotEmpty()) " · ${it.mac}" else "", color = Soft, fontSize = 12.sp)
                    }
                }
                Text("Solo aparecen los equipos que responden. Algunos teléfonos y televisores bloquean la búsqueda y " +
                    "pueden no verse.", color = Soft, fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
        dismissButton = { TextButton(enabled = !running, onClick = { start() }) { Text("Buscar de nuevo") } }
    )
}
