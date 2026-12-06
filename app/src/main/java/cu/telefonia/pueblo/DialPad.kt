package cu.telefonia.pueblo

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

private val padRows = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf("*", "0", "#")
)

// Marcador propio: todo ocurre dentro de la aplicación y las teclas flotan y brillan como los iconos
@Composable
fun DialPad(modifier: Modifier, onKey: (String) -> Unit, onErase: () -> Unit, onPaste: () -> Unit, onDone: () -> Unit) {
    val colors = listOf(Mint, Sun, Sky, Coral)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        padRows.forEachIndexed { line, row ->
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { column, key ->
                    val index = line * 3 + column
                    DialKey(
                        key, index, colors[index % colors.size], Modifier.weight(1f).fillMaxHeight(),
                        big = true, onClick = { onKey(key) }, onLong = if (key == "0") ({ onKey("+") }) else null
                    )
                }
            }
        }
        Row(Modifier.weight(0.7f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DialKey("Pegar", 12, Sky, Modifier.weight(1f).fillMaxHeight(), big = false, onClick = onPaste)
            DialKey("Borrar", 13, Coral, Modifier.weight(1f).fillMaxHeight(), big = false, onClick = onErase)
            DialKey("Listo", 14, Mint, Modifier.weight(1f).fillMaxHeight(), big = false, onClick = onDone)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DialKey(
    label: String, index: Int, color: Color, modifier: Modifier, big: Boolean,
    onClick: () -> Unit, onLong: (() -> Unit)? = null
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val zoom by animateFloatAsState(if (pressed) 0.9f else 1f, tween(90), label = "tecla")
    val loop = rememberInfiniteTransition(label = "marcador")
    // Cada tecla tiene su propia fase, igual que los iconos animados
    val phase by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2400 + index * 110, easing = LinearEasing), RepeatMode.Restart), label = "fase")
    val wave = sin(phase * 2f * PI.toFloat())
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier
            .graphicsLayer {
                translationY = wave * 2.5.dp.toPx()
                scaleX = zoom * (1f + 0.02f * wave)
                scaleY = scaleX
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(color.copy(alpha = if (pressed) 0.55f else 0.24f), Card)))
            .border(1.dp, color.copy(alpha = 0.35f + 0.25f * (wave + 1f) / 2f), shape)
            .combinedClickable(interactionSource = source, indication = null, onClick = onClick, onLongClick = onLong),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // Halo que respira detrás del número
            val radius = min(size.width, size.height) * (0.32f + 0.06f * (wave + 1f) / 2f)
            drawCircle(color.copy(alpha = 0.16f), radius)
            drawCircle(color.copy(alpha = 0.35f), radius * 1.08f, style = Stroke(width = 1.5.dp.toPx()))
        }
        Text(label, color = if (big) Ink else color, fontSize = if (big) 28.sp else 15.sp,
            fontWeight = if (big) FontWeight.Light else FontWeight.Bold)
    }
}
