package com.parkbella.estudio

import android.Manifest
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*

private val Accent = Color(0xFFD4AF37)

// Orden de los ajustes dentro de la lista de valores
private val names = listOf(
    "Granitos", "Suavidad", "Aclarar piel", "Exposición", "Contraste", "Altas luces", "Sombras",
    "Temperatura", "Tinte", "Saturación", "Intensidad", "Nitidez", "Claridad", "Desvanecer",
    "Grano", "Viñeta", "Blanco y negro", "Sepia"
)
// Estos van de -100 a 100; los demás de 0 a 100
private val centered = setOf(3, 4, 5, 6, 7, 8, 9, 10, 12)

private fun values(vararg changes: Pair<String, Int>): List<Int> {
    val list = MutableList(names.size) { 0 }
    for ((name, v) in changes) list[names.indexOf(name)] = v
    return list
}

private val styles = listOf(
    "Original" to values(),
    "Piel perfecta" to values("Granitos" to 85, "Suavidad" to 40, "Aclarar piel" to 12, "Nitidez" to 25),
    "Estudio" to values("Granitos" to 70, "Suavidad" to 25, "Contraste" to 18, "Claridad" to 15, "Nitidez" to 30, "Viñeta" to 25),
    "Quince" to values("Granitos" to 80, "Suavidad" to 40, "Exposición" to 10, "Temperatura" to 10, "Tinte" to 12, "Intensidad" to 25),
    "Boda" to values("Granitos" to 75, "Suavidad" to 30, "Exposición" to 12, "Altas luces" to -20, "Sombras" to 25, "Saturación" to -8),
    "Cine" to values("Granitos" to 60, "Contraste" to 25, "Sombras" to -10, "Temperatura" to -12, "Saturación" to -15, "Grano" to 15, "Viñeta" to 40),
    "Dorado" to values("Granitos" to 70, "Suavidad" to 25, "Temperatura" to 35, "Intensidad" to 20, "Altas luces" to -10),
    "Mate" to values("Granitos" to 60, "Contraste" to -12, "Desvanecer" to 45, "Saturación" to -12),
    "Pastel" to values("Granitos" to 70, "Suavidad" to 30, "Exposición" to 18, "Contraste" to -18, "Desvanecer" to 20, "Tinte" to 8),
    "Vintage" to values("Sepia" to 45, "Desvanecer" to 30, "Grano" to 35, "Viñeta" to 35),
    "B/N elegante" to values("Granitos" to 75, "Blanco y negro" to 100, "Contraste" to 30, "Claridad" to 20, "Viñeta" to 20)
)

private val crops = listOf("Completa" to 0f, "1:1" to 1f, "4:5" to 0.8f, "3:4" to 0.75f, "9:16" to 0.5625f, "5:7" to 5f / 7f)

private fun frame(source: Bitmap, turns: Int, flip: Boolean, ratio: Float): Bitmap {
    val m = Matrix()
    m.postRotate(turns * 90f)
    if (flip) m.postScale(-1f, 1f)
    val turned = Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
    if (ratio <= 0f) return turned
    var w = turned.width
    var h = (w / ratio).roundToInt()
    if (h > turned.height) {
        h = turned.height
        w = (h * ratio).roundToInt().coerceAtMost(turned.width)
    }
    return Bitmap.createBitmap(turned, (turned.width - w) / 2, (turned.height - h) / 2, w, h)
}

