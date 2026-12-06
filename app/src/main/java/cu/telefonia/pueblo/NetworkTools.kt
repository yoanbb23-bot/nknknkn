package cu.telefonia.pueblo

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings as Phone
import android.telephony.*
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class Tower(val kind: String, val id: String, val dbm: Int, val serving: Boolean)

fun quality(dbm: Int, kind: String): String {
    // LTE y 5G miden la potencia en otra escala que 2G y 3G
    val value = if (kind == "4G" || kind == "5G") dbm + 15 else dbm
    return when {
        value >= -70 -> "Excelente"
        value >= -85 -> "Buena"
        value >= -100 -> "Regular"
        else -> "Débil"
    }
}

private fun known(value: Int) = if (value == Int.MAX_VALUE || value < 0) "?" else value.toString()

@Suppress("DEPRECATION")
private fun tower(cell: CellInfo): Tower? {
    val serving = cell.isRegistered
    val found = when {
        cell is CellInfoGsm -> Tower("2G", "celda ${known(cell.cellIdentity.cid)} · área ${known(cell.cellIdentity.lac)}",
            cell.cellSignalStrength.dbm, serving)
        cell is CellInfoWcdma -> Tower("3G", "celda ${known(cell.cellIdentity.cid)} · área ${known(cell.cellIdentity.lac)}",
            cell.cellSignalStrength.dbm, serving)
        cell is CellInfoLte -> Tower("4G", "celda ${known(cell.cellIdentity.ci)} · PCI ${known(cell.cellIdentity.pci)}",
            cell.cellSignalStrength.dbm, serving)
        Build.VERSION.SDK_INT >= 29 && cell is CellInfoNr -> {
            val id = cell.cellIdentity as CellIdentityNr
            Tower("5G", "PCI ${known(id.pci)}", cell.cellSignalStrength.dbm, serving)
        }
        else -> null
    }
    return found?.takeIf { it.dbm in -150..-1 }
}

private fun granted(context: Context, name: String) =
    ContextCompat.checkSelfPermission(context, name) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
private fun towers(context: Context): List<Tower> = try {
    val phone = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    phone.allCellInfo.orEmpty().mapNotNull { tower(it) }
        .sortedWith(compareByDescending<Tower> { it.serving }.thenByDescending { it.dbm })
} catch (e: Exception) {
    emptyList()
}

@Suppress("DEPRECATION")
private fun properties(context: Context): List<Pair<String, String>> {
    val list = mutableListOf<Pair<String, String>>()
    try {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val phone = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val caps = if (Build.VERSION.SDK_INT >= 23) manager.getNetworkCapabilities(manager.activeNetwork) else null
        val type = when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Datos móviles"
            else -> manager.activeNetworkInfo?.typeName ?: "Sin conexión"
        }
        list += "Conexión" to type
        list += "Operadora" to phone.networkOperatorName.ifBlank { "Sin dato" }
        if (Build.VERSION.SDK_INT >= 24 && granted(context, Manifest.permission.READ_PHONE_STATE)) {
            list += "Red móvil" to when (phone.dataNetworkType) {
                1, 2, 4, 7, 11, 16 -> "2G"
                3, 5, 6, 8, 9, 10, 12, 14, 15, 17 -> "3G"
                13 -> "4G (LTE)"
                20 -> "5G"
                else -> "Sin dato"
            }
        }
        if (caps != null) {
            list += "Bajada estimada" to "${caps.linkDownstreamBandwidthKbps / 1000} Mbps"
            list += "Subida estimada" to "${caps.linkUpstreamBandwidthKbps / 1000} Mbps"
        }
        if (Build.VERSION.SDK_INT >= 23) manager.getLinkProperties(manager.activeNetwork)?.let { link ->
            list += "Dirección IP" to link.linkAddresses.mapNotNull { it.address.hostAddress }
                .firstOrNull { '.' in it }.orEmpty().ifEmpty { "Sin dato" }
            list += "DNS" to link.dnsServers.mapNotNull { it.hostAddress }.take(2).joinToString(", ")
        }
    } catch (e: Exception) {
        list += "Aviso" to "Este equipo no permitió leer todos los datos"
    }
    return list
}

