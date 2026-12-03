package com.parkbella.estudio

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max

private val filters = listOf("Original", "Belleza", "Radiante", "Cálido", "Rosado", "Blanco y negro")

@Composable
fun CameraScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) askCamera.launch(Manifest.permission.CAMERA) }

    var photo by remember { mutableStateOf<Bitmap?>(null) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Hacer fotos", onBack)
        val taken = photo
        when {
            !granted -> Button(
                onClick = { askCamera.launch(Manifest.permission.CAMERA) },
                modifier = Modifier.padding(20.dp)
            ) { Text("Permitir usar la cámara") }
            taken == null -> LiveCamera { photo = it }
            else -> FilterEditor(taken) { photo = null }
        }
    }
}

@Composable
private fun LiveCamera(onPhoto: (Bitmap) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var front by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    val controller = remember { LifecycleCameraController(context) }

    DisposableEffect(owner) {
        controller.bindToLifecycle(owner)
        onDispose { controller.unbind() }
    }
    LaunchedEffect(front) {
        controller.cameraSelector =
            if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
    }

    Column(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { PreviewView(it).apply { this.controller = controller } },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            OutlinedButton(onClick = { front = !front }, enabled = !busy) { Text("Girar cámara") }
            Button(enabled = !busy, onClick = {
                busy = true
                try {
                    controller.takePicture(
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                try {
                                    onPhoto(prepare(image, front))
                                } catch (e: Throwable) {
                                    toast(context, "No se pudo procesar la foto")
                                } finally {
                                    image.close()
                                    busy = false
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                busy = false
                                toast(context, "No se pudo tomar la foto")
                            }
                        }
                    )
                } catch (e: IllegalStateException) {
                    busy = false
                    toast(context, "La cámara aún no está lista")
                }
            }) { Text("Tomar foto") }
        }
    }
}

@Composable
private fun FilterEditor(original: Bitmap, onRetake: () -> Unit) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf("Belleza") }
    var result by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(original, filter) {
        result = null
        result = withContext(Dispatchers.Default) { applyFilter(original, filter) }
    }

    fun save() {
        val bitmap = result ?: return
        toast(context, if (saveToGallery(context, bitmap)) "Foto guardada en la galería" else "No se pudo guardar")
    }
    val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) save() else toast(context, "Sin permiso no se puede guardar")
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val shown = result
            if (shown == null) CircularProgressIndicator()
            else Image(shown.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.forEach { name ->
                if (name == filter) Button(onClick = {}) { Text(name) }
                else OutlinedButton(onClick = { filter = name }) { Text(name) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            OutlinedButton(onClick = onRetake) { Text("Otra foto") }
            Button(enabled = result != null, onClick = {
                if (Build.VERSION.SDK_INT < 29 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                    PackageManager.PERMISSION_GRANTED
                ) askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                else save()
            }) { Text("Guardar") }
        }
    }
}

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

// Endereza la foto, la refleja si es selfie y la reduce a un máximo de 1600 px
private fun prepare(image: ImageProxy, mirror: Boolean): Bitmap {
    val source = image.toBitmap()
    val scale = minOf(1f, 1600f / max(source.width, source.height))
    val m = Matrix()
    m.postScale(scale, scale)
    m.postRotate(image.imageInfo.rotationDegrees.toFloat())
    if (mirror) m.postScale(-1f, 1f)
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
}

// Suaviza solo los tonos de piel y conserva los bordes (ojos, pelo, etc.)
private fun smoothSkin(source: Bitmap): Bitmap {
    val w = source.width
    val h = source.height
    val small = Bitmap.createScaledBitmap(source, max(1, w / 5), max(1, h / 5), true)
    val blurred = Bitmap.createScaledBitmap(small, w, h, true)
    val a = IntArray(w * h)
    val b = IntArray(w * h)
    source.getPixels(a, 0, w, 0, 0, w, h)
    blurred.getPixels(b, 0, w, 0, 0, w, h)
    for (i in a.indices) {
        val p = a[i]
        val q = b[i]
        val r = (p shr 16) and 255
        val g = (p shr 8) and 255
        val bl = p and 255
        if (r > 60 && g > 30 && bl > 15 && r > g && r > bl && r - minOf(g, bl) > 10) {
            val r2 = (q shr 16) and 255
            val g2 = (q shr 8) and 255
            val b2 = q and 255
            val diff = abs(r - r2) + abs(g - g2) + abs(bl - b2)
            val k = 0.8f * max(0f, 1f - diff / 90f)
            val nr = (r + (r2 - r) * k).toInt()
            val ng = (g + (g2 - g) * k).toInt()
            val nb = (bl + (b2 - bl) * k).toInt()
            a[i] = (255 shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
    }
    return Bitmap.createBitmap(a, w, h, Bitmap.Config.ARGB_8888)
}

private fun applyFilter(source: Bitmap, name: String): Bitmap {
    if (name == "Original") return source
    val base = if (name == "Blanco y negro") source else smoothSkin(source)
    fun levels(r: Float, g: Float, b: Float, add: Float) = ColorMatrix(
        floatArrayOf(
            r, 0f, 0f, 0f, add,
            0f, g, 0f, 0f, add,
            0f, 0f, b, 0f, add,
            0f, 0f, 0f, 1f, 0f
        )
    )
    val matrix = when (name) {
        "Radiante" -> levels(1.08f, 1.08f, 1.08f, 10f)
        "Cálido" -> levels(1.10f, 1.02f, 0.90f, 6f)
        "Rosado" -> levels(1.10f, 0.97f, 1.04f, 8f)
        "Blanco y negro" -> ColorMatrix().apply { setSaturation(0f) }
        else -> levels(1.03f, 1.02f, 1.02f, 5f)
    }
    val out = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
    Canvas(out).drawBitmap(base, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) })
    return out
}

private fun saveToGallery(context: Context, bitmap: Bitmap): Boolean = try {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "ParkBella_${System.currentTimeMillis()}.jpg")
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ParkBella")
        }
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
    context.contentResolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it) }
} catch (e: Exception) {
    false
}
