package cu.telefonia.pueblo

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class Release(val number: Int, val url: String, val size: Long)

// Actualización interna: busca la versión más nueva publicada en GitHub, la descarga y abre el instalador.
// Android solo la instala si está firmada con la misma firma que la app instalada.
object Updater {
    private const val RELEASES = "https://api.github.com/repos/yoanbb23-bot/nknknkn/releases?per_page=30"

    @Suppress("DEPRECATION")
    fun installed(context: Context): Int {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else info.versionCode
    }

    fun versionName(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""

    // La versión más nueva: la publicación "telefonia-<número>-…" con el número mayor
    fun latest(): Release? {
        val connection = URL(RELEASES).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            val list = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            var best: Release? = null
            for (i in 0 until list.length()) {
                val item = list.getJSONObject(i)
                val number = Regex("""telefonia-(\d+)-""").find(item.optString("tag_name"))?.groupValues?.get(1)?.toIntOrNull()
                    ?: continue
                if (item.optString("name") != "Cub.Mobile") continue
                val assets = item.optJSONArray("assets") ?: continue
                for (j in 0 until assets.length()) {
                    val asset = assets.getJSONObject(j)
                    if (asset.optString("name") == "CubMobile.apk" && (best == null || number > best.number)) {
                        best = Release(number, asset.getString("browser_download_url"), asset.optLong("size"))
                    }
                }
            }
            return best
        } finally {
            connection.disconnect()
        }
    }

    // Descarga el APK a la carpeta temporal de la app
    fun download(context: Context, release: Release, onProgress: (Float) -> Unit): File? {
        val dir = File(context.cacheDir, "actualizacion").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "CubMobile.apk")
        val connection = URL(release.url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.size
            var done = 0L
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        done += count
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            // Un APK es un archivo ZIP y debe tener un tamaño razonable
            val header = file.inputStream().use { ByteArray(2).also { bytes -> it.read(bytes) } }
            return if (file.length() > 500_000 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()) file else null
        } catch (e: Exception) {
            file.delete()
            return null
        } finally {
            connection.disconnect()
        }
    }

    // Devuelve un texto si hay que hacer algo antes de instalar
    fun install(context: Context, file: File): String? {
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return "Permita instalar desde Cub.Mobile, vuelva atrás y toque Actualizar otra vez"
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.archivos", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return null
    }
}

@Composable
fun UpdateDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("Buscando actualizaciones…") }
    var release by remember { mutableStateOf<Release?>(null) }
    var busy by remember { mutableStateOf(true) }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloading by remember { mutableStateOf(false) }
    val now = remember { Updater.installed(context) }

    LaunchedEffect(Unit) {
        if (!License.unlocked) {
            message = "La actualización interna es para los usuarios con licencia. Active su licencia gratis para usarla."
            busy = false
            return@LaunchedEffect
        }
        val found = try {
            withContext(Dispatchers.IO) { Updater.latest() }
        } catch (e: Exception) {
            null
        }
        busy = false
        when {
            found == null -> message = "No se pudo comprobar. Revise su conexión a internet e inténtelo de nuevo."
            found.number > now -> {
                release = found
                val mb = if (found.size > 0) " (${"%.1f".format(found.size / 1_048_576f)} MB)" else ""
                message = "Hay una versión nueva disponible$mb."
            }
            else -> message = "Ya tiene la versión más reciente."
        }
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) onClose() },
        title = { Text("Actualizar Cub.Mobile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Versión instalada: ${Updater.versionName(context)}", color = Soft, fontSize = 12.sp)
                Text(message, color = Ink, fontWeight = FontWeight.SemiBold)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (downloading) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text("Descargando… ${(progress * 100).toInt()} %", color = Soft, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            val target = release
            if (target != null) TextButton(enabled = !downloading, onClick = {
                downloading = true
                progress = 0f
                scope.launch {
                    val file = withContext(Dispatchers.IO) { Updater.download(context, target) { progress = it } }
                    downloading = false
                    if (file == null) message = "La descarga falló. Inténtelo de nuevo."
                    else Updater.install(context, file)?.let { message = it }
                }
            }) { Text("Descargar e instalar") }
            else TextButton(onClick = onClose) { Text("Cerrar") }
        },
        dismissButton = { if (release != null && !downloading) TextButton(onClick = onClose) { Text("Ahora no") } }
    )
}
