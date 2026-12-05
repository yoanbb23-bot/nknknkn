package com.parkbella.estudio

import android.graphics.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlin.math.*

private val stickers = listOf(
    "Tiara", "Gatita", "Santa", "Reno", "Duende", "Zombie", "Bruja", "Vampiro", "Calabaza",
    "Policía", "Enfermera", "Gafas", "Gafas corazón", "Lentes de sol", "Aviador",
    "Lentes estrella", "Bigote", "Payaso", "Enamorada"
)
private val warps = listOf("Ojos grandes", "Nariz gigante", "Boca gigante", "Cabezón", "Carita", "Alien", "Remolino")
private val effects = listOf("Navidad nevada", "Espejo", "Cómic", "Neón", "Destellos")
val funFilters = listOf("Ninguno") + stickers + warps + effects

fun needsFace(name: String) = name in stickers || name in warps

private val Gold = Color.rgb(212, 175, 55)

@Composable
fun FilterStrip(selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AppButton("★ Sorpresa", Modifier.width(100.dp), false) {
            onSelect(funFilters.drop(1).filter { it != selected }.random())
        }
        funFilters.forEach { name ->
            AppButton(name, Modifier.width(100.dp), name == selected) { onSelect(name) }
        }
    }
}

private fun detector(live: Boolean) = FaceDetection.getClient(
    FaceDetectorOptions.Builder()
        .setPerformanceMode(
            if (live) FaceDetectorOptions.PERFORMANCE_MODE_FAST else FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE
        )
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
        .setMinFaceSize(0.08f)
        .apply { if (live) enableTracking() }
        .build()
)

// Filtros en la cámara: sigue todos los rostros que aparezcan. Usar siempre desde el mismo hilo.
class LiveFilter {
    private val finder = detector(true)

    fun process(frame: Bitmap, name: String): Pair<Bitmap, Int> {
        val faces = if (needsFace(name)) Tasks.await(finder.process(InputImage.fromBitmap(frame, 0))) else emptyList<Face>()
        return render(frame, faces, name) to faces.size
    }

    fun close() = finder.close()
}

// Devuelve la foto con el efecto y un aviso (vacío si todo salió bien). Llamar fuera del hilo principal.
fun applyFun(source: Bitmap, name: String): Pair<Bitmap, String> {
    if (name == "Ninguno") return source to ""
    return try {
        var faces = emptyList<Face>()
        if (needsFace(name)) {
            val finder = detector(false)
            faces = try {
                Tasks.await(finder.process(InputImage.fromBitmap(source, 0)))
            } finally {
                finder.close()
            }
            if (faces.isEmpty()) return source to "No se detectó un rostro para este filtro"
        }
        render(source, faces, name) to ""
    } catch (e: Throwable) {
        source to "No se pudo aplicar este filtro"
    }
}

private fun render(source: Bitmap, faces: List<Face>, name: String): Bitmap {
    var out = source.copy(Bitmap.Config.ARGB_8888, true)
    when (name) {
        "Espejo" -> mirror(out, source)
        "Cómic" -> out = recolor(source, false)
        "Neón" -> out = recolor(source, true)
        "Destellos" -> sparkles(Canvas(out), out.width, out.height)
        "Navidad nevada" -> snow(Canvas(out), out.width, out.height)
        in warps -> faces.forEach { distort(out, it, name) }
        else -> faces.forEach { sticker(Canvas(out), it, name) }
    }
    return out
}

