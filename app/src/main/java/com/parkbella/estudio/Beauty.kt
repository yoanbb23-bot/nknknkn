package com.parkbella.estudio

import android.graphics.Bitmap
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

// Todos los ajustes van de 0 a 100. En brillo, contraste, color y calidez, 50 es "sin cambio".
data class Look(
    val smooth: Int = 50,
    val whiten: Int = 15,
    val bright: Int = 50,
    val contrast: Int = 50,
    val color: Int = 50,
    val warmth: Int = 50,
    val vignette: Int = 0,
    val face: Boolean = false,
    val blemish: Int = 60
)

val presets = listOf(
    "Original" to Look(smooth = 0, whiten = 0, blemish = 0),
    "Natural" to Look(),
    "Porcelana" to Look(smooth = 80, whiten = 45, bright = 54, color = 46, face = true),
    "Radiante" to Look(smooth = 55, whiten = 20, bright = 58, contrast = 55, color = 58),
    "Dorado" to Look(smooth = 50, warmth = 72, color = 56, vignette = 20),
    "Fresco" to Look(smooth = 45, whiten = 25, warmth = 35),
    "Estudio" to Look(smooth = 60, contrast = 62, vignette = 45),
    "Blanco y negro" to Look(smooth = 55, color = 0, contrast = 60)
)

private fun luma(r: Int, g: Int, b: Int) = (r * 77 + g * 150 + b * 29) shr 8

// Al subir la luz se aclaran más las sombras que las zonas ya claras
private fun soften(value: Float, light: Float): Float {
    val v = value.coerceIn(0f, 255f)
    return if (light > 0f) v + light * 1.5f * (1f - v / 255f) * (0.35f + v / 390f) * 1.4f
    else v + light * (0.4f + v / 425f)
}

