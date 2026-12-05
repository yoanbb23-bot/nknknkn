package cu.telefonia.pueblo

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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

// Icono flotante siempre visible: se balancea suavemente y se puede arrastrar
@Composable
fun BoxScope.WhatsAppBubble() {
    val context = LocalContext.current
    var x by rememberSaveable { mutableStateOf(0f) }
    var y by rememberSaveable { mutableStateOf(0f) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val loop = rememberInfiniteTransition(label = "whatsapp")
    val wave by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "vaivén")

    Box(Modifier.matchParentSize().onSizeChanged { area = it }) {
        Box(
            Modifier.align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 8.dp)
                .offset { IntOffset(x.roundToInt(), (y - wave * 5.dp.toPx()).roundToInt()) }
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        x = (x + drag.x).coerceIn(-area.width * 0.82f, 0f)
                        y = (y + drag.y).coerceIn(-area.height * 0.85f, 0f)
                    }
                }
                .size(50.dp)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF4BE07A), Color(0xFF12804A))))
                .clickable(onClickLabel = "Escribir por WhatsApp") { openWhatsApp(context) },
            contentAlignment = Alignment.Center
        ) {
            LineIcon("chat", Color.White, Modifier.size(34.dp))
            LineIcon("phone", Color.White, Modifier.padding(bottom = 3.dp).size(14.dp))
        }
    }
}

// Ventanita de la sesión Nauta: se arrastra, se minimiza y se cierra
@Composable
fun BoxScope.SessionWindow() {
    if (Overlay.allowed || Nauta.session == null || !Settings.floating || Nauta.windowClosed) return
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