private fun distort(bitmap: Bitmap, face: Face, name: String) {
    val box = face.boundingBox
    val w = box.width().toFloat()
    fun at(type: Int) = face.getLandmark(type)?.position
    fun eyes(radius: Float, power: Float) {
        for (type in listOf(FaceLandmark.LEFT_EYE, FaceLandmark.RIGHT_EYE)) {
            val p = at(type) ?: continue
            warp(bitmap, p.x, p.y, w * radius, power)
        }
    }
    val cx = box.exactCenterX()
    val cy = box.exactCenterY()
    when (name) {
        "Ojos grandes" -> eyes(0.2f, 0.55f)
        "Nariz gigante" -> at(FaceLandmark.NOSE_BASE)?.let { warp(bitmap, it.x, it.y - w * 0.06f, w * 0.27f, 0.65f) }
        "Boca gigante" -> at(FaceLandmark.MOUTH_BOTTOM)?.let { warp(bitmap, it.x, it.y - w * 0.07f, w * 0.34f, 0.65f) }
        "Cabezón" -> warp(bitmap, cx, cy, w * 1.1f, 0.5f)
        "Carita" -> warp(bitmap, cx, cy, w * 0.75f, -0.7f)
        "Alien" -> {
            warp(bitmap, cx, box.bottom - w * 0.15f, w * 0.55f, -0.6f)
            warp(bitmap, cx, box.top + w * 0.15f, w * 0.7f, 0.35f)
            eyes(0.24f, 0.65f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, w * 0.75f, Color.argb(120, 60, 255, 110), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            Canvas(bitmap).drawCircle(cx, cy, w * 0.75f, paint)
        }
        "Remolino" -> warp(bitmap, cx, cy, w * 0.65f, 0f, 2.2f)
    }
}

// power > 0 agranda el centro, power < 0 lo encoge; twist lo gira
private fun warp(bitmap: Bitmap, cx: Float, cy: Float, radius: Float, power: Float, twist: Float = 0f) {
    val r = radius.toInt()
    if (r < 2) return
    val x0 = (cx.toInt() - r).coerceAtLeast(0)
    val y0 = (cy.toInt() - r).coerceAtLeast(0)
    val w = min(bitmap.width, cx.toInt() + r) - x0
    val h = min(bitmap.height, cy.toInt() + r) - y0
    if (w < 1 || h < 1) return
    val src = IntArray(w * h)
    bitmap.getPixels(src, 0, w, x0, y0, w, h)
    val out = src.copyOf()
    for (y in 0 until h) for (x in 0 until w) {
        val dx = x + x0 - cx
        val dy = y + y0 - cy
        val d = hypot(dx, dy) / radius
        if (d >= 1f) continue
        val fall = (1f - d) * (1f - d)
        val k = 1f - power * fall
        val angle = twist * fall
        val c = cos(angle)
        val s = sin(angle)
        val sx = (cx + (dx * c - dy * s) * k - x0).toInt().coerceIn(0, w - 1)
        val sy = (cy + (dx * s + dy * c) * k - y0).toInt().coerceIn(0, h - 1)
        out[y * w + x] = src[sy * w + sx]
    }
    bitmap.setPixels(out, 0, w, x0, y0, w, h)
}

// Los adornos se dibujan en unidades del ancho del rostro, con el centro entre los ojos
private fun sticker(canvas: Canvas, face: Face, name: String) {
    val a = face.getLandmark(FaceLandmark.LEFT_EYE)?.position ?: return
    val b = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position ?: return
    val (left, right) = if (a.x < b.x) a to b else b to a
    val w = face.boundingBox.width().toFloat()
    val eye = hypot(right.x - left.x, right.y - left.y) / 2f / w
    canvas.save()
    canvas.translate((left.x + right.x) / 2f, (left.y + right.y) / 2f)
    canvas.rotate(Math.toDegrees(atan2(right.y - left.y, right.x - left.x).toDouble()).toFloat())
    canvas.scale(w, w)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 0.022f; color = Gold
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    fun shape(color: Int, vararg p: Float) {
        val path = Path()
        path.moveTo(p[0], p[1])
        for (i in 2 until p.size step 2) path.lineTo(p[i], p[i + 1])
        path.close()
        fill.color = color
        canvas.drawPath(path, fill)
        canvas.drawPath(path, line)
    }
    fun dot(x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        canvas.drawCircle(x, y, r, fill)
    }
    fun oval(x: Float, y: Float, rx: Float, ry: Float, color: Int) {
        fill.color = color
        canvas.drawOval(RectF(x - rx, y - ry, x + rx, y + ry), fill)
    }
    fun stroke(color: Int, width: Float, x1: Float, y1: Float, x2: Float, y2: Float) {
        val old = line.color
        val oldWidth = line.strokeWidth
        line.color = color
        line.strokeWidth = width
        canvas.drawLine(x1, y1, x2, y2, line)
        line.color = old
        line.strokeWidth = oldWidth
    }
    fun heart(x: Float, y: Float, r: Float, color: Int) {
        val path = Path().apply {
            moveTo(x, y + r)
            cubicTo(x - r * 2f, y - r * 0.2f, x - r * 0.7f, y - r * 1.5f, x, y - r * 0.4f)
            cubicTo(x + r * 0.7f, y - r * 1.5f, x + r * 2f, y - r * 0.2f, x, y + r)
        }
        fill.color = color
        canvas.drawPath(path, fill)
        canvas.drawPath(path, line)
    }
    fun bridge() {
        canvas.drawLine(-eye + 0.15f, -0.02f, eye - 0.15f, -0.02f, line)
        canvas.drawLine(-eye - 0.17f, -0.02f, -0.5f, -0.05f, line)
        canvas.drawLine(eye + 0.17f, -0.02f, 0.5f, -0.05f, line)
    }
    val nose = 0.3f
    val mouth = 0.5f
    val red = Color.rgb(200, 20, 35)
    val black = Color.rgb(22, 22, 26)
    val skinTop = -0.48f
    when (name) {
        "Tiara" -> {
            shape(Gold, -0.4f, -0.5f, -0.45f, -0.75f, -0.22f, -0.64f, -0.15f, -0.87f, -0.07f, -0.7f, 0f, -1.0f,
                0.07f, -0.7f, 0.15f, -0.87f, 0.22f, -0.64f, 0.45f, -0.75f, 0.4f, -0.5f, 0f, -0.57f)
            for ((x, y) in listOf(-0.45f to -0.77f, -0.15f to -0.89f, 0f to -1.02f, 0.15f to -0.89f, 0.45f to -0.77f))
                dot(x, y, 0.035f, Color.WHITE)
        }
        "Gatita" -> {
            for (s in listOf(-1f, 1f)) {
                shape(black, s * 0.5f, -0.4f, s * 0.47f, -0.95f, s * 0.13f, -0.62f)
                shape(Color.rgb(255, 150, 180), s * 0.42f, -0.52f, s * 0.43f, -0.8f, s * 0.24f, -0.62f)
                for (k in -1..1) canvas.drawLine(s * 0.14f, nose + k * 0.04f, s * 0.55f, nose + k * 0.12f, line)
            }
            shape(Color.rgb(255, 120, 160), -0.07f, nose - 0.04f, 0.07f, nose - 0.04f, 0f, nose + 0.04f)
        }
        "Santa" -> {
            // Barba por debajo de la boca y gorro con pompón
            for (i in -4..4) {
                val x = i * 0.11f
                dot(x, mouth + 0.3f - abs(i) * 0.05f, 0.13f, Color.WHITE)
                if (abs(i) < 3) dot(x, mouth + 0.46f - abs(i) * 0.04f, 0.12f, Color.WHITE)
            }
            for (s in listOf(-1f, 1f)) oval(s * 0.13f, mouth - 0.09f, 0.15f, 0.055f, Color.WHITE)
            shape(red, -0.5f, skinTop, -0.2f, -1.05f, 0.25f, -1.15f, 0.7f, -0.7f, 0.35f, -0.85f, 0.5f, skinTop)
            dot(0.72f, -0.68f, 0.11f, Color.WHITE)
            for (i in -5..5) dot(i * 0.1f, skinTop, 0.085f, Color.WHITE)
        }
        "Reno" -> {
            val brown = Color.rgb(120, 75, 40)
            for (s in listOf(-1f, 1f)) {
                stroke(brown, 0.08f, s * 0.22f, -0.55f, s * 0.42f, -1.15f)
                stroke(brown, 0.06f, s * 0.29f, -0.76f, s * 0.62f, -0.9f)
                stroke(brown, 0.06f, s * 0.37f, -0.99f, s * 0.2f, -1.18f)
                stroke(brown, 0.05f, s * 0.52f, -0.855f, s * 0.6f, -1.08f)
            }
            dot(0f, nose - 0.02f, 0.12f, red)
            dot(-0.04f, nose - 0.06f, 0.03f, Color.WHITE)
        }
        "Duende" -> {
            val green = Color.rgb(30, 130, 60)
            for (s in listOf(-1f, 1f)) shape(Color.rgb(235, 180, 150), s * 0.5f, -0.05f, s * 0.82f, -0.3f, s * 0.52f, 0.22f)
            shape(green, -0.52f, skinTop, 0f, -1.3f, 0.52f, skinTop)
            shape(red, -0.54f, skinTop - 0.06f, 0.54f, skinTop - 0.06f, 0.52f, skinTop + 0.07f, -0.52f, skinTop + 0.07f)
            dot(0f, -1.32f, 0.08f, Gold)
            for (s in listOf(-1f, 1f)) dot(s * 0.3f, nose - 0.05f, 0.08f, Color.argb(110, 230, 40, 60))
        }
        "Zombie" -> {
            oval(0f, 0.18f, 0.5f, 0.68f, Color.argb(85, 80, 150, 60))
            for (s in listOf(-1f, 1f)) {
                oval(s * eye, 0.02f, 0.16f, 0.12f, Color.argb(120, 45, 20, 55))
                dot(s * eye, 0f, 0.035f, Color.rgb(230, 240, 180))
            }
            val dark = Color.rgb(45, 30, 30)
            stroke(dark, 0.018f, -0.35f, -0.42f, 0.05f, -0.28f)
            for (i in 0..4) stroke(dark, 0.014f, -0.31f + i * 0.08f, -0.36f + i * 0.028f, -0.34f + i * 0.08f, -0.46f + i * 0.035f)
            stroke(dark, 0.018f, 0.2f, 0.28f, 0.4f, 0.55f)
            for (i in 0..3) stroke(dark, 0.014f, 0.2f + i * 0.055f, 0.37f + i * 0.045f, 0.28f + i * 0.055f, 0.3f + i * 0.045f)
        }
        "Bruja" -> {
            val purple = Color.rgb(55, 25, 75)
            shape(purple, -0.4f, -0.62f, -0.05f, -1.45f, 0.3f, -1.3f, 0.1f, -1.2f, 0.4f, -0.62f)
            oval(0f, -0.6f, 0.78f, 0.12f, purple)
            shape(Color.rgb(240, 120, 20), -0.39f, -0.72f, 0.37f, -0.72f, 0.4f, -0.62f, -0.4f, -0.62f)
            dot(0.16f, nose + 0.01f, 0.025f, Color.rgb(60, 110, 40))
        }
        "Vampiro" -> {
            for (s in listOf(-1f, 1f)) {
                shape(black, s * 0.45f, 0.7f, s * 0.82f, 0.35f, s * 0.72f, 1.15f, s * 0.15f, 1.0f)
                dot(s * eye, 0f, 0.035f, Color.argb(200, 230, 10, 10))
                shape(Color.WHITE, s * 0.12f, mouth - 0.03f, s * 0.06f, mouth - 0.02f, s * 0.085f, mouth + 0.12f)
            }
            shape(black, -0.45f, skinTop - 0.1f, 0f, skinTop - 0.2f, 0.45f, skinTop - 0.1f, 0f, -0.33f)
        }
        "Calabaza" -> {
            val orange = Color.rgb(240, 125, 15)
            oval(0f, -0.85f, 0.42f, 0.3f, orange)
            oval(0f, -0.85f, 0.2f, 0.3f, Color.rgb(255, 150, 30))
            shape(Color.rgb(60, 120, 40), -0.04f, -1.13f, 0.02f, -1.3f, 0.12f, -1.26f, 0.06f, -1.13f)
            for (s in listOf(-1f, 1f)) shape(black, s * 0.24f, -0.84f, s * 0.08f, -0.84f, s * 0.16f, -0.98f)
            shape(black, -0.22f, -0.74f, -0.08f, -0.7f, 0f, -0.76f, 0.08f, -0.7f, 0.22f, -0.74f, 0f, -0.62f)
        }
        "Policía" -> {
            val navy = Color.rgb(20, 40, 90)
            shape(navy, -0.55f, -0.62f, -0.62f, -1.0f, 0f, -1.15f, 0.62f, -1.0f, 0.55f, -0.62f)
            shape(black, -0.56f, -0.66f, 0.56f, -0.66f, 0.6f, -0.54f, 0f, -0.47f, -0.6f, -0.54f)
            val star = FloatArray(20)
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) 0.14f else 0.06f
                val t = (-PI / 2 + i * PI / 5).toFloat()
                star[i * 2] = cos(t) * r
                star[i * 2 + 1] = -0.86f + sin(t) * r
            }
            shape(Gold, *star)
        }
        "Enfermera" -> {
            shape(Color.WHITE, -0.46f, -0.56f, -0.38f, -0.98f, 0.38f, -0.98f, 0.46f, -0.56f, 0f, -0.62f)
            heart(0f, -0.79f, 0.11f, Color.rgb(235, 80, 130))
            for (s in listOf(-1f, 1f)) dot(s * 0.3f, nose - 0.05f, 0.08f, Color.argb(90, 240, 80, 110))
        }
        "Gafas" -> {
            line.color = black; line.strokeWidth = 0.035f
            for (s in listOf(-1f, 1f)) {
                dot(s * eye, 0f, 0.17f, Color.argb(35, 200, 230, 255))
                canvas.drawCircle(s * eye, 0f, 0.17f, line)
            }
            bridge()
        }
        "Gafas corazón" -> {
            for (s in listOf(-1f, 1f)) heart(s * eye, 0f, 0.16f, Color.argb(170, 235, 50, 110))
            bridge()
        }
        "Lentes de sol" -> {
            for (s in listOf(-1f, 1f)) {
                val area = RectF(s * eye - 0.18f, -0.11f, s * eye + 0.18f, 0.13f)
                fill.color = Color.argb(235, 15, 15, 18)
                canvas.drawRoundRect(area, 0.07f, 0.07f, fill)
                canvas.drawRoundRect(area, 0.07f, 0.07f, line)
                stroke(Color.argb(150, 255, 255, 255), 0.025f, s * eye - 0.1f, -0.05f, s * eye - 0.04f, -0.07f)
            }
            bridge()
        }
        "Aviador" -> {
            for (s in listOf(-1f, 1f)) {
                shape(Color.argb(190, 40, 90, 110), s * (eye - 0.15f), -0.1f, s * (eye + 0.18f), -0.1f,
                    s * (eye + 0.16f), 0.08f, s * (eye + 0.03f), 0.18f, s * (eye - 0.12f), 0.09f)
            }
            bridge()
            canvas.drawLine(-eye + 0.14f, -0.1f, eye - 0.14f, -0.1f, line)
        }
        "Lentes estrella" -> {
            for (s in listOf(-1f, 1f)) {
                val p = FloatArray(20)
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 0.24f else 0.12f
                    val t = (-PI / 2 + i * PI / 5).toFloat()
                    p[i * 2] = s * eye + cos(t) * r
                    p[i * 2 + 1] = sin(t) * r
                }
                shape(Color.argb(190, 20, 20, 20), *p)
            }
            canvas.drawLine(-eye + 0.1f, 0f, eye - 0.1f, 0f, line)
        }
        "Bigote" -> {
            val y = nose + 0.12f
            val path = Path().apply {
                moveTo(0f, y)
                cubicTo(0.1f, y - 0.1f, 0.25f, y + 0.08f, 0.38f, y - 0.06f)
                cubicTo(0.33f, y + 0.16f, 0.1f, y + 0.14f, 0f, y + 0.05f)
                cubicTo(-0.1f, y + 0.14f, -0.33f, y + 0.16f, -0.38f, y - 0.06f)
                cubicTo(-0.25f, y + 0.08f, -0.1f, y - 0.1f, 0f, y)
            }
            fill.color = black
            canvas.drawPath(path, fill)
        }
        "Payaso" -> {
            dot(0f, nose - 0.03f, 0.12f, red)
            dot(-0.04f, nose - 0.07f, 0.03f, Color.WHITE)
            val colors = intArrayOf(Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.MAGENTA)
            for (i in 0..8) {
                val t = (PI + i * PI / 8).toFloat()
                dot(cos(t) * 0.55f, -0.2f + sin(t) * 0.55f, 0.13f, colors[i % colors.size])
            }
        }
        "Enamorada" -> {
            val pink = Color.rgb(235, 40, 90)
            heart(-eye, 0f, 0.12f, pink); heart(eye, 0f, 0.12f, pink)
            heart(-0.55f, -0.55f, 0.09f, pink); heart(0f, -0.8f, 0.13f, pink); heart(0.55f, -0.55f, 0.09f, pink)
        }
    }
    canvas.restore()
}