// Desenfoque de caja (horizontal y vertical) con suma deslizante
fun boxBlur(src: IntArray, w: Int, h: Int, radius: Int): IntArray {
    fun pass(input: IntArray, lines: Int, length: Int, lineStep: Int, step: Int): IntArray {
        val out = IntArray(input.size)
        val n = radius * 2 + 1
        for (line in 0 until lines) {
            val start = line * lineStep
            var r = 0
            var g = 0
            var b = 0
            for (i in -radius..radius) {
                val p = input[start + i.coerceIn(0, length - 1) * step]
                r += (p shr 16) and 255
                g += (p shr 8) and 255
                b += p and 255
            }
            for (i in 0 until length) {
                out[start + i * step] = (255 shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
                val add = input[start + min(i + radius + 1, length - 1) * step]
                val sub = input[start + max(i - radius, 0) * step]
                r += ((add shr 16) and 255) - ((sub shr 16) and 255)
                g += ((add shr 8) and 255) - ((sub shr 8) and 255)
                b += (add and 255) - (sub and 255)
            }
        }
        return out
    }
    return pass(pass(src, h, w, w, 1), w, h, 1, w)
}

// Prepara la foto una sola vez para que las barras respondan rápido
class Retoucher(private val source: Bitmap) {
    private val w = source.width
    private val h = source.height
    private val pixels = IntArray(w * h).also { source.getPixels(it, 0, w, 0, 0, w, h) }
    private val blurred = boxBlur(pixels, w, h, max(2, max(w, h) / 160))

    // Dos escalas: la diferencia entre ellas son manchas y granitos; el poro queda fuera y se conserva
    private val fine = max(w, h).let { side -> boxBlur(pixels, w, h, max(1, side / 800)) }
    private val broad = max(w, h).let { side ->
        val r = max(4, side / 130)
        boxBlur(boxBlur(pixels, w, h, r), w, h, r)
    }

    // El rostro solo se busca cuando un filtro lo necesita (Porcelana)
    private val found: FaceMask by lazy {
        try {
            findFaces(source)
        } catch (e: Exception) {
            FaceMask(ByteArray(w * h), 0)
        }
    }

    fun faceCount(): Int = found.faces

    fun render(look: Look): Bitmap {
        val mask = if (look.face) found.mask else null
        val out = IntArray(w * h)
        val smooth = look.smooth / 100f
        val blemish = look.blemish / 100f
        val whiten = look.whiten / 100f
        val bright = (look.bright - 50) * 0.9f
        val contrast = 1f + (look.contrast - 50) / 100f
        val sat = look.color / 50f
        val warm = (look.warmth - 50) * 0.6f
        val vig = look.vignette / 100f * 0.75f
        val cx = w / 2f
        val cy = h / 2f
        val maxD = cx * cx + cy * cy
        val cores = Runtime.getRuntime().availableProcessors().coerceIn(1, 8)
        (0 until cores).map { core -> thread {
        for (y in h * core / cores until h * (core + 1) / cores) {
            for (x in 0 until w) {
                val i = y * w + x
                val p = pixels[i]
                val r0 = (p shr 16) and 255
                val g0 = (p shr 8) and 255
                val b0 = p and 255
                var r = r0.toFloat()
                var g = g0.toFloat()
                var b = b0.toFloat()

                // Detección de tonos de piel (sirve para pieles claras y oscuras)
                // En Porcelana el color se mide en la imagen suavizada para que no haya cortes
                val c = if (mask != null) blurred[i] else p
                val rc = (c shr 16) and 255
                val gc = (c shr 8) and 255
                val bc = c and 255
                val cb = 128f - 0.169f * rc - 0.331f * gc + 0.5f * bc
                val cr = 128f + 0.5f * rc - 0.419f * gc - 0.081f * bc
                val ramp = if (mask == null) 12f else 24f
                val tone = (1f - max(abs(cb - 105f) - 20f, 0f) / ramp).coerceIn(0f, 1f) *
                    (1f - max(abs(cr - 153f) - 18f, 0f) / ramp).coerceIn(0f, 1f)
                val skin = if (mask == null) tone else {
                    val lit = ((luma(r0, g0, b0) - 25) / 60f).coerceIn(0f, 1f)
                    (mask[i].toInt() and 255) / 255f * lit * (0.4f + 0.6f * tone)
                }
                if (skin > 0f) {
                    val s = fine[i]
                    val l = broad[i]
                    val dr = ((s shr 16) and 255) - ((l shr 16) and 255)
                    val dg = ((s shr 8) and 255) - ((l shr 8) and 255)
                    val db = (s and 255) - (l and 255)
                    val dark = -(dr * 77 + dg * 150 + db * 29) / 256f
                    val red = (dr - dg).toFloat()
                    val spot = (max(dark - 3f, 0f) / 9f + max(red - 3f, 0f) / 7f).coerceAtMost(1f)
                    // Los contrastes muy fuertes (pestañas, cejas, pelo, labios) no se tocan
                    val keep = (1f - max(abs(dark) - 28f, 0f) / 22f).coerceIn(0f, 1f)
                    val k = skin * keep * max(smooth * 0.65f, blemish * spot)
                    r -= dr * k
                    g -= dg * k
                    b -= db * k
                    val wk = whiten * skin * 0.26f
                    r += (255f - r) * wk
                    g += (255f - g) * wk
                    b += (255f - b) * wk
                }

                val gray = 0.299f * r + 0.587f * g + 0.114f * b
                r = soften((gray + (r - gray) * sat - 128f) * contrast + 128f, bright) + warm
                g = soften((gray + (g - gray) * sat - 128f) * contrast + 128f, bright)
                b = soften((gray + (b - gray) * sat - 128f) * contrast + 128f, bright) - warm
                if (vig > 0f) {
                    val d = ((x - cx) * (x - cx) + (y - cy) * (y - cy)) / maxD
                    val f = 1f - vig * d
                    r *= f
                    g *= f
                    b *= f
                }
                out[i] = (255 shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or
                    (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
            }
        }
        } }.forEach { it.join() }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}

// HDR: combina varias exposiciones dando más peso a las zonas bien iluminadas de cada una
fun mergeHdr(shots: List<Bitmap>): Bitmap {
    val w = shots.minOf { it.width }
    val h = shots.minOf { it.height }
    val size = w * h
    val sr = FloatArray(size)
    val sg = FloatArray(size)
    val sb = FloatArray(size)
    val sw = FloatArray(size)
    val table = FloatArray(256) { val v = (it / 255f - 0.5f) / 0.22f; exp(-0.5f * v * v) + 0.001f }
    val px = IntArray(size)
    for (shot in shots) {
        shot.getPixels(px, 0, w, 0, 0, w, h)
        val soft = boxBlur(px, w, h, 4)
        for (i in 0 until size) {
            val q = soft[i]
            val k = table[luma((q shr 16) and 255, (q shr 8) and 255, q and 255)]
            val p = px[i]
            sr[i] += k * ((p shr 16) and 255)
            sg[i] += k * ((p shr 8) and 255)
            sb[i] += k * (p and 255)
            sw[i] += k
        }
    }
    for (i in 0 until size) {
        px[i] = (255 shl 24) or ((sr[i] / sw[i]).toInt() shl 16) or
            ((sg[i] / sw[i]).toInt() shl 8) or (sb[i] / sw[i]).toInt()
    }
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
}