private fun develop(source: Bitmap, v: List<Int>): Bitmap {
    val w = source.width
    val h = source.height
    val px = IntArray(w * h)
    source.getPixels(px, 0, w, 0, 0, w, h)
    fun at(name: String) = v[names.indexOf(name)] / 100f
    val exposure = 2f.pow(at("Exposición"))
    val contrast = 1f + at("Contraste") * 0.6f
    val high = at("Altas luces") * 70f
    val shadow = at("Sombras") * 70f
    val temp = at("Temperatura") * 35f
    val tint = at("Tinte") * 25f
    val sat = 1f + at("Saturación")
    val vibrance = at("Intensidad")
    val sharp = at("Nitidez") * 1.4f
    val clarity = at("Claridad") * 0.7f
    val fade = at("Desvanecer")
    val grain = at("Grano") * 40f
    val vignette = at("Viñeta") * 0.8f
    val mono = at("Blanco y negro")
    val sepia = at("Sepia")
    val near = if (sharp > 0f) boxBlur(px, w, h, 1) else px
    val far = if (clarity != 0f) boxBlur(px, w, h, max(4, max(w, h) / 70)) else px
    val random = java.util.Random(3)
    val out = IntArray(w * h)
    fun light(p: Int) = ((p shr 16 and 255) * 77 + (p shr 8 and 255) * 150 + (p and 255) * 29) / 256f
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        val p = px[i]
        val base = light(p)
        var detail = 0f
        if (sharp > 0f) detail += (base - light(near[i])) * sharp
        if (clarity != 0f) detail += (base - light(far[i])).coerceIn(-50f, 50f) * clarity
        var r = (p shr 16 and 255) * exposure + detail + temp + tint * 0.5f
        var g = (p shr 8 and 255) * exposure + detail - tint
        var b = (p and 255) * exposure + detail - temp + tint * 0.5f
        val l = ((r * 77 + g * 150 + b * 29) / 256f).coerceIn(0f, 255f) / 255f
        val lift = high * l * l + shadow * (1f - l) * (1f - l)
        r = (r + lift - 128f) * contrast + 128f
        g = (g + lift - 128f) * contrast + 128f
        b = (b + lift - 128f) * contrast + 128f
        val gray = r * 0.299f + g * 0.587f + b * 0.114f
        val spread = (maxOf(r, g, b) - minOf(r, g, b)).coerceIn(0f, 255f) / 255f
        val s = (sat * (1f + vibrance * (1f - spread))) * (1f - mono)
        r = gray + (r - gray) * s
        g = gray + (g - gray) * s
        b = gray + (b - gray) * s
        if (sepia > 0f) {
            r += (gray * 1.12f + 14f - r) * sepia
            g += (gray * 0.95f + 6f - g) * sepia
            b += (gray * 0.74f - b) * sepia
        }
        if (fade > 0f) {
            r = r * (1f - fade * 0.25f) + fade * 52f
            g = g * (1f - fade * 0.25f) + fade * 50f
            b = b * (1f - fade * 0.25f) + fade * 54f
        }
        if (grain > 0f) {
            val n = (random.nextFloat() - 0.5f) * grain
            r += n; g += n; b += n
        }
        if (vignette > 0f) {
            val dx = (x - w / 2f) / (w / 2f)
            val dy = (y - h / 2f) / (h / 2f)
            val f = 1f - vignette * (dx * dx + dy * dy) / 2f
            r *= f; g *= f; b *= f
        }
        out[i] = (255 shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or
            (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

private data class Edit(
    val values: List<Int> = styles[1].second,
    val turns: Int = 0,
    val flip: Boolean = false,
    val crop: Int = 0
)

// Guarda el último retoque de piel para que las demás barras respondan más rápido
private class Studio(private val original: Bitmap) {
    private var shape: Triple<Int, Boolean, Int>? = null
    private var base = original
    private var retoucher: Retoucher? = null
    private var skinKey: List<Int>? = null
    private var skin = original

    @Synchronized
    fun render(e: Edit, funny: String): Bitmap {
        val wanted = Triple(e.turns, e.flip, e.crop)
        if (wanted != shape) {
            base = frame(original, e.turns, e.flip, crops[e.crop].second)
            retoucher = null
            skinKey = null
            shape = wanted
        }
        val key = e.values.take(3)
        if (key != skinKey) {
            skin = if (key.all { it == 0 }) base else {
                val r = retoucher ?: Retoucher(base).also { retoucher = it }
                r.render(Look(smooth = key[1], whiten = key[2], face = true, blemish = key[0]))
            }
            skinKey = key
        }
        return applyFun(develop(skin, e.values), funny).first
    }
}

@Composable
fun ProEditor(original: Bitmap, funny: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val studio = remember(original) { Studio(original) }
    var edit by remember { mutableStateOf(Edit()) }
    var applied by remember { mutableStateOf(Edit()) }
    var history by remember { mutableStateOf(listOf<Edit>()) }
    var done by remember { mutableStateOf<Pair<Edit, Bitmap>?>(null) }
    var tool by remember { mutableStateOf(0) }
    var style by remember { mutableStateOf("Piel perfecta") }
    var compare by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(applied) {
        val wanted = applied
        failed = false
        try {
            done = wanted to withContext(Dispatchers.Default) { studio.render(wanted, funny) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            failed = true
        }
    }

    fun commit(next: Edit) {
        if (next != applied) history = (history + applied).takeLast(30)
        edit = next
        applied = next
    }
    fun save() {
        val bitmap = done?.second ?: return
        toast(context, if (saveToGallery(context, bitmap)) "Foto guardada en la galería" else "No se pudo guardar")
    }
    val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) save() else toast(context, "Sin permiso no se puede guardar")
    }
    val ready = done?.first == applied && edit == applied

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TopToggle("CERRAR", false) { onClose() }
            TopToggle("DESHACER", false, history.isNotEmpty()) {
                val last = history.last()
                history = history.dropLast(1)
                edit = last
                applied = last
            }
            TopToggle("ANTES", compare) { compare = !compare }
            TopToggle("GUARDAR", true, ready) {
                if (Build.VERSION.SDK_INT < 29 && !has(context, Manifest.permission.WRITE_EXTERNAL_STORAGE))
                    askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                else save()
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            val shown = if (compare) original else done?.second ?: original
            Image(shown.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
            if (!ready && !failed) CircularProgressIndicator(color = Accent)
        }
        if (failed) Text("No hay memoria suficiente para este cambio", color = Color.White, fontSize = 12.sp)

        @Composable
        fun Strip(content: @Composable RowScope.() -> Unit) = Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )

        Strip {
            AppButton("Girar", Modifier.width(80.dp), false) { commit(applied.copy(turns = (applied.turns + 1) % 4)) }
            AppButton("Voltear", Modifier.width(80.dp), false) { commit(applied.copy(flip = !applied.flip)) }
            crops.forEachIndexed { i, c ->
                AppButton(c.first, Modifier.width(80.dp), applied.crop == i) { commit(applied.copy(crop = i)) }
            }
        }
        Strip {
            styles.forEach { (name, list) ->
                AppButton(name, Modifier.width(100.dp), style == name) {
                    style = name
                    commit(applied.copy(values = list))
                }
            }
        }
        Strip {
            names.forEachIndexed { i, name ->
                AppButton("$name\n${edit.values[i]}", Modifier.width(96.dp), tool == i) { tool = i }
            }
        }
        Slider(
            value = edit.values[tool].toFloat(),
            onValueChange = { v -> edit = edit.copy(values = edit.values.toMutableList().also { it[tool] = v.roundToInt() }) },
            onValueChangeFinished = { commit(edit) },
            valueRange = (if (tool in centered) -100f else 0f)..100f,
            colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Color(0x66FFFFFF)),
            modifier = Modifier.padding(horizontal = 28.dp)
        )
    }
}
