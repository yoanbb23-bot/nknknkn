package com.parkbella.estudio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private val Accent = Color(0xFFD4AF37)
private val Light = Color(0xFFFFE9A8)

// Dibujos propios de cada categoría, en un lienzo de 100 x 100
private val drawings = mapOf(
    "coin" to "M50 10 a40 40 0 1 0 0.1 0 M64 34 C58 26 36 28 38 40 C40 52 64 48 64 62 C64 74 42 76 36 66 M50 20 L50 80",
    "gift" to "M16 40 L84 40 L84 54 L16 54 Z M22 54 L22 90 L78 90 L78 54 M50 40 L50 90 M50 40 C30 38 24 14 38 14 C46 14 50 28 50 40 C50 28 54 14 62 14 C76 14 70 38 50 40",
    "signal" to "M18 88 L18 72 M39 88 L39 54 M61 88 L61 36 M82 88 L82 14",
    "phone" to "M26 12 L40 12 L47 32 L37 40 C43 54 49 60 62 65 L70 55 L89 63 L89 77 C89 84 83 89 76 89 C42 86 15 59 13 24 C13 17 19 12 26 12",
    "mail" to "M10 24 L90 24 L90 78 L10 78 Z M10 24 L50 56 L90 24 M10 78 L38 48 M90 78 L62 48",
    "chat" to "M50 14 C26 14 10 28 10 46 C10 55 14 62 21 68 L16 86 L36 76 C40 77 45 78 50 78 C74 78 90 64 90 46 C90 28 74 14 50 14 M32 46 L33 46 M50 46 L51 46 M68 46 L69 46",
    "quince" to "M38 17 L40 8 L45 14 L50 4 L55 14 L60 8 L62 17 Q50 13 38 17 M43 27 Q46 24 50 29 Q54 24 57 27 L54 45 L46 45 Z M46 45 C38 62 25 76 12 87 Q24 96 36 89 Q50 99 64 89 Q76 96 88 87 C75 76 62 62 54 45 M48 52 C46 66 40 78 36 89 M52 52 C55 66 61 78 64 89",
    "bodas" to "M38 38 C24 38 14 49 14 63 C14 77 24 88 38 88 C52 88 62 77 62 63 C62 49 52 38 38 38 M62 38 C48 38 38 49 38 63 C38 77 48 88 62 88 C76 88 86 77 86 63 C86 49 76 38 62 38 M54 26 L62 38 L70 26 L66 20 L58 20 Z M54 26 L70 26 M30 24 C22 18 18 13 22 9 C25 6 29 8 30 11 C31 8 35 6 38 9 C42 13 38 18 30 24",
    "familia" to "M28 22 a10 10 0 1 0 0.1 0 M72 26 a9 9 0 1 0 0.1 0 M50 52 a8 8 0 1 0 0.1 0 M10 90 C10 62 16 46 28 46 C36 46 41 52 43 60 M90 90 C90 62 84 48 72 48 C64 48 59 53 57 60 M36 92 C36 76 42 71 50 71 C58 71 64 76 64 92 M22 62 C26 76 34 80 39 80 M78 62 C74 76 66 80 61 80 M50 18 C43 13 41 9 44 6 C46 4 49 5 50 8 C51 5 54 4 56 6 C59 9 57 13 50 18",
    "embarazo" to "M46 6 a10 10 0 1 0 0.1 0 M38 9 C28 10 24 20 30 25 C34 28 31 33 27 34 M42 29 C36 36 34 46 37 54 C39 62 34 76 28 94 M52 29 C56 34 56 40 54 44 C68 48 76 58 72 68 C69 76 60 77 56 76 C58 82 62 88 66 94 M42 38 C42 52 50 62 64 62 M60 60 C52 55 51 50 54 48 C56 46 59 47 60 50 C61 47 64 46 66 48 C69 50 68 55 60 60",
    "packages" to "M50 24 C40 16 24 16 10 20 L10 80 C24 76 40 76 50 84 C60 76 76 76 90 80 L90 20 C76 16 60 16 50 24 L50 84 M18 62 L28 46 L35 55 L39 50 L44 62 Z M30 33 a4 4 0 1 0 0.1 0 M58 34 L82 32 M58 46 L82 44 M58 58 L74 57",
    "camera" to "M14 30 L30 30 L37 18 L63 18 L70 30 L86 30 Q92 30 92 36 L92 76 Q92 82 86 82 L14 82 Q8 82 8 76 L8 36 Q8 30 14 30 M50 37 a18 18 0 1 0 0.1 0 M50 46 a9 9 0 1 0 0.1 0 M76 40 L83 40 M18 30 L18 24 L27 24 L27 30",
    "notes" to "M20 10 L64 10 L78 24 L78 90 L20 90 Z M64 10 L64 24 L78 24 M31 36 L62 36 M31 50 L56 50 M31 64 L46 64 M54 78 L58 66 L84 40 L93 49 L67 75 Z M78 46 L87 55",
    "codes" to "M30 6 L70 6 Q76 6 76 12 L76 88 Q76 94 70 94 L30 94 Q24 94 24 88 L24 12 Q24 6 30 6 M42 14 L58 14 M44 36 L40 66 M60 36 L56 66 M35 45 L67 45 M33 57 L65 57 M46 83 L54 83",
)

