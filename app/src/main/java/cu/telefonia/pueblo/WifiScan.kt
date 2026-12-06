package cu.telefonia.pueblo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

class WifiDevice(
    val ip: String, val name: String, val mac: String, val me: Boolean, val router: Boolean,
    val ms: Int, val ports: List<Int>
) {
    // Suposición según los puertos que responden; no es exacta
    val kind: String get() = when {
        me -> "Este teléfono"
        router -> "Router"
        62078 in ports -> "iPhone / iPad"
        554 in ports -> "Cámara"
        445 in ports -> "Computadora"
        ports.isNotEmpty() -> "Equipo con servicios"
        else -> "Dispositivo"
    }
}

private val portNames = mapOf(
    21 to "FTP", 22 to "SSH", 23 to "Telnet", 53 to "DNS", 80 to "HTTP", 443 to "HTTPS",
    445 to "Archivos (SMB)", 554 to "Cámara (RTSP)", 8080 to "HTTP 8080", 62078 to "iOS"
)

// Puertos que se prueban. Si en los primeros seis no contesta nada, se da el equipo por apagado
private val scanPorts = intArrayOf(80, 443, 53, 445, 8080, 62078, 22, 21, 23, 554)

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

private class Probe(val ms: Int, val ports: List<Int>)

// Los teléfonos suelen ignorar el ping: si no contesta, se prueban puertos comunes.
// Un puerto cerrado que responde "rechazado" también prueba que el equipo está encendido.
private fun probe(ip: String): Probe? {
    val address = InetAddress.getByName(ip)
    var alive = false
    var ms = -1
    val begin = System.nanoTime()
    fun elapsed() = ((System.nanoTime() - begin) / 1_000_000).toInt().coerceAtLeast(1)
    try {
        if (address.isReachable(350)) {
            alive = true
            ms = elapsed()
        }
    } catch (e: Exception) {
        // se sigue con los puertos
    }
    val open = ArrayList<Int>()
    for ((index, port) in scanPorts.withIndex()) {
        if (index == 6 && !alive) return null
        val start = System.nanoTime()
        try {
            Socket().use {
                it.connect(InetSocketAddress(address, port), 200)
                open.add(port)
                alive = true
                if (ms < 0) ms = ((System.nanoTime() - start) / 1_000_000).toInt().coerceAtLeast(1)
            }
        } catch (e: ConnectException) {
            if (e.message?.contains("refused", ignoreCase = true) == true) {
                alive = true
                if (ms < 0) ms = ((System.nanoTime() - start) / 1_000_000).toInt().coerceAtLeast(1)
            }
        } catch (e: Exception) {
            // sin respuesta en este puerto
        }
    }
    return if (alive) Probe(ms, open) else null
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

fun currentGateway(context: Context): String? = wifiInfo(context)?.gateway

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
                val found = if (itsMe) Probe(0, emptyList()) else probe(ip)
                if (found != null) {
                    seen.add(ip)
                    val device = WifiDevice(
                        ip, if (itsMe) Build.MODEL else hostName(ip).orEmpty(),
                        arp()[ip].orEmpty(), itsMe, ip == info.gateway, found.ms, found.ports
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
        if (ip in hosts && seen.add(ip)) onFound(WifiDevice(ip, "", mac, false, ip == info.gateway, -1, emptyList()))
    }
}

private fun netText(info: WifiInfo): String {
    val bits = info.prefix.coerceIn(24, 30)
    val mask = (0xFFFFFFFFL shl (32 - bits)) and 0xFFFFFFFFL
    return "${toIp(toLong(info.me) and mask)}/$bits"
}

private fun tableText(list: List<WifiDevice>) = "Dispositivos en mi Wi-Fi (Cub.Mobile)\n" +
    list.joinToString("\n") {
        "${it.name.ifEmpty { it.kind }} | ${it.ip} | ${it.mac.ifEmpty { "MAC no disponible" }} | " +
            (if (it.ms >= 0) "${it.ms} ms" else "-")
    }

@Composable
fun WifiScanDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val devices = remember { mutableStateListOf<WifiDevice>() }
    var progress by remember { mutableFloatStateOf(0f) }
    var running by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("") }
    var order by rememberSaveable { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    val generation = remember { intArrayOf(0) }
    val job = remember { arrayOfNulls<Job>(1) }
    val info = remember { wifiInfo(context) }

    fun start() {
        job[0]?.cancel()
        val mine = ++generation[0]
        devices.clear()
        selected = null
        message = ""
        progress = 0f
        val current = wifiInfo(context)
        if (current == null) {
            running = false
            message = "Conéctese a una red Wi-Fi para buscar los dispositivos conectados."
            return
        }
        running = true
        job[0] = scope.launch {
            try {
                scan(current, { devices.add(it) }, { progress = it })
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (generation[0] == mine) message = "No se pudo completar la búsqueda."
            } finally {
                if (generation[0] == mine) running = false
            }
        }
    }

    fun copy(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copiada", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(Unit) { start() }
    DisposableEffect(Unit) { onDispose { generation[0]++; job[0]?.cancel() } }

    val query = filter.trim().lowercase()
    val shown = devices
        .filter { query.isEmpty() || (it.name + " " + it.ip + " " + it.mac + " " + it.kind).lowercase().contains(query) }
        .let { list ->
            when (order) {
                1 -> list.sortedBy { it.name.ifEmpty { it.kind }.lowercase() }
                2 -> list.sortedBy { if (it.ms < 0) Int.MAX_VALUE else it.ms }
                else -> list.sortedBy { toLong(it.ip) }
            }
        }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dispositivos en mi Wi-Fi", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text("Cerrar") }
                }
                if (info != null) Text(
                    "Mi IP ${info.me} · Router ${info.gateway ?: "?"} · Red ${netText(info)}",
                    color = Soft, fontSize = 12.sp
                )
                if (running) {
                    Text("Buscando… ${(progress * 100).toInt()} %  ·  ${devices.size} encontrados", color = Soft, fontSize = 12.sp)
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                } else if (message.isEmpty()) {
                    Text("${devices.size} dispositivos conectados", color = Mint, fontWeight = FontWeight.Bold)
                }
                if (message.isNotEmpty()) Text(message, color = Coral)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !running, onClick = { start() }, modifier = Modifier.weight(1f)) { Text("Buscar de nuevo") }
                    OutlinedButton(enabled = devices.isNotEmpty(), modifier = Modifier.weight(1f), onClick = {
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tableText(shown)),
                                "Compartir lista"
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }) { Text("Compartir lista") }
                }
                OutlinedTextField(filter, { filter = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Filtrar por nombre, IP o MAC") })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ordenar:", color = Soft, fontSize = 12.sp)
                    listOf("IP", "Nombre", "Rápidos").forEachIndexed { index, name ->
                        TextButton(onClick = { order = index }) {
                            Text(name, color = if (order == index) Mint else Soft,
                                fontWeight = if (order == index) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp)
                        }
                    }
                }

                // Tabla: dispositivo, IP, MAC y tiempo de respuesta
                Row(
                    Modifier.fillMaxWidth().background(Card).padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Dispositivo" to 1.25f, "IP" to 1.1f, "MAC" to 1.45f, "ms" to 0.5f).forEach { (title, weight) ->
                        Text(title, color = Sun, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(weight))
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    shown.forEach { device ->
                        val open = selected == device.ip
                        Column(
                            Modifier.fillMaxWidth()
                                .background(if (open) Card else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { selected = if (open) null else device.ip }
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1.25f)) {
                                    Text(device.name.ifEmpty { device.kind }, color = if (device.me) Mint else Ink,
                                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    if (device.name.isNotEmpty()) Text(device.kind, color = Soft, fontSize = 10.sp, maxLines = 1)
                                }
                                Text(device.ip, color = Ink, fontSize = 11.sp, modifier = Modifier.weight(1.1f))
                                Text(device.mac.ifEmpty { "—" }, color = Soft, fontSize = 10.sp, modifier = Modifier.weight(1.45f))
                                Text(if (device.ms >= 0) "${device.ms}" else "—", color = Soft, fontSize = 11.sp,
                                    modifier = Modifier.weight(0.5f))
                            }
                            if (open) Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Tipo probable: ${device.kind}", color = Ink, fontSize = 12.sp)
                                Text(
                                    if (device.ports.isEmpty()) "Servicios abiertos: ninguno detectado"
                                    else "Servicios abiertos: " + device.ports.joinToString(", ") { portNames[it] ?: it.toString() },
                                    color = Soft, fontSize = 12.sp
                                )
                                if (device.mac.isEmpty()) Text(
                                    "La MAC no está disponible: Android 10 o superior no deja leerla.", color = Soft, fontSize = 11.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { copy("IP", device.ip) }) { Text("Copiar IP", fontSize = 12.sp) }
                                    if (device.mac.isNotEmpty()) OutlinedButton(onClick = { copy("MAC", device.mac) }) {
                                        Text("Copiar MAC", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = Card)
                    }
                    Text(
                        "Solo aparecen los equipos que responden. Algunos teléfonos y televisores bloquean la búsqueda y " +
                            "pueden no verse. Toque un dispositivo para ver más.",
                        color = Soft, fontSize = 11.sp, modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}