// Descarga 2 MB y mide la velocidad real
private fun speed(): String = try {
    val connection = URL("https://speed.cloudflare.com/__down?bytes=2000000").openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 15_000
    try {
        val asked = System.nanoTime()
        connection.inputStream.use { input ->
            val first = System.nanoTime()
            val buffer = ByteArray(16_384)
            var total = 0L
            while (System.nanoTime() - first < 20_000_000_000L) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
            }
            val seconds = (System.nanoTime() - first).coerceAtLeast(1) / 1e9
            String.format(Locale.US, "Bajada: %.2f Mbps · respuesta: %d ms", total * 8 / seconds / 1e6, (first - asked) / 1_000_000)
        }
    } finally {
        connection.disconnect()
    }
} catch (e: Exception) {
    "No se pudo medir. Revise su conexión"
}

private fun open(context: Context, vararg intents: Intent) {
    for (intent in intents) {
        try {
            context.startActivity(intent)
            return
        } catch (e: Exception) {
            // Se prueba la siguiente pantalla
        }
    }
    Toast.makeText(context, "Su teléfono no permite abrir esa pantalla", Toast.LENGTH_LONG).show()
}

@Composable
fun NetworkDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    var measuring by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val needed = arrayOf(Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    LaunchedEffect(Unit) {
        if (needed.any { !granted(context, it) }) ask.launch(needed)
        while (true) {
            delay(3000)
            tick++
        }
    }
    val info = remember(tick) { properties(context) }
    val cells = remember(tick) { towers(context) }
    val best = cells.maxByOrNull { quality(it.dbm, it.kind).let { q -> listOf("Débil", "Regular", "Buena", "Excelente").indexOf(q) } * 1000 + it.dbm }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Mi red") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                info.forEach { (name, value) -> Text("$name: $value", color = Ink, fontSize = 13.sp) }
                Button(enabled = !measuring, modifier = Modifier.fillMaxWidth(), onClick = {
                    measuring = true
                    result = ""
                    scope.launch {
                        result = withContext(Dispatchers.IO) { speed() }
                        measuring = false
                    }
                }) { Text(if (measuring) "Midiendo…" else "Probar velocidad (usa 2 MB)") }
                if (result.isNotEmpty()) Text(result, color = Mint, fontWeight = FontWeight.Bold)
                Text("Torres y señal", color = Sun, fontWeight = FontWeight.Bold)
                if (cells.isEmpty()) Text("Sin datos. Permita Teléfono y Ubicación, y encienda la ubicación", color = Soft, fontSize = 12.sp)
                cells.take(8).forEach {
                    val marks = (if (it.serving) " · CONECTADA" else "") + (if (it === best) " · ★ MEJOR SEÑAL" else "")
                    Text("${it.kind} · ${it.dbm} dBm · ${quality(it.dbm, it.kind)}$marks\n${it.id}",
                        color = if (it === best) Mint else Ink, fontSize = 12.sp)
                }
                Text("Android no permite que una aplicación fije la torre. Manualmente puede elegir la operadora, " +
                    "o activar y desactivar el modo avión para que el teléfono busque de nuevo.", color = Soft, fontSize = 11.sp)
                OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                    open(context, Intent(Phone.ACTION_NETWORK_OPERATOR_SETTINGS), Intent(Phone.ACTION_WIRELESS_SETTINGS))
                }) { Text("Selección manual de red") }
                OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                    open(context, Intent(Phone.ACTION_AIRPLANE_MODE_SETTINGS))
                }) { Text("Modo avión") }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
}

@Composable
fun NetworkModeDialog(onClose: () -> Unit, onCode: (String) -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Cambiar red") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Android solo permite cambiar entre 2G, 3G, 4G y 5G desde sus propios ajustes. " +
                    "Abra la pantalla y elija “Tipo de red preferido”. Las opciones dependen de su teléfono.", color = Soft, fontSize = 13.sp)
                Button(modifier = Modifier.fillMaxWidth(), onClick = {
                    open(context, Intent(Phone.ACTION_DATA_ROAMING_SETTINGS),
                        Intent(Phone.ACTION_NETWORK_OPERATOR_SETTINGS), Intent(Phone.ACTION_WIRELESS_SETTINGS))
                }) { Text("Abrir ajustes de red móvil") }
                OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { onClose(); onCode("*#*#4636#*#*") }) {
                    Text("Menú avanzado (*#*#4636#*#*)")
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
}
