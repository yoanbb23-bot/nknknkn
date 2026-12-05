package com.parkbella.estudio

import android.graphics.*
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlin.math.*

val funFilters = listOf(
    "Ninguno", "Tiara", "Gatita", "Lentes estrella", "Bigote", "Payaso", "Enamorada",
    "Ojos grandes", "Espejo", "Cómic", "Neón", "Destellos"
)
private val faceFilters = setOf("Tiara", "Gatita", "Lentes estrella", "Bigote", "Payaso", "Enamorada", "Ojos grandes")

private val Gold = Color.rgb(212, 175, 55)

// Devuelve la foto con el efecto y un aviso (vacío si todo salió bien). Llamar fuera del hilo principal.
fun applyFun(source: Bitmap, name: String): Pair<Bitmap, String> {
    if (name == "Ninguno") return source to ""
    return try {
        var faces = emptyList<Face>()
        if (name in faceFilters) {
            val finder = FaceDetection.getClient(
                FaceDetectorOptions.Builder()
                    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                    .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                    .build()
            )
            faces = try {
                Tasks.await(finder.process(InputImage.fromBitmap(source, 0)))
            } finally {
                finder.close()
            }
            if (faces.isEmpty()) return source to "No se detectó un rostro para este filtro"
        }
        var out = source.copy(Bitmap.Config.ARGB_8888, true)
        when (name) {
            "Espejo" -> mirror(out, source)
            "Cómic" -> out = recolor(source, false)
            "Neón" -> out = recolor(source, true)
            "Destellos" -> sparkles(Canvas(out), out.width, out.height)
            "Ojos grandes" -> faces.forEach { face ->
                for (type in listOf(FaceLandmark.LEFT_EYE, FaceLandmark.RIGHT_EYE)) {
                    val eye = face.getLandmark(type)?.position ?: continue
                    bulge(out, eye.x, eye.y, face.boundingBox.width() * 0.19f)
                }
            }
            else -> faces.forEach { sticker(Canvas(out), it, name) }
        }
        out to ""
    } catch (e: Throwable) {
        source to "No se pudo aplicar este filtro"
    }
}

// Los adornos se dibujan en unidades del ancho del rostro, con el centro entre los ojos
private fun sticker(canvas: Canvas, face: Face, name: String) {
    val a = face.getLandmark(FaceLandmark.LEFT_EYE)?.position ?: return
    val b = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position ?: return
    val (left, right) = if (a.x < b.x) a to b else b to a
    val cx = (left.x + right.x) / 2f
    val cy = (left.y + right.y) / 2f
    val w = face.boundingBox.width().toFloat()
    val eye = hypot(right.x - left.x, right.y - left.y) / 2f / w
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(Math.toDegrees(atan2(right.y - left.y, right.x - left.x).toDouble()).toFloat())
    canvas.scale(w, w)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 0.025f; color = Gold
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
    val nose = 0.3f
    when (name) {
        "Tiara" -> {
            shape(Gold, -0.4f, -0.5f, -0.45f, -0.75f, -0.22f, -0.64f, -0.15f, -0.87f, -0.07f, -0.7f, 0f, -1.0f,
                0.07f, -0.7f, 0.15f, -0.87f, 0.22f, -0.64f, 0.45f, -0.75f, 0.4f, -0.5f, 0f, -0.57f)
            for ((x, y) in listOf(-0.45f to -0.77f, -0.15f to -0.89f, 0f to -1.02f, 0.15f to -0.89f, 0.45f to -0.77f))
                dot(x, y, 0.035f, Color.WHITE)
        }
        "Gatita" -> {
            for (s in listOf(-1f, 1f)) {
                shape(Color.rgb(25, 25, 25), s * 0.5f, -0.4f, s * 0.47f, -0.95f, s * 0.13f, -0.62f)
                shape(Color.rgb(255, 150, 180), s * 0.42f, -0.52f, s * 0.43f, -0.8f, s * 0.24f, -0.62f)
                for (k in -1..1) canvas.drawLine(s * 0.14f, nose + k * 0.04f, s * 0.55f, nose + k * 0.12f, line)
            }
            shape(Color.rgb(255, 120, 160), -0.07f, nose - 0.04f, 0.07f, nose - 0.04f, 0f, nose + 0.04f)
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
            fill.color = Color.rgb(30, 20, 15)
            canvas.drawPath(path, fill)
        }
        "Payaso" -> {
            dot(0f, nose - 0.03f, 0.12f, Color.rgb(230, 30, 40))
            dot(-0.04f, nose - 0.07f, 0.03f, Color.WHITE)
            val colors = intArrayOf(Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.MAGENTA)
            for (i in 0..8) {
                val t = (PI + i * PI / 8).toFloat()
                dot(cos(t) * 0.55f, -0.2f + sin(t) * 0.55f, 0.13f, colors[i % colors.size])
            }
        }
        "Enamorada" -> {
            fun heart(x: Float, y: Float, r: Float) {
                val path = Path().apply {
                    moveTo(x, y + r)
                    cubicTo(x - r * 2f, y - r * 0.2f, x - r * 0.7f, y - r * 1.5f, x, y - r * 0.4f)
                    cubicTo(x + r * 0.7f, y - r * 1.5f, x + r * 2f, y - r * 0.2f, x, y + r)
                }
                fill.color = Color.rgb(235, 40, 90)
                canvas.drawPath(path, fill)
                canvas.drawPath(path, line)
            }
            heart(-eye, 0f, 0.12f); heart(eye, 0f, 0.12f)
            heart(-0.55f, -0.55f, 0.09f); heart(0f, -0.8f, 0.13f); heart(0.55f, -0.55f, 0.09f)
        }
    }
    canvas.restore()
}

private fun bulge(bitmap: Bitmap, cx: Float, cy: Float, radius: Float) {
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
        val k = 1f - 0.45f * (1f - d) * (1f - d)
        val sx = (cx + dx * k - x0).toInt().coerceIn(0, w - 1)
        val sy = (cy + dy * k - y0).toInt().coerceIn(0, h - 1)
        out[y * w + x] = src[sy * w + sx]
    }
    bitmap.setPixels(out, 0, w, x0, y0, w, h)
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
            val v = min(1f, edge / 45f)
            Color.HSVToColor(floatArrayOf(360f * (x + y) / (w + h), 0.85f, v))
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