// Botón del menú: el dibujo se traza solo al aparecer y, al tocarlo,
// se hunde, se vuelve a dibujar en luz dorada y suelta destellos
@Composable
fun MenuButton(icon: String, title: String, subtitle: String, modifier: Modifier = Modifier, compact: Boolean = false, onClick: () -> Unit) {
    val strokes = remember(icon) {
        drawings.getValue(icon).split("M").filter { it.isNotBlank() }
            .map { PathParser().parsePathString("M$it").toPath() }
    }
    val intro = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val size by animateFloatAsState(
        if (pressed) 0.93f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pulso"
    )
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }

    Column(
        modifier
            .graphicsLayer {
                scaleX = size
                scaleY = size
            }
            .clip(Corner)
            .background(Brush.verticalGradient(listOf(Color(0xF0221C0E), Color(0xF00D0D0D))))
            .border(1.dp, Brush.linearGradient(listOf(Accent, Color(0x55D4AF37), Accent)), Corner)
            .drawWithContent {
                drawContent()
                val t = burst.value
                if (t > 0f) {
                    // Brillo que cruza el botón
                    val x = -this.size.width + this.size.width * 3f * t
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color(0x55FFE9A8), Color.Transparent),
                            start = Offset(x, 0f),
                            end = Offset(x + this.size.width * 0.5f, this.size.height)
                        )
                    )
                }
            }
            .clickable(interactionSource = source, indication = null, enabled = !burst.isRunning) {
                scope.launch {
                    burst.animateTo(1f, tween(380, easing = LinearEasing))
                    onClick()
                    burst.snapTo(0f)
                }
            }
            .padding(if (compact) 4.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.weight(1f).fillMaxWidth()) {
            val side = minOf(this.size.width, this.size.height)
            val t = burst.value
            val draw = if (t > 0f) (t * 1.25f).coerceAtMost(1f) else intro.value
            translate((this.size.width - side) / 2f, (this.size.height - side) / 2f) {
                scale(side / 100f, Offset.Zero) {
                    val line = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    for (path in strokes) {
                        if (t > 0f) drawPath(path, Accent.copy(alpha = 0.25f), style = line)
                        val measure = PathMeasure()
                        measure.setPath(path, false)
                        val part = Path()
                        measure.getSegment(0f, measure.length * draw, part, true)
                        if (t > 0f) drawPath(part, Light.copy(alpha = 0.3f), style = Stroke(7f, cap = StrokeCap.Round))
                        drawPath(part, if (t > 0f) Light else Accent, style = line)
                    }
                }
            }
            if (t > 0f) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                for (i in 0 until 10) {
                    val angle = i * 0.628f + 0.3f
                    val far = side * (0.3f + t * (if (i % 2 == 0) 0.55f else 0.4f))
                    val p = center + Offset(cos(angle) * far, sin(angle) * far)
                    val r = 5.dp.toPx() * (1f - t)
                    drawLine(Light, p - Offset(r, 0f), p + Offset(r, 0f), 1.5.dp.toPx(), StrokeCap.Round)
                    drawLine(Light, p - Offset(0f, r), p + Offset(0f, r), 1.5.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        Text(title, color = Accent, fontSize = if (compact) 11.sp else 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(subtitle, color = Color(0xFFBBBBBB), fontSize = 10.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}
