package cu.telefonia.pueblo

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private fun openWhatsApp(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/5352566561")))
    } catch (e: Exception) {
        Toast.makeText(context, "WhatsApp: +53 52566561", Toast.LENGTH_LONG).show()
    }
}

// Pestaña pegada al borde derecho: se abre, se recoge y se puede subir o bajar
@Composable
fun BoxScope.WhatsAppTab() {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    var y by rememberSaveable { mutableStateOf(0f) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val green = Color(0xFF1FA855)
    val shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)

    Box(Modifier.matchParentSize().onSizeChanged { area = it }) {
        Row(
            Modifier.align(Alignment.CenterEnd)
                .offset { IntOffset(0, y.roundToInt()) }
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        val limit = area.height * 0.4f
                        y = (y + drag.y).coerceIn(-limit, limit)
                    }
                }
                .height(42.dp).clip(shape).background(green.copy(alpha = if (open) 1f else 0.85f)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (open) {
                Text("WhatsApp", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { openWhatsApp(context) }.padding(horizontal = 14.dp, vertical = 12.dp))
            }
            Text(if (open) "›" else "‹", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { open = !open }.padding(horizontal = if (open) 12.dp else 7.dp, vertical = 5.dp))
        }
    }
}

private fun duration(seconds: Long) =
    String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)

// Ventanita de la sesión Nauta: se arrastra, se minimiza y se cierra
@Composable
fun BoxScope.SessionWindow() {
    if (Nauta.session == null || !Settings.floating || Nauta.windowClosed) return
    var small by rememberSaveable { mutableStateOf(false) }
    var position by remember { mutableStateOf(Offset.Zero) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val clock = SimpleDateFormat("h:mm:ss a", Locale.getDefault()).format(Date(now))
    val connected = duration(((now - Nauta.since) / 1000).coerceAtLeast(0))
    val shape = RoundedCornerShape(14.dp)

    Box(Modifier.matchParentSize().onSizeChanged { area = it }) {
        Column(
            Modifier.align(Alignment.TopStart)
                .padding(top = 4.dp, start = 4.dp)
                .offset { IntOffset(position.x.roundToInt(), position.y.roundToInt()) }
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        position = Offset(
                            (position.x + drag.x).coerceIn(0f, area.width * 0.6f),
                            (position.y + drag.y).coerceIn(0f, area.height * 0.8f)
                        )
                    }
                }
                .width(IntrinsicSize.Max)
                .clip(shape).background(Card.copy(alpha = 0.96f)).border(1.dp, Mint, shape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (small) connected else clock, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Spacer(Modifier.weight(1f))
                WindowButton(if (small) "+" else "–") { small = !small }
                WindowButton("×") { Nauta.closeWindow(true) }
            }
            if (!small) {
                Text("Conectado: $connected", color = Mint, fontSize = 11.sp)
                Nauta.secondsLeft(now)?.let { Text("Disponible: ${duration(it)}", color = Soft, fontSize = 11.sp) }
            }
        }
    }
}

@Composable
private fun WindowButton(text: String, onClick: () -> Unit) {
    Text(text, color = Ink, fontSize = 18.sp,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 2.dp))
}
