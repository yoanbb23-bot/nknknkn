package com.parkbella.estudio

import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Typeface
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val GoldInk = android.graphics.Color.rgb(212, 175, 55)
private val LightInk = android.graphics.Color.rgb(255, 233, 168)

// Cámara y tiara propias, dibujadas en un lienzo de 100 x 100
private const val CAMERA = "M14 48 L30 48 L37 38 L63 38 L70 48 L86 48 Q92 48 92 54 L92 90 Q92 96 86 96 L14 96 Q8 96 8 90 L8 54 Q8 48 14 48 M50 54 a17 17 0 1 0 0.1 0 M50 63 a8 8 0 1 0 0.1 0 M76 58 L84 58"
private const val TIARA = "M28 33 Q50 25 72 33 M28 33 L24 17 L37 25 L41 11 L47 22 L50 3 L53 22 L59 11 L63 25 L76 17 L72 33 M24 14 a2 2 0 1 0 0.1 0 M50 0 a2 2 0 1 0 0.1 0 M76 14 a2 2 0 1 0 0.1 0 M41 8 a1.5 1.5 0 1 0 0.1 0 M59 8 a1.5 1.5 0 1 0 0.1 0"

private fun strokes(data: String): Path = PathParser().parsePathString(data).toPath().asAndroidPath()

private fun textPath(text: String, face: Typeface, width: Float, baseline: Float, share: Float): Pair<Path, Float> {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 100f; letterSpacing = 0.14f }
    paint.textSize = 100f * width * share / paint.measureText(text)
    val path = Path()
    paint.getTextPath(text, 0, text.length, (width - paint.measureText(text)) / 2f, baseline, path)
    return path to paint.textSize
}

// Dibuja solo la parte "progress" del trazo, contorno por contorno
private fun DrawScope.trace(path: Path, progress: Float, thickness: Float) {
    if (progress <= 0f) return
    val measure = PathMeasure(path, false)
    val part = Path()
    do {
        measure.getSegment(0f, measure.length * progress.coerceAtMost(1f), part, true)
    } while (measure.nextContour())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    drawIntoCanvas {
        paint.color = GoldInk
        paint.alpha = 60
        paint.strokeWidth = thickness * 3.5f
        it.nativeCanvas.drawPath(part, paint)
        paint.alpha = 255
        paint.color = if (progress < 1f) LightInk else GoldInk
        paint.strokeWidth = thickness
        it.nativeCanvas.drawPath(part, paint)
    }
}

private fun DrawScope.title(progress: Float, shine: Float) {
    val serif = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
    val (name, big) = textPath("Park Bella", serif, size.width, size.height * 0.62f, 0.82f)
    val (studio, _) = textPath("ESTUDIO", Typeface.create(Typeface.SERIF, Typeface.NORMAL), size.width, size.height * 0.94f, 0.42f)
    // Relleno dorado que aparece al terminar el trazo, con un brillo que lo recorre
    val alpha = ((progress - 0.75f) / 0.25f).coerceIn(0f, 1f)
    val x = -size.width + size.width * 3f * shine
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
            x, 0f, x + size.width * 0.5f, big * 0.3f,
            intArrayOf(GoldInk, android.graphics.Color.WHITE, GoldInk), null, android.graphics.Shader.TileMode.CLAMP
        )
        this.alpha = (alpha * 255).toInt()
    }
    drawIntoCanvas {
        it.nativeCanvas.drawPath(name, fill)
        it.nativeCanvas.drawPath(studio, fill)
    }
    trace(name, progress, 1.2.dp.toPx())
    trace(studio, progress, 0.8.dp.toPx())
}

@Composable
private fun shine(): Float {
    val loop = rememberInfiniteTransition(label = "brillo")
    val value by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "brillo")
    return value
}

// Nombre elegante del menú principal
@Composable
fun ElegantTitle() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(1500)) }
    val light = shine()
    Canvas(Modifier.fillMaxWidth().height(76.dp)) { title(progress.value, light) }
}

// Entrada de la app: nombre, cámara y tiara que se dibujan con trazos. Un toque la salta.
@Composable
fun IntroScreen(onDone: () -> Unit) {
    val time = remember { Animatable(0f) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        time.animateTo(1f, tween(3600, easing = LinearEasing))
        delay(900)
        done()
    }
    val light = shine()
    Column(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { done() },
        verticalArrangement = Arrangement.Center
    ) {
        val t = time.value
        Canvas(Modifier.fillMaxWidth().height(130.dp)) { title(t / 0.45f, light) }
        Canvas(Modifier.fillMaxWidth().height(260.dp)) {
            val side = minOf(size.width * 0.7f, size.height)
            val matrix = android.graphics.Matrix().apply {
                setScale(side / 100f, side / 100f)
                postTranslate((size.width - side) / 2f, 4.dp.toPx())
            }
            val camera = strokes(CAMERA).apply { transform(matrix) }
            val tiara = strokes(TIARA).apply { transform(matrix) }
            trace(camera, (t - 0.3f) / 0.4f, 2.dp.toPx())
            trace(tiara, (t - 0.68f) / 0.32f, 2.dp.toPx())
        }
    }
}
