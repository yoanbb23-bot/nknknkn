package com.parkbella.estudio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Accent = Color(0xFFD4AF37)
private val Panel = Color(0xF0151515)

private val allSizes = listOf("5x7", "6x8", "8x10", "8x12", "10x15", "12x18", "16x24", "20x24", "24x32", "24x39")
private val largeSizes = allSizes.drop(allSizes.indexOf("8x10"))
private val lonaSizes = listOf("60x90 cm", "80x120 cm", "90x150 cm")
private val canvasSizes = listOf("60x90 cm", "80x120 cm")

private val accessories = listOf(
    Triple("lonas", "Lonas", "Tu foto en gran formato para decorar la fiesta o el hogar."),
    Triple("llaveros", "Llaveros", "Un recuerdo pequeño con tu foto para llevar o regalar."),
    Triple("postales", "Postales", "Postales con tus fotos para invitados y familiares."),
    Triple("otros", "Otros accesorios", "Pregúntanos por los demás detalles disponibles.")
)

private fun folder(context: Context, slot: String) = File(context.filesDir, "ejemplos/$slot").apply { mkdirs() }

private fun photos(context: Context, slot: String) =
    folder(context, slot).listFiles().orEmpty().sortedBy { it.name }

private fun decode(file: File, limit: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > limit) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}

@Composable
private fun FileImage(file: File, limit: Int, modifier: Modifier, scale: ContentScale) {
    val bitmap by produceState<Bitmap?>(null, file) { value = withContext(Dispatchers.IO) { decode(file, limit) } }
    val shown = bitmap
    if (shown != null) Image(shown.asImageBitmap(), contentDescription = null, modifier = modifier, contentScale = scale)
    else Box(modifier.background(Color(0xFF222222)))
}

@Composable
fun CategoryScreen(g: Gallery, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var target by rememberSaveable { mutableStateOf("") }
    var version by remember { mutableStateOf(0) }
    var open by remember { mutableStateOf<File?>(null) }
    var confirm by remember { mutableStateOf(false) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        val slot = target
        if (slot.isNotEmpty() && uris.isNotEmpty()) scope.launch {
            val failed = withContext(Dispatchers.IO) {
                var errors = 0
                uris.forEachIndexed { i, uri ->
                    try {
                        val image = load(context, uri)!!
                        File(folder(context, slot), "${System.currentTimeMillis()}_$i.jpg")
                            .outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                    } catch (e: Exception) {
                        errors++
                    }
                }
                errors
            }
            if (failed > 0) toast(context, "No se pudieron agregar $failed fotos")
            version++
        }
    }

    fun ask(what: String) {
        try {
            openWhatsApp(context, "Hola Park Bella Estudio, me interesa $what (${g.title}).")
        } catch (e: Exception) {
            toast(context, "No se pudo abrir WhatsApp")
        }
    }

    // Fila de fotos de ejemplo con el botón para agregar más
    @Composable
    fun Examples(slot: String) {
        val key = "${g.key}/$slot"
        val files = remember(key, version) { photos(context, key) }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            items(files) { file ->
                FileImage(file, 360, Modifier.size(96.dp, 124.dp).clip(Corner).clickable { open = file }, ContentScale.Crop)
            }
            item {
                Box(
                    Modifier.size(96.dp, 124.dp).clip(Corner).border(1.dp, Accent, Corner).clickable {
                        target = key
                        pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    contentAlignment = Alignment.Center
                ) { Text("+ Agregar\nfotos", color = Accent, fontSize = 13.sp) }
            }
        }
    }

    @Composable
    fun Card(title: String, text: String, content: @Composable ColumnScope.() -> Unit) {
        Column(Modifier.fillMaxWidth().clip(Corner).background(Panel).border(1.dp, Accent, Corner).padding(14.dp)) {
            Text(title, color = Accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(text, color = Color(0xFFCCCCCC), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            content()
        }
    }

    @Composable
    fun Sizes(title: String, text: String, sizes: List<String>, product: String, unit: String, slot: String) {
        Card(title, text) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sizes.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { size ->
                            AppButton("$size$unit", Modifier.weight(1f), false) { ask("$product $size$unit") }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Examples(slot)
        }
    }

    @Composable
    fun Heading(text: String) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp, modifier = Modifier.padding(top = 6.dp))
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(g.title, onBack)
            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Heading("LIBROS (PHOTOBOOKS)") }
                items(packs) { p ->
                    val short = p.name.removePrefix("Photobook ")
                    Card(p.name, "Libro de fotos de $short. Toca una opción para pedirla por WhatsApp.") {
                        p.options.forEach { o ->
                            Row(
                                Modifier.fillMaxWidth().clickable { ask("el ${p.name}, ${o.label}") }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text("✦  ${o.label}", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                Text(o.price, color = Accent, fontSize = 14.sp)
                            }
                        }
                        Examples("libro_" + short.substringBefore(" "))
                    }
                }
                if (g.key == "quince" || g.key == "bodas") {
                    item { Heading("ACCESORIOS") }
                    items(accessories) { (slot, name, text) ->
                        Card(name, text) {
                            if (slot == "lonas") Text("Medidas: " + lonaSizes.joinToString(" · "),
                                color = Color.White, fontSize = 13.sp)
                            Examples(slot)
                            AppButton("Preguntar por WhatsApp", Modifier.fillMaxWidth().padding(top = 8.dp), false) {
                                ask(name.lowercase())
                            }
                        }
                    }
                }
                if (g.key == "familia") {
                    item { Heading("FOTOS (EN PULGADAS)") }
                    item { Sizes("Niños y bebés", "Fotos sueltas, además de los libros.", allSizes, "una foto de niños de", "", "fotos_ninos") }
                    item { Sizes("Familia", "Fotos familiares desde 8x10.", largeSizes, "una foto familiar de", "", "fotos_familia") }
                }
                if (g.key == "embarazo") {
                    item { Heading("FOTOS (EN PULGADAS)") }
                    item { Sizes("Embarazadas", "Fotos desde 8x10.", largeSizes, "una foto de", "", "fotos") }
                }
                if (g.key == "familia" || g.key == "embarazo") {
                    item { Heading("GRAN FORMATO (EN CM)") }
                    item { Sizes("Lonas", "Impresión en lona.", lonaSizes, "una lona de", "", "lonas") }
                    item { Sizes("Cavas", "Cuadros en cava.", canvasSizes, "una cava de", "", "cavas") }
                }
            }
        }
        open?.let { file ->
            BackHandler { open = null }
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { open = null }) {
                FileImage(file, 1600, Modifier.fillMaxSize().padding(12.dp), ContentScale.Fit)
                AppButton("Eliminar foto", Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp).width(180.dp), false) {
                    confirm = true
                }
            }
        }
        if (confirm) AlertDialog(
            onDismissRequest = { confirm = false },
            shape = Corner,
            title = { Text("¿Eliminar esta foto?") },
            confirmButton = {
                TextButton(onClick = {
                    open?.delete()
                    open = null
                    confirm = false
                    version++
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } }
        )
    }
}
