package cu.telefonia.pueblo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private const val PHONE = "5352566561"

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

fun openWhatsApp(context: Context, message: String = "") {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$PHONE?text=" + Uri.encode(message))))
    } catch (e: Exception) {
        toast(context, "WhatsApp: +53 52566561")
    }
}

// Datos del desarrollador. Instagram y Facebook se enlazarán cuando existan las cuentas.
@Composable
fun ContactCard(compact: Boolean = false) {
    val context = LocalContext.current
    val f = fonts()
    val shape = RoundedCornerShape(if (compact) 16.dp else 22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Card).border(1.dp, Sun.copy(alpha = 0.5f), shape)
            .padding(horizontal = if (compact) 6.dp else 14.dp, vertical = if (compact) 3.dp else 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 6.dp)
    ) {
        Text("Desarrollada por", color = Soft, fontSize = if (compact) 11.sp else 13.sp,
            lineHeight = if (compact) 12.sp else 17.sp, fontFamily = FontFamily(f.text))
        Text("Yoan Jesús Blanco Betancourt", color = Sun, fontSize = if (compact) 28.sp else 30.sp,
            lineHeight = if (compact) 29.sp else 34.sp, fontFamily = FontFamily(f.signature),
            textAlign = TextAlign.Center, maxLines = if (compact) 1 else 2)
        Text("Contacto: +53 52566561", color = Ink,
            fontSize = if (compact) 13.sp else 15.sp, lineHeight = if (compact) 15.sp else 20.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Social("WhatsApp", compact, listOf(Color(0xFF1FA855), Color(0xFF12804A)), Modifier.weight(1f)) { openWhatsApp(context) }
            Social("Instagram", compact, listOf(Color(0xFF8134AF), Color(0xFFDD2A7B), Color(0xFFF58529)), Modifier.weight(1f)) {
                toast(context, "Instagram: disponible pronto")
            }
            Social("Facebook", compact, listOf(Color(0xFF1877F2), Color(0xFF0D5BC4)), Modifier.weight(1f)) {
                toast(context, "Facebook: disponible pronto")
            }
        }
        Text("Más funciones serán agregadas próximamente. ¡Manténgase actualizado!", color = Soft,
            fontSize = 9.sp, lineHeight = 11.sp, textAlign = TextAlign.Center)
    }
}

// Pestaña flotante con su propio espacio: no tapa botones ni textos y desaparece al activar
@Composable
fun LicenseTab(onOpen: () -> Unit) {
    val loop = rememberInfiniteTransition(label = "licencia")
    val bob by loop.animateFloat(0.97f, 1.02f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "latido")
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Box(
            Modifier.graphicsLayer { scaleX = bob; scaleY = bob }.height(26.dp)
                .clip(RoundedCornerShape(topStart = 13.dp, bottomStart = 13.dp, topEnd = 4.dp, bottomEnd = 4.dp))
                .background(Brush.horizontalGradient(listOf(Sun, Mint))).clickable(onClick = onOpen)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) { Text("★ Adquirir licencia GRATIS", color = OnAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
}

// El diálogo vive fuera de la pestaña: al abrir el teclado para pegar la licencia la pestaña se oculta,
// pero el diálogo debe quedarse abierto
@Composable
fun LicenseDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Adquirir licencia") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(License.state.text, color = Soft); LicenseForm() } },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
}

@Composable
private fun Social(name: String, compact: Boolean, colors: List<Color>, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(if (compact) 28.dp else 44.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(colors)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
fun LicenseForm() {
    val context = LocalContext.current
    var code by rememberSaveable { mutableStateOf("") }
    var result by rememberSaveable { mutableStateOf("") }
    val device = remember { License.device(context) }
    fun copy() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("codigo", device))
        toast(context, "Código copiado")
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Adquiera su licencia gratis", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center)
        Text("Sígame en mis redes sociales, Instagram y Facebook, y envíeme por WhatsApp una captura de pantalla " +
            "que lo demuestre, junto con el código único generado para su teléfono. En cuanto lo reciba, le " +
            "responderé con su clave de licencia: solo tendrá que copiarla, pegarla aquí y registrar la aplicación.",
            color = Soft, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
        Text("Código único de su teléfono", color = Soft, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(device, color = Mint, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { copy() }, shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.height(34.dp)) {
                Text("Copiar", fontSize = 13.sp)
            }
        }
        Button(onClick = { openWhatsApp(context, "Hola, ya te sigo en mis redes y te mando la captura. Quiero mi licencia de Cub.Mobile. Mi código es: $device") },
            modifier = Modifier.fillMaxWidth()) { Text("Enviar captura y código por WhatsApp") }
        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Pegue aquí su licencia") },
            maxLines = 3, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        Button(enabled = code.isNotBlank(), onClick = { result = License.activate(context, code) },
            modifier = Modifier.fillMaxWidth()) { Text("Registrar aplicación") }
        if (result.isNotEmpty()) Text(result, color = Sun, textAlign = TextAlign.Center)
    }
}

@Composable
fun LockScreen() {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Top, Night, Night))).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        androidx.compose.foundation.Image(painterResource(R.drawable.logo), "Cub.Mobile", Modifier.size(110.dp))
        ElegantHeader()
        Text(License.state.text, color = Coral, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        LicenseForm()
        // Aunque venza la prueba, siempre se puede cerrar una sesión Nauta abierta
        if (Nauta.session != null) OutlinedButton(enabled = !Nauta.busy, onClick = { Nauta.logout(context) }) {
            Text("Cerrar mi sesión Nauta", color = Coral)
        }
        if (Nauta.message.isNotEmpty()) Text(Nauta.message, color = Soft, textAlign = TextAlign.Center)
        ContactCard()
    }
}
