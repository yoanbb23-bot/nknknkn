package com.parkbella.estudio

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val Yellow = Color(0xFFD4AF37)
private val Glass = Color(0xE6141008)

private class Tool(val name: String, val get: (Look) -> Int, val set: (Look, Int) -> Look)

private val tools = listOf(
    Tool("Alisado", { it.smooth }, { l, v -> l.copy(smooth = v) }),
    Tool("Aclarar", { it.whiten }, { l, v -> l.copy(whiten = v) }),
    Tool("Brillo", { it.bright }, { l, v -> l.copy(bright = v) }),
    Tool("Contraste", { it.contrast }, { l, v -> l.copy(contrast = v) }),
    Tool("Color", { it.color }, { l, v -> l.copy(color = v) }),
    Tool("Calidez", { it.warmth }, { l, v -> l.copy(warmth = v) }),
    Tool("Viñeta", { it.vignette }, { l, v -> l.copy(vignette = v) })
)

@Composable
fun FilterEditor(original: Bitmap, onRetake: () -> Unit) {
    val context = LocalContext.current
    var preset by remember { mutableStateOf("Natural") }
    var tool by remember { mutableStateOf(0) }
    var look by remember { mutableStateOf(Look()) }
    var applied by remember { mutableStateOf(Look()) }
    var compare by remember { mutableStateOf(false) }
    var retoucher by remember { mutableStateOf<Retoucher?>(null) }
    var result by remember { mutableStateOf<Bitmap?>(null) }
    var rendered by remember { mutableStateOf<Look?>(null) }
    var status by remember { mutableStateOf("") }

    LaunchedEffect(original) { retoucher = withContext(Dispatchers.Default) { Retoucher(original) } }
    LaunchedEffect(retoucher, applied) {
        val r = retoucher ?: return@LaunchedEffect
        val wanted = applied
        if (wanted.face) status = "Buscando rostros..."
        val (image, faces) = withContext(Dispatchers.Default) {
            r.render(wanted) to if (wanted.face) r.faceCount() else -1
        }
        result = image
        rendered = wanted
        status = when (faces) {
            -1 -> ""
            0 -> "No se detectó un rostro: no se alisa ni aclara la piel"
            1 -> "1 rostro detectado"
            else -> "$faces rostros detectados"
        }
    }

    var funny by remember { mutableStateOf(funFilters.first()) }
    var final by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }
    var note by remember { mutableStateOf("") }
    LaunchedEffect(result, funny) {
        val base = result ?: return@LaunchedEffect
        final = null
        val wanted = funny
        val (image, message) = withContext(Dispatchers.Default) { applyFun(base, wanted) }
        final = wanted to image
        note = message
    }

    fun save() {
        val bitmap = final?.second ?: return
        toast(context, if (saveToGallery(context, bitmap)) "Foto guardada en la galería" else "No se pudo guardar")
    }
    val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) save() else toast(context, "Sin permiso no se puede guardar")
    }
    val ready = final?.first == funny && rendered == applied && look == applied

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TopToggle("OTRA", false) { onRetake() }
            TopToggle("ORIGINAL", compare) { compare = !compare }
            TopToggle("GUARDAR", true, ready) {
                if (Build.VERSION.SDK_INT < 29 && !has(context, Manifest.permission.WRITE_EXTERNAL_STORAGE))
                    askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                else save()
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val shown = if (compare) original else final?.second ?: result ?: original
            Image(shown.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
            if (!compare && (rendered != applied || final == null)) CircularProgressIndicator(color = Color.White)
        }
        Text(
            note.ifEmpty { status }, color = Color.White, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(4.dp)
        )
        // Filtros divertidos
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppButton("★ Sorpresa", Modifier.width(100.dp), false) {
                funny = funFilters.drop(1).filter { it != funny }.random()
            }
            funFilters.forEach { name ->
                AppButton(name, Modifier.width(100.dp), name == funny) { funny = name }
            }
        }
        // Ajustes en círculos, como en la app de fotos de un teléfono
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tools.forEachIndexed { i, t ->
                Column(
                    Modifier.width(68.dp).clickable { tool = i },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(Glass)
                            .border(2.dp, if (i == tool) Yellow else Color(0x66FFFFFF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${t.get(look)}", color = if (i == tool) Yellow else Color.White,
                            fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(t.name, color = if (i == tool) Yellow else Color.White, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
        val current = tools[tool]
        Slider(
            value = current.get(look).toFloat(),
            onValueChange = { look = current.set(look, it.roundToInt()) },
            onValueChangeFinished = { applied = look },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Yellow,
                inactiveTrackColor = Color(0x66FFFFFF)
            ),
            modifier = Modifier.padding(horizontal = 32.dp)
        )
        // Filtros
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            presets.forEach { (name, value) ->
                Box(
                    Modifier.height(36.dp).clip(CircleShape)
                        .background(if (name == preset) Glass else Color.Transparent)
                        .clickable {
                            preset = name
                            look = value
                            applied = value
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(name.uppercase(), color = if (name == preset) Yellow else Color.White,
                        fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
