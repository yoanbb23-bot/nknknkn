package com.parkbella.estudio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlin.math.max

// mask: 255 = piel del rostro, 0 = no tocar (fondo, pelo, ojos, cejas y boca)
class FaceMask(val mask: ByteArray, val faces: Int)

// Detecta los rostros dentro del teléfono, sin internet. Llamar fuera del hilo principal.
fun findFaces(source: Bitmap): FaceMask {
    val w = source.width
    val h = source.height
    val finder = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setMinFaceSize(0.08f)
            .build()
    )
    val outliner = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .build()
    )
    val canvasBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(canvasBitmap)
    canvas.drawColor(Color.BLACK)
    val holesBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val holes = Canvas(holesBitmap)
    holes.drawColor(Color.BLACK)
    var faceWidth = 0
    var count = 0
    try {
        for (found in Tasks.await(finder.process(InputImage.fromBitmap(source, 0)))) {
            // El contorno detallado solo sale para un rostro, así que se recorta cada uno
            val box = found.boundingBox
            val pad = box.width() / 2
            val area = Rect(box.left - pad, box.top - pad, box.right + pad, box.bottom + pad)
            if (!area.intersect(0, 0, w, h)) continue
            val crop = Bitmap.createBitmap(source, area.left, area.top, area.width(), area.height())
            val face = Tasks.await(outliner.process(InputImage.fromBitmap(crop, 0)))
                .maxByOrNull { it.boundingBox.width() } ?: continue
            if (draw(canvas, holes, face, area.left.toFloat(), area.top.toFloat())) {
                count++
                faceWidth = max(faceWidth, face.boundingBox.width())
            }
        }
    } finally {
        finder.close()
        outliner.close()
    }
    // Degradado amplio en el borde de la cara y corto alrededor de ojos, cejas y boca
    fun blurred(bitmap: Bitmap, radius: Int): IntArray {
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        return boxBlur(boxBlur(px, w, h, radius), w, h, radius)
    }
    val oval = blurred(canvasBitmap, max(3, faceWidth / 12))
    val parts = blurred(holesBitmap, max(2, faceWidth / 45))
    val mask = ByteArray(w * h) {
        val t = (((oval[it] and 255) / 255f - 0.3f) / 0.7f).coerceIn(0f, 1f)
        val face = t * t * (3f - 2f * t)
        val keep = 1f - ((parts[it] and 255) / 255f * 1.7f).coerceAtMost(1f)
        (face * keep * 255f).toInt().toByte()
    }
    return FaceMask(mask, count)
}

private fun draw(canvas: Canvas, holes: Canvas, face: Face, dx: Float, dy: Float): Boolean {
    fun points(type: Int): List<PointF> = face.getContour(type)?.points.orEmpty()
    fun path(list: List<PointF>) = Path().apply {
        list.forEachIndexed { i, p -> if (i == 0) moveTo(p.x + dx, p.y + dy) else lineTo(p.x + dx, p.y + dy) }
        close()
    }
    val oval = points(FaceContour.FACE)
    if (oval.isEmpty()) return false
    val size = face.boundingBox.width().toFloat()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawPath(path(oval), paint)

    paint.style = Paint.Style.FILL_AND_STROKE
    paint.strokeJoin = Paint.Join.ROUND
    fun protect(list: List<PointF>, margin: Float) {
        if (list.isEmpty()) return
        paint.strokeWidth = size * margin
        holes.drawPath(path(list), paint)
    }
    protect(points(FaceContour.LEFT_EYE), 0.07f)
    protect(points(FaceContour.RIGHT_EYE), 0.07f)
    protect(points(FaceContour.LEFT_EYEBROW_TOP) + points(FaceContour.LEFT_EYEBROW_BOTTOM).reversed(), 0.06f)
    protect(points(FaceContour.RIGHT_EYEBROW_TOP) + points(FaceContour.RIGHT_EYEBROW_BOTTOM).reversed(), 0.06f)
    protect(points(FaceContour.UPPER_LIP_TOP) + points(FaceContour.LOWER_LIP_BOTTOM).reversed(), 0.05f)
    return true
}