private fun mirror(out: Bitmap, source: Bitmap) {
    val canvas = Canvas(out)
    canvas.save()
    canvas.clipRect(source.width / 2, 0, source.width, source.height)
    canvas.scale(-1f, 1f, source.width / 2f, 0f)
    canvas.drawBitmap(source, 0f, 0f, null)
    canvas.restore()
}

// Cómic: pocos colores y bordes negros. Neón: solo los bordes, brillando en colores.
private fun recolor(source: Bitmap, neon: Boolean): Bitmap {
    val w = source.width
    val h = source.height
    val px = IntArray(w * h)
    source.getPixels(px, 0, w, 0, 0, w, h)
    val gray = IntArray(w * h) { (Color.red(px[it]) * 77 + Color.green(px[it]) * 150 + Color.blue(px[it]) * 29) shr 8 }
    val out = IntArray(w * h)
    val step = max(1, max(w, h) / 900)
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        val edge = abs(gray[i] - gray[y * w + min(w - 1, x + step)]) + abs(gray[i] - gray[min(h - 1, y + step) * w + x])
        out[i] = if (neon) {
            Color.HSVToColor(floatArrayOf(360f * (x + y) / (w + h), 0.85f, min(1f, edge / 45f)))
        } else if (edge > 34) Color.BLACK
        else {
            fun level(c: Int) = min(255, c / 52 * 52 + 34)
            Color.rgb(level(Color.red(px[i])), level(Color.green(px[i])), level(Color.blue(px[i])))
        }
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

private fun sparkles(canvas: Canvas, w: Int, h: Int) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    val random = java.util.Random(7)
    val unit = min(w, h) / 100f
    repeat(70) {
        val x = random.nextFloat() * w
        // Más destellos cerca de los bordes para no tapar la cara
        val y = random.nextFloat() * h
        if (abs(x - w / 2f) < w * 0.22f && abs(y - h / 2f) < h * 0.28f) return@repeat
        val r = unit * (1f + random.nextFloat() * 2.5f)
        paint.color = if (it % 3 == 0) Color.WHITE else Gold
        paint.strokeWidth = r * 0.22f
        canvas.drawLine(x - r, y, x + r, y, paint)
        canvas.drawLine(x, y - r, x, y + r, paint)
        canvas.drawCircle(x, y, r * 0.25f, paint)
    }
}

private fun snow(canvas: Canvas, w: Int, h: Int) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val random = java.util.Random(11)
    val unit = min(w, h) / 100f
    repeat(160) {
        paint.color = Color.argb(120 + random.nextInt(130), 255, 255, 255)
        canvas.drawCircle(random.nextFloat() * w, random.nextFloat() * h, unit * (0.3f + random.nextFloat()), paint)
    }
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = unit * 3f
    paint.color = Color.rgb(180, 25, 35)
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    paint.strokeWidth = unit * 0.7f
    paint.color = Gold
    canvas.drawRect(unit * 2.5f, unit * 2.5f, w - unit * 2.5f, h - unit * 2.5f, paint)
}
