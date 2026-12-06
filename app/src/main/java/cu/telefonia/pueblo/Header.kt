package cu.telefonia.pueblo

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Typeface
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class Fonts(val script: Typeface, val signature: Typeface, val text: Typeface)

@Composable
fun fonts(): Fonts {
    val context = LocalContext.current
    return remember {
        fun load(name: String) = try {
            Typeface.createFromAsset(context.assets, name)
        } catch (e: Exception) {
            Typeface.SERIF
        }
        Fonts(load("script.ttf"), load("firma.ttf"), load("texto.ttf"))
    }
}

// Título manuscrito que se traza solo, se rellena y queda recorrido por un brillo
@Composable
private fun Title(face: Typeface, height: Dp) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(2600, easing = LinearEasing)) }
    val loop = rememberInfiniteTransition(label = "brillo")
    val shine by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "brillo")
    val main = Mint.toArgb()
    val glow = if (IsLight) Sky.toArgb() else android.graphics.Color.WHITE
    val gold = Sun.toArgb()

    Canvas(Modifier.fillMaxWidth().height(height)) {
        val text = "Cub.Mobile"
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = size.height * 0.68f }
        val width = paint.measureText(text)
        val path = Path()
        paint.getTextPath(text, 0, text.length, 0f, 0f, path)
        val fit = minOf(1f, size.width * 0.94f / width)
        path.transform(Matrix().apply {
            setScale(fit, fit)
            postTranslate((size.width - width * fit) / 2f, size.height * 0.68f)
        })
        val x = -size.width + size.width * 3f * shine
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(
                x, 0f, x + size.width * 0.5f, size.height * 0.4f,
                intArrayOf(main, glow, main), null, android.graphics.Shader.TileMode.CLAMP
            )
            alpha = (((progress.value - 0.5f) / 0.3f).coerceIn(0f, 1f) * 255).toInt()
        }
        val measure = PathMeasure(path, false)
        val part = Path()
        do {
            measure.getSegment(0f, measure.length * (progress.value / 0.7f).coerceAtMost(1f), part, true)
        } while (measure.nextContour())
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9.dp.toPx()
            color = gold
            alpha = ((1f - progress.value) * 3f).coerceIn(0f, 1f).times(255).toInt()
        }
        val under = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            strokeWidth = 1.5.dp.toPx()
            strokeCap = Paint.Cap.ROUND
        }
        val reach = size.width * 0.3f * progress.value
        drawIntoCanvas {
            it.nativeCanvas.drawPath(path, fill)
            it.nativeCanvas.drawPath(part, line)
            it.nativeCanvas.drawLine(size.width / 2f - reach, size.height - 2f, size.width / 2f + reach, size.height - 2f, under)
        }
    }
}

@Composable
fun ElegantHeader(compact: Boolean = false, showSubtitle: Boolean = true) {
    val f = fonts()
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(1100, delayMillis = 900, easing = FastOutSlowInEasing)) }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Title(f.script, if (compact) 56.dp else 66.dp)
        if (showSubtitle) Text(
            "Aplicación desarrollada para facilitar el uso de los servicios de telefonía del pueblo",
            color = Soft, fontSize = if (compact) 9.sp else 11.sp, lineHeight = if (compact) 11.sp else 14.sp, textAlign = TextAlign.Center,
            fontFamily = FontFamily(f.text),
            modifier = Modifier.graphicsLayer { alpha = appear.value; translationY = (1f - appear.value) * 24f }
        )
    }
}
